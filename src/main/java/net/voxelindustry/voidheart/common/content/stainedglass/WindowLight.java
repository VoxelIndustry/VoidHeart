package net.voxelindustry.voidheart.common.content.stainedglass;

import net.voxelindustry.voidheart.common.world.daedalus.Compass;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The sunlight through a window, in the window's own frame: {@code across} from its left edge as its front is looked at, {@code up} from its lower edge and
 * {@code out} from the glass into the room the light falls in. The sun crosses the sky from east to west exactly overhead, so a window facing either
 * way throws its picture in while the sun stands on its far side, and is dark for the other half of the day. By that a window facing north or south would
 * never be lit, so its light keeps a slant into the room all day and swings across the floor with the sun instead.
 */
public final class WindowLight
{
    /** The sun's height, as a share of straight overhead, at which its light starts to come through and is all there. */
    private static final double DAWN = 0.05, DAY = 0.3;
    /** How far the sun stands to a window's side before its light comes through, and is all there. */
    private static final double GRAZING = 0.12, FACING = 0.4;
    /** The least and the most the light falls for each block it goes in, by an east or west window. */
    private static final double LEAST_FALL = 0.45, MOST_FALL = 2.5;
    /** What a north or south window's light falls a block at the horizon and what noon adds, and how far it swings aside. */
    private static final double SIDE_FALL = 0.6, SIDE_NOON_FALL = 0.8, SIDE_SWING = 0.8;

    /**
     * The light at one moment.
     *
     * @param inward   1 if it falls before the window's front, -1 if behind it
     * @param fall     how far it falls for each block it goes in
     * @param drift    how far it goes to the right, as the front is looked at, for each block it goes in
     * @param strength from 0 to 1
     */
    public record Beam(int inward, double fall, double drift, double strength)
    {
        /** Where across the window the light at a place came through. */
        public double sourceAcross(double across, double out)
        {
            return across - drift * out;
        }

        /** How far up the window the light at a place came through. */
        public double sourceUp(double up, double out)
        {
            return up + fall * out;
        }
    }

    private WindowLight()
    {
    }

    /**
     * @param sun    the sun's angle in radians, 0 at noon, a quarter turn as it sets
     * @param facing the way the window's front faces
     * @param inward 1 if the room lies before its front, -1 if behind it
     * @return the light, or null when none falls into the room
     */
    public static @Nullable Beam beam(double sun, int facing, int inward)
    {
        double height = Math.cos(sun), west = Math.sin(sun);
        double strength = ease(height, DAWN, DAY);
        if (strength <= 0)
            return null;
        int right = HungGlass.right(facing);
        if (Compass.dx(facing) == 0)
            return new Beam(inward, SIDE_FALL + SIDE_NOON_FALL * height, west * SIDE_SWING * Compass.dx(right), strength);
        // Light from a sun in the west goes east
        if (west * Compass.dx(facing) * inward <= 0)
            return null;
        strength *= ease(Math.abs(west), GRAZING, FACING);
        if (strength <= 0)
            return null;
        return new Beam(inward, Math.clamp(height / Math.abs(west), LEAST_FALL, MOST_FALL), 0, strength);
    }

    private static double ease(double value, double from, double to)
    {
        double t = Math.clamp((value - from) / (to - from), 0, 1);
        return t * t * (3 - 2 * t);
    }

    /**
     * Cuts a surface down to what of it the window's picture falls on.
     *
     * @param corners the surface's corners in turn, each as across, up and out
     * @return the lit part's corners in turn, each as across, up, out and then where across and up the window its light came through; empty if none is lit
     */
    public static List<double[]> lit(Beam beam, StainedGlass glass, double[][] corners)
    {
        List<double[]> shape = new ArrayList<>(corners.length + 4);
        for (double[] corner : corners)
            shape.add(new double[] { corner[0], corner[1], corner[2], beam.sourceAcross(corner[0], corner[2]), beam.sourceUp(corner[1], corner[2]) });
        shape = cut(shape, 3, 0, 1);
        shape = cut(shape, 3, glass.width(), -1);
        shape = cut(shape, 4, 0, 1);
        shape = cut(shape, 4, glass.height(), -1);
        return shape.size() < 3 ? List.of() : shape;
    }

    /** Keeps the side of a shape where one of its values is over a bound, or under it for a negative sign. */
    private static List<double[]> cut(List<double[]> shape, int value, double bound, int sign)
    {
        var kept = new ArrayList<double[]>(shape.size() + 1);
        for (int i = 0; i < shape.size(); i++)
        {
            double[] from = shape.get(i), to = shape.get((i + 1) % shape.size());
            double a = (from[value] - bound) * sign, b = (to[value] - bound) * sign;
            if (a >= 0)
                kept.add(from);
            if (a > 0 && b < 0 || a < 0 && b > 0)
            {
                double share = a / (a - b);
                var between = new double[from.length];
                for (int k = 0; k < between.length; k++)
                    between[k] = from[k] + (to[k] - from[k]) * share;
                kept.add(between);
            }
        }
        return kept;
    }
}
