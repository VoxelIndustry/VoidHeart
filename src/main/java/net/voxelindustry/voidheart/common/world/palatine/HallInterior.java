package net.voxelindustry.voidheart.common.world.palatine;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Volume;
import net.voxelindustry.voidheart.common.world.palatine.VolumePlan.Fate;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutionException;

import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.DECK;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.STOREY;

/**
 * What fills a hall or a court, beside its tiers: nothing, what the Kernacian machines left where they were stopped ({@link WreckGround}), the lattice of a {@link Carceri} or the column forest of a {@link Hypostyle} in a hall,
 * the balance of a {@link WeighingHall}, or the lamps of a {@link Lampadarium} where the balance finds no room, the alcoves of a {@link SleepersCourt}, in a hall, the empty seat of an {@link Audience} or the steles of a {@link SteleField} in a court. Which one holds is drawn from the key and the space alone. A hall's tiers then shrink to ledges
 * along its walls, and the interior joins its floor to them and to whatever else hangs a floor in the hall; a tier its ways don't reach is climbed
 * to up a wall, as a bare hall's are, and a hall where even that finds no room is left bare, its tiers still ledges. A court keeps its tiers and
 * the flights up its walls as a bare one's, and one where the seat finds no room is left bare.
 * <p>
 * An interior is worked out from the hall as scattered, with nothing left out, so every plan, deciding or laying, wide or narrow, finds the same one;
 * its ways keep clear of every other space that meets the hall and of every cut. Floors it joins that the regions leave out after all are only ever ones
 * it can't reach, so none of its ways leads nowhere.
 */
final class HallInterior
{
    enum Kind
    {
        PLAIN, CARCERI, HYPOSTYLE, AUDIENCE, WEIGHING, LAMPADARIUM, SLEEPERS, STELES, DESCENT,
        /** Where the machines were stopped: the great stand of a court, and a hall's skirmish. */
        STAND, SKIRMISH,
        /** A {@link Threshold}'s dais and mouth, in its own hall alone, never drawn. */
        THRESHOLD;

        /** Whether the space's tiers shrink to ledges along its walls round it. */
        boolean ledges()
        {
            return this == CARCERI || this == HYPOSTYLE;
        }

        /** Whether the space's tiers are still climbed up its walls as a bare one's, the interior joining none of them. */
        boolean keepsTiers()
        {
            return this == AUDIENCE || this == WEIGHING || this == LAMPADARIUM || this == SLEEPERS || this == STELES || this == DESCENT || this == THRESHOLD || wrecked();
        }

        boolean wrecked()
        {
            return this == STAND || this == SKIRMISH;
        }

        /** How many levels the space must have to stand on, its floor counted, to hold it. */
        int leastLevels()
        {
            return this == AUDIENCE || this == LAMPADARIUM || this == STELES || this == DESCENT || this == THRESHOLD || wrecked() ? 1 : 2;
        }
    }

    static final double CARCERI_ODDS = 0.25;
    static final double HYPOSTYLE_ODDS = 0.25;
    /** Few halls have room for the balance among the spaces crossing them, so it is drawn often, the rest hung with lamps instead. */
    static final double WEIGHING_ODDS = 0.15;
    static final double LAMPADARIUM_ODDS = 0.12;
    static final double SLEEPERS_ODDS = 0.12;
    /** Of the courts, the rarest of the spaces. */
    static final double AUDIENCE_ODDS = 0.2;
    static final double STELES_ODDS = 0.25;
    /** Of the courts and halls the draw above leaves bare. */
    static final double STAND_ODDS = 0.45;
    static final double SKIRMISH_ODDS = 0.5;
    /** How far its tiers reach out from a hall's walls once an interior fills it. */
    static final int LEDGE_RIM = 7;
    /** How far round a hall what an interior depends on lies. */
    static final int MARGIN = 160;
    private static final long KIND_SALT = 0x696E746572696F72L;
    private static final long WRECK_SALT = 0x7772656374416674L;
    private static final long WALL_SALT = 0x77616C6C436C696DL;
    /** The most a flight up a wall climbs, two storeys, as a bare hall's tiers stand at most that far apart. */
    private static final int MAX_WALL_RISE = 2 * STOREY;
    /** How far a flight up a wall is slid along it each time it finds no room. */
    private static final int WALL_SLIDE = 6;
    private static final int CACHE_SIZE = 512;

    private record Key(long key, Volume hall)
    {
    }

    private static final Cache<Key, Optional<HallInterior>> INTERIORS = CacheBuilder.newBuilder().maximumSize(CACHE_SIZE).build();

