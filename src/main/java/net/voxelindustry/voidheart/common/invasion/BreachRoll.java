package net.voxelindustry.voidheart.common.invasion;

import net.voxelindustry.voidheart.common.energy.FoundationBalance;

/**
 * Whether a breached node breaks. Pure, so it is unit tested.
 */
public final class BreachRoll
{
    private BreachRoll()
    {
    }

    /**
     * Breaks expected per minute: none below {@link FoundationBalance#BREACHED_FROM}, rising with the square of how far past it the node stands, to
     * {@link InvasionBalance#BREAK_PER_MINUTE_AT_FULL} at full taint. Squared, so a node barely breached is all but safe and one kept full is not.
     */
    public static double perMinute(float taint)
    {
        if (!(taint >= FoundationBalance.BREACHED_FROM))
            return 0;
        double past = Math.min(1, (taint - FoundationBalance.BREACHED_FROM) / (FoundationBalance.MAX_TAINT - FoundationBalance.BREACHED_FROM));
        return InvasionBalance.BREAK_PER_MINUTE_AT_FULL * past * past;
    }

    /**
     * The chance it breaks within a stretch of this many minutes, at a steady taint.
     */
    public static double chance(float taint, double minutes)
    {
        double rate = perMinute(taint);
        return rate <= 0 || minutes <= 0 ? 0 : 1 - Math.exp(-rate * minutes);
    }
}
