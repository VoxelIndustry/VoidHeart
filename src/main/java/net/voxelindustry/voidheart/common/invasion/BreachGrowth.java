package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.util.Mth;

/**
 * What a breach's mass and ribs make of it. Pure, so it is unit tested.
 */
public final class BreachGrowth
{
    private BreachGrowth()
    {
    }

    /**
     * How many ribs this much mass has paid for, whether or not they stand yet.
     */
    public static int ribsDue(double mass)
    {
        int due = 0;
        while (due < InvasionBalance.RIBS && mass >= InvasionBalance.RIB_MASS[due])
            due++;
        return due;
    }

    /**
     * Mass still needed for the next rib, or 0 once every rib is paid for.
     */
    public static double massToNextRib(double mass)
    {
        int due = ribsDue(mass);
        return due >= InvasionBalance.RIBS ? 0 : InvasionBalance.RIB_MASS[due] - mass;
    }

    /**
     * How grown the breach is from 0 to 1, by its ribs standing, a rib half built counting half.
     */
    public static float grown(float ribsStanding)
    {
        return Mth.clamp(ribsStanding / InvasionBalance.RIBS, 0, 1);
    }

    public static float tearWidth(float ribsStanding)
    {
        return Mth.lerp(grown(ribsStanding), InvasionBalance.TEAR_WIDTH_FIRST, InvasionBalance.TEAR_WIDTH_LAST);
    }

    public static float tearHeight(float ribsStanding)
    {
        return Mth.lerp(grown(ribsStanding), InvasionBalance.TEAR_HEIGHT_FIRST, InvasionBalance.TEAR_HEIGHT_LAST);
    }

    /**
     * How far the flesh reaches from the tear: nowhere until the first rib stands.
     */
    public static int reach(int ribsStanding)
    {
        if (ribsStanding <= 0)
            return 0;
        float along = InvasionBalance.RIBS <= 1 ? 1 : (ribsStanding - 1F) / (InvasionBalance.RIBS - 1);
        return Math.round(Mth.lerp(Mth.clamp(along, 0, 1), InvasionBalance.REACH_FIRST, InvasionBalance.REACH_LAST));
    }

    public static int gorgerCap(int ribsStanding)
    {
        return Math.min(InvasionBalance.GORGERS_MAX, InvasionBalance.GORGERS_FIRST + ribsStanding * InvasionBalance.GORGERS_PER_RIB);
    }
}
