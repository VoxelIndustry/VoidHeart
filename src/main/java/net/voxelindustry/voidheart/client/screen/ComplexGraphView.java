package net.voxelindustry.voidheart.client.screen;

import net.voxelindustry.voidheart.common.content.rune.complex.ComplexDesign;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * Where the Graving Table's graph view draws a Graven Tablet's nodes, apart from the screen: in rows by how far down the flow each sits, the runes nothing
 * points at on top and each row below the runes they wake, so edges mostly run downward. Where edges loop back, a node sits one row below the first node that
 * reaches it. Pure, so it is unit tested.
 */
public final class ComplexGraphView
{
    public record Point(int x, int y)
    {
    }

    private ComplexGraphView()
    {
    }

    /**
     * The row each node sits in, from 0 at the top.
     */
    public static int[] rows(ComplexDesign design)
    {
        int count = design.size();
        var rows = new int[count];
        Arrays.fill(rows, -1);
        var queue = new ArrayDeque<Integer>();
        for (int node = 0; node < count; node++)
            if (design.upstream(node).isEmpty())
            {
                rows[node] = 0;
                queue.add(node);
            }
        if (queue.isEmpty() && count > 0)
        {
            rows[0] = 0;
            queue.add(0);
        }
        while (!queue.isEmpty())
        {
            int node = queue.poll();
            for (int next : design.downstream(node))
                if (rows[next] < 0)
                {
                    rows[next] = rows[node] + 1;
                    queue.add(next);
                }
        }
        // Nodes only edges into a loop reach, or none at all, go below what is placed
        int bottom = Arrays.stream(rows).max().orElse(-1);
        for (int node = 0; node < count; node++)
            if (rows[node] < 0)
                rows[node] = ++bottom;
        return rows;
    }

    /**
     * The middle of each node in a box of this size, its rows spread evenly down it and each row's nodes evenly across, in node order.
     */
    public static List<Point> positions(ComplexDesign design, int width, int height)
    {
        return positions(design, width, height, Integer.MAX_VALUE, Integer.MAX_VALUE);
    }

    /**
     * The middle of each node in a box holding at most {@code perLine} nodes across and {@code maxLines} lines down. Each row starts a new line, wrapping
     * when it holds more than a line does; when that takes more lines than the box has, the rows instead follow on from each other, line after line, in
     * row order.
     */
    public static List<Point> positions(ComplexDesign design, int width, int height, int perLine, int maxLines)
    {
        var rows = rows(design);
        int across = Math.max(1, perLine);
        var order = new ArrayList<Integer>();
        for (int node = 0; node < rows.length; node++)
            order.add(node);
        order.sort(Comparator.comparingInt(node -> rows[node]));

        var lines = new ArrayList<List<Integer>>();
        for (int node : order)
        {
            var last = lines.isEmpty() ? null : lines.getLast();
            if (last == null || last.size() >= across || rows[last.getFirst()] != rows[node])
                lines.add(new ArrayList<>());
            lines.getLast().add(node);
        }
        if (lines.size() > Math.max(1, maxLines))
        {
            lines.clear();
            for (int node : order)
            {
                if (lines.isEmpty() || lines.getLast().size() >= across)
                    lines.add(new ArrayList<>());
                lines.getLast().add(node);
            }
        }

        var points = new Point[rows.length];
        for (int line = 0; line < lines.size(); line++)
        {
            var nodes = lines.get(line);
            for (int at = 0; at < nodes.size(); at++)
                points[nodes.get(at)] = new Point((int) Math.round(width * (at + 0.5) / nodes.size()), (int) Math.round(height * (line + 0.5) / lines.size()));
        }
        return List.of(points);
    }
}
