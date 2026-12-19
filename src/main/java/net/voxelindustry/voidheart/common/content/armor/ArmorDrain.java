package net.voxelindustry.voidheart.common.content.armor;

import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.GlyphRole;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneEffects;
import org.jspecify.annotations.Nullable;

/**
 * What wearing a frame costs. Standing in it and its running modules cost a steady amount each tick, walking and sprinting cost by the block so standing
 * still with sprint held costs nothing more, and powered jumps, powered hits, falls taken by the legs and the runes on its mounts cost by the event. The
 * socketed apparatus's shield costs by the point refilled.
 */
public final class ArmorDrain
{
    private ArmorDrain()
    {
    }

    /**
     * The steady cost of a tick worn, before any walking. A limp frame has nothing left to spend.
     */
    public static long perTick(ArmorLoad load)
    {
        return perTick(load, UnderFrame.NONE);
    }

    /**
     * The steady cost of a tick worn over this armour, whose helmet may run the sights for less.
     */
    public static long perTick(ArmorLoad load, UnderFrame under)
    {
        if (load.limp())
            return 0;
        long drain = ArmorBalance.STANDING_DRAIN;
        drain += load.exoskeletons() * ArmorBalance.EXOSKELETON_DRAIN;
        if (load.nightVision())
            drain += under.nightVisionDrain(ArmorBalance.NIGHT_VISION_DRAIN);
        if (load.spectral())
            drain += under.spectralDrain(ArmorBalance.SPECTRAL_DRAIN);
        if (load.walkingPylon())
            drain += ArmorBalance.WALKING_PYLON_DRAIN;
        return drain;
    }

    /**
     * The void energy a rune on one of the frame's mounts draws, for what a staff's charge would pay.
     */
    public static long runeCost(int castCost)
    {
        return Math.max(0, castCost) * ArmorBalance.RUNE_DRAIN_PER_CHARGE;
    }

    /**
     * The void energy the Assault Staff draws for a cast whose staff would spend this much: a mount's price, less its discount, never nothing.
     */
    public static long assaultCost(int castCost)
    {
        long full = runeCost(castCost);
        return full <= 0 ? 0 : Math.max(1, Math.round(full * (1 - ArmorBalance.ASSAULT_DISCOUNT)));
    }

    /**
     * The void energy a rune mount's answer draws: a Wound rune pays half, as an armor piece's does, since it rides on a blow already taken.
     */
    public static long mountPrice(Rune rune)
    {
        boolean wound = rune.single(GlyphRole.TRIGGER).orElse(null) == Glyph.WOUND;
        return runeCost(wound ? RuneBalance.armorCost(rune) : RuneBalance.castCost(rune));
    }

    /**
     * What a rune mount adds to the frame's capacity: {@value ArmorBalance#MOUNT_RESERVE_ANSWERS} answers of its rune, nothing while it holds none or one
     * that never answers there, so a silent slate is no battery.
     */
    public static long mountReserve(@Nullable Rune rune)
    {
        if (rune == null || RuneEffects.resolve(rune, RuneCarrier.VOID_ARMOR) == null)
            return 0;
        var trigger = rune.single(GlyphRole.TRIGGER).orElse(null);
        return trigger == Glyph.CAST || trigger == Glyph.WOUND ? ArmorBalance.MOUNT_RESERVE_ANSWERS * mountPrice(rune) : 0;
    }

    /**
     * What the Assault Staff adds to the frame's capacity: {@value ArmorBalance#ASSAULT_RESERVE_CASTS} casts of its rune, nothing while it holds none or
     * one it can't cast.
     */
    public static long assaultReserve(@Nullable Rune rune)
    {
        return rune == null || RuneEffects.resolve(rune, RuneCarrier.ASSAULT_STAFF) == null ? 0
               : ArmorBalance.ASSAULT_RESERVE_CASTS * assaultCost(RuneBalance.castCost(rune));
    }

    public static double walking(double blocks, boolean sprinting)
    {
        return walking(blocks, sprinting, UnderFrame.NONE);
    }

    /** What walking costs over this armour, whose limb pieces carry a share of it. */
    public static double walking(double blocks, boolean sprinting, UnderFrame under)
    {
        return Math.max(0, blocks) * (sprinting ? ArmorBalance.SPRINT_DRAIN_PER_BLOCK : ArmorBalance.WALK_DRAIN_PER_BLOCK) * under.walkShare();
    }

    /**
     * How many points of a fall's damage the legs take, as many as the charge pays for in whole points. The rest reaches the wearer.
     */
    public static int fallTaken(int damage, long charge)
    {
        if (damage <= 0 || charge <= 0)
            return 0;
        return (int) Math.min(damage, charge / ArmorBalance.FALL_DRAIN_PER_POINT);
    }

    public static long fallCost(int taken)
    {
        return taken * ArmorBalance.FALL_DRAIN_PER_POINT;
    }

    /**
     * How much of a blow the ablative plating takes: whatever lies past {@value ArmorBalance#PLATING_THRESHOLD} health, as far as the charge pays. The
     * rest reaches the wearer.
     */
    public static float platingTaken(float damage, long charge)
    {
        return platingTaken(damage, charge, UnderFrame.NONE);
    }

    /** How much of a blow the plating takes over this armour, whose chestplate lines it so each point costs less. */
    public static float platingTaken(float damage, long charge, UnderFrame under)
    {
        float past = damage - ArmorBalance.PLATING_THRESHOLD;
        if (past <= 0 || charge <= 0)
            return 0;
        return Math.min(past, charge / (float) under.platingDrainPerPoint());
    }

    public static long platingCost(float taken)
    {
        return platingCost(taken, UnderFrame.NONE);
    }

    public static long platingCost(float taken, UnderFrame under)
    {
        return taken <= 0 ? 0 : (long) Math.ceil(taken * under.platingDrainPerPoint());
    }

    /**
     * How fast the frame refills the shield of the apparatus in its socket: faster than the apparatus alone while it has the charge to spare, and not at all
     * once it has cut its regen or gone limp, since inside the frame the apparatus draws on nothing else.
     */
    public static float shieldRegen(float regenPerTick, LoadShedding.Stage stage)
    {
        return stage.regen() ? regenPerTick * ArmorBalance.REGEN_BOOST : 0;
    }

    public static double shieldCost(float refilled)
    {
        return Math.max(0, refilled) * ArmorBalance.REGEN_DRAIN_PER_POINT;
    }
}
