package net.voxelindustry.voidheart.common.content.conquest.war;

import net.voxelindustry.voidheart.common.content.conquest.world.People;
import net.voxelindustry.voidheart.common.content.conquest.world.Strength;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;

import java.util.ArrayList;

/**
 * What the world does about it: it raises hosts from its sites, feeds its garrisons, stands its hosts in the army's way, then turns them on the chain and
 * in the end on the landing.
 */
final class Resistance
{
    private static final double SURE_ENOUGH = 0.9;
    private static final double MISJUDGED   = 0.5;
    private static final double VEILED      = 100;

    private final War       war;
    private final WorldPlan plan;

    Resistance(War war)
    {
        this.war = war;
        this.plan = war.plan;
    }

    void act()
    {
        for (var front : war.fronts)
            front.razedFor = Math.max(0, front.razedFor - WarBalance.ORDERS_EVERY);
        muster();
        feed();
        callChampion();
        if (war.alarm.atLeast(Alarm.ROUSED))
            for (var host : war.world)
                if (!host.posted && !host.marching() && !war.fighting(host.at))
                    send(host);
        launch();
    }

    private void muster()
    {
        int hosts = 0;
        for (var squad : war.world)
            if (!squad.posted)
                hosts++;
        for (var front : war.fronts)
        {
            if (!front.raisesHosts() || war.fighting(front.land.index()))
                continue;
            front.levy = Math.min(1.5, front.levy + WarBalance.ORDERS_EVERY * war.alarm.musterPace * war.wrath() / WarBalance.musterTime(front.land.site()));
            if (front.levy < 1 || hosts >= WarBalance.MOST_HOSTS * war.wrath())
                continue;
            front.levy--;
            hosts++;
            war.raise(Defenders.host(plan.spec(), war.random(front.land.index())), front.land.index(), false);
        }
    }

    private void feed()
    {
        if (plan.spec().people() == People.MACHINES)
            return;
        double pace = plan.spec().people() == People.WILDS ? 3 : 1;
        for (var front : war.fronts)
        {
            int index = front.land.index();
            if (front.held || front.harried || front.under(Aid.FIERY) || front.under(Aid.SUFFERING) || war.fighting(index) || !war.standing(war.army, index).isEmpty() || !fed(index))
                continue;
            Squad garrison = null;
            for (var squad : war.world)
                if (squad.posted && squad.at == index)
                    garrison = squad;
            if (garrison == null)
            {
                garrison = war.raise(Defenders.garrison(plan.spec(), front.land.site(), war.random(index)), index, true);
                for (var rank : garrison.ranks)
                    rank.pool = rank.troop.health();
            }
            int mustered = garrison.mustered();
            for (var rank : garrison.ranks)
            {
                double grown = WarBalance.GARRISON_GROWS * pace * WarBalance.ORDERS_EVERY * rank.mustered / mustered * rank.troop.health();
                rank.pool = Math.min(rank.mustered * rank.troop.health(), rank.pool + grown);
            }
        }
    }

    private boolean fed(int territory)
    {
        for (var front : war.fronts)
            if (front.raisesHosts() && plan.steps(territory, front.land.index()) <= WarBalance.GARRISON_FED_FROM)
                return true;
        return false;
    }

    private void callChampion()
    {
        if (war.championRose || war.heldShare() < WarBalance.CHAMPION_AT)
            return;
        war.championRose = true;
        var capital = war.front(plan.capital());
        var from = capital.held ? war.paths.nearestMuster(plan.capital()) : capital;
        if (from != null)
            sendOut(from.land.index());
    }

    void sendOut(int from)
    {
        war.championRose = true;
        war.raise(Defenders.champion(plan.spec()), from, false).champion = true;
        war.tell(Report.Kind.CHAMPION_ROSE, from, null, null);
    }

    private void send(Squad host)
    {
        var champion = war.champion();
        if (host == champion)
        {
            int next = straightAhead(host);
            if (next != host.aim)
                host.waited = 0;
            host.aim = next;
        }
        else if (champion != null)
        {
            // Everybody still on their feet rides with it
            if (host.aim != champion.aim)
                host.waited = 0;
            host.aim = champion.aim;
        }
        boolean onLanding = war.alarm == Alarm.DESPERATE || champion != null || war.alarm == Alarm.UNITED && host.id % 2 == 0;
        if (onLanding || war.alarm.atLeast(Alarm.MUSTERED))
            counterattack(host, onLanding);
        else
            stiffen(host);
    }

    /** The first land the army holds on the shortest way from a host to the landing, whatever else might be easier to take. */
    private int straightAhead(Squad host)
    {
        int at = host.at;
        while (at != plan.landing())
        {
            int best = Squad.NOWHERE;
            for (int near : plan.territory(at).neighbours())
                if (plan.steps(near, plan.landing()) < plan.steps(at, plan.landing()) && (best == Squad.NOWHERE || worseGoing(best) > worseGoing(near)))
                    best = near;
            at = best;
            if (war.front(at).held)
                return war.front(at).under(Aid.VOID) ? Squad.NOWHERE : at;
        }
        return Squad.NOWHERE;
    }

