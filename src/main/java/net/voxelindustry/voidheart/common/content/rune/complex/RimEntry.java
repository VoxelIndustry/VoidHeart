package net.voxelindustry.voidheart.common.content.rune.complex;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * How a track runs on into a rune from the edge of its face, in cells of the slate, only ever straight or at right angles: straight ahead into the first rim
 * its channel would run into, stepping across just short of it if the track itself would graze past its corner, or, where the channel would pass between
 * the glyphs, ahead to just short of the nearest rim facing it, across, and in. A track never threads the seam between two glyphs.
 */
public final class RimEntry
{
    private static final double EPSILON = 1e-9;

    /** The rim a track straight ahead meets first: which glyph's, and how far ahead in cells. */
    public record Hit(int loop, double depth)
    {
    }

    private RimEntry()
    {
    }

    /**
     * @param rims  each glyph's rim loop
     * @param start where the track enters, in cells
     * @param dx    the way in, one of -1, 0 or 1 across the slate
     * @param dy    the way in, one of -1, 0 or 1 down the slate, with {@code dx} at right angles
     * @param jog   how far short of the rim it steps across, in cells
     * @param half  half the width of the track's channel, in cells: a rim within it blocks the way
     * @return the points after {@code start}, ending on a rim, or none if no rim faces it
     */
    public static List<PieceOutline.Point> towards(List<List<PieceOutline.Point>> rims, PieceOutline.Point start, double dx, double dy, double jog, double half)
    {
        double bestDepth = Double.MAX_VALUE;
        double bestGap = Double.MAX_VALUE;
        double bestLateral = 0;
        boolean straight = false;
        double startDepth = start.x() * dx + start.y() * dy;
        double startLateral = start.x() * -dy + start.y() * dx;
        for (var loop : rims)
            for (int i = 0; i < loop.size(); i++)
            {
                var a = loop.get(i);
                var b = loop.get((i + 1) % loop.size());
                // Only sides square to the way in, ahead of the start
                double depthA = a.x() * dx + a.y() * dy;
                double depthB = b.x() * dx + b.y() * dy;
                if (Math.abs(depthA - depthB) > EPSILON)
                    continue;
                double depth = depthA - startDepth;
                if (depth < -EPSILON)
                    continue;
                double lateralA = a.x() * -dy + a.y() * dx;
                double lateralB = b.x() * -dy + b.y() * dx;
                double low = Math.min(lateralA, lateralB);
                double high = Math.max(lateralA, lateralB);
                double gap = startLateral < low ? low - startLateral : startLateral > high ? startLateral - high : 0;
                if (gap <= half + EPSILON)
                {
                    if (!straight || depth < bestDepth)
                    {
                        straight = true;
                        bestDepth = depth;
                        bestLateral = Math.clamp(startLateral, low, high);
                    }
                }
                else if (!straight && (gap < bestGap - EPSILON || Math.abs(gap - bestGap) <= EPSILON && depth < bestDepth))
                {
                    bestGap = gap;
                    bestDepth = depth;
                    bestLateral = startLateral < low ? low : high;
                }
            }
        var points = new ArrayList<PieceOutline.Point>();
        if (bestDepth == Double.MAX_VALUE)
            return points;
        if (straight && Math.abs(bestLateral - startLateral) <= EPSILON)
        {
            points.add(point(startDepth + bestDepth, startLateral, dx, dy));
            return points;
        }
        double shortOf = Math.max(0, bestDepth - jog);
        points.add(point(startDepth + shortOf, startLateral, dx, dy));
        points.add(point(startDepth + shortOf, bestLateral, dx, dy));
        points.add(point(startDepth + bestDepth, bestLateral, dx, dy));
        return points;
    }

    /**
     * The first rim a line straight ahead from {@code start} meets, or null if it passes them all.
     */
    public static @Nullable Hit first(List<List<PieceOutline.Point>> rims, PieceOutline.Point start, double dx, double dy)
    {
        double startDepth = start.x() * dx + start.y() * dy;
        double startLateral = start.x() * -dy + start.y() * dx;
        Hit best = null;
        for (int l = 0; l < rims.size(); l++)
        {
            var loop = rims.get(l);
            for (int i = 0; i < loop.size(); i++)
            {
                var a = loop.get(i);
                var b = loop.get((i + 1) % loop.size());
                double depthA = a.x() * dx + a.y() * dy;
                if (Math.abs(depthA - (b.x() * dx + b.y() * dy)) > EPSILON)
                    continue;
                double depth = depthA - startDepth;
                double lateralA = a.x() * -dy + a.y() * dx;
                double lateralB = b.x() * -dy + b.y() * dx;
                if (depth < -EPSILON || startLateral < Math.min(lateralA, lateralB) - EPSILON || startLateral > Math.max(lateralA, lateralB) + EPSILON)
                    continue;
                if (best == null || depth < best.depth())
                    best = new Hit(l, depth);
            }
        }
        return best;
    }

    /** Back from depth along the way in and lateral to its left, into cells. */
    private static PieceOutline.Point point(double depth, double lateral, double dx, double dy)
    {
        return new PieceOutline.Point(depth * dx - lateral * dy, depth * dy + lateral * dx);
    }
}
