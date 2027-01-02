package net.voxelindustry.voidheart.common.content.conquest.war;

import com.mojang.serialization.Codec;
import net.voxelindustry.voidheart.common.content.conquest.world.Ground;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.People;
import net.voxelindustry.voidheart.common.content.conquest.world.Strength;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.TreeSet;
import java.util.function.IntFunction;

/**
 * A world being conquered, a second at a time. Squads come in at the landing and are never ordered again: what they do follows from their doctrine
 * ({@link Orders}), and what the world does from its people and its alarm ({@link Resistance}). The same squads landed at the same seconds always fight the
 * same war.
 */
public final class War
{
    public enum Outcome
    {
        FOUGHT,
        WON,
        LOST
    }

    public static final Codec<War> CODEC = Codec.lazyInitialized(() -> WarCodec.WAR);

    final WorldPlan    plan;
    final Front[]      fronts;
    final List<Squad>  army  = new ArrayList<>();
    final List<Squad>  world = new ArrayList<>();
    final List<Report> chronicle = new ArrayList<>();
    final long         seed;
    final int          beaten;

    Alarm   alarm   = Alarm.UNAWARE;
    Outcome outcome = Outcome.FOUGHT;
    int     second;
    boolean championRose;
    boolean championFell;
    /** The scores of every squad that fought the champion. */
    final Set<Integer> championFoes = new TreeSet<>();

    final Paths              paths;
    final Lessons            lessons;
    final Storm.Watch        watch = new Storm.Watch();
    private final Orders     orders;
    private final Resistance resistance;
    private double           pour;
    private boolean          deep;
    private int              nextId;
    private int              fallen;
    private double           drunk;

    public War(WorldPlan plan, long seed, double pour)
    {
        this(plan, seed, pour, Past.NONE);
    }

    /**
     * @param pour essence the portal passes each second
     * @param past what the world keeps of wars before this one
     */
    public War(WorldPlan plan, long seed, double pour, Past past)
    {
        this.plan = plan;
        this.beaten = past.beaten();
        this.seed = seed;
        this.pour = pour;
        this.fronts = new Front[plan.size()];
        var random = random(0);
        for (var territory : plan.territories())
        {
            var front = new Front(territory);
            fronts[territory.index()] = front;
            front.walls = Defenders.walls(plan.spec(), territory.site());
            front.scar = Math.min(front.thirst, past.steeped(territory.index()));
            front.steeped = front.scar;
            if (territory.index() != plan.landing())
                world.add(new Squad(nextId++, 0, null, Defenders.garrison(plan.spec(), territory.site(), random), territory.index(), true));
        }
        front(plan.landing()).held = true;
        front(plan.landing()).seen = true;
        alarm = past.alarm();
        lessons = new Lessons(plan.spec());
        paths = new Paths(this);
        orders = new Orders(this);
        resistance = new Resistance(this);
        Chain.trace(plan, fronts);
    }

    /**
     * @param score which of the factory's scores it was built from, so that remnants of like squads join up
     * @return false when the far side has no room for it yet
     */
    public boolean land(List<Troop> bodies, Doctrine doctrine, int score)
    {
        if (outcome != Outcome.FOUGHT || Troop.room(bodies) > room())
            return false;
        var ranks = new ArrayList<Rank>();
        for (var troop : bodies.stream().distinct().toList())
            ranks.add(new Rank(troop, Collections.frequency(bodies, troop)));
        army.add(new Squad(nextId++, score, doctrine, ranks, plan.landing(), false));
        tell(Report.Kind.LANDED, plan.landing(), army.getLast(), null);
        return true;
    }

    public void step()
    {
        if (outcome != Outcome.FOUGHT)
            return;
        second++;
        for (var front : fronts)
            work(front);
        army.forEach(this::walk);
        world.forEach(this::walk);
        var ours = occupied(army);
        var theirs = occupied(world);
        for (int at = 0; at < fronts.length; at++)
            if (fronts[at].under(Aid.STILLNESS))
                continue;
            else if (ours[at] || theirs[at] && fronts[at].held || fronts[at].foughtFor > 0)
                contest(fronts[at]);
            else
                fronts[at].taking = 0;
        steep();
        army.forEach(this::rest);
        world.forEach(squad -> mend(squad, 1));
        bury();
        if (second % WarBalance.ORDERS_EVERY == 0)
        {
            look();
            raiseAlarm();
            learn();
            join();
            orders.give();
            resistance.act();
        }
        judge();
        watchLanding();
    }

