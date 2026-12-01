package net.voxelindustry.voidheart.common.curse;

/**
 * How a place in the void pushes corruption: up at its own pace while below its ceiling, and no further. Corruption already above the ceiling holds there.
 *
 * @param name      shown by the debug commands
 * @param ceiling   how high this place can push corruption
 * @param perMinute how fast it climbs there
 */
public record VoidDepth(String name, int ceiling, float perMinute)
{
    /**
     * Neither pushes nor lets corruption fade, as in a fissure's seep, which raises it on its own up to the ceiling.
     */
    public static VoidDepth holding(String name, int ceiling)
    {
        return new VoidDepth(name, ceiling, 0);
    }

    /**
     * A depth that fills from nothing to its ceiling in the same time as every other, so deeper places climb faster.
     */
    static VoidDepth filling(String name, int ceiling)
    {
        return new VoidDepth(name, ceiling, (float) ceiling / CorruptionBalance.FILL_MINUTES);
    }
}
