package net.voxelindustry.voidheart.common.invasion;

/**
 * How far a breach has come toward harvesting the world: growing its ribcage, then gathering, calling the sky tear, the tentacle descending, and the
 * harvest, which never ends. Each stage past the ribcage is reached at a total mass, so a breach grows into them loaded or not; the ribcage is done
 * once every rib it may grow has grown, broken or not, so breaking ribs never takes a stage back. Pure, so it is unit tested.
 */
public enum HarvestStage
{
    RIBCAGE,
    GATHERING,
    CALL,
    DESCENT,
    HARVEST;

    private static final HarvestStage[] VALUES = values();

    /**
     * The stage a breach is due.
     *
     * @param ribsGrown ribs it has grown, broken or not
     * @param maxRibs   the most it may grow, fewer for a scarred node broken again
     * @param mass      all it has taken in
     */
    public static HarvestStage of(int ribsGrown, int maxRibs, double mass)
    {
        if (ribsGrown < Math.clamp(maxRibs, 1, InvasionBalance.RIBS))
            return RIBCAGE;
        if (!(mass >= InvasionBalance.CALL_MASS))
            return GATHERING;
        if (mass < InvasionBalance.DESCENT_MASS)
            return CALL;
        if (mass < InvasionBalance.HARVEST_MASS)
            return DESCENT;
        return HARVEST;
    }

    /**
     * The total mass at which this stage starts, or 0 for the ribcage and the gathering, which go by ribs.
     */
    public int fromMass()
    {
        return switch (this)
        {
            case RIBCAGE, GATHERING -> 0;
            case CALL -> InvasionBalance.CALL_MASS;
            case DESCENT -> InvasionBalance.DESCENT_MASS;
            case HARVEST -> InvasionBalance.HARVEST_MASS;
        };
    }

    /**
     * Mass still needed for the stage after this one, or 0 for the ribcage, whose end goes by ribs, and the harvest, which has none.
     */
    public double massToNext(double mass)
    {
        if (this == RIBCAGE || this == HARVEST)
            return 0;
        double next = VALUES[ordinal() + 1].fromMass();
        return Double.isFinite(mass) ? Math.max(0, next - mass) : next;
    }

    public boolean atLeast(HarvestStage other)
    {
        return ordinal() >= other.ordinal();
    }

    /**
     * The stage of an ordinal sent over the network, the ribcage for one out of range.
     */
    public static HarvestStage byOrdinal(int ordinal)
    {
        return ordinal >= 0 && ordinal < VALUES.length ? VALUES[ordinal] : RIBCAGE;
    }
}
