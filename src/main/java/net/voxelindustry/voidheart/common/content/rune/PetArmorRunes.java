package net.voxelindustry.voidheart.common.content.rune;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.rune.mark.PetMarks;
import org.jspecify.annotations.Nullable;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Armor runes on a tamed creature: a rune set in the armor a player's pet or mount wears answers Wound, Brink and Fall from the creature, as a player's
 * armor does from them, through {@link CreatureRunes}. Its owner bears its weight and its foulness, so it answers only while they are online, and the
 * armor's charge pays for each answer. The hits it watches are also told to the creature's Graven Mark, see {@link PetMarks}.
 */
public final class PetArmorRunes
{
    /** When each creature's armor may answer again. Lost with the creature. */
    private static final Map<LivingEntity, Long> READY_AT = new WeakHashMap<>();
    /** The hits being dealt to each runed creature, see {@link Hits}. */
    private static final Map<LivingEntity, Hits> HITS     = new WeakHashMap<>();

    private PetArmorRunes()
    {
    }

    /**
     * The creature's health as each hit being dealt began, since the damage the hit reports is counted before armor and absorption. Kept by hit, and forgotten
     * each tick in case a hit never finished.
     */
    private static final class Hits
    {
        final Map<DamageSource, Float> healthBefore = new IdentityHashMap<>();
        long tick = Long.MIN_VALUE;
    }

    public static void register()
    {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register(PetArmorRunes::beforeDamage);
        ServerLivingEntityEvents.AFTER_DAMAGE.register(PetArmorRunes::onDamage);
    }

    private static boolean beforeDamage(LivingEntity entity, DamageSource source, float amount)
    {
        if (runedArmor(entity) == null && !PetMarks.marked(entity))
            return true;
        var hits = HITS.computeIfAbsent(entity, key -> new Hits());
        long now = entity.level().getGameTime();
        if (hits.tick != now)
        {
            hits.healthBefore.clear();
            hits.tick = now;
        }
        hits.healthBefore.put(source, entity.getHealth());
        return true;
    }

    private static void onDamage(LivingEntity entity, DamageSource source, float baseDamage, float damage, boolean blocked)
    {
        if (blocked || damage <= 0 || GearRunes.acting() || !entity.isAlive() || !(entity.level() instanceof ServerLevel level))
            return;
        var piece = runedArmor(entity);
        boolean marked = PetMarks.marked(entity);
        if (piece == null && !marked)
            return;
        var hits = HITS.get(entity);
        var recorded = hits == null ? null : hits.healthBefore.remove(source);
        float after = entity.getHealth();
        float before = recorded == null ? after + damage : recorded;
        // A fall answers no Wound, but a drop below the brink is one whatever dealt it, as a player's armor has it
        boolean fall = source.is(DamageTypeTags.IS_FALL);
        var attacker = !fall && source.getEntity() instanceof LivingEntity living && living != entity && living.isAlive() ? living : null;
        boolean brink = GearTriggers.crossesBrink(before, after, entity.getMaxHealth());
        if (piece != null)
            answer(level, entity, piece, attacker, false, brink);
        if (marked)
            PetMarks.hurt(level, entity, attacker, brink);
    }

    /**
     * The creature landed: a Fall rune on its armor answers a landing from high enough, whether it hurt or not. Called from a mixin on its fall damage,
     * before any hurt is dealt.
     */
    public static void landed(LivingEntity entity, double fallDistance)
    {
        if (GearRunes.acting() || !entity.isAlive() || !GearTriggers.landsHard(fallDistance) || !(entity.level() instanceof ServerLevel level))
            return;
        var piece = runedArmor(entity);
        if (piece != null)
            answer(level, entity, piece, null, true, false);
    }

    private static void answer(ServerLevel level, LivingEntity entity, ItemStack piece, @Nullable LivingEntity attacker, boolean landing, boolean brink)
    {
        long now = level.getGameTime();
        if (!GearTriggers.rested(now, READY_AT.getOrDefault(entity, 0L)))
            return;
        var owner = owner(level, (OwnableEntity) entity);
        var rune = RuneHolders.rune(piece);
        var cast = RuneEffects.resolve(rune, RuneCarrier.ARMOR);
        if (owner == null || cast == null)
            return;
        var act = RuneAct.worn(level, cast, entity, piece, owner.getUUID());
        int rest = CreatureRunes.answer(level, entity, act, rune, attacker, landing, brink, () -> pay(entity, owner, piece, rune));
        if (rest > 0)
            READY_AT.put(entity, now + rest);
    }

    /**
     * The armor piece with a rune that a tamed creature wears, or null when it isn't tamed or wears none.
     */
    private static @Nullable ItemStack runedArmor(LivingEntity entity)
    {
        if (!(entity instanceof OwnableEntity pet) || pet.getOwnerReference() == null)
            return null;
        var piece = entity.getItemBySlot(EquipmentSlot.BODY);
        return RuneHolders.carrierOf(piece) == RuneCarrier.ARMOR && RuneHolders.rune(piece) != null ? piece : null;
    }

    /** The creature's owner while they are online, wherever they are. */
    private static @Nullable ServerPlayer owner(ServerLevel level, OwnableEntity pet)
    {
        var keeper = pet.getOwnerReference();
        return keeper == null ? null : level.getServer().getPlayerList().getPlayer(keeper.getUUID());
    }

    /**
     * Takes the answer's price from the armor's charge, what a player's armor piece pays for the rune, refusing an owner who can't bear the rune's weight. A
     * Void rune answers only where the void reaches the creature, and a profane one corrupts its owner.
     */
    private static boolean pay(LivingEntity entity, ServerPlayer owner, ItemStack piece, Rune rune)
    {
        return GearRunes.bears(owner, rune) && RunePayment.pay(entity, owner, piece, rune, RuneHolders.element(piece), RuneBalance.armorCost(rune));
    }
}