    final Kind kind;
    final Volume hall;
    /** Piers, columns, beams and arches; ledges, bridges and terraces; dressing. */
    final List<PlanBox> solid = new ArrayList<>();
    final List<PlanBox> decks = new ArrayList<>();
    final List<PlanBox> detail = new ArrayList<>();
    final List<VolumePlan.Stair> flights = new ArrayList<>();
    final List<CellPlan.Spot> spots = new ArrayList<>();
    final List<Sleeper> sleepers = new ArrayList<>();
    /** A stele field's tallest, or a weighing hall's balance. */
    @Nullable HighStele stele;
    @Nullable Balance balance;
    /** What the machines left, what of it and of the damage always lies there, and the damage that gives way to a flight. */
    @Nullable WreckSite wrecks;
    final List<PlanBox> ruins = new ArrayList<>();
    final List<Wound> wounds = new ArrayList<>();
    /** The floors it joins to the hall's own. */
    final List<Volume> joined = new ArrayList<>();
    /** The room nothing else may take: what it stands, every way and the room over them. */
    final List<int[]> rooms = new ArrayList<>();

    /** Damage in a room, {x0, y0, z0, x1, y1, z1}, laid only where no flight that could stand climbs through it. */
    record Wound(int[] room, List<PlanBox> boxes)
    {
    }

    HallInterior(Kind kind, Volume hall)
    {
        this.kind = kind;
        this.hall = hall;
    }

    /** Which interior a hall, court or well holds, from the key and the space alone; of the halls and courts only a floored one holds one. */
    static Kind kindOf(long key, Volume v)
    {
        if (v.kind() == PalatineVolumes.Kind.WELL)
            return PalatineRandom.unit(PalatineRandom.hash(key, KIND_SALT, v.hash())) < Descent.ODDS ? Kind.DESCENT : Kind.PLAIN;
        if (v.kind() != PalatineVolumes.Kind.HALL && v.kind() != PalatineVolumes.Kind.COURT || !v.floored())
            return Kind.PLAIN;
        if (Threshold.isHall(v))
            return Kind.THRESHOLD;
        double roll = PalatineRandom.unit(PalatineRandom.hash(key, KIND_SALT, v.hash()));
        if (v.kind() == PalatineVolumes.Kind.COURT)
        {
            if (roll < AUDIENCE_ODDS)
                return Kind.AUDIENCE;
            return roll < AUDIENCE_ODDS + STELES_ODDS ? Kind.STELES : wrecked(key, v, STAND_ODDS, Kind.STAND);
        }
        if (roll < CARCERI_ODDS)
            return Kind.CARCERI;
        if (roll < CARCERI_ODDS + HYPOSTYLE_ODDS)
            return Kind.HYPOSTYLE;
        if (roll < CARCERI_ODDS + HYPOSTYLE_ODDS + WEIGHING_ODDS)
            return Kind.WEIGHING;
        if (roll < CARCERI_ODDS + HYPOSTYLE_ODDS + WEIGHING_ODDS + LAMPADARIUM_ODDS)
            return Kind.LAMPADARIUM;
        return roll < CARCERI_ODDS + HYPOSTYLE_ODDS + WEIGHING_ODDS + LAMPADARIUM_ODDS + SLEEPERS_ODDS ? Kind.SLEEPERS : wrecked(key, v, SKIRMISH_ODDS, Kind.SKIRMISH);
    }

    /** Whether the machines were stopped in a space the draw leaves bare, on a draw of its own. */
    private static Kind wrecked(long key, Volume v, double odds, Kind kind)
    {
        return PalatineRandom.unit(PalatineRandom.hash(key, WRECK_SALT, v.hash())) < odds ? kind : Kind.PLAIN;
    }

    static void clear()
    {
        INTERIORS.invalidateAll();
    }

    /**
     * A hall's interior, or null if it holds none: worked out from {@code whole}, a plan with nothing left out, when it reaches far enough round the
     * hall, else from the volumes scattered round it.
     */
    static @Nullable HallInterior of(long key, Volume hall, @Nullable VolumePlan whole)
    {
        if (kindOf(key, hall) == Kind.PLAIN)
            return null;
        try
        {
            return INTERIORS.get(new Key(key, hall), () -> Optional.ofNullable(work(key, hall, whole))).orElse(null);
        }
        catch (ExecutionException e)
        {
            throw new IllegalStateException("Could not plan the palatine hall at " + hall.centreX() + ", " + hall.centreZ(), e.getCause());
        }
    }