    Front front(int territory)
    {
        return fronts[territory];
    }

    SplittableRandom random(int salt)
    {
        return new SplittableRandom(seed ^ second * 0x9E3779B97F4A7C15L ^ salt * 0xC2B2AE3D27D4EB4FL);
    }

    Squad raise(List<Rank> ranks, int at, boolean posted)
    {
        var squad = new Squad(nextId++, 0, null, ranks, at, posted);
        world.add(squad);
        return squad;
    }

    List<Squad> standing(List<Squad> side, int territory)
    {
        var standing = new ArrayList<Squad>();
        for (var squad : side)
            if (squad.at == territory && !squad.marching() && !squad.slipping && squad.health() > 0)
                standing.add(squad);
        return standing;
    }

    private boolean[] occupied(List<Squad> side)
    {
        var occupied = new boolean[fronts.length];
        for (var squad : side)
            if (!squad.marching() && !squad.slipping && squad.health() > 0)
                occupied[squad.at] = true;
        return occupied;
    }

    static double strength(List<Squad> side)
    {
        double strength = 0;
        for (var squad : side)
            strength += squad.strength();
        return strength;
    }

    @Nullable Squad champion()
    {
        for (var squad : world)
            if (squad.champion)
                return squad;
        return null;
    }

    /** Whether the world's champion stands there, whose light keeps the void off and its people from running. */
    boolean daylit(int territory)
    {
        var champion = champion();
        return champion != null && !champion.marching() && champion.at == territory;
    }

    boolean fighting(int territory)
    {
        return front(territory).foughtFor > 0;
    }

    void tell(Report.Kind kind, int territory, @Nullable Squad squad, @Nullable Undoing undoing)
    {
        chronicle.add(new Report(second, kind, territory, squad == null ? -1 : squad.score, undoing,
                squad != null && undoing == Undoing.LEARNED ? lessons.worstFor(squad) : null, kind == Report.Kind.ALARM ? alarm : null));
    }

    private void walk(Squad squad)
    {
        if (squad.marching())
        {
            if (front(squad.bound).under(Aid.STILLNESS) && squad.onTheWay <= 1)
                return;
            squad.onTheWay--;
            if (squad.onTheWay > 0)
                return;
            squad.from = squad.at;
            squad.at = squad.bound;
            squad.bound = Squad.NOWHERE;
            boolean slips = squad.army() ? squad.doctrine.role() == Role.RAIDER : deepRoads();
            squad.slipping = slips && squad.at != squad.dest && front(squad.at).held != squad.army();
            if (squad.slipping && squad.army())
                harry(squad);
        }
        if (squad.at == squad.dest || squad.health() <= 0 || !mayLeave(squad))
            return;
        squad.slipping = false;
        setOut(squad, squad.dest);
        if (!squad.marching())
            squad.dest = squad.at;
    }

    private boolean mayLeave(Squad squad)
    {
        if (front(squad.at).under(Aid.STILLNESS))
            return false;
        if (squad.slipping)
            return true;
        var front = front(squad.at);
        if (squad.army())
            return !fighting(squad.at) && (front.held || squad.broken || squad.doctrine.role() == Role.RAIDER);
        return !fighting(squad.at) && !front.held;
    }

    /** A raider that slips past defenders pays for it in passing, less the faster it is. */
    private void harry(Squad squad)
    {
        var watchers = standing(world, squad.at);
        if (watchers.isEmpty())
            return;
        double haste = paths.speed(squad) / WarBalance.USUAL_SPEED;
        double blows = 0;
        for (var watcher : watchers)
            for (var rank : watcher.ranks)
                blows += rank.count() * rank.troop.blow() / rank.troop.interval();
        double harm = blows * WarBalance.PACE * WarBalance.HARRYING / Math.max(0.3, haste);
        double health = squad.health();
        for (var rank : squad.ranks)
            rank.pool = Math.max(0, rank.pool - harm * rank.pool / health);
    }

