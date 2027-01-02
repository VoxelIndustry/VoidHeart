package net.voxelindustry.voidheart.client.render.conquest;

import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;

import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.PriorityQueue;

/** The way on foot between any two neighbouring territories, round slopes and water, never leaving the two. */
final class Roads
{
    private static final double CLIMB  = 1.6;
    private static final double WADE   = 3;
    private static final int    EASING = 3;

    /** Points a cell or less apart, from the middle of one territory to the middle of the other. */
    record Road(float[] x, float[] z, float[] reached)
    {
        float length()
        {
            return reached[reached.length - 1];
        }

        /** Where somebody who walked that far is, neither before its start nor past its end. */
        float[] at(float walked)
        {
            if (walked <= 0)
                return new float[] { x[0], z[0] };
            int last = x.length - 1;
            if (walked >= length())
                return new float[] { x[last], z[last] };
            int next = 1;
            while (reached[next] < walked)
                next++;
            float share = (walked - reached[next - 1]) / Math.max(1E-4F, reached[next] - reached[next - 1]);
            return new float[] { x[next - 1] + (x[next] - x[next - 1]) * share, z[next - 1] + (z[next] - z[next - 1]) * share };
        }

        Road reversed()
        {
            int last = x.length - 1;
            var backX = new float[x.length];
            var backZ = new float[x.length];
            for (int point = 0; point <= last; point++)
            {
                backX[point] = x[last - point];
                backZ[point] = z[last - point];
            }
            return of(backX, backZ);
        }

        private static Road of(float[] x, float[] z)
        {
            var reached = new float[x.length];
            for (int point = 1; point < x.length; point++)
                reached[point] = reached[point - 1] + (float) Math.hypot(x[point] - x[point - 1], z[point] - z[point - 1]);
            return new Road(x, z, reached);
        }
    }

    private record Step(double cost, int cell)
    {
    }

    private final WorldPlan          plan;
    private final int[]              tops;
    private final boolean[]          water;
    private final Map<Integer, Road> laid = new HashMap<>();

    Roads(WorldPlan plan, int[] tops, boolean[] water)
    {
        this.plan = plan;
        this.tops = tops;
        this.water = water;
        for (var territory : plan.territories())
        {
            for (int near : territory.neighbours())
            {
                if (near < territory.index())
                    continue;
                var road = eased(walk(territory.index(), near));
                laid.put(key(territory.index(), near), road);
                laid.put(key(near, territory.index()), road.reversed());
            }
        }
    }

    Road between(int from, int to)
    {
        return laid.get(key(from, to));
    }

    private int key(int from, int to)
    {
        return from * plan.size() + to;
    }

    private int[] walk(int from, int to)
    {
        int span = plan.span();
        var start = plan.territory(from);
        var end = plan.territory(to);
        int goal = end.z() * span + end.x();
        var cost = new double[span * span];
        var before = new int[span * span];
        Arrays.fill(cost, Double.MAX_VALUE);
        var open = new PriorityQueue<>(Comparator.comparingDouble(Step::cost).thenComparingInt(Step::cell));
        int first = start.z() * span + start.x();
        cost[first] = 0;
        before[first] = -1;
        open.add(new Step(0, first));
        while (!open.isEmpty())
        {
            var step = open.poll();
            if (step.cell == goal)
                break;
            if (step.cost > cost[step.cell])
                continue;
            int x = step.cell % span;
            int z = step.cell / span;
            for (int aside = -1; aside <= 1; aside++)
            {
                for (int along = -1; along <= 1; along++)
                {
                    int owner = plan.owner(x + aside, z + along);
                    if (aside == 0 && along == 0 || owner != from && owner != to || cuts(x, z, aside, along))
                        continue;
                    int next = (z + along) * span + x + aside;
                    double toll = Math.hypot(aside, along) + CLIMB * Math.abs(tops[next] - tops[step.cell]) + (water[next] ? WADE : 0);
                    if (step.cost + toll >= cost[next])
                        continue;
                    cost[next] = step.cost + toll;
                    before[next] = step.cell;
                    open.add(new Step(cost[next], next));
                }
            }
        }
        int length = 0;
        for (int cell = goal; cell >= 0; cell = before[cell])
            length++;
        var cells = new int[length];
        for (int cell = goal; cell >= 0; cell = before[cell])
            cells[--length] = cell;
        return cells;
    }

    private boolean cuts(int x, int z, int aside, int along)
    {
        return aside != 0 && along != 0 && (plan.owner(x + aside, z) == WorldPlan.OUTSIDE || plan.owner(x, z + along) == WorldPlan.OUTSIDE);
    }

    private Road eased(int[] cells)
    {
        int span = plan.span();
        var x = new float[cells.length];
        var z = new float[cells.length];
        for (int point = 0; point < cells.length; point++)
        {
            int reach = Math.min(inland(cells[point]) ? EASING : 0, Math.min(point, cells.length - 1 - point));
            for (int near = point - reach; near <= point + reach; near++)
            {
                x[point] += cells[near] % span + 0.5F;
                z[point] += cells[near] / span + 0.5F;
            }
            x[point] /= 2 * reach + 1;
            z[point] /= 2 * reach + 1;
        }
        return Road.of(x, z);
    }

    /** Whether a way eased off that cell would still be on land. */
    private boolean inland(int cell)
    {
        for (int aside = -EASING + 1; aside < EASING; aside++)
            for (int along = -EASING + 1; along < EASING; along++)
                if (plan.owner(cell % plan.span() + aside, cell / plan.span() + along) == WorldPlan.OUTSIDE)
                    return false;
        return true;
    }
}
