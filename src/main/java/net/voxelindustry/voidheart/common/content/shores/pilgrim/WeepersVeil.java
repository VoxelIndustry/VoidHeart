package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import eu.pb4.trinkets.api.TrinketsApi;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.content.shores.BlackBloodPoolBlock;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.shores.ShoresEnvironment;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.Random;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Weeper's Veil, worn in the face slot: a blow from any creature spills its wearer's black blood round them ({@link VeilSpill}), as pools that slow
 * whatever wades through them and wither and weaken the foes among them, and dry within seconds. Its wearer wades through every black blood pool freely,
 * the Weeping's and the pilgrims' too, and draws no corruption from them. Players wade through spilled blood freely too, so it never hinders a covenant.
 */
public final class WeepersVeil
{
    public static final String SLOT = "head/face";

    /** Ticks after a spill before the next blow spills again, so a flurry of small blows doesn't flood the floor. */
    public static final int REST      = 10;
    /** How long a foe in spilled blood stays withered and weakened, and how low that may run before standing there renews it. */
    public static final int FOE_TICKS = 60;
    public static final int FOE_RENEW = 20;
    private static final int SPLASHES = 4;

    /** When a wearer last spilled. Not saved. */
    private static final AttachmentType<Long> SPILLED_AT = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "weepers_veil_spill"));

    private WeepersVeil()
    {
    }

    public static void register()
    {
        ServerLivingEntityEvents.AFTER_DAMAGE.register(WeepersVeil::onHurt);
    }

    public static boolean wearing(Player player)
    {
        var attachment = TrinketsApi.getAttachment(player);
        return attachment != null && attachment.isEquipped(stack -> stack.is(VoidHeartItems.WEEPERS_VEIL), true);
    }

    /** Whether a player wades through a block unslowed: any black blood for the veil's wearer, the blood it spilled for everyone. */
    public static boolean wades(Player player, BlockState state)
    {
        return state.is(ShoresContent.BLACK_BLOOD_POOL) && (state.getValue(BlackBloodPoolBlock.SPILLED) || wearing(player));
    }

    /** Whether a creature in spilled blood is withered by it: a monster, or anything else hunting a player, never a player or a pet. */
    public static boolean foe(Entity entity)
    {
        if (!(entity instanceof LivingEntity) || entity instanceof Player || entity instanceof OwnableEntity owned && owned.getOwnerReference() != null)
            return false;
        return entity instanceof Enemy || entity instanceof Mob mob && mob.getTarget() instanceof Player;
    }

    /** A foe standing in spilled blood is withered and weakened for a while, renewed while it stays. */
    public static void sicken(LivingEntity foe)
    {
        var withered = foe.getEffect(MobEffects.WITHER);
        if (withered != null && withered.getDuration() > FOE_RENEW)
            return;
        foe.addEffect(new MobEffectInstance(MobEffects.WITHER, FOE_TICKS));
        foe.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, FOE_TICKS));
    }

    private static void onHurt(LivingEntity entity, DamageSource source, float baseDamage, float damageTaken, boolean blocked)
    {
        if (!(entity instanceof ServerPlayer player) || blocked || damageTaken <= 0 || !player.isAlive() || player.isSpectator())
            return;
        var striker = source.getEntity();
        if (striker == null || striker == player || !wearing(player))
            return;
        long now = player.level().getGameTime();
        Long last = player.getAttached(SPILLED_AT);
        if (last != null && now - last >= 0 && now - last < REST)
            return;
        player.setAttached(SPILLED_AT, now);
        spill(player.level(), player, source.getDirectEntity() instanceof LivingEntity near ? near : null, damageTaken);
    }

    /** Spills blood round a wearer for a blow doing so much harm, under the foe that struck if it stands near. Returns how many pools it laid. */
    public static int spill(ServerLevel level, Player wearer, @Nullable Entity foe, float harm)
    {
        var origin = wearer.blockPosition();
        int[] under = foe == null ? null : new int[] { foe.getBlockX() - origin.getX(), foe.getBlockZ() - origin.getZ() };
        var pool = (BlackBloodPoolBlock) ShoresContent.BLACK_BLOOD_POOL;
        int laid = 0;
        for (var cell : VeilSpill.cells(new Random(wearer.getRandom().nextLong()), VeilSpill.pools(harm), under))
        {
            var at = floor(level, pool, origin.offset(cell[0], 0, cell[1]));
            if (at == null)
                continue;
            var state = pool.spilled(level, at);
            if (state == null)
                continue;
            level.setBlock(at, state, Block.UPDATE_ALL);
            level.sendParticles(ShoresEnvironment.WEEPING_SPLASH, at.getX() + 0.5, at.getY() + 0.1, at.getZ() + 0.5, SPLASHES, 0.3, 0, 0.3, 0);
            laid++;
        }
        if (laid > 0)
            level.playSound(null, wearer.getX(), wearer.getY(), wearer.getZ(), VoidHeartSounds.WEEPERS_VEIL_SPILL, SoundSource.PLAYERS, 1,
                    0.9F + wearer.getRandom().nextFloat() * 0.2F);
        return laid;
    }

    /** The open cell over the floor in a column, from a block above its wearer's feet to two below, or null where no blood can lie there. */
    private static @Nullable BlockPos floor(ServerLevel level, BlackBloodPoolBlock pool, BlockPos feet)
    {
        for (int up = 1; up >= -2; up--)
        {
            var at = feet.above(up);
            if (level.getBlockState(at).isAir() && pool.placed(level, at) != null)
                return at;
        }
        return null;
    }
}
