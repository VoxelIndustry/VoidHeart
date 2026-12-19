package net.voxelindustry.voidheart.common.content.armor;

import net.voxelindustry.voidheart.common.curse.Corruption;
import net.voxelindustry.voidheart.common.curse.VoidDepth;
import org.jspecify.annotations.Nullable;

/**
 * What a worn frame's void intakes breathe in. Anywhere they breathe a little; in the void they breathe more the denser it is there, read as the depth
 * that pushes corruption where the wearer stands, so the dungeons' shallows add a little, the Daedalus and the Underway a lot and the Shores the most.
 */
public final class VoidIntake
{
    private VoidIntake()
    {
    }

    /**
     * How many times its base pace an intake breathes at this depth, from one out of the void's reach to {@code 1 + INTAKE_DEPTH_BONUS} at the deepest.
     */
    public static double density(@Nullable VoidDepth depth)
    {
        if (depth == null)
            return 1;
        double share = Math.clamp(depth.ceiling() / (double) Corruption.MAX, 0, 1);
        return 1 + share * ArmorBalance.INTAKE_DEPTH_BONUS;
    }

    /**
     * The charge this many intakes breathe in a tick at this depth.
     */
    public static double perTick(int intakes, @Nullable VoidDepth depth)
    {
        if (intakes <= 0)
            return 0;
        return intakes * ArmorBalance.INTAKE_PER_TICK * density(depth);
    }

    /**
     * How much of what has been breathed in so far reaches a frame holding this charge now: every whole unit, but never enough to wake what the frame cut
     * until it has banked {@link ArmorBalance#INTAKE_RESTART}, so a limp frame doesn't stir and fall back every tick, nor a cut module flicker on and off
     * at its threshold. Until then it fills the frame up to just short of waking it.
     */
    public static long released(double gathered, long charge, long capacity)
    {
        long whole = (long) Math.floor(Math.max(0, gathered));
        if (whole <= 0 || whole >= ArmorBalance.INTAKE_RESTART)
            return whole;
        var stage = LoadShedding.stage(charge, capacity);
        if (LoadShedding.stage(charge + whole, capacity) == stage)
            return whole;
        // The most that keeps the stage: the stage only rises with the charge
        long kept = 0, wakes = whole;
        while (wakes - kept > 1)
        {
            long mid = (kept + wakes) >>> 1;
            if (LoadShedding.stage(charge + mid, capacity) == stage)
                kept = mid;
            else
                wakes = mid;
        }
        return kept;
    }
}
