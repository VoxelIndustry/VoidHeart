package net.voxelindustry.voidheart.common.content.conquest.haul;

import org.jspecify.annotations.Nullable;

/**
 * How a world being hauled folds, by the seconds its chains have pulled. They are thrown, come taut, then pull it in by jerks no two alike, one of them
 * slipping and catching again, until it is shut; it is held so a beat, and gives. Pure and unit tested.
 */
public final class HaulFold
{
    public static final double THROWN = 10, TAUT = 20, SHUT = 158, GIVES = 0.5;
    /** How far bent it is once taut and once shut, 1 being a whole ball. */
    public static final double BENT_TAUT = 0.10, BENT_SHUT = 0.93;

    /** When each pull comes, and its share of the way. */
    private static final double[] PULLS  = { 20, 29, 40, 48, 60, 71, 82, 96, 107, 117, 126, 138, 148 };
    private static final double[] SHARES = { 0.7, 1, 1.3, 0.8, 1.2, 0.9, 1.3, 1.1, 0.8, 1.2, 1, 0.9, 0.8 };
    private static final double   PULL_TAKES = 6.5;
    private static final double   SLIPS_AT = 89, SLIPS_IN = 0.7, CAUGHT_AT = 96, SLIPS_BY = 0.045;
    /** The chains tighten on what is already shut. */
    private static final double[] TIGHTENS = { 164, 169.5, 173.5, 177 };
    private static final double   TIGHTENS_BY = 0.008, TIGHTENS_IN = 0.35;
    private static final int      SLOWEST_THROWN = 7;
    private static final double   FLIES = 5, LEAVES_HAND = 0.1;

    public enum Cue
    {
        THROWN, PULL, SLIP, TIGHTEN, GIVE
    }

    private HaulFold()
    {
    }

    public static double bent(double seconds)
    {
        if (seconds <= THROWN)
            return 0;
        double bent = BENT_TAUT * smooth((seconds - THROWN) / (TAUT - THROWN));
        double all = 0;
        for (double share : SHARES)
            all += share;
        for (int pull = 0; pull < PULLS.length; pull++)
            bent += (BENT_SHUT - BENT_TAUT) * SHARES[pull] / all * hauled((seconds - PULLS[pull]) / PULL_TAKES);
        bent -= SLIPS_BY * smooth((seconds - SLIPS_AT) / SLIPS_IN) * (1 - hauled((seconds - CAUGHT_AT) / (PULL_TAKES / 2)));
        for (double tightens : TIGHTENS)
            bent += TIGHTENS_BY * smooth((seconds - tightens) / TIGHTENS_IN);
        return bent;
    }

    /** How high over its table it hangs, in cells. */
    public static double lift(double bent)
    {
        return bent < BENT_TAUT ? 40 * bent : bent < 0.42 ? 4 + (bent - BENT_TAUT) / 0.32 * 3 : 7 + (bent - 0.42) / 0.51 * 5;
    }

    public static double cracked(double bent)
    {
        return Math.clamp(bent < BENT_TAUT ? 1.2 * bent : bent < 0.42 ? 0.12 + (bent - BENT_TAUT) / 0.32 * 0.28 : 0.4 + (bent - 0.42) / 0.51 * 0.6, 0, 1);
    }

    public static double thrown(double seconds, int chain)
    {
        return smooth((seconds - leaves(chain)) / FLIES);
    }

    private static double leaves(int chain)
    {
        return chain * 3 % SLOWEST_THROWN * (THROWN - FLIES) / (SLOWEST_THROWN - 1);
    }

    /** What is to be heard of the time from one moment to the next, or null. */
    public static @Nullable Cue cue(double was, double now)
    {
        if (passed(was, now, HaulBalance.SECONDS))
            return Cue.GIVE;
        if (passed(was, now, SLIPS_AT))
            return Cue.SLIP;
        for (double pull : PULLS)
            if (passed(was, now, pull))
                return Cue.PULL;
        for (double tightens : TIGHTENS)
            if (passed(was, now, tightens))
                return Cue.TIGHTEN;
        for (int chain = 0; chain < SLOWEST_THROWN; chain++)
            if (passed(was, now, leaves(chain) + LEAVES_HAND))
                return Cue.THROWN;
        return null;
    }

    private static boolean passed(double was, double now, double at)
    {
        return was < at && now >= at;
    }

    /** How slack they hang, 1 as they land and none once taut. */
    public static double slack(double seconds)
    {
        return 1 - smooth((seconds - THROWN) / (TAUT - THROWN));
    }

    public static double given(double seconds)
    {
        return Math.clamp((seconds - HaulBalance.SECONDS) / GIVES, 0, 1);
    }

    /** How many times the chains have pulled, slipped or tightened by then, each of them to be heard. */
    public static int jerks(double seconds)
    {
        int jerks = seconds >= SLIPS_AT ? 1 : 0;
        for (double pull : PULLS)
            jerks += seconds >= pull ? 1 : 0;
        for (double tightens : TIGHTENS)
            jerks += seconds >= tightens ? 1 : 0;
        return jerks;
    }

    public static double shakes(double seconds)
    {
        double shakes = 0;
        for (double pull : PULLS)
            shakes = Math.max(shakes, dies(seconds - pull));
        for (double tightens : TIGHTENS)
            shakes = Math.max(shakes, dies(seconds - tightens));
        return Math.max(shakes, dies(seconds - SLIPS_AT));
    }

    private static double dies(double since)
    {
        return since < 0 ? 0 : Math.max(0, 1 - since / 1.4);
    }

    /** Quick at first, then slower as the land resists. */
    private static double hauled(double share)
    {
        double left = 1 - Math.clamp(share, 0, 1);
        return 1 - left * left * left;
    }

    private static double smooth(double share)
    {
        double clamped = Math.clamp(share, 0, 1);
        return clamped * clamped * (3 - 2 * clamped);
    }
}
