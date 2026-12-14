package net.voxelindustry.voidheart.common.energy.distil;

import net.voxelindustry.voidheart.common.ley.flow.LeyFlowBalance;

/**
 * Ruled: the Contravoid band works only over a tainted node, faster the fouler it is, and taints it further. Pure, so the tipping point between the
 * node healing and the band running away is tested against {@code LeyTaintMath}.
 */
public final class DistillTaint
{
    private DistillTaint()
    {
    }

    /**
     * Share of its full speed the Contravoid band runs at: nothing until the node is tainted, rising to full once it festers.
     *
     * @param taint the node's taint, 0 to 100
     */
    public static double factor(float taint)
    {
        return Math.clamp((taint - LeyFlowBalance.TAINTED_FROM) / (double) (LeyFlowBalance.FESTERING_FROM - LeyFlowBalance.TAINTED_FROM), 0, 1);
    }

    /**
     * Taint pushed into the node for each Contravoid made. A catalyst doesn't lower it, only the pace.
     */
    public static double perUnit(DistillPace pace)
    {
        return DistillBalance.TAINT_PER_CONTRAVOID * pace.cost();
    }

    /**
     * Taint a minute a full Contravoid band pushes into its node at this taint.
     *
     * @param coils the band's coils
     */
    public static double perMinute(float taint, int coils, DistillPace pace)
    {
        var band = new DistillStep.Band(DistillRung.CONTRAVOID, coils, pace, 1, factor(taint));
        return band.maxUnits() * 20 * 60 * perUnit(pace);
    }
}
