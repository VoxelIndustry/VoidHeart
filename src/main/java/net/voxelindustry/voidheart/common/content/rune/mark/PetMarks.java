package net.voxelindustry.voidheart.common.content.rune.mark;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.graven.HideRules;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.VoidGrafts;
import net.voxelindustry.voidheart.common.content.rune.CreatureRunes;
import net.voxelindustry.voidheart.common.content.rune.GearRunes;
import net.voxelindustry.voidheart.common.content.rune.GearTriggers;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.GlyphRole;
import net.voxelindustry.voidheart.common.content.rune.Litanies;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneAct;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneEffects;
import net.voxelindustry.voidheart.common.content.rune.RunePayment;
import net.voxelindustry.voidheart.common.content.rune.RuneText;
import net.voxelindustry.voidheart.common.content.salt.SaltWard;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Graven Marks in a tamed creature's flesh. VoidHeart opens it to no creature of its own: an addon names which creatures bear marks and the research that
 * lets their owner grave them, see {@link #bearers}. Its owner feeds it a mark, one at most, which answers Wound, Brink and Fall from the creature as their
 * own marks do from them, paid in its owner's hunger while they are online. Its weight is held back from the owner's tolerance wherever the creature is, and
 * salt scours it away. A mark answering as a graven litany never answers its trigger: it is there for whatever the litany's addon makes of it.
 */
public final class PetMarks
{
    /** How many marks a tamed creature carries. */
    public static final int ROOM = 1;

    /** Health the salt burns from a creature as it scours a mark, never past the last of it. */
    public static final float SCOUR_BURN = HideRules.SCOUR_BURN;

    /** Creatures of a tag whose owners may grave marks into them once they have finished the research. */
    public record Bearers(TagKey<EntityType<?>> creatures, Identifier research)
    {
    }

    private static final List<Bearers> BEARERS = new CopyOnWriteArrayList<>();

    /** When each creature's mark may answer again. Lost with the creature. */
    private static final Map<LivingEntity, Long> READY_AT = new WeakHashMap<>();

    private PetMarks()
    {
    }

    public static void register()
    {
        UseEntityCallback.EVENT.register(PetMarks::use);
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) ->
        {
            if (entity.level() instanceof ServerLevel level)
                PetMarkRoster.get(level.getServer()).forget(entity.getUUID());
        });
    }

    /** Lets the owners of these creatures grave marks into them once they finished the research. */
    public static void bearers(TagKey<EntityType<?>> creatures, Identifier research)
    {
        BEARERS.add(new Bearers(creatures, research));
    }

    /** Whether any addon lets creatures of this type bear marks. */
    public static boolean bears(EntityType<?> type)
    {
        for (var bearers : BEARERS)
            if (type.builtInRegistryHolder().is(bearers.creatures()))
                return true;
        return false;
    }

    /** Whether the player finished a research letting them grave marks into a creature of this type. */
    public static boolean mayGrave(MinecraftServer server, UUID player, EntityType<?> type)
    {
        for (var bearers : BEARERS)
            if (type.builtInRegistryHolder().is(bearers.creatures()) && Knowledge.hasCompleted(server, player, bearers.research()))
                return true;
        return false;
    }

    /** The owner of a tamed creature, or null when it is no tamed creature or an abomination, whose hide is its own. */
    private static @Nullable UUID ownerOf(Entity entity)
    {
        if (entity instanceof Abomination || !(entity instanceof OwnableEntity pet))
            return null;
        var owner = pet.getOwnerReference();
        return owner == null ? null : owner.getUUID();
    }

    /** Whether the creature is the player's. A client is never told who owns a horse, only that it is tamed, so there any tamed one may be theirs. */
    private static boolean mayOwn(Player player, Entity entity)
    {
        return player.getUUID().equals(ownerOf(entity)) || entity.level().isClientSide() && entity instanceof AbstractHorse horse && horse.isTamed();
    }

    /** The marks a tamed creature carries for its owner, oldest first. Only the server knows. */
    public static List<Rune> marks(LivingEntity entity)
    {
        var owner = ownerOf(entity);
        if (owner == null || !(entity.level() instanceof ServerLevel level))
            return List.of();
        return PetMarkRoster.get(level.getServer()).marksOf(entity.getUUID(), owner);
    }

    /** Whether a mark in the creature's flesh answers as this graven litany for its owner, who must be online and bear their marks. */
    public static boolean carriesLitany(LivingEntity entity, Identifier litany)
    {
        var owner = ownerOf(entity);
        if (owner == null || !(entity.level() instanceof ServerLevel level))
            return false;
        var server = level.getServer();
        var keeper = server.getPlayerList().getPlayer(owner);
        if (keeper == null || !GravenMarks.bearsAll(keeper))
            return false;
        for (var mark : PetMarkRoster.get(server).marksOf(entity.getUUID(), owner))
            if (litany.equals(Litanies.gravenAs(server, owner, mark)))
                return true;
        return false;
    }

    // Graving and scouring --------------------------------------------------------------------------------------------

    /**
     * A Graven Mark used on a creature one owns is eaten into its flesh; salt used on it, sneaking, scours its mark away. The client only knows what the
     * creature and its owner are, so it holds a mark back from being eaten whenever it is held out to one's own bearer.
     */
    private static InteractionResult use(Player player, Level level, InteractionHand hand, Entity entity, @Nullable EntityHitResult hit)
    {
        var stack = player.getItemInHand(hand);
        boolean mark = stack.getItem() instanceof GravenMarkItem;
        boolean salt = stack.is(VoidHeartItems.SALT) && player.isSecondaryUseActive();
        if ((!mark && !salt) || player.isSpectator() || !(entity instanceof LivingEntity pet) || !mayOwn(player, entity) || !bears(entity.getType()))
            return InteractionResult.PASS;
        if (!(player instanceof ServerPlayer server) || !(level instanceof ServerLevel serverLevel))
            return mark ? InteractionResult.SUCCESS : InteractionResult.PASS;
        return mark ? engrave(server, serverLevel, pet, stack) : scour(server, serverLevel, pet, stack);
    }

    private static InteractionResult engrave(ServerPlayer player, ServerLevel level, LivingEntity pet, ItemStack stack)
    {
        var server = level.getServer();
        if (!mayGrave(server, player.getUUID(), pet.getType()))
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".pet_mark.unknown"));
            return InteractionResult.FAIL;
        }
        var rune = GravenMarkItem.rune(stack);
        var roster = PetMarkRoster.get(server);
        int held = MarkRules.weight(GravenMarks.marks(player)) + GravenMarks.hideWeight(server, player.getUUID());
        var refusal = HideRules.refusal(rune, roster.marksOf(pet.getUUID(), player.getUUID()), ROOM, held, VoidGrafts.attunementOf(player));
        if (refusal == null && !roster.engrave(pet.getUUID(), player.getUUID(), rune))
            refusal = HideRules.Refusal.NO_ROOM;
        if (refusal != null)
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".pet_mark.refused." + refusal.key()));
            return InteractionResult.FAIL;
        }
        stack.consume(1, player);
        level.playSound(null, pet.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.NEUTRAL, 1, 0.9F);
        level.playSound(null, pet.blockPosition(), SoundEvents.GENERIC_EAT.value(), SoundSource.NEUTRAL, 1, 0.9F);
        var center = pet.getBoundingBox().getCenter();
        level.sendParticles(ParticleTypes.SCULK_SOUL, center.x, center.y, center.z, 8, pet.getBbWidth() / 3, pet.getBbHeight() / 3, pet.getBbWidth() / 3, 0.02);
        player.sendSystemMessage(Component.translatable(MODID + ".pet_mark.taken", pet.getDisplayName(), RuneText.describe(rune)));
        return InteractionResult.SUCCESS;
    }

    private static InteractionResult scour(ServerPlayer player, ServerLevel level, LivingEntity pet, ItemStack salt)
    {
        var roster = PetMarkRoster.get(level.getServer());
        // Whoever bears them, so an owner can free a creature they were given of its first owner's mark
        if (roster.of(pet.getUUID()).isEmpty())
            return InteractionResult.PASS;
        if (!player.hasInfiniteMaterials() && salt.getCount() < MarkRules.SCOUR_SALT)
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".pet_mark.scour_salt", MarkRules.SCOUR_SALT));
            return InteractionResult.FAIL;
        }
        var scoured = roster.scourNewest(pet.getUUID());
        if (scoured.isEmpty())
            return InteractionResult.FAIL;
        salt.consume(MarkRules.SCOUR_SALT, player);
        float burn = Math.min(SCOUR_BURN, pet.getHealth() - 1);
        if (burn > 0)
            pet.hurtServer(level, level.damageSources().source(SaltWard.DAMAGE), burn);
        level.playSound(null, pet.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.NEUTRAL, 1, 0.7F);
        player.sendSystemMessage(Component.translatable(MODID + ".pet_mark.scoured", pet.getDisplayName(), RuneText.describe(scoured.get())));
        return InteractionResult.SUCCESS;
    }

    // Answering -------------------------------------------------------------------------------------------------------

    /** Whether the creature may have a mark to answer with, checked before every hit it takes. */
    public static boolean marked(LivingEntity entity)
    {
        return ownerOf(entity) != null && entity.level() instanceof ServerLevel level && PetMarkRoster.get(level.getServer()).of(entity.getUUID()).isPresent();
    }

    /** The creature was hurt: its Wound mark answers whoever struck it, never an ally of its owner, and its Brink mark a drop below the brink. */
    public static void hurt(ServerLevel level, LivingEntity pet, @Nullable LivingEntity attacker, boolean brink)
    {
        answerAll(level, pet, attacker, false, brink);
    }

    /** The creature landed: its Fall mark answers a landing from high enough, whether it hurt or not. */
    public static void landed(LivingEntity pet, double fallDistance)
    {
        if (GearRunes.acting() || !pet.isAlive() || !GearTriggers.landsHard(fallDistance) || !(pet.level() instanceof ServerLevel level))
            return;
        answerAll(level, pet, null, true, false);
    }

    private static void answerAll(ServerLevel level, LivingEntity pet, @Nullable LivingEntity attacker, boolean landing, boolean brink)
    {
        var owner = ownerOf(pet);
        if (owner == null)
            return;
        long now = level.getGameTime();
        if (!GearTriggers.rested(now, READY_AT.getOrDefault(pet, 0L)))
            return;
        for (var mark : PetMarkRoster.get(level.getServer()).marksOf(pet.getUUID(), owner))
        {
            var cast = RuneEffects.resolve(mark, RuneCarrier.BODY);
            if (cast == null)
                continue;
            int rest = CreatureRunes.answer(level, pet, RuneAct.graven(level, cast, pet, owner), mark, attacker, landing, brink,
                    () -> pay(level, pet, owner, mark));
            if (rest > 0)
                READY_AT.put(pet, now + rest);
        }
    }

    /**
     * Pays an answer in its owner's hunger, which a starved owner can't give, nor one away or no longer bearing every mark they hold. A Void mark answers only
     * where the void reaches the creature, and a Fouled one corrupts its owner. A graven litany never answers.
     */
    private static boolean pay(ServerLevel level, LivingEntity pet, UUID ownerId, Rune mark)
    {
        var owner = level.getServer().getPlayerList().getPlayer(ownerId);
        if (owner == null || !GravenMarks.bearsAll(owner) || Litanies.gravenAs(level.getServer(), ownerId, mark) != null)
            return false;
        if (mark.single(GlyphRole.ELEMENT).orElse(null) == Glyph.VOID && !RunePayment.voidReaches(level, pet.blockPosition()))
            return false;
        if (!owner.hasInfiniteMaterials())
        {
            if (owner.getFoodData().getFoodLevel() <= 0)
                return false;
            owner.causeFoodExhaustion(MarkRules.exhaustion(mark));
        }
        RunePayment.foul(owner, mark);
        return true;
    }
}
