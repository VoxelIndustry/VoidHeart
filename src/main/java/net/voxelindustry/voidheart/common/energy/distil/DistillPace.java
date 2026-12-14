package net.voxelindustry.voidheart.common.energy.distil;

/**
 * Ruled: how hard the whole pit is driven, one setting for every band. A faster pace multiplies each band's speed, and costs more void energy per unit
 * made, so it never comes cheaper than Steady.
 */
public enum DistillPace
{
    STEADY(1, 1),
    BRISK(1.5, 1.25),
    FORCED(2, 1.6),
    FRANTIC(3, 2.2);

    private final double speed;
    private final double cost;

    DistillPace(double speed, double cost)
    {
        this.speed = speed;
        this.cost = cost;
    }

    /**
     * Multiplies every band's units a tick.
     */
    public double speed()
    {
        return speed;
    }

    /**
     * Multiplies every band's void energy per unit, and the Contravoid band's taint per unit.
     */
    public double cost()
    {
        return cost;
    }

    /**
     * Multiplies a band's draw at its full speed: its speed times its cost.
     */
    public double draw()
    {
        return speed * cost;
    }

    /**
     * Steps the pace, wrapping round as the azurium spike's claim does.
     *
     * @param by 1 to step up, -1 to step down
     */
    public DistillPace cycle(int by)
    {
        return values()[Math.floorMod(ordinal() + by, values().length)];
    }
}
