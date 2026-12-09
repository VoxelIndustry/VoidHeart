package net.voxelindustry.voidheart.common.energy.gnawer;

/**
 * Every number of the Gnawer. All are guesses to tune from play.
 */
public final class GnawerBalance
{
    /**
     * The widest a box may be on either side.
     */
    public static final int    MAX_WIDTH         = 32;
    /**
     * How far from its box a Gnawer may stand, on any axis.
     */
    public static final int    RANGE             = 8;
    /**
     * Void energy per block, times its hardness, never below {@link #MIN_COST}. Stone costs 120.
     */
    public static final long   COST_PER_HARDNESS = 80;
    public static final long   MIN_COST          = 40;
    /**
     * Erasing costs this share of keeping.
     */
    public static final double ERASE_SHARE       = 0.5;
    /**
     * The most a Gnawer draws a tick. A bite spreads its cost over its ticks, so this only slows the hardest blocks.
     */
    public static final long   MAX_DRAW          = 64;
    /**
     * Ticks a bite takes per point of hardness, between {@link #MIN_BITE_TICKS} and {@link #MAX_BITE_TICKS}: stone takes 6, about 3 a second.
     */
    public static final int    BITE_TICKS_PER_HARDNESS = 4;
    public static final int    MIN_BITE_TICKS    = 2;
    public static final int    MAX_BITE_TICKS    = 40;
    /**
     * Positions looked at in a tick at most, so a box full of air is crossed quickly without stalling the server.
     */
    public static final int    SCAN_PER_TICK     = 512;
    /**
     * Suffering essence from each erased block, handed to an essence storage beside the Gnawer.
     */
    public static final double ERASE_ESSENCE     = 0.1;

    private GnawerBalance()
    {
    }

    /**
     * How many ticks a block takes to eat. A fluid is lapped up in one.
     */
    public static int biteTicks(float hardness, boolean fluid)
    {
        if (fluid)
            return 1;
        return Math.clamp(Math.round(hardness * BITE_TICKS_PER_HARDNESS), MIN_BITE_TICKS, MAX_BITE_TICKS);
    }

    /**
     * @param hardness the block's destroy speed
     * @param fluid    whether it's a fluid, whose hardness means nothing here
     */
    public static long cost(float hardness, boolean fluid, boolean erase)
    {
        var keep = fluid ? MIN_COST : Math.max(MIN_COST, Math.round(hardness * COST_PER_HARDNESS));
        return erase ? Math.round(keep * ERASE_SHARE) : keep;
    }
}
