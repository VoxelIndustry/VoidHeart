package net.voxelindustry.voidheart.common.content.glassed;

/**
 * The life of a cell of brittle glass: whole, cracking under weight, broken open, and mending back from the rim. Kept as one number in the block state.
 * A broken cell only starts to mend beside glass that is whole, so a patch closes from its edges inward.
 */
public enum BrittleGlassStage
{
    WHOLE,
    CRACKED_1,
    CRACKED_2,
    CRACKED_3,
    BROKEN,
    MENDING_1,
    MENDING_2,
    MENDING_3;

    public static final int CRACK_STEP_TICKS = 5;
    /** How long after a cell breaks its whole neighbours start to crack, so a patch gives way outward from the first step. */
    public static final int SPREAD_TICKS = 4;
    /** Four steps from broken to whole: a ring of a patch mends in about 40 seconds, a patch of four rings in about three minutes. */
    public static final int MEND_STEP_TICKS = 200;

    private static final BrittleGlassStage[] STAGES = values();

    public static BrittleGlassStage of(int index)
    {
        return STAGES[index];
    }

    public boolean isCracking()
    {
        return this == CRACKED_1 || this == CRACKED_2 || this == CRACKED_3;
    }

    public boolean isMending()
    {
        return this == MENDING_1 || this == MENDING_2 || this == MENDING_3;
    }

    /** Whole glass and glass still cracking hold what stands on it; nothing else does. */
    public boolean bearsWeight()
    {
        return this == WHOLE || isCracking();
    }

    /**
     * Where a cell goes on its scheduled tick.
     *
     * @param besideWhole whether any side neighbour is whole glass or other solid ground, which a broken cell needs to start mending
     * @param occupied    whether something stands in the cell, which glass can't close over
     */
    public BrittleGlassStage next(boolean besideWhole, boolean occupied)
    {
        return switch (this)
        {
            case WHOLE -> CRACKED_1;
            case CRACKED_1 -> CRACKED_2;
            case CRACKED_2 -> CRACKED_3;
            case CRACKED_3 -> BROKEN;
            case BROKEN -> besideWhole ? MENDING_1 : BROKEN;
            case MENDING_1 -> MENDING_2;
            case MENDING_2 -> MENDING_3;
            case MENDING_3 -> occupied ? MENDING_3 : WHOLE;
        };
    }

    /** How long until the next scheduled tick, once in this stage. */
    public int delay()
    {
        return isCracking() ? CRACK_STEP_TICKS : MEND_STEP_TICKS;
    }
}
