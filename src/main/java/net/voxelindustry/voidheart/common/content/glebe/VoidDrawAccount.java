package net.voxelindustry.voidheart.common.content.glebe;

/**
 * What one group of a Void-fed planting's cells asked over a step and what it got, so the next step can tell whether they were fed. Pure: the level
 * draws and records here, and reads {@link #met} back.
 */
final class VoidDrawAccount
{
    private long asked;
    private long got;

    void record(long asked, long got)
    {
        this.asked += asked;
        this.got += got;
    }

    long asked()
    {
        return asked;
    }

    long got()
    {
        return got;
    }

    /**
     * Whether what was asked over the step was met, near enough that the first tick a grid delivers a new ask late doesn't starve it. With nothing asked
     * yet, a fresh group or one whose cells are all ripe, whatever the place could give now decides.
     */
    boolean met(boolean couldGive)
    {
        if (asked == 0)
            return couldGive;
        return got >= Math.ceil(asked * GlebeBalance.VOID_DRAW_MET_SHARE);
    }

    /** The whole essence due to a pocket's reserve for growth owed in cell-ticks; the caller keeps the remainder owed. */
    static long due(long owed)
    {
        return owed / GlebeBalance.POCKET_VOID_TICKS;
    }
}
