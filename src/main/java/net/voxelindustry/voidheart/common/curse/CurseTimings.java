package net.voxelindustry.voidheart.common.curse;

/**
 * How long each curse runs, shared so that the server and the afflicted client let go of it at the same moment.
 */
public final class CurseTimings
{
    public static final int ECHO_TICKS  = 90;
    public static final int KNELL_TICKS = 1200;
    public static final int HOMILY_TICKS = 1800;
    public static final int REQUIEM_TICKS = 800;
    public static final int NOCTURN_TICKS = 1800;
    public static final int TABERNACLE_TICKS = 1200;
    public static final int CREED_TICKS = 900;
    public static final int ALMS_TICKS = 1200;
    public static final int OMEN_TICKS  = 300;
    public static final int VIGIL_TICKS = 212;
    public static final int HYMN_TICKS  = 100;
    // Its client settles it a little before, as the dream ends; this only lets go of a sleeper whose client never said so
    public static final int MATINS_TICKS = 480;
    public static final int TITHE_TICKS = 1800;
    public static final int STIGMA_TICKS = 6000;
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
            case KNELL -> KNELL_TICKS;
            case HOMILY -> HOMILY_TICKS;
            case REQUIEM -> REQUIEM_TICKS;
            case NOCTURN -> NOCTURN_TICKS;
            case TABERNACLE -> TABERNACLE_TICKS;
            case CREED -> CREED_TICKS;
            case ALMS -> ALMS_TICKS;
            case OMEN -> OMEN_TICKS;
            case VIGIL -> VIGIL_TICKS;
            case HYMN -> HYMN_TICKS;
            case MATINS -> MATINS_TICKS;
            case TITHE -> TITHE_TICKS;
            case STIGMA -> STIGMA_TICKS;
            case PSALM -> PSALM_TICKS;
            case RAPTURE -> RaptureLift.totalTicks(seed);
        };
    }
}
