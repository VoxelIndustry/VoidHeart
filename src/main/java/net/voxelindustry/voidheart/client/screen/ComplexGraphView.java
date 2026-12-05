package net.voxelindustry.voidheart.client.screen;

import net.voxelindustry.voidheart.common.content.rune.complex.ComplexDesign;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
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
        var rows = rows(design);
        int rowCount = Arrays.stream(rows).max().orElse(-1) + 1;
        var points = new ArrayList<Point>();
        for (int node = 0; node < rows.length; node++)
        {
            int row = rows[node];
            int inRow = 0;
            int before = 0;
            for (int other = 0; other < rows.length; other++)
                if (rows[other] == row)
                {
                    if (other < node)
                        before++;
                    inRow++;
                }
            int x = (int) Math.round(width * (before + 0.5) / inRow);
            int y = (int) Math.round(height * (row + 0.5) / rowCount);
            points.add(new Point(x, y));
        }
        return points;
    }
}
