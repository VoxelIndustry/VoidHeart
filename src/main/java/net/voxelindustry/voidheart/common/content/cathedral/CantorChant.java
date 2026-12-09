package net.voxelindustry.voidheart.common.content.cathedral;

/**
 * The Cantor's chant, worked out from where it stands in its phrase alone. It sings a call, holds its last note, and the Fallen within earshot answer;
 * each who answers is tied to it by a thread of incense until the next answer, and while any are tied, a blow to the Cantor is shared out among them.
 * A blow during the held note breaks the line: the threads drop and none are tied again for a while.
 */
public final class CantorChant
{
    public enum Stage
    {
        CALL, HELD, ANSWER, REST
    }

    public static final int CALL_TICKS = 40;
    public static final int HELD_TICKS = 24;
    public static final int ANSWER_TICKS = 30;
    public static final int REST_TICKS = 26;
    public static final int PHRASE_TICKS = CALL_TICKS + HELD_TICKS + ANSWER_TICKS + REST_TICKS;
    /**
     * How long a broken line keeps every thread dropped, about four and a half seconds: its phrase staggers back to rest, so this is the rest, a call and a
     * held note, and the answer that follows ties them again.
     */
    public static final int BROKEN_TICKS = REST_TICKS + CALL_TICKS + HELD_TICKS;
    /** How far the Fallen hear it, and how far a lit votive rack near it carries its voice. */
    public static final double EARSHOT = 14;
    public static final double EARSHOT_LIT = 22;
    /** A thread holds out to this share of its earshot before it parts. */
    public static final double THREAD_SLACK = 1.3;
    public static final int MOST_TIED = 6;

    private CantorChant()
    {
    }

    public static Stage stageAt(int tick)
    {
        int t = Math.floorMod(tick, PHRASE_TICKS);
        if (t < CALL_TICKS)
            return Stage.CALL;
        if (t < CALL_TICKS + HELD_TICKS)
            return Stage.HELD;
        if (t < CALL_TICKS + HELD_TICKS + ANSWER_TICKS)
            return Stage.ANSWER;
        return Stage.REST;
    }

    /** How far into its own stage the phrase stands, from 0 to 1. */
    public static float progress(int tick)
    {
        int t = Math.floorMod(tick, PHRASE_TICKS);
        return switch (stageAt(tick))
        {
            case CALL -> t / (float) CALL_TICKS;
            case HELD -> (t - CALL_TICKS) / (float) HELD_TICKS;
            case ANSWER -> (t - CALL_TICKS - HELD_TICKS) / (float) ANSWER_TICKS;
            case REST -> (t - CALL_TICKS - HELD_TICKS - ANSWER_TICKS) / (float) REST_TICKS;
        };
    }

    /** The tick the answer is gathered on, when the threads are tied anew. */
    public static boolean gathersAt(int tick)
    {
        return Math.floorMod(tick, PHRASE_TICKS) == CALL_TICKS + HELD_TICKS;
    }

    /** Where the phrase starts again once a broken line has staggered it: at rest, so a call comes before any answer. */
    public static int afterBreak()
    {
        return CALL_TICKS + HELD_TICKS + ANSWER_TICKS;
    }

    /** Whether a blow at this point breaks the line. */
    public static boolean breaks(int tick, int broken)
    {
        return broken <= 0 && stageAt(tick) == Stage.HELD;
    }

    /** Whether it ties threads at this answer: not while a broken line still holds them dropped. */
    public static boolean ties(int broken)
    {
        return broken <= 0;
    }

    public static double earshot(boolean lit)
    {
        return lit ? EARSHOT_LIT : EARSHOT;
    }

    /** Each one's part of a blow shared between the Cantor and those tied to it, the Cantor taking one part like each of them. */
    public static float share(float damage, int tied)
    {
        return damage / (Math.max(0, tied) + 1);
    }
}