    private void contest(Front front)
    {
        int at = front.land.index();
        var ours = standing(army, at);
        var theirs = standing(world, at);
        if (!ours.isEmpty() && !theirs.isEmpty())
        {
            Clash.second(plan.spec(), lessons, front, ours, theirs, ambushed(front, ours, theirs));
            front.taking = 0;
            if (theirs.stream().anyMatch(squad -> squad.champion))
                ours.forEach(squad -> championFoes.add(squad.score));
            for (var squad : ours)
                if (squad.health() > 0 && breaks(squad))
                    fallBack(squad);
            for (var squad : theirs)
                if (squad.health() > 0 && !squad.posted && !squad.has(Trait.STEADFAST) && squad.count() <= squad.mustered() * (daylit(at) ? 0 : front.under(Aid.SUFFERING) ? WarBalance.DREAD_BREAKS : WarBalance.HOST_BREAKS))
                    disband(squad);
            return;
        }
        if (front.foughtFor > 0)
        {
            front.foughtFor = 0;
            for (var squad : ours)
            {
                Arrays.fill(squad.woes, 0);
                squad.unseen = false;
            }
        }
        if (!front.held && !ours.isEmpty())
            take(front, ours);
        else if (front.held && !theirs.isEmpty())
            lose(front);
        else
            front.taking = 0;
        if (front.held && ours.stream().anyMatch(squad -> squad.has(Trait.BUILDS)))
            front.works = Math.min(1, front.works + 1D / WarBalance.WORKS_RAISED_IN);
    }

    private boolean ambushed(Front front, List<Squad> ours, List<Squad> theirs)
    {
        if (front.held)
            return deepRoads() && ours.stream().noneMatch(squad -> squad.has(Trait.HEARS));
        return !front.seen && ours.stream().noneMatch(squad -> squad.has(Trait.HEARS))
                && (front.land.ground() == Ground.FOREST || theirs.stream().anyMatch(squad -> squad.has(Trait.AMBUSHES)));
    }

    private boolean breaks(Squad squad)
    {
        double left = squad.doctrine.losses().leftAsItBreaks * (escorted(squad) ? WarBalance.ESCORTED_BREAKS : 1);
        return squad.doctrine.role() == Role.SCOUT || squad.count() <= squad.mustered() * left;
    }

    private boolean escorted(Squad squad)
    {
        for (var other : army)
            if (other != squad && other.at == squad.at && !other.marching() && !other.broken && other.doctrine.role() == Role.ESCORT
                    && squad.doctrine.role() != Role.ESCORT && other.doctrine.supports(squad))
                return true;
        return false;
    }

    private void fallBack(Squad squad)
    {
        // Nobody falls back off the landing: there is nothing behind it
        if (squad.at == plan.landing())
            return;
        squad.broken = true;
        squad.aim = Squad.NOWHERE;
        squad.rested = 0;
        boolean home = squad.has(Trait.MENDS_ONLY_AT_LANDING) || squad.count() <= squad.mustered() * WarBalance.REMNANT;
        setOut(squad, home ? plan.landing() : paths.quietHeld(squad.at));
        tell(Report.Kind.FELL_BACK, squad.at, squad, squad.worstWoe());
    }

    private void setOut(Squad squad, int dest)
    {
        squad.dest = dest;
        int next = paths.next(squad);
        if (next == squad.at)
            return;
        squad.unseen = squad.army() && front(squad.at).under(Aid.VOID);
        squad.bound = next;
        squad.onTheWay = paths.crossing(squad, next);
        squad.crossing = squad.onTheWay;
    }

    private void disband(Squad host)
    {
        var home = paths.nearestMuster(host.at);
        if (home != null)
            home.levy += 0.5 * host.count() / Math.max(1, host.mustered());
        for (var rank : host.ranks)
            rank.pool = 0;
    }

    private void take(Front front, List<Squad> ours)
    {
        boolean reached = false;
        for (int near : front.land.neighbours())
            reached |= front(near).held;
        boolean raided = ours.stream().allMatch(squad -> squad.doctrine.role() == Role.RAIDER);
        if (++front.taking < WarBalance.TAKING)
            return;
        front.taking = 0;
        if (raided && front.raisesHosts())
        {
            front.razedFor = WarBalance.RAZED_FOR;
            front.levy = 0;
            front.walls = 0;
            tell(Report.Kind.RAZED, front.land.index(), ours.getFirst(), null);
        }
        if (!reached)
        {
            for (var squad : ours)
                if (squad.doctrine.role() != Role.RAIDER)
                {
                    squad.broken = true;
                    setOut(squad, paths.quietHeld(squad.at));
                }
            return;
        }
        front.held = true;
        front.seen = true;
        front.walls = 0;
        front.works = 0;
        front.levy = 0;
        tell(Report.Kind.TOOK, front.land.index(), ours.getFirst(), null);
        Chain.trace(plan, fronts);
    }

