package net.voxelindustry.voidheart.common.world.shores;

import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import org.jetbrains.annotations.Nullable;

/**
 * A world hauled in on the horizon. About every 45 minutes, on one clock for the whole coast, a dark torn world rises out of the haze on the southern
 * horizon west of the sun and hangs there while the long chains running from it to the line of moorings far down the coast take up their slack; then it
 * is drawn west along the horizon on them, shrinking as it goes further off, and fades into the haze where they meet the coast. Which world it is, where
 * it rises and where it is drawn to change each time, worked out from the clock alone, so every client in the Shores sees the same. It has no effect on
 * play.
 * <p>
 * Angles are in degrees: bearings east of due south, the way the sky's shapes are placed, so the world's are all negative, and elevations over the
 * horizon.
 */
public final class HauledWorld
{
    /** How often one comes, and how long it is seen from rising to fading. */
    public static final int    EVERY        = 54_000;
    public static final int    LENGTH       = 12_000;
    /** Where on the clock the coast starts, so the first comes twenty minutes into a world rather than as it opens. */
    public static final long   OFFSET       = EVERY - 24_000;
    /** How long it takes to come out of the haze and rise to hang over the horizon, how long its chains then take to come taut before it moves, and
     * how long it takes to fade at the end, while the last of its haul eases it to a stop. */
    public static final int    RISE         = 1_600;
    public static final int    TAKE_UP      = 600;
    public static final int    FADE         = 1_200;
    /** How many worlds there are to haul, each a row of its sheets, and the rows with one for each land after them. */
    public static final int    WORLDS       = 3;
    public static final int    ROWS         = WORLDS + Land.values().length;
    /** Where its middle rises, at most how much further west, and where it is drawn to and how much further west at most. */
    public static final double RISES_AT     = -19;
    public static final double RISES_SPREAD = 9;
    public static final double ENDS_AT      = -66;
    public static final double ENDS_SPREAD  = 11;
    /** How wide it spans as it rises and once drawn in, and how tall it stands for its width. */
    public static final double NEAR_WIDTH   = 18;
    public static final double FAR_WIDTH    = 4;
    public static final double ASPECT       = 0.5;
    /** How far under the horizon its foot starts, in its heights, where it hangs once risen and where it hangs drawn in. */
    public static final double SUNK         = 1.1;
    public static final double HANGS        = 3.2;
    public static final double HANGS_FAR    = 0.6;
    /** How much further west than where it ends its chains meet the coast, and how high there. */
    public static final double MOORED_PAST  = 4.5;
    public static final double MOORED_AT    = 0.1;
    /** How deep its chains sag, as a share of their span, while slack as it rises and once taut. */
    public static final double SLACK        = 0.1;
    public static final double TAUT         = 0.035;
    /** Where on it each chain is made fast, across from -1 east to 1 west and up from 0 its foot to 1 its top, as the sky's sheets are laid. */
    public static final double[][] CHAINS   = { { 0.88, 0.6 }, { 0.78, 0.5 }, { 0.6, 0.42 } };

    private HauledWorld()
    {
    }

    /** The row of the sheets a world is drawn from: the land of the last one whoever looks hauled in themselves, if they did. */
    public static int row(int world, @Nullable Land own)
    {
        return own == null ? world : WORLDS + own.ordinal();
    }

    /** How far into the clock a game time stands, shifted by review, from 0 as one rises. */
    public static double clock(double time, long shift)
    {
        return floorMod(time + shift + OFFSET, EVERY);
    }

    /** How long since the one now showing rose, or a negative age for none. */
    public static double age(double time, long shift)
    {
        double clock = clock(time, shift);
        return clock < LENGTH ? clock : -1;
    }

    public static boolean showing(double time, long shift)
    {
        return age(time, shift) >= 0;
    }

    /** Which haul of the clock a game time falls in, the same on every client. */
    public static long haul(double time, long shift)
    {
        return Math.floorDiv((long) Math.floor(time) + shift + OFFSET, EVERY);
    }

    /** The shift that puts a game time an age into a haul, keeping the next ones on the same clock from it. */
    public static long shiftTo(long now, long age)
    {
        return Math.floorMod(age - now - OFFSET, (long) EVERY);
    }

    /** The shift that puts a game time an age into a haul of a given world, the hauls a whole clock apart until one is of it. */
    public static long shiftTo(long now, long age, int world)
    {
        long shift = shiftTo(now, age);
        for (int hauls = 0; hauls < 64; hauls++)
        {
            long tried = shift + (long) hauls * EVERY;
            var pose = pose(haul(now, tried), age);
            if (pose != null && pose.world() == world)
                return tried;
        }
        return shift;
    }

