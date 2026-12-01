package net.voxelindustry.voidheart.common.curse;

/**
 * How long each curse runs, shared so that the server and the afflicted client let go of it at the same moment.
 */
public final class CurseTimings
{
    public static final int ECHO_TICKS  = 90;
    public static final int OMEN_TICKS  = 300;
    public static final int VIGIL_TICKS = 212;
    public static final int HYMN_TICKS  = 100;
    public static final int TITHE_TICKS = 1800;
    // Waits for as long as the player takes to look, so its client says when it is over
    public static final int PSALM_TICKS = Integer.MAX_VALUE;

    private CurseTimings()
    {
    }

    public static int duration(CurseKind kind, long seed)
    {
        return switch (kind)
        {
            case ECHO -> ECHO_TICKS;
            case OMEN -> OMEN_TICKS;
            case VIGIL -> VIGIL_TICKS;
            case HYMN -> HYMN_TICKS;
            case TITHE -> TITHE_TICKS;
            case PSALM -> PSALM_TICKS;
            case RAPTURE -> RaptureLift.totalTicks(seed);
        };
    }
}