    private void lose(Front front)
    {
        if (++front.taking < (front.land.index() == plan.landing() ? WarBalance.LANDING_FALLS_IN : WarBalance.RETAKING))
            return;
        front.taking = 0;
        front.held = false;
        front.seen = false;
        front.works = 0;
        tell(Report.Kind.LOST, front.land.index(), null, null);
        Chain.trace(plan, fronts);
    }

    private void steep()
    {
        double left = pour;
        var thirsty = new ArrayList<Front>();
        for (var front : fronts)
        {
            if (daylit(front.land.index()))
                front.steeped = Math.max(Math.min(front.scar, front.steeped), front.steeped - WarBalance.DRINKS * WarBalance.DAYLIGHT);
            else if (front.held && front.joined)
            {
                if (!front.spent() && !fighting(front.land.index()))
                    thirsty.add(front);
            }
            else if (front.steeped > 0 && !(front.held && carried(front)))
                front.steeped = Math.max(front.scar, front.steeped - WarBalance.DRINKS * WarBalance.HEALS_BACK);
        }
        thirsty.sort(Comparator.comparingDouble(front -> front.thirst - front.steeped));
        for (var front : thirsty)
        {
            double drinks = Math.min(left, Math.min(WarBalance.DRINKS * (deep ? WarBalance.DEEP : 1) * ease(front), front.thirst - front.steeped));
            front.steeped += drinks;
            left -= drinks;
            drunk += drinks;
            if (front.spent())
                tell(Report.Kind.STEEPED, front.land.index(), null, null);
        }
    }

    private double ease(Front front)
    {
        double ease = 1;
        if (plan.spec().land() == Land.ARID && !carried(front))
            ease = Math.max(0.4, 1 - WarBalance.ARID_CHAIN * plan.steps(plan.landing(), front.land.index()));
        if (plan.spec().people() == People.HOLY)
            for (int near : front.land.neighbours())
                if (front(near).raisesHosts())
                    return ease * WarBalance.SHRINE_HOLDS_BACK;
        return ease;
    }

    private boolean carried(Front front)
    {
        for (var squad : army)
            if (plan.steps(squad.at, front.land.index()) <= 1 && squad.has(Trait.CARRIES))
                return true;
        return false;
    }

    private void rest(Squad squad)
    {
        if (squad.marching() || fighting(squad.at) || !front(squad.at).held)
            return;
        mend(squad, WarBalance.REST_MEND * (escorted(squad) ? WarBalance.ESCORTED_REST : 1));
        if (squad.at == plan.landing())
            for (var rank : squad.ranks)
                rank.mend(rank.count() * rank.troop.health() * WarBalance.LANDING_MEND);
        if (!squad.broken || squad.at != squad.dest)
            return;
        squad.rested++;
        double whole = squad.health() + squad.wounds();
        if (squad.health() >= whole * WarBalance.RESTED || squad.rested >= WarBalance.MOST_REST)
            squad.broken = false;
    }

    private void mend(Squad squad, double share)
    {
        if (squad.marching() || fighting(squad.at))
            return;
        for (var rank : squad.ranks)
            rank.mend(rank.count() * rank.troop.health() * rank.troop.mend() * share);
    }

    private void bury()
    {
        for (var squad : army)
        {
            if (squad.health() > 0)
                continue;
            fallen += squad.mustered();
            tell(Report.Kind.BROKE, squad.at, squad, squad.worstWoe());
        }
        for (var squad : world)
            if (squad.champion && squad.ranks.getFirst().pool <= 0)
            {
                squad.champion = false;
                championFell = true;
                tell(Report.Kind.CHAMPION_FELL, squad.at, null, null);
            }
        army.removeIf(squad -> squad.health() <= 0);
        world.removeIf(squad -> squad.health() <= 0);
    }