    /** How much of it has come out of the haze, from 0 none to 1 all of it. */
    public static float shown(double age)
    {
        if (age < 0 || age >= LENGTH)
            return 0;
        if (age < RISE)
            return smooth(age / RISE);
        return 1 - smooth((age - (LENGTH - FADE)) / FADE);
    }

    /** How far it has risen from under the horizon to hang over it, quick at first and settling. */
    public static double risen(double age)
    {
        double t = Math.clamp(age / RISE, 0, 1);
        return 1 - (1 - t) * (1 - t);
    }

    /** How far along its haul it has been drawn, still until its chains are taut, easing in and out. */
    public static double travel(double age)
    {
        double from = RISE + TAKE_UP;
        double t = Math.clamp((age - from) / (LENGTH - FADE / 2.0 - from), 0, 1);
        return t * t * t * (t * (t * 6 - 15) + 10);
    }

    /** How deep its chains sag, as a share of their span: slack as it rises, taken up before it moves. */
    public static double sag(double age)
    {
        return SLACK + (TAUT - SLACK) * smooth((age - RISE) / TAKE_UP);
    }

    /** How thick the haze is over its foot: it rises out of it, and the haze gathers again as it fades. */
    public static float haze(double age)
    {
        if (age < 0 || age >= LENGTH)
            return 0;
        if (age < LENGTH - FADE)
            return 1 - smooth((age - RISE * 0.35) / (RISE * 0.9));
        return smooth((age - (LENGTH - FADE)) / (FADE * 0.6)) * (1 - smooth((age - (LENGTH - FADE * 0.3)) / (FADE * 0.3)));
    }

    /** Where the world of a haul stands at an age into it, or null while none is seen. */
    public static @Nullable Pose pose(long haul, double age)
    {
        if (age < 0 || age >= LENGTH)
            return null;
        long mixed = mix(haul);
        int world = (int) Math.floorMod(mixed, (long) WORLDS);
        double rises = RISES_AT - RISES_SPREAD * unit(mixed >>> 8);
        double ends = ENDS_AT - ENDS_SPREAD * unit(mixed >>> 24);
        double travel = travel(age);
        double width = NEAR_WIDTH * Math.pow(FAR_WIDTH / NEAR_WIDTH, travel);
        double height = width * ASPECT;
        double hangs = HANGS + (HANGS_FAR - HANGS) * travel;
        double foot = -SUNK * height + (hangs + SUNK * height) * risen(age);
        return new Pose(world, rises + (ends - rises) * travel, width, height, foot, shown(age), haze(age), sag(age), ends - MOORED_PAST, travel);
    }

    /** The world now showing at a game time, or null while none is. */
    public static @Nullable Pose at(double time, long shift)
    {
        return pose(haul(time, shift), age(time, shift));
    }

    /**
     * Where a world stands in the sky.
     *
     * @param world   which world it is, a row of its sheets
     * @param bearing where its middle stands, east of due south
     * @param width   how wide it spans
     * @param height  how tall it stands
     * @param foot    the elevation of its foot
     * @param shown   how much of it has come out of the haze
     * @param haze    how thick the haze over its foot is
     * @param sag     how deep its chains sag, as a share of their span
     * @param moored  the bearing where its chains meet the coast, on the horizon at {@link #MOORED_AT}
     * @param travel  how far along its haul it has been drawn, from 0 to 1
     */
    public record Pose(int world, double bearing, double width, double height, double foot, float shown, float haze, double sag, double moored,
                       double travel)
    {
        /** The bearing of a point across it, from -1 east to 1 west. */
        public double bearingAt(double across)
        {
            return bearing - across * width / 2;
        }

        /** The elevation of a point up it, from 0 its foot to 1 its top. */
        public double elevationAt(double up)
        {
            return foot + up * height;
        }
    }

    private static double floorMod(double value, double by)
    {
        double mod = value % by;
        return mod < 0 ? mod + by : mod;
    }

    private static long mix(long value)
    {
        long z = value * 0x9E3779B97F4A7C15L + 0x5D_2C_A1L;
        z = (z ^ z >>> 30) * 0xBF58476D1CE4E5B9L;
        z = (z ^ z >>> 27) * 0x94D049BB133111EBL;
        return z ^ z >>> 31;
    }

    private static double unit(long bits)
    {
        return (bits & 0xFFFF) / 65535.0;
    }

    private static float smooth(double t)
    {
        double clamped = Math.clamp(t, 0, 1);
        return (float) (clamped * clamped * (3 - 2 * clamped));
    }
}
