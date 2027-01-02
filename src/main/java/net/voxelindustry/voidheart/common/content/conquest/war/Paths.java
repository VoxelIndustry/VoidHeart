package net.voxelindustry.voidheart.common.content.conquest.war;

import net.voxelindustry.voidheart.common.content.conquest.world.Ground;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;

/**
 * Ways across the land. Each side walks through what it holds and ends at most one border past it, but for raiders, the broken and whoever has deep roads.
 */
final class Paths
{
    private static final double THROUGH_THE_ENEMY = 3;

    private final War       war;
    private final WorldPlan plan;

    Paths(War war)
    {
        this.war = war;
        this.plan = war.plan;
    }

    /** The next territory on the way to where a squad is sent, or where it stands when there is no way. */
    int next(Squad squad)
    {
        if (squad.at == squad.dest)
            return squad.at;
        int size = plan.size();
        var cost = new double[size];
        var done = new boolean[size];
        Arrays.fill(cost, Double.POSITIVE_INFINITY);
        cost[squad.dest] = 0;
        // Searched from the far end, so that the neighbour it is reached from is the next step
        for (int settled = 0; settled < size; settled++)
        {
            int at = -1;
            for (int index = 0; index < size; index++)
                if (!done[index] && cost[index] < Double.POSITIVE_INFINITY && (at < 0 || cost[index] < cost[at]))
                    at = index;
            if (at < 0)
                break;
            done[at] = true;
            for (int near : plan.territory(at).neighbours())
            {
                if (near == squad.at || !open(squad, near))
                    continue;
                double through = cost[at] + slowness(squad, at) * (passable(squad, near) ? 1 : THROUGH_THE_ENEMY);
                cost[near] = Math.min(cost[near], through);
            }
        }
        int best = squad.at;
        double least = Double.POSITIVE_INFINITY;
        for (int near : plan.territory(squad.at).neighbours())
        {
            double whole = cost[near] + slowness(squad, near);
            if (whole < least)
            {
                least = whole;
                best = near;
            }
        }
        return best;
    }

    private boolean passable(Squad squad, int territory)
    {
        return war.front(territory).held == squad.army();
    }

    private boolean open(Squad squad, int territory)
    {
        return passable(squad, territory) || squad.broken || squad.army() && squad.doctrine.role() == Role.RAIDER || !squad.army() && war.deepRoads();
    }

    double crossing(Squad squad, int next)
    {
        double time = WarBalance.CROSSING * (slowness(squad, squad.at) + slowness(squad, next)) / 2 * WarBalance.USUAL_SPEED / speed(squad);
        if (squad.army() && war.front(squad.at).held && war.front(next).held)
            time *= WarBalance.HELD_ROADS;
        if (!squad.army() && (war.front(squad.at).harried || war.front(next).harried))
            time *= WarBalance.HARRIED_ROADS;
        if (!squad.army() && war.deepRoads())
            time *= WarBalance.DEEP_ROADS;
        return Math.max(1, time);
    }

    double speed(Squad squad)
    {
        double slowest = Double.POSITIVE_INFINITY;
        for (var rank : squad.ranks)
            if (rank.pool > 0)
                slowest = Math.min(slowest, rank.troop.speed());
        return slowest == Double.POSITIVE_INFINITY ? WarBalance.USUAL_SPEED : slowest;
    }

    private double slowness(Squad squad, int territory)
    {
        var ground = plan.territory(territory).ground();
        if (squad.every(Trait.FLIES) || ground.wet() && squad.every(Trait.SWIMS) || ground.steep() && squad.every(Trait.CLIMBS))
            return 1;
        return ground == Ground.WATER && squad.has(Trait.SINKS) ? ground.slowness * 1.5 : ground.slowness;
    }

    /** The nearest joined land nobody fights over. */
    int quietHeld(int from)
    {
        int best = plan.landing();
        for (var front : war.fronts)
        {
            int index = front.land.index();
            if (front.held && front.joined && index != from && !war.fighting(index) && plan.steps(from, index) < plan.steps(from, best))
                best = index;
        }
        return best;
    }

    @Nullable Front nearestMuster(int from)
    {
        Front best = null;
        for (var front : war.fronts)
            if (front.raisesHosts() && (best == null || plan.steps(from, front.land.index()) < plan.steps(from, best.land.index())))
                best = front;
        return best;
    }
}
