package net.voxelindustry.voidheart.common.content.conquest.war;

import net.voxelindustry.voidheart.common.content.conquest.world.Site;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;

import java.util.ArrayList;
import java.util.List;

/**
 * What each of the army's squads makes of its doctrine. Those that take land pledge themselves to a target, gather beside it and go in together once they
 * reckon themselves strong enough, which is only as good as what they have seen of it.
 */
final class Orders
{
    private static final double UNWALLED_THREAT = 1.6;
    private static final double PLEDGED_ALREADY = 1.5;
    private static final double LANDING_POST    = 1000;

    private final War       war;
    private final WorldPlan plan;
    private final double[]  usualGarrison = new double[Site.values().length];
    private boolean         landingStormed;

    Orders(War war)
    {
        this.war = war;
        this.plan = war.plan;
        var counted = new int[usualGarrison.length];
        for (var squad : war.world)
        {
            int site = plan.territory(squad.at).site().ordinal();
            usualGarrison[site] += squad.strength();
            counted[site]++;
        }
        for (int site = 0; site < counted.length; site++)
            usualGarrison[site] /= Math.max(1, counted[site]);
    }

    void give()
    {
        landingStormed = false;
        for (var host : war.world)
            landingStormed |= host.at == plan.landing() || host.bound == plan.landing();
        for (var squad : war.army)
        {
            if (squad.broken || squad.marching() || war.fighting(squad.at))
                continue;
            if (answersCall(squad))
                continue;
            if (squad.count() <= squad.mustered() * WarBalance.REMNANT)
            {
                squad.aim = Squad.NOWHERE;
                squad.dest = plan.landing();
                continue;
            }
            switch (squad.doctrine.role())
            {
                case VANGUARD, SIEGE -> pledge(squad);
                case ESCORT -> escort(squad);
                case GARRISON -> post(squad);
                case RAIDER -> raid(squad);
                case SCOUT -> scout(squad);
            }
        }
        for (var front : war.fronts)
            if (!front.held)
                assault(front);
    }

    /** What a squad believes stands in a territory. Mist hides every host in it. */
    double threat(Front front)
    {
        return front.seen ? War.strength(war.standing(war.world, front.land.index())) : usualGarrison[front.land.site().ordinal()];
    }

    private double threat(Front front, Squad squad)
    {
        return threat(front) * (front.walls > 0 && !squad.passesWalls() ? UNWALLED_THREAT : 1);
    }

    private boolean answersCall(Squad squad)
    {
        if (squad.doctrine.role() == Role.SCOUT)
            return false;
        int best = Squad.NOWHERE;
        int nearest = WarBalance.WARNED_FROM + 1;
        for (var front : war.fronts)
        {
            int index = front.land.index();
            int steps = plan.steps(squad.at, index);
            if (steps >= nearest || steps == 0 || steps > (front.watched ? WarBalance.WARNED_FROM : WarBalance.HEARD_FROM))
                continue;
            boolean warned = front.watched && front.held;
            if (!war.fighting(index) && !warned)
                continue;
            var friends = war.standing(war.army, index);
            var foes = War.strength(warned ? comingFor(index) : war.standing(war.world, index));
            if (foes == 0 || friends.stream().noneMatch(squad.doctrine::supports) && !warned || War.strength(friends) > foes * 1.2)
                continue;
            nearest = steps;
            best = index;
        }
        // The landing is everybody's to hold
        if (landingStormed && plan.steps(squad.at, plan.landing()) <= WarBalance.LANDING_CALLS_FROM)
            best = plan.landing();
        if (best == Squad.NOWHERE)
            return false;
        squad.aim = Squad.NOWHERE;
        squad.dest = best;
        return true;
    }

    private List<Squad> comingFor(int territory)
    {
        return war.world.stream().filter(host -> host.at == territory || host.bound == territory).toList();
    }

    private boolean borders(Front front)
    {
        for (int near : front.land.neighbours())
            if (war.front(near).held && war.front(near).joined)
                return true;
        return false;
    }

    private void pledge(Squad squad)
    {
        if (squad.aim != Squad.NOWHERE && (war.front(squad.aim).held || !borders(war.front(squad.aim))))
            squad.aim = Squad.NOWHERE;
        if (squad.aim == Squad.NOWHERE)
        {
            squad.waited = 0;
            squad.aim = target(squad);
        }
        gather(squad);
    }

