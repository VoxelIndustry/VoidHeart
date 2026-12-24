package net.voxelindustry.voidheart.common.content.glebe;

/**
 * What a bower over sap gathered for the athanors beside it: a drop is one brew's worth, and it holds {@link GlebeBalance#DEW_HOLDS} of them. Pure, and unit
 * tested.
 *
 * @param gathered in drops, those still forming included
 */
public record BowerDew(double gathered)
{
    public static final BowerDew NONE = new BowerDew(0);

    public BowerDew
    {
        gathered = Double.isFinite(gathered) ? Math.clamp(gathered, 0, GlebeBalance.DEW_HOLDS) : 0;
    }

    /** The whole drops hanging. */
    public int drops()
    {
        // A hair short of whole is whole, or adding a step at a time would keep a drop back a step
        return (int) (gathered + 1.0E-6);
    }

    public boolean full()
    {
        return drops() >= GlebeBalance.DEW_HOLDS;
    }

    public BowerDew over(int ticks, double pace)
    {
        return new BowerDew(gathered + ticks * pace / GlebeBalance.DEW_TICKS);
    }

    /** One drop fewer, or itself with none to give. */
    public BowerDew spent()
    {
        return drops() == 0 ? this : new BowerDew(gathered - 1);
    }
}