    private void look()
    {
        for (var front : fronts)
        {
            front.watched = false;
            front.harried = false;
        }
        for (var squad : army)
        {
            if (squad.marching())
                continue;
            if (squad.doctrine.role() == Role.RAIDER && !front(squad.at).held)
                for (int near : plan.territory(squad.at).neighbours())
                    front(near).harried = true;
            boolean scout = squad.doctrine.role() == Role.SCOUT;
            int reach = (squad.has(Trait.SEES) ? 1 : 0) + (scout ? 1 : 0);
            if (reach == 0)
                continue;
            for (var front : fronts)
                if (plan.steps(squad.at, front.land.index()) <= reach)
                {
                    front.seen = true;
                    front.watched |= scout;
                }
        }
    }

    /** Two worn squads of one score that meet at rest become one, so that remnants don't hold room a fresh squad could use. */
    private void join()
    {
        for (var squad : army)
        {
            if (squad.marching() || squad.health() <= 0 || fighting(squad.at))
                continue;
            for (var other : army)
            {
                if (other == squad || other.score != squad.score || other.at != squad.at || other.marching() || other.health() <= 0
                        || squad.count() + other.count() > Math.max(WarBalance.SQUAD_MOST, squad.mustered()) || other.id < squad.id)
                    continue;
                for (int rank = 0; rank < squad.ranks.size(); rank++)
                {
                    squad.ranks.get(rank).pool += other.ranks.get(rank).pool;
                    other.ranks.get(rank).pool = 0;
                }
            }
        }
        army.removeIf(squad -> squad.health() <= 0);
    }

    private void raiseAlarm()
    {
        var now = Alarm.of(heldShare(), stagesByTime());
        if (!now.atLeast(alarm) || now == alarm)
            return;
        alarm = now;
        tell(Report.Kind.ALARM, plan.landing(), null, null);
    }

    private double stagesByTime()
    {
        return second / (WarBalance.STAGE_BY_TIME * plan.size() / WorldSize.MIDDLING.territories);
    }

    /** How much more a world raises once a war has gone on past its last alarm, so that none stands still for ever. */
    double wrath()
    {
        return 1 + WarBalance.WRATH * Math.max(0, stagesByTime() - Alarm.DESPERATE.ordinal());
    }

    private void learn()
    {
        for (var lesson : lessons.learn(army, alarm))
            chronicle.add(new Report(second, Report.Kind.LEARNED, plan.landing(), -1, null, lesson, null));
    }

    private void judge()
    {
        if (!front(plan.landing()).held)
        {
            outcome = Outcome.LOST;
            tell(Report.Kind.LANDING_FELL, plan.landing(), null, null);
            return;
        }
        for (var front : fronts)
            if (!front.held || !front.spent())
                return;
        outcome = Outcome.WON;
        tell(Report.Kind.WON, plan.landing(), null, null);
    }

    private void watchLanding()
    {
        if (outcome != Outcome.FOUGHT)
            return;
        double theirs = 0;
        boolean here = false;
        for (var host : world)
            if (comesFor(host, plan.landing()))
            {
                theirs += host.strength();
                here |= host.at == plan.landing();
            }
        if (watch.look(second, strength(standing(army, plan.landing())), theirs, here))
            tell(Report.Kind.STORM_HELD, plan.landing(), null, null);
    }

    static boolean comesFor(Squad host, int territory)
    {
        return host.at == territory && !host.marching() || host.bound == territory || host.dest == territory && !host.posted;
    }

    /** Whether a rite may be cast on a territory now: one the army holds, sees or borders on. */
    public Aid.Taking taking(int territory)
    {
        if (outcome != Outcome.FOUGHT)
            return Aid.Taking.OVER;
        var front = front(territory);
        if (front.aidRest > 0)
            return Aid.Taking.RESTS;
        boolean known = front.held || front.seen;
        for (int near : front.land.neighbours())
            known |= front(near).held;
        return known ? Aid.Taking.TAKES : Aid.Taking.UNKNOWN;
    }