    private int target(Squad squad)
    {
        int best = Squad.NOWHERE;
        double least = Double.POSITIVE_INFINITY;
        for (var front : war.fronts)
        {
            int index = front.land.index();
            if (front.held || index == squad.shunned || !borders(front))
                continue;
            double cost = cost(squad, front) + 0.001 * index;
            if (cost < least)
            {
                least = cost;
                best = index;
            }
        }
        squad.shunned = Squad.NOWHERE;
        return best;
    }

    private double cost(Squad squad, Front front)
    {
        double steps = plan.steps(squad.at, front.land.index()) + 0.3 * plan.steps(plan.landing(), front.land.index());
        double danger = threat(front, squad) / Math.max(1, squad.strength());
        double cost = switch (squad.doctrine.seek())
        {
            case NEAREST -> steps + 0.5 * danger;
            case WEAKEST -> 2 * danger + 0.5 * steps - front.land.site().thirst;
            case RICHEST -> 0.5 * steps + 0.5 * danger - 3 * front.land.site().thirst;
        };
        if (squad.doctrine.role() == Role.SIEGE)
            cost -= front.walls > 0 ? 6 : 0;
        double pledged = pledged(front.land.index(), squad);
        if (pledged > 0 && pledged < threat(front))
            cost -= PLEDGED_ALREADY;
        return cost;
    }

    private double pledged(int target, Squad but)
    {
        double pledged = 0;
        for (var squad : war.army)
            if (squad != but && squad.aim == target && !squad.broken)
                pledged += squad.strength();
        return pledged;
    }

    private void gather(Squad squad)
    {
        if (squad.aim == Squad.NOWHERE)
        {
            squad.dest = nearestBorder(squad);
            return;
        }
        if (plan.steps(squad.at, squad.aim) == 1 && war.front(squad.at).held)
        {
            squad.dest = squad.at;
            return;
        }
        int best = squad.at;
        double least = Double.POSITIVE_INFINITY;
        for (int near : plan.territory(squad.aim).neighbours())
        {
            var front = war.front(near);
            double cost = plan.steps(squad.at, near) + (war.fighting(near) ? 0.5 : 0);
            if (front.held && front.joined && cost < least)
            {
                least = cost;
                best = near;
            }
        }
        squad.dest = best;
    }

    private int nearestBorder(Squad squad)
    {
        int best = squad.at;
        double least = Double.POSITIVE_INFINITY;
        for (var front : war.fronts)
        {
            int index = front.land.index();
            if (front.held && front.joined && exposed(front) && plan.steps(squad.at, index) < least)
            {
                least = plan.steps(squad.at, index);
                best = index;
            }
        }
        return best;
    }

    private boolean exposed(Front front)
    {
        for (int near : front.land.neighbours())
            if (!war.front(near).held)
                return true;
        return false;
    }

    private void assault(Front target)
    {
        int index = target.land.index();
        List<Squad> ready = new ArrayList<>();
        double strength = 0;
        double daring = 0;
        boolean waitedOut = false;
        for (var squad : war.army)
        {
            if (squad.aim != index || squad.broken || squad.marching() || war.fighting(squad.at) || plan.steps(squad.at, index) != 1 || !war.front(squad.at).held)
                continue;
            ready.add(squad);
            strength += squad.strength() / (threat(target) > 0 ? threat(target, squad) / threat(target) : 1);
            daring = Math.max(daring, squad.doctrine.losses().daring);
            squad.waited += WarBalance.ORDERS_EVERY;
            waitedOut |= squad.waited > WarBalance.MOST_WAIT;
        }
        if (ready.isEmpty())
            return;
        boolean goes = strength * daring >= threat(target);
        for (var squad : ready)
        {
            if (goes || waitedOut && squad.doctrine.losses() == Losses.TO_THE_LAST)
            {
                squad.dest = index;
                squad.waited = 0;
            }
            else if (squad.waited > WarBalance.MOST_WAIT)
            {
                squad.shunned = index;
                squad.aim = Squad.NOWHERE;
            }
        }
    }

