package net.voxelindustry.voidheart.common.world.underway;

import java.util.ArrayList;
import java.util.List;

/**
 * A stretch of tunnel the Armored Convoy may form in and never leaves: a trunk vault between two halls, gates or cave-ins, or a hub's gallery to its
 * atelier. It is a path of straight spans down the tunnel's middle, measured in blocks from its first end, with the tunnel's width round it.
 *
 * @param id     the same for the same stretch in every call, to key what is kept about it
 * @param feetY  the lowest block a walker's feet stand in
 * @param height how many blocks of air stand over the feet
 */
public record ConvoyHaunt(String id, List<Span> spans, int feetY, int height)
{
    /**
     * One straight piece of the path, from a start point down a unit direction. A span the path turns into or out of reaches past its end by its half
     * width, so the corner square of a bend belongs to the tunnel.
     */
    public record Span(double startX, double startZ, int stepX, int stepZ, double length, double halfWidth, double alongStart, boolean openStart, boolean openEnd)
    {
        double project(double x, double z)
        {
            return (x - startX) * stepX + (z - startZ) * stepZ;
        }

        double offset(double x, double z)
        {
            return Math.abs((x - startX) * stepZ - (z - startZ) * stepX);
        }

        boolean holds(double x, double z)
        {
            double t = project(x, z);
            double before = openStart ? halfWidth : 0;
            double after = openEnd ? halfWidth : 0;
            return t >= -before && t <= length + after && offset(x, z) <= halfWidth;
        }
    }

    public ConvoyHaunt
    {
        spans = List.copyOf(spans);
    }

    /** @return a haunt of straight spans joined end to end, through the given points of its middle line */
    static ConvoyHaunt through(String id, List<double[]> points, double halfWidth, int feetY, int height)
    {
        var spans = new ArrayList<Span>();
        double along = 0;
        for (int i = 1; i < points.size(); i++)
        {
            double[] from = points.get(i - 1), to = points.get(i);
            double length = Math.abs(to[0] - from[0]) + Math.abs(to[1] - from[1]);
            int stepX = (int) Math.signum(to[0] - from[0]);
            int stepZ = (int) Math.signum(to[1] - from[1]);
            spans.add(new Span(from[0], from[1], stepX, stepZ, length, halfWidth, along, i > 1, i < points.size() - 1));
            along += length;
        }
        return new ConvoyHaunt(id, spans, feetY, height);
    }

    public double length()
    {
        var last = spans.getLast();
        return last.alongStart() + last.length();
    }

    public double width()
    {
        return spans.getFirst().halfWidth() * 2;
    }

    /** @return whether a block lies inside the haunt */
    public boolean contains(int x, int y, int z)
    {
        return y >= feetY && y < feetY + height && span(x + 0.5, z + 0.5) != null;
    }

    /** @return whether a point lies inside the haunt, feet height counted from {@link #feetY} */
    public boolean holds(double x, double y, double z)
    {
        return y >= feetY && y < feetY + height && span(x, z) != null;
    }

    /** @return how far down the haunt a point lies, its nearest place on the middle line, or -1 outside it */
    public double along(double x, double z)
    {
        // Round a bend a place is held by both spans: it lies down the one whose middle line passes nearest
        double along = -1;
        double nearest = Double.MAX_VALUE;
        for (var span : spans)
        {
            if (!span.holds(x, z))
                continue;
            double t = Math.clamp(span.project(x, z), 0, span.length());
            double dx = x - (span.startX() + span.stepX() * t), dz = z - (span.startZ() + span.stepZ() * t);
            double away = dx * dx + dz * dz;
            if (away < nearest)
            {
                nearest = away;
                along = span.alongStart() + t;
            }
        }
        return along;
    }

    /**
     * @param margin how far from the walls and the closed ends the point must stay, as half a body's width
     * @return the nearest point to {x, z} that lies in the haunt at least that far from its walls and its two ends, as {x, z}
     */
    public double[] clamp(double x, double z, double margin)
    {
        double[] best = null;
        double nearest = Double.MAX_VALUE;
        for (int i = 0; i < spans.size(); i++)
        {
            var span = spans.get(i);
            double side = Math.max(0, span.halfWidth() - margin);
            double low = span.openStart() ? -side : i == 0 ? margin : 0;
            double high = span.length() + (span.openEnd() ? side : i == spans.size() - 1 ? -margin : 0);
            double t = Math.clamp(span.project(x, z), low, Math.max(low, high));
            double across = (x - span.startX()) * span.stepZ() - (z - span.startZ()) * span.stepX();
            across = Math.clamp(across, -side, side);
            double px = span.startX() + span.stepX() * t + span.stepZ() * across;
            double pz = span.startZ() + span.stepZ() * t - span.stepX() * across;
            double away = (px - x) * (px - x) + (pz - z) * (pz - z);
            if (away < nearest)
            {
                nearest = away;
                best = new double[] { px, pz };
            }
        }
        return best;
    }

    /** @return the point of the middle line that far down the haunt, as {x, z} */
    public double[] point(double along)
    {
        var span = spanAlong(along);
        double t = Math.clamp(along, 0, length()) - span.alongStart();
        return new double[] { span.startX() + span.stepX() * t, span.startZ() + span.stepZ() * t };
    }

    /** @return the direction down the haunt at that place, as a unit step {x, z} */
    public int[] heading(double along)
    {
        var span = spanAlong(along);
        return new int[] { span.stepX(), span.stepZ() };
    }

    /**
     * @return for each block of the path, whether any of the spheres given as {x, y, z, radius} covers its place on the middle line, taken at the
     * height of the sphere's centre held to the haunt's
     */
    public boolean[] covered(List<double[]> spheres)
    {
        int blocks = (int) Math.ceil(length());
        var covered = new boolean[blocks];
        for (var sphere : spheres)
        {
            double dy = sphere[1] - Math.clamp(sphere[1], feetY, feetY + height);
            for (int block = 0; block < blocks; block++)
            {
                if (covered[block])
                    continue;
                double[] point = point(block + 0.5);
                double dx = point[0] - sphere[0], dz = point[1] - sphere[2];
                covered[block] = dx * dx + dy * dy + dz * dz <= sphere[3] * sphere[3];
            }
        }
        return covered;
    }

    private Span span(double x, double z)
    {
        for (var span : spans)
        {
            if (span.holds(x, z))
                return span;
        }
        return null;
    }

    private Span spanAlong(double along)
    {
        for (var span : spans)
        {
            if (along < span.alongStart() + span.length())
                return span;
        }
        return spans.getLast();
    }
}
