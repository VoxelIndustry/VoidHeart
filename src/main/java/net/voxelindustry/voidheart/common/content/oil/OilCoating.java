package net.voxelindustry.voidheart.common.content.oil;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.voxelindustry.voidheart.common.content.mob.DragoonAdaptation;
import net.voxelindustry.voidheart.common.content.mob.FallenBishop;
import net.voxelindustry.voidheart.common.content.mob.KernacianDragoon;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.voxelindustry.voidheart.common.content.fight.TerrainFire;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;

/**
 * Oils coat melee weapons and arrows. A coated hit counts as the oil's kind of damage and carries the oil's effect. Each swing that lands on a living
 * thing uses a charge of a weapon's coat, however many foes it catches, and an arrow's coat lasts one hit. Only the weapon's own blows carry the coat:
 * a relic or rite striking in its carrier's name leaves it be.
 */
public final class OilCoating
{
    /**
     * How long a searing hit sets its target alight.
     */
    public static final float SEARING_FIRE_SECONDS = 4;
    public static final float STRONG_FIRE_SECONDS  = 8;
    /**
     * Extra knockback of a concussive hit, on top of the hit's own. A Knockback I sword adds 0.5.
     */
    public static final float CONCUSSIVE_KNOCKBACK = 0.8F;
    public static final float STRONG_KNOCKBACK     = 1.4F;
    /**
     * Blessings an arcane hit strips, plain and from a stronger brew.
     */
    public static final int   ARCANE_STRIPS        = 1;
    public static final int   STRONG_STRIPS        = 2;
    /**
     * Durability a seething steel coat costs its weapon on each hit, on top of the hit's own.
     */
    public static final int   SEETHING_WEAR        = 1;
    /**
     * Share more a kernacian hit deals to the constructs the Dragoon was made beside, plain and from a stronger brew.
     */
    public static final float CONSTRUCT_BONUS      = 0.3F;
    public static final float STRONG_CONSTRUCT_BONUS = 0.5F;
    /**
     * How long a rooting hit holds its target where it stands, plain and from a stronger brew, and how long after a root wears off before another
     * takes, so a quick blade can't hold a foe for good.
     */
    public static final int   ROOT_TICKS           = 30;
    public static final int   STRONG_ROOT_TICKS    = 50;
    public static final int   ROOT_REST_TICKS      = 60;

    /**
     * How long a hit leaves barbs in its target, or lulls it, plain and from a stronger brew. Another hit renews it and never adds to it.
     */
    public static final int   SAP_TICKS            = 80;
    public static final int   STRONG_SAP_TICKS     = 120;

    /**
     * Arrows one flask coats.
     */
    public static final int   ARROWS_PER_FLASK     = 32;

    private static final OilSwings SWINGS = new OilSwings();
    /** When each creature rooted lately may be rooted again, by game time; forgotten with the creature. */
    private static final java.util.Map<LivingEntity, Long> ROOT_REST = new java.util.WeakHashMap<>();
    private static int bladeless;

    private OilCoating()
    {
    }

    public static boolean canCoat(ItemStack stack)
    {
        return stack.is(ItemTags.SWORDS) || stack.is(ItemTags.AXES) || stack.is(ItemTags.SPEARS) || stack.is(Items.MACE) || stack.is(Items.TRIDENT);
    }

    public static boolean isArrow(ItemStack stack)
    {
        return stack.is(ItemTags.ARROWS);
    }

    /**
     * Replaces whatever coated the weapon with a fresh coat.
     */
    public static void coat(ItemStack weapon, OilType type)
    {
        coat(weapon, type, Brew.PLAIN);
    }

    public static void coat(ItemStack weapon, OilType type, Brew brew)
    {
        weapon.set(VoidHeartDataComponents.WEAPON_OIL, WeaponOil.fresh(type, brew));
    }

    /**
     * Coats each arrow of the stack for a single hit, replacing any other oil.
     */
    public static void coatArrows(ItemStack arrows, OilType type)
    {
        coatArrows(arrows, type, Brew.PLAIN);
    }