    /** The same as {@link #of}, worked out afresh and kept nowhere. */
    static @Nullable HallInterior work(long key, Volume hall, @Nullable VolumePlan whole)
    {
        var plan = whole != null && whole.covers(hall, MARGIN) ? whole : around(key, hall);
        var kind = kindOf(key, hall);
        var site = Site.of(plan, hall, kind.leastLevels());
        if (site == null)
            return null;
        return switch (kind)
        {
            case CARCERI -> Carceri.plan(site);
            case HYPOSTYLE -> Hypostyle.plan(site);
            case AUDIENCE -> Audience.plan(site);
            case WEIGHING ->
            {
                var balance = WeighingHall.plan(site);
                yield balance != null ? balance : Lampadarium.plan(site);
            }
            case LAMPADARIUM -> Lampadarium.plan(site);
            case SLEEPERS -> SleepersCourt.plan(site);
            case STELES -> SteleField.plan(site);
            case DESCENT -> Descent.plan(site);
            case THRESHOLD -> Threshold.plan(site);
            case STAND, SKIRMISH -> WreckGround.plan(site, kind);
            case PLAIN -> null;
        };
    }

    /** A plan of everything scattered round a hall, nothing left out. */
    static VolumePlan around(long key, Volume hall)
    {
        int minX = hall.x0() - MARGIN;
        int minZ = hall.z0() - MARGIN;
        int maxX = hall.x1() + MARGIN;
        int maxZ = hall.z1() + MARGIN;
        var field = PalatineVolumes.scatter(key, minX, minZ, maxX, maxZ);
        var plan = new VolumePlan(key, false, minX, minZ, maxX, maxZ, VolumePlan.settle(field, v -> Fate.KEPT), field.lightwells(), field.rifts());
        plan.prepare();
        return plan;
    }

    /** Whether any of a box lies in the room it takes. */
    boolean takes(int x0, int y0, int z0, int x1, int y1, int z1)
    {
        // Its rooms may reach into the hall's own walls, as a sleepers' court's alcoves do
        int wall = PalatineVolumes.WALL;
        if (x1 < hall.x0() - wall || x0 > hall.x1() + wall || z1 < hall.z0() - wall || z0 > hall.z1() + wall)
            return false;
        int[] box = { x0, y0, z0, x1, y1, z1 };
        for (int[] room : rooms)
        {
            if (HallWays.meets(box, room))
                return true;
        }
        return false;
    }

    /** Keeps a box's room, as solid, deck or what stands over a way. */
    void room(PlanBox box)
    {
        rooms.add(new int[] { box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ() });
    }

    /** Lays a way: a flight's treads, its landing deck or a bridge, with their lit edges, and keeps its room. */
    void lay(HallWays.Walk walk, String kind)
    {
        rooms.addAll(walk.room());
        int axis = walk.axis();
        if (walk.rise() > 0)
        {
            int middle = walk.strip() + HallWays.WIDTH / 2;
            int before = walk.foot() - walk.sense();
            int land = walk.foot() + walk.sense() * walk.steps();
            flights.add(new VolumePlan.Stair(walk.way(), walk.y0(), walk.rise(), kind, hall, hall, axis == PalatineVolumes.X ? before : middle,
                    axis == PalatineVolumes.X ? middle : before, axis == PalatineVolumes.X ? land : middle, axis == PalatineVolumes.X ? middle : land, false));
        }
        if (walk.length() == 0)
            return;
        int y = walk.highY();
        int s0 = walk.strip();
        int s1 = walk.strip() + HallWays.WIDTH - 1;
        decks.add(VolumePlan.slab(axis, walk.deck0(), y - DECK, s0, walk.deck1(), y - 1, s1, PalatineMaterial.DECK, PlanBox.SET));
        detail.add(VolumePlan.slab(axis, walk.deck0(), y - 2, s0, walk.deck1(), y - 2, s0, PalatineMaterial.LIGHT, PlanBox.INLAY));
        detail.add(VolumePlan.slab(axis, walk.deck0(), y - 2, s1, walk.deck1(), y - 2, s1, PalatineMaterial.LIGHT, PlanBox.INLAY));
        if (walk.bridge())
            spots.add(PalatineVolumes.at(axis, (walk.deck0() + walk.deck1()) / 2, y, (s0 + s1) / 2, "bridge"));
    }