    /** @return false where the land takes none now */
    public boolean cast(Aid aid, int territory)
    {
        if (taking(territory) != Aid.Taking.TAKES)
            return false;
        var front = front(territory);
        front.aid = aid;
        front.aidRest = Aid.REST;
        chronicle.add(new Report(second, Report.Kind.CAST, territory, -1, null, null, null, aid));
        switch (aid)
        {
            case FIERY ->
            {
                front.walls = Math.max(0, front.walls - WarBalance.BURNS_WALLS);
                front.razedFor = Math.max(front.razedFor, WarBalance.BURNT_FOR);
                front.levy = 0;
            }
            case OFFERING -> raiseFallen(territory);
            case CONTRAVOID -> rend(front);
            case VOID ->
            {
                for (var host : world)
                    if (host.aim == territory)
                    {
                        host.aim = Squad.NOWHERE;
                        host.dest = host.at;
                    }
            }
            case STILLNESS, SUFFERING ->
            {
            }
        }
        return true;
    }

    private void raiseFallen(int territory)
    {
        int room = Math.max(0, room());
        for (var squad : standing(army, territory))
        {
            for (var rank : squad.ranks)
            {
                // Remnants joined into it may have it stand over what it mustered
                double whole = Math.max(rank.pool, rank.mustered * rank.troop.health());
                int before = rank.count();
                rank.pool = Math.min(rank.pool + (whole - rank.pool) * WarBalance.OFFERED, (before + room / rank.troop.width()) * rank.troop.health());
                room -= (rank.count() - before) * rank.troop.width();
            }
            squad.broken = false;
        }
    }

    private void rend(Front front)
    {
        int at = front.land.index();
        front.walls = 0;
        front.works = 0;
        front.steeped = Math.min(front.steeped, front.scar);
        for (var side : List.of(army, world))
            for (var squad : standing(side, at))
                for (var rank : squad.ranks)
                    rank.pool *= 1 - (rank.troop.has(Trait.STEADFAST) && squad.champion ? WarBalance.RENDS_CHAMPIONS : WarBalance.RENDS);
    }

    private void work(Front front)
    {
        front.aidRest = Math.max(0, front.aidRest - 1);
        if (!front.under(Aid.FIERY))
            return;
        double burns = WarBalance.BURNS * (plan.spec().people() == People.WILDS ? 2 : 1);
        for (var squad : standing(world, front.land.index()))
            for (var rank : squad.ranks)
                rank.pool *= 1 - burns * rank.troop.taken(Harm.FIRE);
    }

    /** Has its land drink faster than it does by itself from now on, or as it does. */
    public void deepen(boolean deep)
    {
        this.deep = deep;
    }

    /** Sets what the portal passes from now on, which is only what it is fed. */
    public void pour(double pour)
    {
        this.pour = pour;
    }

    double pour()
    {
        return pour;
    }

    WarCodec.Count count()
    {
        return new WarCodec.Count(second, nextId, fallen, drunk, championRose, championFell, List.copyOf(championFoes), watch.storm, watch.warnedAt, watch.warnings);
    }

    void lay(WarCodec.Count count, Alarm alarm, Outcome outcome)
    {
        second = count.second();
        nextId = count.nextId();
        fallen = count.fallen();
        drunk = count.drunk();
        championRose = count.championRose();
        championFell = count.championFell();
        championFoes.addAll(count.championFoes());
        watch.storm = count.storm();
        watch.warnedAt = count.warnedAt();
        watch.warnings = count.warnings();
        this.alarm = alarm;
        this.outcome = outcome;
        Chain.trace(plan, fronts);
    }

    /** What its world will keep of this war once it has thrown the army back. */
    public Past past()
    {
        return new Past(beaten + 1, Arrays.stream(fronts).map(front -> front.steeped * Past.KEEPS).toList());
    }

    /** @param roles what the squads of a score were sent to do, null where nobody knows any more */
    public Account account(IntFunction<@Nullable Role> roles)
    {
        return Account.of(plan, chronicle(), roles);
    }

    /** Gives the landing up, as if it had been stormed. */
    public void lose()
    {
        if (outcome != Outcome.FOUGHT)
            return;
        // Whoever looks on is told of a second only once
        second++;
        front(plan.landing()).held = false;
        judge();
    }

    /** Steeps the whole world at once, for review. */
    public void overrun(double share)
    {
        for (var front : fronts)
        {
            front.held = true;
            front.seen = true;
            front.steeped = Math.max(front.steeped, front.thirst * share);
        }
        world.clear();
        Chain.trace(plan, fronts);
        judge();
    }