    /**
     * An arrow's coat is always one hit, so only a stronger brew changes it.
     */
    public static void coatArrows(ItemStack arrows, OilType type, Brew brew)
    {
        arrows.set(VoidHeartDataComponents.WEAPON_OIL, new WeaponOil(type, 1, 1, brew.empowered(), false));
    }

    @Nullable
    public static WeaponOil coatingOf(ItemStack stack)
    {
        return stack.get(VoidHeartDataComponents.WEAPON_OIL);
    }

    /** A coated item and the coat it struck with. */
    private record Coat(ItemStack stack, WeaponOil coating)
    {
    }

    /**
     * The coated item a hit was dealt with: the weapon in hand for a hit struck by hand, or the arrow or thrown trident itself. Null for anything else.
     */
    @Nullable
    private static Coat coatOf(DamageSource source)
    {
        if (!(source.getEntity() instanceof LivingEntity attacker))
            return null;

        if (source.getDirectEntity() instanceof AbstractArrow projectile)
        {
            var stack = projectile.getPickupItemStackOrigin();
            return coatingOf(stack) == null ? null : new Coat(stack, coatingOf(stack));
        }
        if (source.getDirectEntity() != attacker || !isBlow(source))
            return null;
        var stack = attacker.getMainHandItem();
        var coating = coatingOf(stack);
        // The swing that paid a coat's last charge still carries it to the other foes it catches
        if (coating == null)
            coating = SWINGS.lingering(attacker.getUUID(), attacker.level().getGameTime(), stack);
        return coating == null ? null : new Coat(stack, coating);
    }

    /**
     * A blow struck with the weapon in hand, not one dealt in its wielder's name by something else.
     */
    private static boolean isBlow(DamageSource source)
    {
        return bladeless == 0 && (source.is(DamageTypeTags.IS_PLAYER_ATTACK) || source.is(DamageTypes.MOB_ATTACK));
    }

    /** Whether what is struck now is struck in a player's name by something other than their weapon. */
    public static boolean isBladeless()
    {
        return bladeless > 0;
    }

    /**
     * Runs strikes dealt in a player's name by something other than their weapon, such as a relic's, so that the coat in their hand neither marks
     * nor pays for them.
     */
    public static void bladeless(Runnable strikes)
    {
        bladeless++;
        try
        {
            strikes.run();
        }
        finally
        {
            bladeless--;
        }
    }

    /**
     * @return the kind the hit counts as because of its weapon's coating, or null when it has none
     */
    @Nullable
    public static DragoonAdaptation.Kind kindOf(DamageSource source)
    {
        var coat = coatOf(source);
        return coat == null ? null : coat.coating().type().kind();
    }

    /**
     * A coated hit landed: the target takes the oil's effect, and the coating loses a charge unless this swing already paid one.
     */
    public static void onHitLanded(LivingEntity target, DamageSource source)
    {
        var coat = coatOf(source);
        if (coat == null)
            return;

        var stack = coat.stack();
        var coating = coat.coating();
        // The Dragoon answers oils only by what kind they count as. Burn ticks would also teach it fire again, using up what the coating is for
        if (!(target instanceof KernacianDragoon))
            applyEffect(coating, target, source);
        boolean byHand = source.getDirectEntity() == source.getEntity() && source.getEntity() instanceof LivingEntity;
        if (byHand && !SWINGS.spends(source.getEntity().getUUID(), target.level().getGameTime()))
            return;
        if (coating.wearing() && byHand)
            stack.hurtAndBreak(SEETHING_WEAR, (LivingEntity) source.getEntity(), EquipmentSlot.MAINHAND);

        var spent = coating.spend();
        if (spent == null)
        {
            stack.remove(VoidHeartDataComponents.WEAPON_OIL);
            if (byHand)
                SWINGS.spentLast(source.getEntity().getUUID(), target.level().getGameTime(), stack, coating);
        }
        else
            stack.set(VoidHeartDataComponents.WEAPON_OIL, spent);
    }