    private double worseGoing(int territory)
    {
        return plan.territory(territory).ground().slowness + (war.front(territory).under(Aid.VOID) ? VEILED : 0);
    }

    /** Stands a host in the land the army is most likely to come for next. */
    private void stiffen(Squad host)
    {
        int best = host.at;
        double least = Double.POSITIVE_INFINITY;
        for (var front : war.fronts)
        {
            int index = front.land.index();
            if (front.held || !besideHeld(front))
                continue;
            double cost = plan.steps(host.at, index) + 2 * hostsBound(index, host) - front.land.site().thirst + (war.fighting(index) ? -3 : 0);
            if (cost < least)
            {
                least = cost;
                best = index;
            }
        }
        host.aim = Squad.NOWHERE;
        host.dest = best;
    }

    private boolean besideHeld(Front front)
    {
        for (int near : front.land.neighbours())
            if (war.front(near).held)
                return true;
        return false;
    }

    private int hostsBound(int territory, Squad but)
    {
        int bound = 0;
        for (var host : war.world)
            if (host != but && !host.posted && host.dest == territory)
                bound++;
        return bound;
    }

    private void counterattack(Squad host, boolean onLanding)
    {
        if (host.aim == Squad.NOWHERE || !war.front(host.aim).held || !assailable(war.front(host.aim)))
        {
            host.waited = 0;
            host.aim = mark(host, onLanding);
        }
        if (host.aim == Squad.NOWHERE)
        {
            stiffen(host);
            return;
        }
        if (inReach(host, host.aim))
        {
            host.dest = host.at;
            return;
        }
        int best = host.at;
        for (int near : plan.territory(host.aim).neighbours())
            if (!war.front(near).held && (best == host.at || plan.steps(host.at, near) < plan.steps(host.at, best)))
                best = near;
        host.dest = best;
    }

    private boolean inReach(Squad host, int target)
    {
        return plan.steps(host.at, target) <= (war.deepRoads() ? WarBalance.DEEP_ROADS_REACH : 1);
    }

    private boolean assailable(Front front)
    {
        if (front.under(Aid.VOID))
            return false;
        for (int near : front.land.neighbours())
            if (!war.front(near).held)
                return true;
        return war.deepRoads();
    }

    private int mark(Squad host, boolean onLanding)
    {
        int best = Squad.NOWHERE;
        double least = Double.POSITIVE_INFINITY;
        for (var front : war.fronts)
        {
            int index = front.land.index();
            if (!front.held || !assailable(front))
                continue;
            double guard = believed(host, front) / Math.max(1, host.strength());
            double cost = onLanding
                    ? 2 * plan.steps(index, plan.landing()) + 0.4 * plan.steps(host.at, index) + 0.7 * guard
                    : 0.8 * plan.steps(host.at, index) + 2 * guard - 0.6 * Math.min(8, front.behind);
            if (cost < least)
            {
                least = cost;
                best = index;
            }
        }
        return best;
    }

    /** How strong it takes the army to be there. Only good scouts are ever right. */
    private double believed(Squad host, Front front)
    {
        double guard = War.strength(war.standing(war.army, front.land.index())) * (1 + WarBalance.WORKS * front.works);
        if (plan.spec().has(Strength.GOOD_SCOUTS))
            return guard;
        return guard * (1 + MISJUDGED * (2 * war.random(host.id * 31 + front.land.index()).nextDouble() - 1));
    }

    private void launch()
    {
        for (var front : war.fronts)
        {
            int index = front.land.index();
            if (!front.held)
                continue;
            var ready = new ArrayList<Squad>();
            boolean waitedOut = false;
            for (var host : war.world)
            {
                if (host.posted || host.aim != index || host.marching() || war.fighting(host.at) || !inReach(host, index))
                    continue;
                ready.add(host);
                host.waited += WarBalance.ORDERS_EVERY;
                waitedOut |= host.waited > WarBalance.MOST_WAIT;
            }
            if (ready.isEmpty())
                continue;
            double guard = believed(ready.getFirst(), front);
            boolean led = ready.stream().anyMatch(host -> host.champion && (ready.size() >= WarBalance.RIDES_WITH || host.waited > WarBalance.RIDES_AFTER));
            boolean goes = led || War.strength(ready) >= guard * SURE_ENOUGH || waitedOut && war.alarm.atLeast(Alarm.UNITED);
            for (var host : ready)
            {
                if (goes)
                    host.dest = index;
                else if (host.waited > WarBalance.MOST_WAIT)
                    host.aim = Squad.NOWHERE;
            }
        }
    }
}