    /** Sends the world's champion out for review, from the land nearest the front it could come from unless its own capital is asked for. */
    public boolean sendOutChampion(boolean near)
    {
        if (outcome != Outcome.FOUGHT || champion() != null)
            return false;
        int from = Squad.NOWHERE;
        for (var front : fronts)
            if (!front.held && front.land.index() != plan.landing() && (from == Squad.NOWHERE || plan.steps(front.land.index(), plan.landing()) < plan.steps(from, plan.landing())))
                from = front.land.index();
        if (from == Squad.NOWHERE)
            return false;
        championFell = false;
        championFoes.clear();
        resistance.sendOut(near || front(plan.capital()).held ? from : plan.capital());
        return true;
    }

    /** Fells it where it stands, for review. */
    public boolean fellChampion()
    {
        var champion = champion();
        if (champion == null)
            return false;
        champion.ranks.getFirst().pool = 0;
        bury();
        return true;
    }

    /**
     * Sends enough of the world at the landing to take it, for review, from the nearest land beside it.
     *
     * @param weight how many times what stands there they are
     */
    public boolean sendStorm(double weight)
    {
        if (outcome != Outcome.FOUGHT)
            return false;
        int from = plan.territory(plan.landing()).neighbours().stream().min(Comparator.comparing(near -> front(near).held)).orElseThrow();
        double wanted = Math.max(1, strength(standing(army, plan.landing())) * weight), sent = 0;
        for (int host = 0; sent < wanted && host < 64; host++)
        {
            var squad = raise(Defenders.host(plan.spec(), random(host + 7)), from, false);
            squad.aim = squad.dest = squad.bound = plan.landing();
            squad.onTheWay = squad.crossing = paths.crossing(squad, plan.landing());
            sent = strength(world.stream().filter(other -> comesFor(other, plan.landing())).toList());
        }
        watchLanding();
        return true;
    }

    /** Steeps its landing alone, for review. */
    public void steepLanding(double share)
    {
        var front = front(plan.landing());
        front.steeped = front.thirst * share;
    }

    public WorldPlan plan()
    {
        return plan;
    }

    /** The share of its thirst a territory has drunk. */
    public double steeped(int territory)
    {
        var front = front(territory);
        return Math.min(1, front.steeped / front.thirst);
    }

    /** Whether it is held, joined to the landing and has drunk its fill. */
    public boolean yields(int territory)
    {
        var front = front(territory);
        return front.held && front.joined && front.spent();
    }

    /** Whether its champion is out and on its way, and whether it has fallen. */
    public boolean championOut()
    {
        return champion() != null;
    }

    public boolean championFell()
    {
        return championFell;
    }

    /** The scores of every squad that fought it. */
    public Set<Integer> championFoes()
    {
        return Collections.unmodifiableSet(championFoes);
    }

    /** Whether what could take its landing is on its way, and how many times that was warned of. */
    public Storm storm()
    {
        return outcome == Outcome.FOUGHT ? watch.storm : Storm.NONE;
    }

    public int warnings()
    {
        return watch.warnings;
    }

    public boolean fought(int territory)
    {
        return fighting(territory);
    }

    public Outcome outcome()
    {
        return outcome;
    }

    public int second()
    {
        return second;
    }

    public Alarm alarm()
    {
        return alarm;
    }

    public List<Report> chronicle()
    {
        return Collections.unmodifiableList(chronicle);
    }

    public int bodies()
    {
        int bodies = 0;
        for (var squad : army)
            bodies += squad.count();
        return bodies;
    }

    /** What is left for more of the army, in the width of a Small body. */
    public int room()
    {
        int taken = 0;
        for (var squad : army)
            for (var rank : squad.ranks)
                taken += rank.count() * rank.troop.width();
        return WarBalance.room(plan.spec().size()) - taken;
    }

    /** Share of its territories the army holds. */
    public double heldShare()
    {
        int held = 0;
        for (var front : fronts)
            if (front.held)
                held++;
        return (held - 1D) / (fronts.length - 1);
    }

    public double steepedShare()
    {
        double steeped = 0;
        double thirst = 0;
        for (var front : fronts)
        {
            steeped += Math.min(front.steeped, front.thirst);
            thirst += front.thirst;
        }
        return steeped / thirst;
    }

    public double essenceDrunk()
    {
        return drunk;
    }

    boolean deepRoads()
    {
        return plan.spec().has(Strength.DEEP_ROADS);
    }
}