    private static void applyEffect(WeaponOil coating, LivingEntity target, DamageSource source)
    {
        boolean strong = coating.strong();
        switch (coating.type())
        {
            case SEARING -> target.igniteForSeconds(strong ? STRONG_FIRE_SECONDS : SEARING_FIRE_SECONDS);
            case CONCUSSIVE -> concuss(target, source, strong ? STRONG_KNOCKBACK : CONCUSSIVE_KNOCKBACK);
            case ARCANE -> dispel(target, strong ? STRONG_STRIPS : ARCANE_STRIPS);
            case ROOTING -> root(target, strong ? STRONG_ROOT_TICKS : ROOT_TICKS);
            case BARBED -> target.addEffect(new MobEffectInstance(VoidHeartEffects.BARBED, strong ? STRONG_SAP_TICKS : SAP_TICKS));
            case LULLING -> lull(target, strong ? STRONG_SAP_TICKS : SAP_TICKS);
            // Its whole effect is on the damage, before the hit lands, see againstConstruct
            case KERNACIAN ->
            {
            }
        }
    }

    /**
     * @return the damage a construct takes from this hit, more when it was struck with kernacian oil
     */
    public static float againstConstruct(DamageSource source, float damage)
    {
        var coat = coatOf(source);
        if (coat == null)
            return damage;
        var coating = coat.coating();
        if (coating.type() != OilType.KERNACIAN)
            return damage;
        return damage * (1 + (coating.strong() ? STRONG_CONSTRUCT_BONUS : CONSTRUCT_BONUS));
    }

    /**
     * Knocks the target further away from the blow, and breaks off a Bishop's lance before it is cast.
     */
    private static void concuss(LivingEntity target, DamageSource source, float strength)
    {
        double awayX;
        double awayZ;
        if (source.getDirectEntity() instanceof AbstractArrow projectile)
        {
            var motion = projectile.getDeltaMovement();
            awayX = -motion.x;
            awayZ = -motion.z;
        }
        else
        {
            awayX = source.getEntity().getX() - target.getX();
            awayZ = source.getEntity().getZ() - target.getZ();
        }
        target.knockback(strength, awayX, awayZ, source, 0);
        if (target instanceof FallenBishop bishop)
            bishop.breakLance();
    }

    /**
     * Weakens the target and dulls its sight as a ripe Soporific glebe does. A boss is weakened but goes on seeing, as in a glebe, or it would forget the
     * fight it is in.
     */
    private static void lull(LivingEntity target, int ticks)
    {
        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks));
        if (target instanceof Mob && !TerrainFire.shrugsOff(target))
            target.addEffect(new MobEffectInstance(VoidHeartEffects.DROWSY, ticks));
    }

    /** Whether a root would take on the target now: it isn't held already, nor in the rest after the last one. */
    public static boolean mayRoot(LivingEntity target)
    {
        var rest = ROOT_REST.get(target);
        return !target.hasEffect(VoidHeartEffects.ROOTED) && (rest == null || target.level().getGameTime() >= rest);
    }

    /**
     * Holds the target where it stands a moment, unless it is held already or was let go too lately.
     */
    public static void root(LivingEntity target, int ticks)
    {
        if (!mayRoot(target))
            return;
        target.addEffect(new MobEffectInstance(VoidHeartEffects.ROOTED, ticks));
        ROOT_REST.put(target, target.level().getGameTime() + ticks + ROOT_REST_TICKS);
        target.level().playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.ROOTED_DIRT_PLACE, SoundSource.NEUTRAL, 1F, 0.7F);
    }

    /**
     * Strips some of the target's beneficial effects, picked at random.
     */
    private static void dispel(LivingEntity target, int count)
    {
        var beneficial = new ArrayList<>(target.getActiveEffects().stream().filter(effect -> effect.getEffect().value().isBeneficial()).toList());
        if (beneficial.isEmpty())
            return;

        for (int i = 0; i < count && !beneficial.isEmpty(); i++)
            target.removeEffect(beneficial.remove(target.getRandom().nextInt(beneficial.size())).getEffect());
        target.level().playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.BEACON_DEACTIVATE, SoundSource.NEUTRAL, 0.6F, 1.6F);
    }
}