    /**
     * Flights up the walls onto each tier the ways inside don't reach, each from the floor one level under it, clear of everything the interior lays
     * but, like a bare hall's, passing through whatever other space meets the wall; false if one finds no room, and the hall is left bare.
     */
    boolean climbWalls(Site site)
    {
        var standing = site.standing;
        long hash = PalatineRandom.hash(site.seed, WALL_SALT, hall.hash());
        // Taken low to high, every floor under a tier is reached by the time it comes
        for (int i = 1; i < standing.size(); i++)
        {
            var high = site.tiers.get(standing.get(i));
            if (joined.contains(high))
                continue;
            int rise = (standing.get(i) - standing.get(i - 1)) * STOREY;
            if (rise > MAX_WALL_RISE)
                return false;
            var low = i == 1 ? hall : site.tiers.get(standing.get(i - 1));
            var walk = wallWalk(site, low, high, standing.get(i - 1) * STOREY, rise, hash + i);
            if (walk == null)
                return false;
            lay(walk, "climb");
            joined.add(high);
        }
        return true;
    }

    /** A flight up one of the walls, tried from each corner first, then slid along the wall a step at a time. */
    private HallWays.@Nullable Walk wallWalk(Site site, Volume low, Volume high, int y0, int rise, long hash)
    {
        for (int slide = 0; ; slide++)
        {
            boolean room = false;
            for (int attempt = 0; attempt < 8; attempt++)
            {
                int wall = (int) ((attempt / 2 + (hash & 3)) % 4);
                int sense = (attempt + (hash >> 2 & 1)) % 2 == 0 ? 1 : -1;
                int axis = wall < 2 ? PalatineVolumes.Z : PalatineVolumes.X;
                int strip = switch (wall)
                {
                    case 0 -> hall.x0() + 1;
                    case 1 -> hall.x1() - HallWays.WIDTH;
                    case 2 -> hall.z0() + 1;
                    default -> hall.z1() - HallWays.WIDTH;
                };
                int a0 = hall.along0(axis) + 3;
                int a1 = hall.along1(axis) - 3;
                int foot = (sense > 0 ? a0 : a1) + sense * slide * WALL_SLIDE;
                var walk = new HallWays.Walk(axis, strip, foot, sense, y0, rise, 0, -1, -1, 0);
                int land = foot + sense * rise;
                if (walk.top() < a0 || walk.top() > a1)
                    continue;
                room = true;
                // The tiers' spot lies halfway along the first wall across z
                int middle = (hall.x0() + hall.x1()) / 2;
                if (wall == 2 && Math.min(foot, land) <= middle && Math.max(foot, land) >= middle)
                    continue;
                if (wallFits(site, walk, low, high, land))
                    return walk;
            }
            if (!room)
                return null;
        }
    }

    private boolean wallFits(Site site, HallWays.Walk walk, Volume low, Volume high, int land)
    {
        int axis = walk.axis();
        int before = walk.foot() - walk.sense();
        for (int across = walk.strip(); across < walk.strip() + HallWays.WIDTH; across++)
        {
            if (!site.floorAt(low, axis == PalatineVolumes.X ? before : across, axis == PalatineVolumes.X ? across : before)
                    || !site.floorAt(high, axis == PalatineVolumes.X ? land : across, axis == PalatineVolumes.X ? across : land))
                return false;
        }
        for (int[] step : walk.room())
        {
            if (takes(step[0], step[1], step[2], step[3], step[4], step[5]))
                return false;
            for (var list : List.of(solid, decks, detail))
            {
                for (var box : list)
                {
                    if (box.mode() == PlanBox.SET && HallWays.meets(step, new int[] { box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ() }))
                        return false;
                }
            }
        }
        return true;
    }

    /**
     * What an interior knows of the hall it fills: its floor and spring, its tiers by storey, the floors of other spaces hung in it, and the room
     * every other space meeting it and every cut take, which it keeps out of.
     */
    static final class Site
    {
        final long seed;
        final Volume hall;
        final int floorY;
        final int spring;
        /** The storeys one stands on, low to high, the floor's first. */
        final List<Integer> standing;
        final Map<Integer, Volume> tiers = new HashMap<>();
        /** Floored spaces whose decks lie in the hall's space, over its floor. */
        final List<Volume> mouths = new ArrayList<>();
        /** The room of every other space meeting the hall, and of every cut, as boxes. */
        final List<int[]> blocked = new ArrayList<>();
        private final VolumePlan plan;

        private Site(VolumePlan plan, Volume hall, List<Integer> standing)
        {
            this.plan = plan;
            this.seed = plan.seed;
            this.hall = hall;
            this.floorY = hall.y0();
            this.spring = VolumeOrnament.springOf(hall);
            this.standing = standing;
        }

        static @Nullable Site of(VolumePlan plan, Volume hall)
        {
            return of(plan, hall, 2);
        }

