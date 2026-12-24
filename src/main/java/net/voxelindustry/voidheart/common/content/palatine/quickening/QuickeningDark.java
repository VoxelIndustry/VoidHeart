package net.voxelindustry.voidheart.common.content.palatine.quickening;

/** The dark that falls at the Seat's foot between two waves of the halls' breath while it grows there, by how far the breath is past a wave's crest. */
public final class QuickeningDark
{
    private static final double FALLS = 0.20, FALLEN = 0.34, LIFTS = 0.955, LIFTED = 0.995;
    /** How dark it is while its crystal hangs open, whatever the breath. */
    private static final double OPEN = 0.35;

    private QuickeningDark()
    {
    }

    /** How dark it is, 0 not at all to 1. */
    public static double dark(double phase)
    {
        return smooth((phase - FALLS) / (FALLEN - FALLS)) * (1 - smooth((phase - LIFTS) / (LIFTED - LIFTS)));
    }

    public static double dark(double phase, QuickeningPhase doing)
    {
        return switch (doing)
        {
            case SLEEP -> 0;
            case HANG -> dark(phase);
            case GAPE -> Math.min(OPEN, dark(phase));
            case FINISHED -> 1;
        };
    }

    private static double smooth(double share)
    {
        double at = Math.clamp(share, 0, 1);
        return at * at * (3 - 2 * at);
    }
}
