package net.voxelindustry.voidheart.common.content.conquest.war;

import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;

import java.util.function.IntPredicate;

/** The held land that reaches back to the landing over borders of its own. */
final class Chain
{
    private Chain()
    {
    }

    static void trace(WorldPlan plan, Front[] fronts)
    {
        var joined = joined(plan, territory -> fronts[territory].held);
        int whole = count(joined);
        for (int territory = 0; territory < fronts.length; territory++)
        {
            int gone = territory;
            fronts[territory].joined = joined[territory];
            fronts[territory].behind = joined[territory] ? whole - 1 - count(joined(plan, other -> other != gone && fronts[other].held)) : 0;
        }
    }

    static boolean[] joined(WorldPlan plan, IntPredicate held)
    {
        var joined = new boolean[plan.size()];
        if (!held.test(plan.landing()))
            return joined;
        var open = new int[plan.size()];
        int last = 0;
        open[last++] = plan.landing();
        joined[plan.landing()] = true;
        for (int first = 0; first < last; first++)
        {
            for (int near : plan.territory(open[first]).neighbours())
            {
                if (joined[near] || !held.test(near))
                    continue;
                joined[near] = true;
                open[last++] = near;
            }
        }
        return joined;
    }

    private static int count(boolean[] joined)
    {
        int count = 0;
        for (boolean one : joined)
            if (one)
                count++;
        return count;
    }
}
