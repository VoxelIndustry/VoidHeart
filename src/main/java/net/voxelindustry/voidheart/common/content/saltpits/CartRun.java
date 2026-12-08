package net.voxelindustry.voidheart.common.content.saltpits;

import net.minecraft.core.Direction;

/**
 * How a runaway cart runs down its line: it sets off slowly, gathers speed on the flat and faster down a slope, up to {@link #MAX_SPEED}, about twelve
 * blocks a second.
 */
public final class CartRun
{
    public static final double START_SPEED = 0.05;
    public static final double FLAT_ACCELERATION = 0.02;
    public static final double SLOPE_ACCELERATION = 0.06;
    public static final double MAX_SPEED = 0.6;
    /** Ends a run that somehow never meets the end of its line. */
    public static final int MAX_TICKS = 400;

    private CartRun()
    {
    }

    public static double nextSpeed(double speed, boolean downSlope)
    {
        return Math.min(MAX_SPEED, Math.max(START_SPEED, speed) + (downSlope ? SLOPE_ACCELERATION : FLAT_ACCELERATION));
    }

    /**
     * Height over the bottom of a sloped rail's cell at a point inside it: 0 at its low edge, 1 at the edge it rises toward.
     *
     * @param x z    the point, in the same frame as the cell's corner
     * @param rising the direction the rail rises toward
     */
    public static double slopeHeight(double x, double z, int cellX, int cellZ, Direction rising)
    {
        double along = rising.getAxis() == Direction.Axis.X ? x - cellX : z - cellZ;
        double t = rising.getAxisDirection() == Direction.AxisDirection.POSITIVE ? along : 1 - along;
        return Math.clamp(t, 0, 1);
    }
}
