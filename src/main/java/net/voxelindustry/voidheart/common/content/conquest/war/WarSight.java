package net.voxelindustry.voidheart.common.content.conquest.war;

import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;

/**
 * A war as somebody looking on sees it: hosts the army has no eyes on are left out, so that whoever is sent this can't know of them.
 *
 * @param names   what the squads of each score are called, blank for those nobody named
 */
public record WarSight(WorldSpec spec, int second, Alarm alarm, War.Outcome outcome, Storm storm, List<Field> fields, List<Host> hosts, List<String> names,
                       Optional<Account> account)
{
    public static final int NOWHERE = Squad.NOWHERE;

    public record Field(float steeped, boolean held, boolean joined, boolean seen, boolean fought, boolean razed, boolean walled,
                        Optional<Rite> rite)
    {
    }

    /** The rite last cast on a territory, for as long as the land {@code rests} from it. */
    public record Rite(Aid aid, int rests)
    {
        public boolean works()
        {
            return aid.works(rests);
        }

        public int age()
        {
            return Aid.REST - rests;
        }

        public int left()
        {
            return Math.max(0, aid.lasts - age());
        }
    }

    public record Sent(int score, Role role)
    {
    }

    /**
     * One of the army's has what it was {@code sent} to do, one of the world's nothing. Its way is told by how far {@code along} it is, from 0 to 1, and
     * the seconds {@code crossing} it takes, bound {@link #NOWHERE} while it stands.
     */
    public record Host(int id, Optional<Sent> sent, boolean champion, boolean posted, int at, int from, int bound, float along, float crossing,
                       List<Bodies> bodies)
    {
        public boolean army()
        {
            return sent.isPresent();
        }

        public boolean marching()
        {
            return bound != NOWHERE;
        }

        public int count()
        {
            int count = 0;
            for (var kind : bodies)
                count += kind.count;
            return count;
        }
    }

    public record Bodies(String kind, int width, int count)
    {
    }

    public static WarSight of(War war)
    {
        return of(war, List.of(), Optional.empty());
    }

    public static WarSight of(War war, List<String> names, Optional<Account> account)
    {
        var fields = new ArrayList<Field>();
        for (var front : war.fronts)
            fields.add(new Field((float) Math.min(1, front.steeped / front.thirst), front.held, front.joined, front.seen || front.held, front.foughtFor > 0,
                    front.razedFor > 0, !front.held && front.seen && front.walls > 0,
                    front.aid == null || front.aidRest == 0 ? Optional.empty() : Optional.of(new Rite(front.aid, front.aidRest))));
        var hosts = new ArrayList<Host>();
        for (var squad : war.army)
            hosts.add(host(squad));
        for (var squad : war.world)
            if (seen(fields, squad.at) || squad.marching() && seen(fields, squad.bound))
                hosts.add(host(squad));
        return new WarSight(war.plan.spec(), war.second, war.alarm, war.outcome, war.storm(), fields, hosts, names, account);
    }

    /** Whoever has come for a territory or is on their way there, with whoever leads them first. */
    public static List<Bodies> comers(War war, int territory)
    {
        var counts = new LinkedHashMap<Bodies, Integer>();
        war.world.stream().filter(host -> War.comesFor(host, territory)).sorted(Comparator.comparing(host -> !host.champion))
                .flatMap(host -> host.ranks.stream()).filter(rank -> rank.count() > 0)
                .forEach(rank -> counts.merge(new Bodies(rank.troop.name(), rank.troop.width(), 0), rank.count(), Integer::sum));
        return counts.entrySet().stream().map(kind -> new Bodies(kind.getKey().kind, kind.getKey().width, kind.getValue())).toList();
    }

    public static int standing(War war, int territory)
    {
        return war.standing(war.army, territory).stream().mapToInt(Squad::count).sum();
    }

    /** What {@link War#taking} answers, as far as can be told from here. */
    public Aid.Taking taking(WorldPlan plan, int territory)
    {
        if (outcome != War.Outcome.FOUGHT)
            return Aid.Taking.OVER;
        var field = fields.get(territory);
        if (field.rite.isPresent())
            return Aid.Taking.RESTS;
        boolean known = field.seen;
        for (int near : plan.territory(territory).neighbours())
            known |= fields.get(near).held;
        return known ? Aid.Taking.TAKES : Aid.Taking.UNKNOWN;
    }

    private static boolean seen(List<Field> fields, int territory)
    {
        return fields.get(territory).seen || fields.get(territory).fought;
    }

    private static Host host(Squad squad)
    {
        var bodies = new ArrayList<Bodies>();
        for (var rank : squad.ranks)
            if (rank.count() > 0)
                bodies.add(new Bodies(rank.troop.name(), rank.troop.width(), rank.count()));
        float along = squad.marching() ? (float) Math.clamp(1 - squad.onTheWay / Math.max(1, squad.crossing), 0, 1) : 0;
        var sent = Optional.ofNullable(squad.doctrine).map(doctrine -> new Sent(squad.score, doctrine.role()));
        return new Host(squad.id, sent, squad.champion, squad.posted, squad.at, squad.from, squad.bound, along, (float) squad.crossing,
                bodies);
    }
}
