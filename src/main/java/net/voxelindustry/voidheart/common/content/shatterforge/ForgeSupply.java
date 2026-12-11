package net.voxelindustry.voidheart.common.content.shatterforge;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.List;

/**
 * Splits what a Shatter Forge's tracks still lack, once their own collectors paid, across the supplies each one can reach. A track only asks what
 * its own relays reach, and a supply two tracks share is split so both are paid whenever any split pays them, not only the one the nearest-first
 * order would find.
 */
public final class ForgeSupply
{
    private ForgeSupply()
    {
    }

    /**
     * @param amount   what the track still lacks
     * @param supplies indices of the supplies it may draw on, nearest first
     */
    public record Need(int amount, List<Integer> supplies)
    {
    }

    /**
     * @param available what each supply holds of the aspect it is listed for
     * @return for each need, what it takes from each supply, or null when no split pays every need
     */
    public static int @Nullable [][] plan(List<Need> needs, int[] available)
    {
        var needCount = needs.size();
        var supplyCount = available.length;
        // Nodes: the start, each need, each supply, then the end
        var nodes = needCount + supplyCount + 2;
        var start = 0;
        var end = nodes - 1;
        var capacity = new long[nodes][nodes];
        long wanted = 0;
        for (var i = 0; i < needCount; i++)
        {
            var need = needs.get(i);
            capacity[start][1 + i] = need.amount();
            wanted += need.amount();
            for (var supply : need.supplies())
                capacity[1 + i][1 + needCount + supply] = Long.MAX_VALUE / 4;
        }
        for (var s = 0; s < supplyCount; s++)
            capacity[1 + needCount + s][end] = Math.max(0, available[s]);

        var flow = new long[nodes][nodes];
        long sent = 0;
        while (sent < wanted)
        {
            var path = augmentingPath(needs, capacity, flow, needCount, start, end);
            if (path == null)
                break;

            var push = Long.MAX_VALUE;
            for (var node = end; node != start; node = path[node])
                push = Math.min(push, capacity[path[node]][node] - flow[path[node]][node]);
            for (var node = end; node != start; node = path[node])
            {
                flow[path[node]][node] += push;
                flow[node][path[node]] -= push;
            }
            sent += push;
        }
        if (sent < wanted)
            return null;

        var taken = new int[needCount][supplyCount];
        for (var i = 0; i < needCount; i++)
        {
            for (var s = 0; s < supplyCount; s++)
                taken[i][s] = (int) Math.max(0, flow[1 + i][1 + needCount + s]);
        }
        return taken;
    }

    /**
     * Shortest path with room left, each need trying its supplies in its own order, so an uncontested need takes from its nearest supply.
     *
     * @return each node's predecessor on the path, null when none reaches the end
     */
    private static int @Nullable [] augmentingPath(List<Need> needs, long[][] capacity, long[][] flow, int needCount, int start, int end)
    {
        var nodes = capacity.length;
        var parent = new int[nodes];
        Arrays.fill(parent, -1);
        parent[start] = start;
        var queue = new ArrayDeque<Integer>();
        queue.add(start);
        while (!queue.isEmpty())
        {
            var node = queue.poll();
            for (var next : neighbours(needs, node, needCount, nodes))
            {
                if (parent[next] != -1 || capacity[node][next] - flow[node][next] <= 0)
                    continue;
                parent[next] = node;
                if (next == end)
                    return parent;
                queue.add(next);
            }
        }
        return null;
    }

    private static int[] neighbours(List<Need> needs, int node, int needCount, int nodes)
    {
        var end = nodes - 1;
        if (node == 0)
        {
            var out = new int[needCount];
            for (var i = 0; i < needCount; i++)
                out[i] = 1 + i;
            return out;
        }
        if (node <= needCount)
        {
            var supplies = needs.get(node - 1).supplies();
            var out = new int[supplies.size()];
            for (var i = 0; i < out.length; i++)
                out[i] = 1 + needCount + supplies.get(i);
            return out;
        }
        if (node < end)
        {
            // A supply leads on to the end, or back to a need already taking from it, which may give it up for another supply
            var out = new int[needCount + 1];
            out[0] = end;
            for (var i = 0; i < needCount; i++)
                out[1 + i] = 1 + i;
            return out;
        }
        return new int[0];
    }
}