    private void escort(Squad squad)
    {
        Squad ward = null;
        double least = Double.POSITIVE_INFINITY;
        for (var other : war.army)
        {
            if (other == squad || other.doctrine.role() == Role.ESCORT || other.doctrine.role() == Role.SCOUT || !squad.doctrine.supports(other)
                    || other.broken)
                continue;
            int escorts = 0;
            for (var escort : war.army)
                if (escort != squad && escort.doctrine.role() == Role.ESCORT && escort.aim != Squad.NOWHERE && escort.aim == other.aim)
                    escorts++;
            double cost = escorts * 3 + plan.steps(squad.at, other.at) + other.id * 0.001;
            if (cost < least)
            {
                least = cost;
                ward = other;
            }
        }
        if (ward == null)
        {
            post(squad);
            return;
        }
        if (ward.doctrine.role().takesLand())
        {
            squad.aim = ward.aim;
            gather(squad);
        }
        else
        {
            squad.aim = Squad.NOWHERE;
            squad.dest = war.front(ward.at).held ? ward.at : nearestBorder(squad);
        }
    }

    private void post(Squad squad)
    {
        squad.aim = Squad.NOWHERE;
        int best = plan.landing();
        double most = Double.NEGATIVE_INFINITY;
        for (var front : war.fronts)
        {
            int index = front.land.index();
            if (!front.held || !front.joined || posted(index, squad))
                continue;
            double worth = worth(front) - 0.6 * plan.steps(squad.at, index) + (squad.dest == index ? 2 : 0);
            if (worth > most)
            {
                most = worth;
                best = index;
            }
        }
        squad.dest = best;
    }

    private boolean posted(int territory, Squad but)
    {
        for (var squad : war.army)
            if (squad != but && squad.doctrine.role() == Role.GARRISON && squad.dest == territory && !squad.broken)
                return true;
        return false;
    }

    private double worth(Front front)
    {
        if (front.land.index() == plan.landing())
            return LANDING_POST;
        double worth = 1.5 * front.behind + 2 * front.land.site().thirst;
        double menace = 0;
        for (int near : front.land.neighbours())
        {
            var beside = war.front(near);
            if (beside.held)
                continue;
            menace += 1;
            for (var host : beside.seen ? war.standing(war.world, near) : List.<Squad>of())
                if (!host.posted)
                    menace += 3;
        }
        return menace == 0 ? worth * 0.1 : worth + 2 * menace;
    }

    private void raid(Squad squad)
    {
        int best = Squad.NOWHERE;
        double least = Double.POSITIVE_INFINITY;
        for (var front : war.fronts)
        {
            int index = front.land.index();
            if (!front.raisesHosts() || threat(front, squad) > squad.strength() * squad.doctrine.losses().daring || raidedByAnother(index, squad))
                continue;
            double cost = switch (squad.doctrine.seek())
            {
                case NEAREST -> plan.steps(squad.at, index);
                case WEAKEST -> plan.steps(squad.at, index) * 0.4 + 4 * threat(front, squad) / squad.strength();
                case RICHEST -> plan.steps(squad.at, index) * 0.4 - 4 * front.land.site().thirst;
            };
            if (cost < least)
            {
                least = cost;
                best = index;
            }
        }
        if (best == Squad.NOWHERE)
        {
            if (war.front(squad.at).held)
                pledge(squad);
            else
                squad.dest = war.paths.quietHeld(squad.at);
            return;
        }
        squad.aim = Squad.NOWHERE;
        squad.dest = best;
    }

    private boolean raidedByAnother(int territory, Squad but)
    {
        for (var squad : war.army)
            if (squad != but && squad.doctrine.role() == Role.RAIDER && squad.dest == territory)
                return true;
        return false;
    }

    private void scout(Squad squad)
    {
        int best = squad.at;
        double least = Double.POSITIVE_INFINITY;
        for (var front : war.fronts)
        {
            int index = front.land.index();
            if (!front.held || !front.joined || war.fighting(index))
                continue;
            int nearestMist = 9;
            for (var other : war.fronts)
                if (!other.seen)
                    nearestMist = Math.min(nearestMist, plan.steps(index, other.land.index()));
            double cost = nearestMist * 4 + plan.steps(squad.at, index);
            if (cost < least)
            {
                least = cost;
                best = index;
            }
        }
        squad.dest = best;
    }
}
