package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.minecraft.util.Mth;

/**
 * The shapes of the Ferryman's moves. Its oar is held upright, blade high, drawn back over its right shoulder, then brought down and round in a low arc
 * from behind its right to its left, and with its pattern grown swept back again; whoever the blade passes within its reach is struck. Its current runs
 * as a lane of tide from the far wall to where it hangs, drawing whoever stands in it along the lane toward it.
 * <p>
 * Bearings are angles in radians from where it faces, toward its right: 0 ahead, a half pi to its right, minus a half pi to its left.
 */
public final class FerrymanPattern
{
    /** Where its oar rests and is drawn back to, as bearings, and how far its blade leans from upright there, in radians. */
    public static final float REST_BEARING = Mth.HALF_PI;
    public static final float REST_LEAN    = 0.12F;
    public static final float DRAWN        = 2.2F;
    public static final float DRAWN_LEAN   = 0.8F;
    /** Where the sweep ends, just past its left: only behind its left is safe from it. */
    public static final float SWEPT        = -1.6F;
    /** How far the blade hangs below level through the sweep, as an angle from straight down. */
    public static final float LOW          = 0.98F;
    /** How long the oar takes to draw back, to swing through its arc, to wait before sweeping back, and to come to rest again. */
    public static final int   DRAW_TICKS    = 14;
    public static final int   SWING_TICKS   = 6;
    public static final int   BETWEEN_TICKS = 10;
    public static final int   RECOVER_TICKS = 16;
    /** How much of a swing the blade takes to come down from on high to its low arc. */
    private static final float COMES_DOWN  = 0.5F;
    /** How far from it, flat, the oar's blade strikes: its blade's end, held low, a little past the figure's own reach. */
    public static final double REACH       = 4.5;
    /** How far below and above its hem the blade passes through its sweep, from its end near the floor to its shaft near the fist. */
    public static final double SWEEP_BELOW = 1.2;
    public static final double SWEEP_ABOVE = 1.5;

    /** How wide its current's lane is, and how much wider with each step. */
    public static final double LANE          = 5;
    public static final double LANE_PER_STEP = 1;
    /** How near to it the current stops drawing, so nobody is drawn into it. */
    public static final double STILL_NEAR    = 2;
    /** How long the lane shows before the tide rushes in, from when it is sent with the move, and how fast it rushes in, in blocks a tick. */
    public static final int    FUSE          = Pilgrim.TELEGRAPH - 1;
    public static final double SURGE_SPEED   = 2.5;
    /** How long the current runs, and how much longer with each step, then how long it takes to drain. */
    public static final int    FLOW          = 60;
    public static final int    FLOW_PER_STEP = 15;
    public static final int    EBB           = 12;
    /** How hard a current hurts whoever stands in it, every {@link net.voxelindustry.voidheart.common.content.shores.ShoresTideEffects#HURT_EVERY} ticks. */
    public static final float  CURRENT_HURT  = 8;

    private FerrymanPattern()
    {
    }

    /** How long a sweep of its oar lasts from its start, with one swing or two. */
    public static int sweepTicks(int swings)
    {
        return Pilgrim.TELEGRAPH + swings * SWING_TICKS + (swings - 1) * BETWEEN_TICKS + RECOVER_TICKS;
    }

    /**
     * Where the oar's blade points so far into a sweep: its bearing and how far it leans from straight up, in radians, into {@code out}. It draws back over
     * the telegraph, swings down and round, sweeps back with a second swing, and comes to rest.
     */
    public static float[] oarAt(float age, int swings, float[] out)
    {
        float swingsFrom = Pilgrim.TELEGRAPH;
        if (age < swingsFrom)
        {
            float drawn = smooth(age / DRAW_TICKS);
            return set(out, Mth.lerp(drawn, REST_BEARING, DRAWN), Mth.lerp(drawn, REST_LEAN, DRAWN_LEAN));
        }
        float into = age - swingsFrom;
        float lowLean = Mth.PI - LOW;
        for (int swing = 0; swing < swings; swing++)
        {
            boolean back = swing % 2 == 1;
            float from = back ? SWEPT : DRAWN;
            float to = back ? DRAWN : SWEPT;
            if (into < SWING_TICKS)
            {
                float t = into / SWING_TICKS;
                float startLean = back ? lowLean : DRAWN_LEAN;
                return set(out, Mth.lerp(t, from, to), Mth.lerp(smooth(t / COMES_DOWN), startLean, lowLean));
            }
            into -= SWING_TICKS;
            if (swing < swings - 1)
            {
                if (into < BETWEEN_TICKS)
                    return set(out, to, lowLean);
                into -= BETWEEN_TICKS;
            }
        }
        float end = swings % 2 == 1 ? SWEPT : DRAWN;
        float rested = smooth(into / RECOVER_TICKS);
        // It lifts the blade first, so it comes back over high rather than sweeping again
        float lifted = smooth(into / (RECOVER_TICKS * 0.5F));
        return set(out, Mth.lerp(rested, end, REST_BEARING), Mth.lerp(lifted, lowLean, REST_LEAN));
    }