        /** What an interior knows of a space, or null if it isn't in the plan or has fewer than {@code least} levels to stand on. */
        static @Nullable Site of(VolumePlan plan, Volume hall, int least)
        {
            Volume found = null;
            for (var v : plan.volumes)
            {
                if (v.equals(hall))
                    found = v;
            }
            if (found == null)
                return null;
            var standing = plan.levelsOf(found).stream().sorted().toList();
            if (standing.size() < least)
                return null;
            var site = new Site(plan, found, standing);
            for (var tier : plan.tiersOf(found))
                site.tiers.put(tier.floorStorey(), tier);
            for (var v : plan.volumesNear(found.x0(), found.z0(), found.x1(), found.z1()))
            {
                // A space on the hall's own floor is only more of the hall inside it
                if (v == found || site.tiers.containsValue(v) || PalatineVolumes.Rect.overlap(v, found) == null || v.floored() && v.y0() == found.y0())
                    continue;
                site.blocked.add(new int[] { v.x0(), v.bottom(), v.z0(), v.x1(), v.y1(), v.z1() });
                if (v.floored() && v.y0() > found.y0() && v.y0() - DECK <= found.y1())
                    site.mouths.add(v);
            }
            for (var cut : plan.cutsNear(found.x0(), found.z0(), found.x1(), found.z1()))
            {
                var r = cut.rect();
                site.blocked.add(new int[] { r.x0(), cut.bottom(), r.z0(), r.x1(), cut.top(), r.z1() });
            }
            return site;
        }

        boolean floorAt(Volume v, int x, int z)
        {
            return hall.holds(x, z) && plan.floorAt(v, x, z);
        }

        /** Whether a box meets another space's room or a cut. */
        boolean blocked(int x0, int y0, int z0, int x1, int y1, int z1)
        {
            int[] box = { x0, y0, z0, x1, y1, z1 };
            for (int[] b : blocked)
            {
                if (HallWays.meets(box, b))
                    return true;
            }
            return false;
        }

        /**
         * Whether a box meets any space but the hall and its tiers, walls and all, or any cut, wherever it lies: for what is cut into the hall's own
         * walls, behind which another space may stand without crossing the hall, and through which one may pass out of it.
         */
        boolean meetsBeyond(int x0, int y0, int z0, int x1, int y1, int z1)
        {
            int[] box = { x0, y0, z0, x1, y1, z1 };
            int wall = PalatineVolumes.WALL;
            for (var v : plan.volumesNear(x0 - wall, z0 - wall, x1 + wall, z1 + wall))
            {
                if (v != hall && !tiers.containsValue(v)
                        && HallWays.meets(box, new int[] { v.x0() - wall, v.shellBottom(), v.z0() - wall, v.x1() + wall, v.roof(), v.z1() + wall }))
                    return true;
            }
            for (var cut : plan.cutsNear(x0, z0, x1, z1))
            {
                var r = cut.rect();
                if (HallWays.meets(box, new int[] { r.x0(), cut.bottom(), r.z0(), r.x1(), cut.top(), r.z1() }))
                    return true;
            }
            return false;
        }

        /** The lowest room over a column's footprint above a height, or {@code Integer.MAX_VALUE}. */
        int ceilingOver(int x0, int z0, int x1, int z1, int above)
        {
            int lowest = Integer.MAX_VALUE;
            for (int[] b : blocked)
            {
                if (b[0] <= x1 && b[3] >= x0 && b[2] <= z1 && b[5] >= z0 && b[4] >= above)
                    lowest = Math.min(lowest, Math.max(b[1], above));
            }
            return lowest;
        }

        int topStorey()
        {
            return standing.getLast();
        }

        /** The wall ledges of the tiers, as boxes of their decks. */
        List<int[]> ledges(int storey)
        {
            var out = new ArrayList<int[]>();
            if (!tiers.containsKey(storey))
                return out;
            int y = storey * STOREY;
            int r = LEDGE_RIM - 1;
            out.add(new int[] { hall.x0(), y - DECK, hall.z0(), hall.x0() + r, y - 1, hall.z1() });
            out.add(new int[] { hall.x1() - r, y - DECK, hall.z0(), hall.x1(), y - 1, hall.z1() });
            out.add(new int[] { hall.x0(), y - DECK, hall.z0(), hall.x1(), y - 1, hall.z0() + r });
            out.add(new int[] { hall.x0(), y - DECK, hall.z1() - r, hall.x1(), y - 1, hall.z1() });
            return out;
        }
    }
}
