package net.voxelindustry.voidheart.common.content.rune.complex;

import net.voxelindustry.voidheart.common.content.apparatus.ComponentShape.Cell;
import net.voxelindustry.voidheart.common.content.rune.Rune;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The rim round a glyph's piece as one closed loop, for a glint to travel along and lines to start from: the outline of its cells, drawn {@code inset} cells in
 * from their edge so it runs along the middle of the rim's pixels.
 */
public final class PieceOutline
{
    /** A corner of the loop, in cells from the slate's top left. */
    public record Point(double x, double y)
    {
        public double distance(Point other)
        {
            return Math.hypot(x - other.x, y - other.y);
        }
    }

    /** The rim is half a pixel of a cell's sixteen, and its loop runs along its middle. */
    public static final double RIM_INSET = 0.25 / 16;

    private PieceOutline()
    {
    }

    /**
     * @return the loop's corners in order, the last joining back to the first
     */
    public static List<Point> loop(Set<Cell> cells, double inset)
    {
        // Every edge of a cell with no cell across it, walked so the piece lies on its right in a y-down grid
        var next = new HashMap<Cell, List<Cell>>();
        for (var cell : cells)
        {
            int x = cell.x();
            int y = cell.y();
            if (!cells.contains(new Cell(x, y - 1)))
                link(next, new Cell(x, y), new Cell(x + 1, y));
            if (!cells.contains(new Cell(x + 1, y)))
                link(next, new Cell(x + 1, y), new Cell(x + 1, y + 1));
            if (!cells.contains(new Cell(x, y + 1)))
                link(next, new Cell(x + 1, y + 1), new Cell(x, y + 1));
            if (!cells.contains(new Cell(x - 1, y)))
                link(next, new Cell(x, y + 1), new Cell(x, y));
        }
        if (next.isEmpty())
            return List.of();

        var start = next.keySet().stream().min((a, b) -> a.y() != b.y() ? Integer.compare(a.y(), b.y()) : Integer.compare(a.x(), b.x())).orElseThrow();
        var corners = new ArrayList<Cell>();
        var used = new HashSet<String>();
        var at = start;
        Cell previous = null;
        do
        {
            var options = next.get(at);
            Cell chosen = null;
            for (var option : options)
                if (!used.contains(at + ">" + option) && (chosen == null || previous != null && turnsRight(previous, at, option)))
                    chosen = option;
            if (chosen == null)
                break;
            used.add(at + ">" + chosen);
            if (previous == null || !straight(previous, at, chosen))
                corners.add(at);
            previous = at;
            at = chosen;
        }
        while (!at.equals(start) || used.size() < count(next));
        if (corners.size() > 1 && straight(corners.getLast(), start, corners.get(1)))
            corners.removeFirst();

        var loop = new ArrayList<Point>();
        for (int i = 0; i < corners.size(); i++)
        {
            var before = corners.get((i + corners.size() - 1) % corners.size());
            var corner = corners.get(i);
            var after = corners.get((i + 1) % corners.size());
            // The piece lies on the right of each edge, so the inward normal of an edge (dx, dy) is (-dy, dx)
            double inX = -Integer.signum(corner.y() - before.y()) - Integer.signum(after.y() - corner.y());
            double inY = Integer.signum(corner.x() - before.x()) + Integer.signum(after.x() - corner.x());
            loop.add(new Point(corner.x() + inX * inset, corner.y() + inY * inset));
        }
        return loop;
    }

    /** The rim of each glyph of a rune, in the order of its placements. */
    public static List<List<Point>> rims(Rune rune)
    {
        var rims = new ArrayList<List<Point>>();
        for (var placement : rune.placements())
            rims.add(loop(placement.cells(), RIM_INSET));
        return rims;
    }

    /** The loop's length, back round to its start. */
    public static double length(List<Point> loop)
    {
        double length = 0;
        for (int i = 0; i < loop.size(); i++)
            length += loop.get(i).distance(loop.get((i + 1) % loop.size()));
        return length;
    }

    /** The point a distance round the loop from its first corner. */
    public static Point along(List<Point> loop, double distance)
    {
        double total = length(loop);
        double left = ((distance % total) + total) % total;
        for (int i = 0; i < loop.size(); i++)
        {
            var a = loop.get(i);
            var b = loop.get((i + 1) % loop.size());
            double edge = a.distance(b);
            if (left <= edge)
                return new Point(a.x() + (b.x() - a.x()) * left / edge, a.y() + (b.y() - a.y()) * left / edge);
            left -= edge;
        }
        return loop.getFirst();
    }

    /** The point of the loop nearest to another. */
    public static Point nearest(List<Point> loop, Point to)
    {
        Point best = loop.getFirst();
        for (int i = 0; i < loop.size(); i++)
        {
            var a = loop.get(i);
            var b = loop.get((i + 1) % loop.size());
            double dx = b.x() - a.x();
            double dy = b.y() - a.y();
            double t = Math.clamp(((to.x() - a.x()) * dx + (to.y() - a.y()) * dy) / (dx * dx + dy * dy), 0, 1);
            var point = new Point(a.x() + dx * t, a.y() + dy * t);
            if (point.distance(to) < best.distance(to))
                best = point;
        }
        return best;
    }

    private static void link(HashMap<Cell, List<Cell>> next, Cell from, Cell to)
    {
        next.computeIfAbsent(from, key -> new ArrayList<>()).add(to);
    }

    private static int count(HashMap<Cell, List<Cell>> next)
    {
        return next.values().stream().mapToInt(List::size).sum();
    }

    private static boolean straight(Cell a, Cell b, Cell c)
    {
        return (b.x() - a.x()) * (c.y() - b.y()) - (b.y() - a.y()) * (c.x() - b.x()) == 0;
    }

    /** In a y-down grid, a positive cross product turns clockwise, to the right. */
    private static boolean turnsRight(Cell a, Cell b, Cell c)
    {
        return (b.x() - a.x()) * (c.y() - b.y()) - (b.y() - a.y()) * (c.x() - b.x()) > 0;
    }
}