    /** The bearing the blade has swept to so far into a sweep, or NaN while it isn't swinging. */
    public static float swingBearing(float age, int swings)
    {
        float into = age - Pilgrim.TELEGRAPH;
        for (int swing = 0; swing < swings; swing++)
        {
            if (into >= 0 && into <= SWING_TICKS)
            {
                float t = into / SWING_TICKS;
                return swing % 2 == 1 ? Mth.lerp(t, SWEPT, DRAWN) : Mth.lerp(t, DRAWN, SWEPT);
            }
            into -= SWING_TICKS + BETWEEN_TICKS;
        }
        return Float.NaN;
    }

    /** Which swing a moment of a sweep falls in, from 0, or -1 outside them. */
    public static int swingAt(float age, int swings)
    {
        float into = age - Pilgrim.TELEGRAPH;
        for (int swing = 0; swing < swings; swing++)
        {
            if (into >= 0 && into <= SWING_TICKS)
                return swing;
            into -= SWING_TICKS + BETWEEN_TICKS;
        }
        return -1;
    }

    /** The bearing of a place offset by dx, dz from something facing that yaw, in degrees as entities face. */
    public static double bearing(double dx, double dz, float yaw)
    {
        double radians = yaw * Mth.DEG_TO_RAD;
        double ahead = -dx * Math.sin(radians) + dz * Math.cos(radians);
        double right = -dx * Math.cos(radians) - dz * Math.sin(radians);
        return Math.atan2(right, ahead);
    }

    /** Whether a bearing lies between two, whichever way round they are given, never wrapping behind. */
    public static boolean between(double bearing, double a, double b)
    {
        return bearing >= Math.min(a, b) && bearing <= Math.max(a, b);
    }

    /** How wide its current's lane is with its pattern grown so far. */
    public static double lane(int step)
    {
        return LANE + LANE_PER_STEP * step;
    }

    /** How long its current runs with its pattern grown so far, from when the tide rushes in until it drains. */
    public static int flow(int step)
    {
        return FLOW + FLOW_PER_STEP * step;
    }

    /**
     * How far along a lane from its start the tide covers so far into a current's life: none through its fuse, then rushing in from the far end, then all
     * of it, then draining back from the far end.
     *
     * @return the stretch covered, from {@code out[0]} to {@code out[1]} along the lane, empty when they meet
     */
    public static float[] covered(float age, float length, int flow, float[] out)
    {
        out[0] = 0;
        out[1] = 0;
        if (age < FUSE)
            return out;
        float running = age - FUSE;
        if (running < flow)
        {
            out[0] = Math.max(0, length - running * (float) SURGE_SPEED);
            out[1] = length;
            return out;
        }
        float ebbing = Math.min(1, (running - flow) / EBB);
        out[1] = length * (1 - ebbing);
        return out;
    }

    /**
     * How far a lane running from a place in a direction goes before it meets the walls of a box, flat, or 0 if it starts outside.
     *
     * @param box x0, z0, x1, z1 of the box's inside, the far edges exclusive
     */
    public static double laneLength(double x, double z, double dirX, double dirZ, double[] box)
    {
        if (x < box[0] || x > box[2] || z < box[1] || z > box[3])
            return 0;
        double length = Double.MAX_VALUE;
        if (dirX > 1.0E-6)
            length = Math.min(length, (box[2] - x) / dirX);
        else if (dirX < -1.0E-6)
            length = Math.min(length, (box[0] - x) / dirX);
        if (dirZ > 1.0E-6)
            length = Math.min(length, (box[3] - z) / dirZ);
        else if (dirZ < -1.0E-6)
            length = Math.min(length, (box[1] - z) / dirZ);
        return length == Double.MAX_VALUE ? 0 : length;
    }

    /**
     * How far along a lane a place lies and how far off its middle, into {@code out}: along from its start, across to its right.
     */
    public static double[] inLane(double dx, double dz, double dirX, double dirZ, double[] out)
    {
        out[0] = dx * dirX + dz * dirZ;
        out[1] = dx * dirZ - dz * dirX;
        return out;
    }

    /** Whether a place along and across a lane of that length and width lies in it, and far enough from its start to be drawn. */
    public static boolean drawn(double along, double across, double length, double width)
    {
        return along >= STILL_NEAR && along <= length && Math.abs(across) <= width / 2;
    }

    private static float[] set(float[] out, float bearing, float lean)
    {
        out[0] = bearing;
        out[1] = lean;
        return out;
    }

    private static float smooth(float t)
    {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
