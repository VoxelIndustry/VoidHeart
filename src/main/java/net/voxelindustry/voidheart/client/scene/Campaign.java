package net.voxelindustry.voidheart.client.scene;

import net.voxelindustry.voidheart.client.scene.ConquestCue.Cast;
import net.voxelindustry.voidheart.client.scene.ConquestCue.Host;
import net.voxelindustry.voidheart.client.scene.ConquestCue.March;
import net.voxelindustry.voidheart.client.scene.ConquestCue.Steeps;
import net.voxelindustry.voidheart.client.scene.ConquestCue.War;
import net.voxelindustry.voidheart.client.scene.Scene.Change;
import net.voxelindustry.voidheart.client.scene.Scene.Moment;
import net.voxelindustry.voidheart.common.content.conquest.war.WarSight.Bodies;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

/** Writes out a scene's war over a world, by the way from its landing to its capital. */
final class Campaign
{
    private static final int MARCHES = 22;

    private final WorldPlan    plan;
    private final int[]        way;
    private final List<Steeps> steeps = new ArrayList<>();
    private final List<Host>   hosts  = new ArrayList<>();
    private final Set<Integer> drinks = new HashSet<>();

    Campaign(WorldSpec world)
    {
        plan = WorldPlan.of(world);
        int steps = plan.steps(plan.landing(), plan.capital());
        way = new int[steps + 1];
        way[0] = plan.landing();
        for (int step = 1; step <= steps; step++)
            for (int near : plan.territory(way[step - 1]).neighbours())
                if (plan.steps(near, plan.capital()) == steps - step)
                    way[step] = near;
    }

    WorldPlan plan()
    {
        return plan;
    }

    /** From the landing to the capital, each beside the one before. */
    int[] way()
    {
        return way;
    }

    /** Has the first territories of the way taken and steeped before the scene starts. */
    void holds(Moment before, int count)
    {
        for (int step = 0; step < count; step++)
        {
            steep(way[step], before, before);
            stand(before, way[step], 0);
        }
    }

    void steep(int territory, Moment from, Moment to)
    {
        if (drinks.add(territory))
            steeps.add(new Steeps(territory, from, to));
    }

    /** A squad of the army's that stands where it is. */
    void stand(Moment from, int territory, int count)
    {
        march(from, territory, count, List.of());
    }

    void march(Moment comes, int territory, int count, List<March> marches)
    {
        hosts.add(new Host(true, List.of(new Bodies("flesh", 2, count)), comes, territory, marches, Moment.NEVER, Moment.NEVER));
    }

    void defend(int territory, String kind, int count)
    {
        defend(territory, kind, count, Moment.NEVER, Moment.NEVER);
    }

    void defend(int territory, String kind, int count, Moment struck, Moment falls)
    {
        hosts.add(new Host(false, List.of(new Bodies(kind, 1, count)), new Moment(0, -1000), territory, List.of(), struck, falls));
    }

    /** A territory beside both, or beside the first where none is beside both, and never one of the way's. */
    int beside(int one, int other)
    {
        int found = -1;
        for (int near : plan.territory(one).neighbours())
        {
            if (Arrays.stream(way).anyMatch(on -> on == near))
                continue;
            if (plan.territory(other).neighbours().contains(near))
                return near;
            found = near;
        }
        return found < 0 ? one : found;
    }

    /** Has squads stand on all that is left, the nearest to the landing first, each taken and steeped in its turn between two ticks of a step. */
    void takeTheRest(Scene.Builder scene, int from, int until)
    {
        var left = IntStream.range(0, plan.size()).filter(territory -> !drinks.contains(territory)).boxed()
                .sorted(Comparator.comparingInt(territory -> plan.steps(plan.landing(), territory))).toList();
        for (int turn = 0; turn < left.size(); turn++)
        {
            int territory = left.get(turn), at = from + (until - from) * turn / (left.size() + 2), nearer = nearer(territory);
            march(scene.at(at - MARCHES), nearer, 7, List.of(new March(scene.at(at), scene.at(at + MARCHES), territory)));
            defend(territory, "levy", 5, scene.at(at + MARCHES / 2), scene.at(at + MARCHES + 4));
            steep(territory, scene.at(at + MARCHES + 4), scene.at(at + MARCHES + 30));
        }
    }

    private int nearer(int territory)
    {
        int steps = plan.steps(plan.landing(), territory);
        for (int near : plan.territory(territory).neighbours())
            if (plan.steps(plan.landing(), near) < steps)
                return near;
        return territory;
    }

    War war(Moment begins, List<Cast> rites, List<Change> pulled)
    {
        return new War(begins, plan, steeps, hosts, rites, pulled);
    }
}
