package net.voxelindustry.voidheart.common.content.body.unfinished;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.common.content.abomination.AbominationBalance;
import net.voxelindustry.voidheart.common.content.abomination.AcidGob;
import net.voxelindustry.voidheart.common.content.body.Body;
import net.voxelindustry.voidheart.common.content.body.BodyExtension;
import net.voxelindustry.voidheart.common.content.rune.LitanyWorks;
import net.voxelindustry.voidheart.common.content.rune.RuneAllies;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Unfinished Flesh: a body that grows the {@link Organ} of whatever reagent it is fed raw, in place of the last one. Feet, fins, quills, eyes and ears work by
 * themselves, horns and the gland when the body key asks.
 */
public final class Unfinished
{
    private static final AttachmentType<Growth> GROWTH = AttachmentRegistry.create(id("organ_growth"),
            builder -> builder.syncWith(Growth.STREAM_CODEC, AttachmentSyncPredicate.all()));
    /** When the horns or the gland were last used. */
    private static final AttachmentType<Long>   WORKED = AttachmentRegistry.create(id("organ_worked"),
            builder -> builder.syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.all()));

    private static final int    SCRAPES_EVERY = 7;
    private static final double SCRAPES_FROM = 0.05;
    private static final double THROAT = 0.35, BEFORE = 0.5;
    private static final float  STRAYS = 1;

    private Unfinished()
    {
    }

    private static Identifier id(String path)
    {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }

    public static void register()
    {
        ServerTickEvents.END_SERVER_TICK.register(server -> server.getPlayerList().getPlayers().forEach(Unfinished::tick));
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, dealt, blocked) ->
        {
            if (!blocked && entity instanceof ServerPlayer player && has(player, Organ.QUILLS))
                prick(player, source, base);
        });
    }

    /** Whether this player has an organ, whole and at work, on either side. */
    public static boolean has(Player player, Organ organ)
    {
        var body = Body.of(player);
        return body.organ().isPresent() && body.organ().get() == organ && body.bears(BodyExtension.UNFINISHED_FLESH) && !player.hasAttached(GROWTH);
    }

    public static @Nullable Growth growth(Player player)
    {
        return player.getAttached(GROWTH);
    }

    /** Ticks since the horns or the gland were last used, or a great many. */
    public static long sinceWorked(Player player)
    {
        var worked = player.getAttached(WORKED);
        return worked == null ? Integer.MAX_VALUE : Math.max(0, player.level().getGameTime() - worked);
    }

    public static boolean charges(Player player)
    {
        return has(player, Organ.HORNS) && sinceWorked(player) < OrganBalance.CHARGE_TICKS;
    }

    public static boolean rests(Player player)
    {
        return player.hasAttached(GROWTH) || sinceWorked(player) < (has(player, Organ.HORNS) ? OrganBalance.CHARGE_RESTS : OrganBalance.SPIT_RESTS);
    }

    /** Why a body won't take an organ now, as the end of a translation key, or null where it will. */
    public static @Nullable String refusal(Player player, Organ organ)
    {
        if (player.hasAttached(GROWTH))
            return "growing";
        return Body.of(player).organ().filter(organ::equals).isPresent() ? "borne" : null;
    }

    public static void grow(ServerPlayer player, Organ organ)
    {
        var body = Body.of(player);
        player.setAttached(GROWTH, new Growth(player.level().getGameTime(), body.organ()));
        player.removeAttached(WORKED);
        Body.set(player, body.growing(Optional.of(organ)));
        sound(player, body.organ().isPresent() ? VoidHeartSounds.UNFINISHED_FLESH_WITHERS : VoidHeartSounds.UNFINISHED_FLESH_GROWS);
        player.sendOverlayMessage(Component.translatable(MODID + ".unfinished_flesh.grows." + organ.getSerializedName(),
                Component.keybind("key." + MODID + ".body")));
    }

    /** Has whatever is growing out at once, and what was used ready again. */
    public static void hurry(ServerPlayer player)
    {
        player.removeAttached(GROWTH);
        player.removeAttached(WORKED);
    }

    private static void tick(ServerPlayer player)
    {
        OrganSenses.tick(player);
        var growth = growth(player);
        if (growth != null)
            push(player, growth);
        else if (HookedFeet.holds(player))
            cling(player);
    }

    private static void push(ServerPlayer player, Growth growth)
    {
        long now = player.level().getGameTime();
        if (growth.over(now) || !Body.bears(player, BodyExtension.UNFINISHED_FLESH))
        {
            player.removeAttached(GROWTH);
            return;
        }
        if (growth.old().isEmpty())
            return;
        long age = now - growth.since();
        if (age == Growth.WITHERED)
            sound(player, VoidHeartSounds.UNFINISHED_FLESH_GROWS);
        if (age == Growth.FALLEN)
            player.level().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SOUL_SOIL.defaultBlockState()),
                    player.getX(), player.getY() + 0.1, player.getZ(), 14, 0.3, 0.05, 0.3, 0.05);
    }

    /** On a wall: no fall is counted, and the claws are heard. */
    private static void cling(ServerPlayer player)
    {
        player.resetFallDistance();
        if (player.tickCount % SCRAPES_EVERY == 0 && Math.abs(player.getKnownMovement().y) > SCRAPES_FROM)
            sound(player, VoidHeartSounds.UNFINISHED_FLESH_CLIMBS);
    }

    /** A guardian's beam counts as direct to the game, though nothing touched anybody. */
    private static boolean byHand(DamageSource source)
    {
        return source.isDirect() && !source.is(DamageTypes.THORNS) && !source.is(DamageTypes.INDIRECT_MAGIC) && !source.is(DamageTypeTags.IS_EXPLOSION);
    }

    private static void prick(ServerPlayer player, DamageSource source, float blow)
    {
        if (!byHand(source) || !(source.getEntity() instanceof LivingEntity striker) || !RuneAllies.mayStrike(player.level(), player, striker))
            return;
        striker.hurtServer(player.level(), player.damageSources().thorns(player), blow * OrganBalance.QUILLS_SHARE);
        sound(player, VoidHeartSounds.UNFINISHED_FLESH_PRICKS);
    }

    public static void charge(ServerPlayer player)
    {
        if (!has(player, Organ.HORNS) || rests(player) || player.isPassenger())
            return;
        player.setAttached(WORKED, player.level().getGameTime());
        sound(player, VoidHeartSounds.UNFINISHED_FLESH_CHARGES);
        LitanyWorks.start(new Charge(player));
    }

    public static void spit(ServerPlayer player)
    {
        if (!has(player, Organ.GLAND) || rests(player))
            return;
        player.setAttached(WORKED, player.level().getGameTime());
        var look = player.getLookAngle();
        var gob = new AcidGob(player.level(), player, player.getEyePosition().subtract(0, THROAT, 0).add(look.scale(BEFORE)),
                OrganBalance.SPIT_DAMAGE, OrganBalance.CORRODES);
        gob.shoot(look.x, look.y, look.z, AbominationBalance.SPIT_SPEED, STRAYS);
        player.level().addFreshEntity(gob);
        sound(player, VoidHeartSounds.UNFINISHED_FLESH_SPITS);
    }

    static void sound(ServerPlayer player, SoundEvent sound)
    {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, 1,
                0.95F + player.getRandom().nextFloat() * 0.1F);
    }
}
