package net.voxelindustry.voidheart.common.world.palatine;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Kind;
import net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Lightwell;
import net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Rect;
import net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Rift;
import net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Volume;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

import static net.voxelindustry.voidheart.common.world.palatine.PalatineMaterial.*;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.DECK;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.STOREY;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.WALL;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.X;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Z;

/**
 * The halls as one void carved from overlapping volumes ({@link PalatineVolumes}). Every shell is written first and every interior carves after, so
 * no wall stands between two spaces that overlap: where one cuts another's wall the cut is framed in carved stone. Each volume lays its own deck:
 * where it hangs in another's space narrowly it is a bridge, broadly a ring round an opening onto the space below, and a flight joins it to that
 * space's floor. Tall spaces are ringed by tiers, climbed by flights along their walls. Piers carry each deck down to whatever lies under it.
 * Lightwells and rifts cut down through every deck in their way, bridged wherever they would cut a floor in two. {@link VolumeOrnament} dresses it.
 * <p>
 * A plan either decides or lays. Deciding, over a wide window, works out which floors can be reached, which flights join them and where sealed doors
 * stand, which {@link PalatineReach} keeps for each region. Laying writes one cell's boxes from the volumes round it, with the decisions of the
 * regions they belong to, so two cells always agree where a feature crosses between them.
 */
final class VolumePlan
{
    /** A deck hung higher than this over the floor below is seen from it but reached another way. */
    static final int MAX_HUNG_RISE = 64;
    /** A deck hanging in another's space no wider than this is laid whole, as a bridge; wider, as a ring this wide round an opening. */
    static final int BRIDGE_MAX = 48;
    static final int RIM = 14;
    static final int FLIGHT_WIDTH = 5;
    /** The steps of landing past the top tread of a flight alongside a deck's edge: to the edge's end, the top tread standing two in from it. */
    static final int ALONGSIDE_LANDING = 2;
    /** Piers under the decks, on one grid for the world. */
    static final int PIER_GRID = Palatine.DECK_PIER_GRID;
    static final int PIER = 6;
    /** How wide a bridge across a cut is. */
    static final int RIFT_SPAN = 8;
    static final double LIT_SEAMS = 0.3;
    static final double LOGGIA_ODDS = 0.45;
    /** How far round a cell the volumes it is laid from are gathered: past anything whose shapes reach into it, or whose shapes those depend on. */
    static final int CONTEXT = 192;
    /** How far past a volume's shell its dressing reaches: the ring round a loggia's middle stands furthest out. */
    static final int DRESS_REACH = 80;
    /** How far a flight reaches from the middle of the overlap it joins, so how far round a cell the regions that planned them are asked. */
    static final int STAIR_REACH = 900;
    /** How far round a cell the flights that could cut into one laid in it reach: one flight's length past one meeting it. */
    static final int CROSSING_REACH = 2 * MAX_HUNG_RISE + 32;

    private static final long PAIR_SALT = 0x70616972566F6CL;
    private static final long LOGGIA_SALT = 0x6C6F67676961566FL;
    private static final int CUT_CELL = 64;
    private static final int INTERIOR_CELL = 64;

    /** Air cut down through the decks from bottom to top over a rect, by a lightwell or a rift. */
    record Cut(Rect rect, int bottom, int top, boolean rift)
    {
        /** Whether this takes the deck of the volume given where they meet. */
        boolean takes(Volume v)
        {
            return v.floored() && v.y0() - DECK >= bottom && v.y0() - 1 <= top && Rect.overlap(v, rect) != null;
        }
    }

    /** A deck hung in the space of a volume under it, a ring {@code rim} wide round an opening if it is broad. */
    record Hanging(Volume low, Volume high, Rect overlap, boolean ring, int rim)
    {
    }

    /** A flight's treads advance along {@code axis} from {@code foot}, the way {@code sense} says, across a strip from {@code strip}. */
    record Way(int axis, int strip, int foot, int sense)
    {
    }

    /**
     * A flight as planned, climbing {@code rise} from {@code y0} along its way from one floor to another: from the floor of {@code low} at the step
     * before its foot to the deck of {@code high} at its landing. Late flights join floors nothing else reached. One climbing alongside a deck's edge
     * carries its strip on past its top tread as a landing level with the deck, to the edge's end, so whoever climbs it steps straight off onto a floor.
     */
    record Stair(Way way, int y0, int rise, String kind, Volume low, Volume high, int beforeX, int beforeZ, int landX, int landZ, boolean late)
    {
        int x0()
        {
            return way.axis() == X ? Math.min(way.foot(), end()) : way.strip();
        }

        int x1()
        {
            return way.axis() == X ? Math.max(way.foot(), end()) : way.strip() + FLIGHT_WIDTH - 1;
        }

        int z0()
        {
            return way.axis() == X ? way.strip() : Math.min(way.foot(), end());
        }

        int z1()
        {
            return way.axis() == X ? way.strip() + FLIGHT_WIDTH - 1 : Math.max(way.foot(), end());
        }

        int top()
        {
            return way.foot() + way.sense() * (rise - 1);
        }

        /** Whether it lands beside its top tread, climbing alongside the deck's edge, rather than on the deck ahead of it. */
        boolean alongside()
        {
            return (way.axis() == X ? landX : landZ) == top();
        }

        /** How many steps of landing it lays past its top tread. */
        int landing()
        {
            return alongside() ? ALONGSIDE_LANDING : 0;
        }

        /** The last step it lays along its way: its top tread, or its landing's far end. */
        int end()
        {
            return top() + way.sense() * landing();
        }

        /** The last step its room counts: the one past its top tread or its landing. */
        int past()
        {
            return rise + landing();
        }

        Stair on(Volume low, Volume high)
        {
            return new Stair(way, y0, rise, kind, low, high, beforeX, beforeZ, landX, landZ, late);
        }
    }

    /** The volumes left once the floors that can't be reached are left out, the storeys one can stand on in each tall space, and what each came from. */
    record Settled(List<Volume> volumes, Map<Volume, List<Integer>> levels, Map<Volume, Volume> fromOriginal)
    {
    }

    /** What becomes of a scattered volume: kept whole, kept with its floor taken out, or left out. */
    enum Fate
    {
        KEPT, OPENED, LEFT_OUT
    }

    final long seed;
    final boolean laying;
    /** The cell laid, or the window decided over. */
    final int minX;
    final int minZ;
    final int maxX;
    final int maxZ;
    final List<Volume> volumes;
    private final Map<Volume, List<Integer>> levels;
    private final List<Lightwell> lightwells;
    final List<Rift> rifts;
    final PalatineVolumes.Index shells;
    private final PalatineVolumes.Index rects;
    private final Map<Long, List<Volume>> tiersOf = new HashMap<>();
    private final List<Cut> cuts = new ArrayList<>();
    private final Long2ObjectOpenHashMap<List<Cut>> cutGrid = new Long2ObjectOpenHashMap<>();
    final List<Hanging> hangings = new ArrayList<>();
    private final IdentityHashMap<Volume, List<Hanging>> rings = new IdentityHashMap<>();
    private final Set<Hanging> flighted = Collections.newSetFromMap(new IdentityHashMap<>());
    /** Pairs of floors a flight joins. */
    final List<Volume[]> joins = new ArrayList<>();
    /** The flights planned while deciding. */
    final List<Stair> stairs = new ArrayList<>();
    final List<CellPlan.Spot> spots = new ArrayList<>();
    final List<Sleeper> sleepers = new ArrayList<>();
    final List<HighStele> steles = new ArrayList<>();
    final List<Balance> balances = new ArrayList<>();
    /** The flights laid. */
    final List<CellPlan.Flight> flights = new ArrayList<>();
    private final List<Stair> laid = new ArrayList<>();
    final List<SealedDoor> doors = new ArrayList<>();
    /** What fills each hall an interior fills, by the hall. */
    private final IdentityHashMap<Volume, HallInterior> interiors = new IdentityHashMap<>();
    /** The same, filed by the squares their halls' shells reach, past which none takes room. */
    private final Long2ObjectOpenHashMap<List<HallInterior>> interiorGrid = new Long2ObjectOpenHashMap<>();

    /** The lattice and the rings round loggias, which every shell and space is written over. */
    private final List<PlanBox> frame = new ArrayList<>();
    private final List<PlanBox> shellBoxes = new ArrayList<>();
    private final List<PlanBox> carving = new ArrayList<>();
    /** What the ornament cuts into walls: panels, openings, a sealed door's doorway. */
    private final List<PlanBox> walls = new ArrayList<>();
    private final List<PlanBox> piers = new ArrayList<>();
    private final List<PlanBox> decks = new ArrayList<>();
    private final List<PlanBox> openings = new ArrayList<>();
    private final List<PlanBox> inside = new ArrayList<>();
    private final List<PlanBox> crossings = new ArrayList<>();
    private final List<PlanBox> wells = new ArrayList<>();
    private final List<PlanBox> spans = new ArrayList<>();
    private final List<PlanBox> detail = new ArrayList<>();
    private final List<PlanBox> treads = new ArrayList<>();
    /** The narrow ways behind the sealed doors near the cell, laid only by a plan laying a cell. */
    final List<NarrowWay> ways = new ArrayList<>();
    /** The room inside the narrow ways, written after everything. */
    private final List<PlanBox> wayInside = new ArrayList<>();
    /** The processionals' colossi and the reliquaries, written over everything but the flights. */
    private final List<PlanBox> statues = new ArrayList<>();
    /** Every flight that could cut into one laid in the cell, laid or not: what nothing standing on a floor may take room from. */
    private final List<Stair> considered = new ArrayList<>();
    /** The machines' sites near the cell and what they broke, written over everything until they are mended. */
    final List<WreckSite> sites = new ArrayList<>();
    private final List<List<PlanBox>> ruins = new ArrayList<>();
    final List<Processional.Colossus> colossi = new ArrayList<>();
    final List<Reliquary> reliquaries = new ArrayList<>();
    /** The balconies past the processionals' ends toward the Seat, {x0, z0, x1, z1}, kept clear of the lattice. */
    final List<int[]> balconies = new ArrayList<>();
    /** The thresholds whose hall, road or sight may meet the cell, looked up only by a plan laying one. */
    final List<Threshold> thresholds = new ArrayList<>();

    VolumePlan(long seed, boolean laying, int minX, int minZ, int maxX, int maxZ, Settled settled, List<Lightwell> lightwells, List<Rift> rifts)
    {
        this.seed = seed;
        this.laying = laying;
        this.minX = minX;
        this.minZ = minZ;
        this.maxX = maxX;
        this.maxZ = maxZ;
        this.volumes = settled.volumes();
        this.levels = settled.levels();
        this.lightwells = lightwells;
        this.rifts = rifts;
        shells = new PalatineVolumes.Index(volumes, WALL);
        rects = new PalatineVolumes.Index(volumes, 0);
        for (var v : volumes)
        {
            if (v.kind() == Kind.TIER)
                tiersOf.computeIfAbsent(rectKey(v), key -> new ArrayList<>()).add(v);
        }
    }

    private static long rectKey(Volume v)
    {
        return PalatineRandom.hash(v.x0(), v.z0(), v.x1(), v.z1());
    }

    // Settling what was scattered

    /**
     * Leaves out the volumes their fates say, takes out the floors they say, and with them the storeys one stood on: a tall space's floor taken out,
     * its tiers left out. A shaft keeps its storeys, which its own galleries give.
     */
    static Settled settle(PalatineVolumes.Field field, Function<Volume, Fate> fates)
    {
        var volumes = new ArrayList<Volume>();
        var fromOriginal = new HashMap<Volume, Volume>();
        var fateOf = new HashMap<Volume, Fate>();
        for (var v : field.volumes())
        {
            var fate = fates.apply(v);
            fateOf.put(v, fate);
            if (fate == Fate.LEFT_OUT)
                continue;
            var settled = fate == Fate.OPENED ? v.opened() : v;
            volumes.add(settled);
            fromOriginal.put(v, settled);
        }
        var tiers = new HashMap<Long, Map<Integer, Volume>>();
        for (var v : field.volumes())
        {
            if (v.kind() == Kind.TIER)
                tiers.computeIfAbsent(rectKey(v), key -> new HashMap<>()).put(v.floorStorey(), v);
        }
        var levels = new HashMap<Volume, List<Integer>>();
        field.levels().forEach((v, standing) ->
        {
            var settled = fromOriginal.get(v);
            if (settled == null)
                return;
            if (v.kind() == Kind.SHAFT)
            {
                levels.put(settled, standing);
                return;
            }
            var kept = new ArrayList<Integer>();
            var own = tiers.getOrDefault(rectKey(v), Map.of());
            for (int storey : standing)
            {
                if (v.floored() && storey == v.floorStorey())
                {
                    if (settled.floored())
                        kept.add(storey);
                    continue;
                }
                var tier = own.get(storey);
                if (tier != null && fateOf.get(tier) != Fate.LEFT_OUT)
                    kept.add(storey);
            }
            levels.put(settled, kept);
        });
        return new Settled(List.copyOf(volumes), levels, fromOriginal);
    }

    /** Whether a gallery opens as a loggia. */
    boolean hasLoggia(Volume v)
    {
        return hasLoggia(seed, v);
    }

    static boolean hasLoggia(long seed, Volume v)
    {
        if (v.kind() == Kind.PROCESSIONAL)
            return false;
        return PalatineRandom.unit(PalatineRandom.hash(seed, LOGGIA_SALT, v.hash())) < LOGGIA_ODDS;
    }

    /** The storeys one can stand on in a tall space, or none for any other volume. */
    List<Integer> levelsOf(Volume v)
    {
        return levels.getOrDefault(v, List.of());
    }

    /** Whether a volume's shell, reached out this much further, meets the cell laid. */
    boolean near(Volume v, int reach)
    {
        return v.meets(minX, minZ, maxX, maxZ, reach);
    }

    /** Whether any of the columns given lies within this much of the cell laid. */
    boolean near(int x0, int z0, int x1, int z1, int reach)
    {
        return x1 >= minX - reach && x0 <= maxX + reach && z1 >= minZ - reach && z0 <= maxZ + reach;
    }

    /** Every cut meeting the columns given. */
    List<Cut> cutsNear(int x0, int z0, int x1, int z1)
    {
        var found = new ArrayList<Cut>();
        for (int cz = Math.floorDiv(z0, CUT_CELL); cz <= Math.floorDiv(z1, CUT_CELL); cz++)
        {
            for (int cx = Math.floorDiv(x0, CUT_CELL); cx <= Math.floorDiv(x1, CUT_CELL); cx++)
            {
                var list = cutGrid.get(cellKey(cx, cz));
                if (list == null)
                    continue;
                for (var cut : list)
                {
                    if (!found.contains(cut) && cut.rect().meets(x0, z0, x1, z1))
                        found.add(cut);
                }
            }
        }
        return found;
    }

    private static long cellKey(int a, int b)
    {
        return ((long) a << 32) ^ (b & 0xFFFFFFFFL);
    }

    // Deciding

    /** Works out the cuts and every hung deck, which interiors are worked out from. */
    void prepare()
    {
        planCuts();
        hangings();
    }

    /**
     * Works out every hung deck and the flights that join the floors, as {@link PalatineReach} needs them, laying nothing: the interiors of the halls
     * {@code whole}, a plan of the same window with nothing left out, reaches far enough round, the rest of the halls taken as bare.
     */
    void decide(VolumePlan whole)
    {
        prepare();
        for (var v : volumes)
        {
            if ((v.floored() || v.kind() == Kind.WELL) && whole.covers(v, HallInterior.MARGIN))
                interior(v, whole);
        }
        for (var hanging : hangings)
        {
            var low = hanging.low();
            var high = hanging.high();
            if (low.floored() && low.kind() != Kind.TIER && !own(hanging) && high.y0() - low.y0() <= MAX_HUNG_RISE)
                flight(hanging, false);
        }
        for (var v : volumes)
        {
            var interior = interiors.get(v);
            if (interior != null)
            {
                for (var joined : interior.joined)
                {
                    var other = instanceOf(joined);
                    if (other != null)
                        joins.add(new Volume[] { v, other });
                }
            }
            if (keepsTiers(interior) && levels.containsKey(v))
            {
                for (var stair : tierStairs(v, levels.get(v)))
                    joins.add(new Volume[] { stair.low(), stair.high() });
            }
        }
        joinLate();
    }

    /** The interior filling a hall of this plan, worked out once, or null if it holds none. */
    private @Nullable HallInterior interior(Volume v, @Nullable VolumePlan whole)
    {
        if (!v.floored() && v.kind() != Kind.WELL || HallInterior.kindOf(seed, v) == HallInterior.Kind.PLAIN)
            return null;
        var interior = interiors.get(v);
        if (interior == null && !interiors.containsKey(v))
        {
            interior = HallInterior.of(seed, v, whole);
            interiors.put(v, interior);
            if (interior != null)
                file(interior);
        }
        return interior;
    }

    private void file(HallInterior interior)
    {
        var hall = interior.hall;
        for (int cz = Math.floorDiv(hall.z0() - WALL, INTERIOR_CELL); cz <= Math.floorDiv(hall.z1() + WALL, INTERIOR_CELL); cz++)
        {
            for (int cx = Math.floorDiv(hall.x0() - WALL, INTERIOR_CELL); cx <= Math.floorDiv(hall.x1() + WALL, INTERIOR_CELL); cx++)
                interiorGrid.computeIfAbsent(cellKey(cx, cz), key -> new ArrayList<>()).add(interior);
        }
    }

    /** The interior filling a hall of this plan, worked out now if it wasn't yet, or null if it holds none. */
    @Nullable HallInterior fillingOf(Volume v)
    {
        return interior(v, null);
    }

    /** Whether a space's tiers are climbed up its walls as a bare one's, with what fills it. */
    private static boolean keepsTiers(@Nullable HallInterior interior)
    {
        return interior == null || interior.kind.keepsTiers();
    }

    /** What fills a hall, if this plan worked it out. */
    @Nullable HallInterior interiorOf(Volume v)
    {
        return interiors.get(v);
    }

    /** This plan's own instance of a volume equal to the one given, or null if it holds none. */
    private @Nullable Volume instanceOf(Volume v)
    {
        for (var other : rects.near(v.x0(), v.z0(), v.x1(), v.z1()))
        {
            if (other.equals(v))
                return other;
        }
        return null;
    }

    /** Whether the window planned reaches this far round a volume. */
    boolean covers(Volume v, int margin)
    {
        return v.x0() - margin >= minX && v.z0() - margin >= minZ && v.x1() + margin <= maxX && v.z1() + margin <= maxZ;
    }

    /** Every volume whose rect meets the columns given. */
    List<Volume> volumesNear(int x0, int z0, int x1, int z1)
    {
        return rects.near(x0, z0, x1, z1);
    }

    /** A hall's own tiers, low to high. */
    List<Volume> tiersOf(Volume hall)
    {
        var own = new ArrayList<Volume>();
        for (var tier : tiersOf.getOrDefault(rectKey(hall), List.of()))
        {
            if (sameRect(tier, hall))
                own.add(tier);
        }
        own.sort(Comparator.comparingInt(Volume::y0));
        return own;
    }

    /** Whether any interior near a box takes room in it. */
    private boolean inInterior(int x0, int y0, int z0, int x1, int y1, int z1)
    {
        for (int cz = Math.floorDiv(z0, INTERIOR_CELL); cz <= Math.floorDiv(z1, INTERIOR_CELL); cz++)
        {
            for (int cx = Math.floorDiv(x0, INTERIOR_CELL); cx <= Math.floorDiv(x1, INTERIOR_CELL); cx++)
            {
                var near = interiorGrid.get(cellKey(cx, cz));
                if (near == null)
                    continue;
                for (var interior : near)
                {
                    if (interior.takes(x0, y0, z0, x1, y1, z1))
                        return true;
                }
            }
        }
        return false;
    }

    private static boolean own(Hanging hanging)
    {
        return hanging.high().kind() == Kind.TIER && sameRect(hanging.low(), hanging.high());
    }

    private static boolean sameRect(Volume a, Volume b)
    {
        return a.x0() == b.x0() && a.z0() == b.z0() && a.x1() == b.x1() && a.z1() == b.z1();
    }

    /** How wide a volume's deck is round the opening its own space leaves in it: a tier's, as its hall says. */
    private int rimOf(Volume v)
    {
        for (var hanging : rings.getOrDefault(v, List.of()))
        {
            if (own(hanging))
                return hanging.rim();
        }
        return RIM;
    }

    /**
     * Which of the floors joined by the plan each volume belongs to, numbered by the first volume of each: floors at one height whose spaces overlap
     * enough to walk between, and floors a flight joins.
     */
    int[] components()
    {
        var index = indexOf();
        int[] parent = joinedFloors(index);
        for (int i = 0; i < parent.length; i++)
            parent[i] = find(parent, i);
        return parent;
    }

    private IdentityHashMap<Volume, Integer> indexOf()
    {
        var index = new IdentityHashMap<Volume, Integer>();
        for (int i = 0; i < volumes.size(); i++)
            index.put(volumes.get(i), i);
        return index;
    }

    private int[] joinedFloors(IdentityHashMap<Volume, Integer> index)
    {
        int n = volumes.size();
        int[] parent = new int[n];
        for (int i = 0; i < n; i++)
            parent[i] = i;
        for (int i = 0; i < n; i++)
        {
            var a = volumes.get(i);
            if (!a.floored())
                continue;
            for (var b : rects.near(a.x0(), a.z0(), a.x1(), a.z1()))
            {
                if (b != a && b.floored() && a.y0() == b.y0() && Math.min(a.x1(), b.x1()) - Math.max(a.x0(), b.x0()) >= 2 && Math.min(a.z1(), b.z1()) - Math.max(a.z0(), b.z0()) >= 2)
                    union(parent, i, index.get(b));
            }
        }
        for (var join : joins)
            union(parent, index.get(join[0]), index.get(join[1]));
        return parent;
    }

    /**
     * Hung decks whose floors the plan doesn't join yet get a flight after all: from a tier's rim, or up to twice as high as a flight is otherwise
     * hung, so long as it fits.
     */
    private void joinLate()
    {
        var index = indexOf();
        int[] parent = joinedFloors(index);
        for (var hanging : hangings)
        {
            var low = hanging.low();
            var high = hanging.high();
            if (flighted.contains(hanging) || !low.floored() || high.y0() - low.y0() > 2 * MAX_HUNG_RISE)
                continue;
            int a = find(parent, index.get(low));
            int b = find(parent, index.get(high));
            if (a == b || own(hanging) || !flight(hanging, true))
                continue;
            parent[a] = b;
        }
    }

    /**
     * A flight in the space below the hung deck, from its floor up to the deck's edge: alongside an edge of the deck, or head on into one, picked at
     * random among those that fit.
     */
    private boolean flight(Hanging hanging, boolean late)
    {
        var low = hanging.low();
        var high = hanging.high();
        var o = hanging.overlap();
        int rise = high.y0() - low.y0();
        var ways = new ArrayList<Stair>();
        int middleX = (o.x0() + o.x1()) / 2 - FLIGHT_WIDTH / 2;
        int middleZ = (o.z0() + o.z1()) / 2 - FLIGHT_WIDTH / 2;
        for (int sense : new int[] { 1, -1 })
        {
            // Alongside: the top tread two in from the end of the edge, the flight running down from there beside it
            offer(ways, low, high, new Way(Z, o.x0() - FLIGHT_WIDTH, (sense > 0 ? o.z1() - 2 : o.z0() + 2) - sense * (rise - 1), sense), rise, o.x0(), late);
            offer(ways, low, high, new Way(Z, o.x1() + 1, (sense > 0 ? o.z1() - 2 : o.z0() + 2) - sense * (rise - 1), sense), rise, o.x1(), late);
            offer(ways, low, high, new Way(X, o.z0() - FLIGHT_WIDTH, (sense > 0 ? o.x1() - 2 : o.x0() + 2) - sense * (rise - 1), sense), rise, o.z0(), late);
            offer(ways, low, high, new Way(X, o.z1() + 1, (sense > 0 ? o.x1() - 2 : o.x0() + 2) - sense * (rise - 1), sense), rise, o.z1(), late);
        }
        // Head on: the top tread just off the edge, in the middle of it
        if (o.depth() >= FLIGHT_WIDTH)
        {
            offer(ways, low, high, new Way(X, middleZ, o.x0() - rise, 1), rise, Integer.MIN_VALUE, late);
            offer(ways, low, high, new Way(X, middleZ, o.x1() + rise, -1), rise, Integer.MIN_VALUE, late);
        }
        if (o.width() >= FLIGHT_WIDTH)
        {
            offer(ways, low, high, new Way(Z, middleX, o.z0() - rise, 1), rise, Integer.MIN_VALUE, late);
            offer(ways, low, high, new Way(Z, middleX, o.z1() + rise, -1), rise, Integer.MIN_VALUE, late);
        }
        if (ways.isEmpty())
            return false;
        stairs.add(ways.get(new PalatineRandom(seed, PAIR_SALT, low.hash(), high.hash()).nextInt(ways.size())));
        joins.add(new Volume[] { low, high });
        flighted.add(hanging);
        return true;
    }

    /**
     * Keeps a way whose strip, treads and the step before its foot all lie in the space below, the step before its foot on the floor there and the step
     * off its top on the hung deck: beyond the top tread head on, or beside it at {@code landAcross}.
     */
    private void offer(List<Stair> ways, Volume low, Volume high, Way way, int rise, int landAcross, boolean late)
    {
        int top = way.foot() + way.sense() * (rise - 1);
        int before = way.foot() - way.sense();
        int axis = way.axis();
        int middle = way.strip() + FLIGHT_WIDTH / 2;
        boolean headOn = landAcross == Integer.MIN_VALUE;
        int landAlong = headOn ? top + way.sense() : top;
        int landAt = headOn ? middle : landAcross;
        var stair = new Stair(way, low.y0(), rise, "landing", low, high, axis == X ? before : middle, axis == X ? middle : before,
                axis == X ? landAlong : landAt, axis == X ? landAt : landAlong, late);
        if (fits(stair))
            ways.add(stair);
    }

    /**
     * Whether a planned flight still fits: its treads and the step before its foot in the space below, that whole step on its floor, and its landing on
     * the deck it climbs to, the whole step past its top head on, or beside it.
     */
    boolean fits(Stair stair)
    {
        var way = stair.way();
        var low = stair.low();
        int top = stair.top();
        int before = way.foot() - way.sense();
        int from = Math.min(stair.end(), before);
        int to = Math.max(stair.end(), before);
        int axis = way.axis();
        if (from < low.along0(axis) || to > low.along1(axis) || way.strip() < low.across0(axis) || way.strip() + FLIGHT_WIDTH - 1 > low.across1(axis))
            return false;
        int landAlong = axis == X ? stair.landX() : stair.landZ();
        boolean headOn = landAlong == top + way.sense();
        for (int across = way.strip(); across < way.strip() + FLIGHT_WIDTH; across++)
        {
            if (!floorAt(low, axis == X ? before : across, axis == X ? across : before))
                return false;
            if (headOn && !floorAt(stair.high(), axis == X ? landAlong : across, axis == X ? across : landAlong))
                return false;
        }
        if (!headOn && !floorAt(stair.high(), stair.landX(), stair.landZ()))
            return false;
        // Most flights come near no interior, so the box round all of one is asked about before its steps
        int[] all = { Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE };
        for (int t = -1; t <= stair.past(); t++)
        {
            for (int side = 0; side < 3; side++)
            {
                all[side] = Math.min(all[side], step(stair, t, side));
                all[side + 3] = Math.max(all[side + 3], step(stair, t, side + 3));
            }
        }
        if (!inInterior(all[0], all[1], all[2], all[3], all[4], all[5]))
            return true;
        for (int t = -1; t <= stair.past(); t++)
        {
            if (inInterior(step(stair, t, 0), step(stair, t, 1), step(stair, t, 2), step(stair, t, 3), step(stair, t, 4), step(stair, t, 5)))
                return false;
        }
        return true;
    }

    /** Whether one can stand on the volume's own deck there: inside it, not over an opening in it nor where a cut takes it. */
    boolean floorAt(Volume v, int x, int z)
    {
        if (!v.floored() || !v.holds(x, z) || inOpening(v, x, z, 0))
            return false;
        for (var cut : cutsNear(x, z, x, z))
        {
            if (cut.rect().holds(x, z) && cut.takes(v))
                return false;
        }
        return true;
    }

    /**
     * Flights up a tall space's walls from each level one can stand on to the next, each on another wall, rising through the tier above. They come before
     * every other flight, so none is laid across them.
     */
    private List<Stair> tierStairs(Volume hall, List<Integer> standing)
    {
        var stairs = new ArrayList<Stair>();
        if (hall.kind() == Kind.SHAFT)
            return stairs;
        long hash = PalatineRandom.hash(seed, PalatineVolumes.TIER_SALT, hall.hash(), 1);
        for (int k = 0; k + 1 < standing.size(); k++)
        {
            int rise = (standing.get(k + 1) - standing.get(k)) * STOREY;
            int y0 = standing.get(k) * STOREY;
            for (int attempt = 0; attempt < 4; attempt++)
            {
                int wall = (int) ((k + attempt + (hash & 3)) % 4);
                int axis = wall < 2 ? Z : X;
                int strip = switch (wall)
                {
                    case 0 -> hall.x0() + 1;
                    case 1 -> hall.x1() - FLIGHT_WIDTH;
                    case 2 -> hall.z0() + 1;
                    default -> hall.z1() - FLIGHT_WIDTH;
                };
                int sense = k % 2 == 0 ? 1 : -1;
                int a0 = hall.along0(axis) + 3;
                int a1 = hall.along1(axis) - 3;
                int foot = sense > 0 ? a0 : a1;
                int top = foot + sense * (rise - 1);
                if (top < a0 || top > a1)
                    continue;
                var low = standingAt(hall, standing.get(k));
                var high = standingAt(hall, standing.get(k + 1));
                int middle = strip + FLIGHT_WIDTH / 2;
                int before = foot - sense;
                int land = top + sense;
                var stair = new Stair(new Way(axis, strip, foot, sense), y0, rise, "climb", low, high, axis == X ? before : middle, axis == X ? middle : before,
                        axis == X ? land : middle, axis == X ? middle : land, false);
                if (!fits(stair))
                    continue;
                stairs.add(stair);
                break;
            }
        }
        return stairs;
    }

    /** Whether two flights would cut into each other: a tread, its headroom or the deck under it, or the steps off either end, in the other's. */
    static boolean collide(Stair a, Stair b)
    {
        // The runs of one descent meet only on the landings between them, as they are laid to
        if (a.kind().equals(Descent.KIND) && b.kind().equals(Descent.KIND) && a.low().equals(b.low()))
            return false;
        if (a.x0() - 1 > b.x1() + 1 || b.x0() - 1 > a.x1() + 1 || a.z0() - 1 > b.z1() + 1 || b.z0() - 1 > a.z1() + 1
                || a.y0() - 1 > b.y0() + b.rise() + 2 || b.y0() - 1 > a.y0() + a.rise() + 2)
            return false;
        for (int t = -1; t <= a.past(); t++)
        {
            for (int u = -1; u <= b.past(); u++)
            {
                if (step(a, t, 0) <= step(b, u, 3) && step(b, u, 0) <= step(a, t, 3)
                        && step(a, t, 1) <= step(b, u, 4) && step(b, u, 1) <= step(a, t, 4)
                        && step(a, t, 2) <= step(b, u, 5) && step(b, u, 2) <= step(a, t, 5))
                    return true;
            }
        }
        return false;
    }

    /**
     * One coordinate of the room a flight's step takes, the step before its foot and the one past its top or its landing counted: 0 to 2 its least x, y
     * and z, 3 to 5 its greatest, from the deck under the tread or landing to the top of the headroom over it.
     */
    private static int step(Stair stair, int t, int which)
    {
        var way = stair.way();
        int along = way.foot() + way.sense() * t;
        int tread = stair.y0() + Math.clamp(t, 0, stair.rise() - 1);
        boolean landing = t >= stair.rise() && t < stair.past();
        return switch (which)
        {
            case 0 -> way.axis() == X ? along : way.strip();
            case 1 -> landing ? stair.y0() + stair.rise() - DECK : tread - 1;
            case 2 -> way.axis() == X ? way.strip() : along;
            case 3 -> way.axis() == X ? along : way.strip() + FLIGHT_WIDTH - 1;
            case 4 -> tread + 3;
            default -> way.axis() == X ? way.strip() + FLIGHT_WIDTH - 1 : along;
        };
    }

    /** What one stands on at a level of a tall space: its own floor, or its tier there. */
    private Volume standingAt(Volume hall, int storey)
    {
        if (hall.floored() && storey == hall.floorStorey())
            return hall;
        for (var tier : tiersOf.getOrDefault(rectKey(hall), List.of()))
        {
            if (tier.y0() == storey * STOREY && tier.x0() == hall.x0() && tier.z0() == hall.z0() && tier.x1() == hall.x1() && tier.z1() == hall.z1())
                return tier;
        }
        return hall;
    }

    // Laying

    /**
     * Writes the cell's boxes: the flights the regions planned, where they still fit and no flight before them crosses them, and the sealed doors they
     * placed, where their walls are still whole.
     */
    void lay(List<Stair> planned, List<SealedDoor> placed)
    {
        planCuts();
        planBalconies();
        thresholds.addAll(Threshold.near(seed, minX - CROSSING_REACH, minZ - CROSSING_REACH, maxX + CROSSING_REACH, maxZ + CROSSING_REACH));
        var ornament = new VolumeOrnament(this);
        ornament.lattice(frame);
        for (var way : ways)
        {
            way.lay(frame, wayInside);
            int[] entry = way.entry();
            int[] exit = way.exit();
            spots.add(new CellPlan.Spot(entry[0], entry[1], entry[2], "way"));
            spots.add(new CellPlan.Spot(exit[0], exit[1], exit[2], "way_out"));
        }
        for (var volume : volumes)
        {
            if (volume.kind() == Kind.TIER || !near(volume, DRESS_REACH))
                continue;
            shell(volume);
            ornament.carve(volume, carving, detail);
            if (volume.kind() == Kind.GALLERY || volume.kind() == Kind.SCALA)
            {
                ends(volume, ornament);
                loggia(volume, ornament);
            }
            else if (volume.kind() == Kind.PROCESSIONAL)
            {
                ends(volume, ornament);
            }
        }
        for (var balcony : balconies)
            balcony(balcony);
        for (var threshold : thresholds)
        {
            if (near(threshold.processional(), 2 * WALL) && threshold.stands(seed))
                threshold.road(walls, detail);
        }
        hangings();
        for (var volume : volumes)
        {
            if (near(volume, CROSSING_REACH))
                interior(volume, null);
        }
        for (var volume : volumes)
        {
            if (!near(volume, 0))
                continue;
            if (volume.floored())
            {
                deck(volume);
                ornament.floor(volume, detail);
            }
            spot(volume);
            var interior = interiors.get(volume);
            if (interior != null)
            {
                inside.addAll(interior.decks);
                inside.addAll(interior.solid);
                detail.addAll(interior.detail);
                spots.addAll(interior.spots);
                sleepers.addAll(interior.sleepers);
                if (interior.stele != null)
                    steles.add(interior.stele);
                if (interior.balance != null)
                    balances.add(interior.balance);
            }
        }
        for (var hanging : hangings)
        {
            var o = hanging.overlap();
            if (near(o.x0(), o.z0(), o.x1(), o.z1(), 0))
                hang(hanging);
        }
        // Every flight that could cut into one laid here, those of the halls' interiors and up the tall spaces' walls first: one is laid unless it fits no
        // more, or one before it is laid across it
        var candidates = new ArrayList<Stair>();
        for (var v : volumes)
        {
            var interior = interiors.get(v);
            if (interior != null)
                candidates.addAll(interior.flights);
        }
        for (var v : volumes)
        {
            if (keepsTiers(interiors.get(v)) && levels.containsKey(v) && near(v, CROSSING_REACH))
                candidates.addAll(tierStairs(v, levels.get(v)));
        }
        int tiers = candidates.size();
        candidates.addAll(planned);
        considered.addAll(candidates);
        for (int i = 0; i < candidates.size(); i++)
        {
            var stair = candidates.get(i);
            if (!near(stair.x0(), stair.z0(), stair.x1(), stair.z1(), 16) || i >= tiers && !fits(stair))
                continue;
            boolean crossed = false;
            for (int before = 0; before < i && !crossed; before++)
                crossed = collide(candidates.get(before), stair);
            if (!crossed)
                layFlight(stair);
        }
        colossi();
        for (var volume : volumes)
        {
            if (volume.kind() != Kind.BAY || !near(volume, 2 * Reliquary.HALF))
                continue;
            var reliquary = ornament.reliquary(volume);
            if (reliquary != null && !onConsidered(reliquary.room()))
                reliquary(reliquary);
        }
        for (var volume : volumes)
        {
            var interior = interiors.get(volume);
            if (interior != null && interior.wrecks != null)
                wreck(volume, interior);
        }
        for (var volume : volumes)
        {
            if (volume.floored() && near(volume, 0))
                piers(volume, ornament);
        }
        for (var cut : cuts)
        {
            var c = cut.rect();
            if (near(c.x0(), c.z0(), c.x1(), c.z1(), RIFT_SPAN + 1))
                cut(cut);
        }
        for (var a : volumes)
        {
            if (a.kind() == Kind.TIER || !near(a, 0))
                continue;
            for (var b : shells.near(a.x0() - WALL, a.z0() - WALL, a.x1() + WALL, a.z1() + WALL))
            {
                if (a != b && b.kind() != Kind.TIER)
                    seams(a, b, ornament);
            }
        }
        for (var door : placed)
        {
            if (ornament.fits(door))
                doors.add(door);
        }
        ornament.walls(walls, detail);
        ornament.rooms(detail);
        for (var flight : flights)
            flightLights(flight);
    }

    /** What each of the {@link #sites} broke and left, cut to the cell. */
    private List<List<PlanBox>> ruins()
    {
        var cut = new ArrayList<List<PlanBox>>();
        for (var broken : ruins)
            cut.add(broken.stream().map(box -> box.clip(minX, minZ, maxX, maxZ)).filter(Objects::nonNull).toList());
        return cut;
    }

    /** Every box laid, in the order they are written, cut to the cell. */
    List<PlanBox> boxes()
    {
        var boxes = new ArrayList<PlanBox>();
        for (var list : List.of(frame, shellBoxes, carving, walls, piers, decks, openings, inside, crossings, wells, spans, detail, statues, treads, wayInside))
        {
            for (var box : list)
            {
                var clipped = box.clip(minX, minZ, maxX, maxZ);
                if (clipped != null)
                    boxes.add(clipped);
            }
        }
        return boxes;
    }

    private void shell(Volume v)
    {
        shellBoxes.add(PlanBox.of(v.x0() - WALL, v.shellBottom(), v.z0() - WALL, v.x1() + WALL, v.roof(), v.z1() + WALL, STONE));
    }

    /**
     * A gallery opening onto whatever lies beside it: both walls cut away between columns on a world grid from the floor to under the cornice, each
     * column reeded over a ring of glyphs, as a loggia onto the void or a window into the next space; a ring stands round it at its middle.
     */
    private void loggia(Volume v, VolumeOrnament ornament)
    {
        if (!hasLoggia(v))
            return;
        int axis = VolumeOrnament.longAxis(v);
        int top = ornament.spring(v) - 7;
        int bay = VolumeOrnament.BAY;
        int low = Math.max(v.along0(axis), (axis == X ? minX : minZ) - bay);
        int high = Math.min(v.along1(axis), (axis == X ? maxX : maxZ) + bay);
        for (int b0 = Math.ceilDiv(low, bay) * bay; b0 + bay - 1 <= high; b0 += bay)
        {
            for (int side = 0; side < 2; side++)
            {
                int s0 = side == 0 ? v.across0(axis) - WALL : v.across1(axis) + 1;
                int s1 = s0 + WALL - 1;
                carving.add(slab(axis, b0 + 2, v.y0(), s0, b0 + 13, top, s1, AIR, PlanBox.SET));
                detail.add(slab(axis, b0 - 2, v.y0() + 2, s0, b0 + 1, v.y0() + 3, s1, GLYPH, PlanBox.DRESS_STONE));
                detail.add(slab(axis, b0 - 2, v.y0(), s0, b0 + 1, top, s1, REEDED, PlanBox.DRESS_STONE));
            }
        }
        ornament.threadRing(v, axis, frame);
        spots.add(PalatineVolumes.at(axis, (v.along0(axis) + v.along1(axis)) / 2 / bay * bay + 7, v.y0(), v.across0(axis) + 2, "loggia"));
    }

    /** The light along both sides of a flight, under each tread. */
    private void flightLights(CellPlan.Flight flight)
    {
        for (int tread = 0; tread < flight.rise(); tread++)
        {
            int y = flight.y() + tread - 1;
            for (int across : new int[] { 0, flight.width() - 1 })
            {
                int x = flight.treadX(tread, across);
                int z = flight.treadZ(tread, across);
                treads.add(PlanBox.of(x, y, z, x, y, z, LIGHT, PlanBox.INLAY));
            }
        }
    }

    /** Whether a gallery's end comes out into nothing: 0 its low end along its long axis, 1 its high end. */
    private boolean openEnd(Volume v, int end)
    {
        int axis = VolumeOrnament.longAxis(v);
        int along = end == 0 ? v.along0(axis) - 2 : v.along1(axis) + 2;
        int across = (v.across0(axis) + v.across1(axis)) / 2;
        int x = axis == X ? along : across;
        int z = axis == X ? across : along;
        return !shells.any(x, z, x, z, other -> other != v && other.covers(x, z) && other.roof() >= v.y0() && other.bottom() <= v.y1());
    }

    /** A gallery's end that comes out into nothing opens onto it. */
    private void ends(Volume v, VolumeOrnament ornament)
    {
        int axis = VolumeOrnament.longAxis(v);
        for (int end = 0; end < 2; end++)
        {
            int across = (v.across0(axis) + v.across1(axis)) / 2;
            if (!openEnd(v, end))
                continue;
            int slab0 = end == 0 ? v.along0(axis) - WALL : v.along1(axis) + 1;
            int slab1 = slab0 + WALL - 1;
            int a0 = v.across0(axis) + 4;
            int a1 = v.across1(axis) - 4;
            int top = ornament.spring(v) - 7;
            carving.add(axis == X ? PlanBox.of(slab0, v.y0(), a0, slab1, top, a1, AIR) : PlanBox.of(a0, v.y0(), slab0, a1, top, slab1, AIR));
            int inside = end == 0 ? v.along0(axis) + 2 : v.along1(axis) - 2;
            spots.add(PalatineVolumes.at(axis, inside, v.y0(), across, "window"));
        }
    }

    /** Every deck that lies in the space of a volume under it. */
    private void hangings()
    {
        for (var low : volumes)
        {
            for (var high : rects.near(low.x0(), low.z0(), low.x1(), low.z1()))
            {
                if (low == high || !high.floored() || high.y0() <= low.y0() || high.y0() - DECK > low.y1())
                    continue;
                var overlap = Rect.overlap(low, high);
                if (overlap == null)
                    continue;
                boolean ring = Math.min(overlap.width(), overlap.depth()) > BRIDGE_MAX;
                // A hall drawn to hold an interior keeps its tiers as ledges along its walls, even one whose interior finds no room
                int rim = high.kind() == Kind.TIER && sameRect(low, high) && HallInterior.kindOf(seed, low).ledges() ? HallInterior.LEDGE_RIM : RIM;
                var hanging = new Hanging(low, high, overlap, ring, rim);
                hangings.add(hanging);
                if (ring)
                    rings.computeIfAbsent(high, key -> new ArrayList<>()).add(hanging);
            }
        }
    }

    private void deck(Volume v)
    {
        var deck = PlanBox.of(v.x0(), v.y0() - DECK, v.z0(), v.x1(), v.y0() - 1, v.z1(), PalatineMaterial.DECK);
        (v.kind() == Kind.GALLERY || v.kind() == Kind.SCALA || v.kind() == Kind.BAY || v.kind() == Kind.PROCESSIONAL ? crossings : decks).add(deck);
    }

    private void spot(Volume v)
    {
        int cx = (v.x0() + v.x1()) / 2;
        int cz = (v.z0() + v.z1()) / 2;
        switch (v.kind())
        {
            case HALL, COURT, LOFT ->
            {
                // An interior stands its own spots on the floor it fills
                if (interiors.get(v) == null)
                    standOn(v, cx, cz, "floor");
            }
            case GALLERY -> standOn(v, cx, cz, "gallery");
            case BAY -> standOn(v, cx, cz, "bay");
            case PROCESSIONAL -> standOn(v, cx, cz, "processional");
            case TIER -> standOn(v, cx, v.z0() + rimOf(v) / 2, "tier");
            default ->
            {
            }
        }
    }

    /** A spot on a volume's own deck, where nothing opens it nor cuts it. */
    private void standOn(Volume v, int x, int z, String kind)
    {
        if (floorAt(v, x, z))
            spots.add(new CellPlan.Spot(x, v.y0(), z, kind));
    }

    /** A deck in another's space: a bridge, or a ring round an opening onto the floor below, lit round its lip. */
    private void hang(Hanging hanging)
    {
        var high = hanging.high();
        var overlap = hanging.overlap();
        int top = high.y0() - 1;
        if (hanging.ring())
        {
            // The opening takes only its own deck: any other laid at its height covers it there
            var pieces = new ArrayList<Rect>();
            pieces.add(overlap.inset(hanging.rim()));
            for (var other : rects.near(overlap.x0(), overlap.z0(), overlap.x1(), overlap.z1()))
            {
                if (other == high || !other.floored() || other.y0() != high.y0())
                    continue;
                var left = new ArrayList<Rect>();
                for (var piece : pieces)
                    subtract(piece, other, left);
                pieces = left;
            }
            for (var piece : pieces)
                openings.add(PlanBox.of(piece.x0(), high.y0() - DECK, piece.z0(), piece.x1(), top, piece.z1(), AIR));
            var lip = overlap.inset(hanging.rim() - 1);
            ring(detail, lip.x0(), lip.z0(), lip.x1(), lip.z1(), top, LIGHT, PlanBox.INLAY);
            standOn(high, overlap.x0() + hanging.rim() / 2, (overlap.z0() + overlap.z1()) / 2, label(hanging, "ring"));
        }
        else
            standOn(high, (overlap.x0() + overlap.x1()) / 2, (overlap.z0() + overlap.z1()) / 2, label(hanging, "bridge"));
    }

    /** What of a rect lies outside a volume's, as up to four rects. */
    private static void subtract(Rect piece, Volume v, List<Rect> out)
    {
        if (v.x0() > piece.x1() || v.x1() < piece.x0() || v.z0() > piece.z1() || v.z1() < piece.z0())
        {
            out.add(piece);
            return;
        }
        if (piece.z0() < v.z0())
            out.add(new Rect(piece.x0(), piece.z0(), piece.x1(), v.z0() - 1));
        if (piece.z1() > v.z1())
            out.add(new Rect(piece.x0(), v.z1() + 1, piece.x1(), piece.z1()));
        int z0 = Math.max(piece.z0(), v.z0());
        int z1 = Math.min(piece.z1(), v.z1());
        if (piece.x0() < v.x0())
            out.add(new Rect(piece.x0(), z0, v.x0() - 1, z1));
        if (piece.x1() > v.x1())
            out.add(new Rect(v.x1() + 1, z0, piece.x1(), z1));
    }

    private static String label(Hanging hanging, String otherwise)
    {
        if (!hanging.low().floored())
            return hanging.low().kind() == Kind.SHAFT ? "shaft" : "well";
        if (hanging.high().kind() == Kind.LOFT)
            return "loft";
        if (hanging.high().kind() == Kind.SCALA && hanging.low().kind() == Kind.SCALA)
            return "step";
        return otherwise;
    }

    /** The four sides of a rectangle at one height. */
    static void ring(List<PlanBox> out, int x0, int z0, int x1, int z1, int y, PalatineMaterial material, int mode)
    {
        out.add(PlanBox.of(x0, y, z0, x1, y, z0, material, mode));
        out.add(PlanBox.of(x0, y, z1, x1, y, z1, material, mode));
        out.add(PlanBox.of(x0, y, z0, x0, y, z1, material, mode));
        out.add(PlanBox.of(x1, y, z0, x1, y, z1, material, mode));
    }

    /** A flight's treads, each with headroom over it and a deck under it, and its landing, lit along both sides as its treads are; a spot at its top. */
    private void layFlight(Stair stair)
    {
        var way = stair.way();
        int rise = stair.rise();
        int y0 = stair.y0();
        if (!near(stair.x0(), stair.z0(), stair.x1(), stair.z1(), 16))
            return;
        int strip1 = way.strip() + FLIGHT_WIDTH - 1;
        var stairMaterial = way.axis() == X ? PalatineMaterial.stair(way.sense(), 0) : PalatineMaterial.stair(0, way.sense());
        for (int tread = 0; tread < rise; tread++)
        {
            int at = way.foot() + way.sense() * tread;
            int y = y0 + tread;
            int clear = tread == rise - 1 ? 2 : 3;
            if (way.axis() == Z)
            {
                treads.add(PlanBox.of(way.strip(), y + 1, at, strip1, y + clear, at, AIR));
                treads.add(PlanBox.of(way.strip(), y - 1, at, strip1, y - 1, at, PalatineMaterial.DECK));
                treads.add(PlanBox.of(way.strip(), y, at, strip1, y, at, stairMaterial));
            }
            else
            {
                treads.add(PlanBox.of(at, y + 1, way.strip(), at, y + clear, strip1, AIR));
                treads.add(PlanBox.of(at, y - 1, way.strip(), at, y - 1, strip1, PalatineMaterial.DECK));
                treads.add(PlanBox.of(at, y, way.strip(), at, y, strip1, stairMaterial));
            }
        }
        if (stair.landing() > 0)
        {
            int near = stair.top() + way.sense();
            int y = y0 + rise;
            treads.add(slab(way.axis(), near, y, way.strip(), stair.end(), y + 2, strip1, AIR, PlanBox.SET));
            treads.add(slab(way.axis(), near, y - DECK, way.strip(), stair.end(), y - 1, strip1, PalatineMaterial.DECK, PlanBox.SET));
            treads.add(slab(way.axis(), near, y - 2, way.strip(), stair.end(), y - 2, way.strip(), LIGHT, PlanBox.INLAY));
            treads.add(slab(way.axis(), near, y - 2, strip1, stair.end(), y - 2, strip1, LIGHT, PlanBox.INLAY));
        }
        // A spot the flight passes through or just over has no room left to stand in
        int low = Math.min(way.foot(), stair.end());
        int high = Math.max(way.foot(), stair.end());
        spots.removeIf(spot ->
        {
            int along = way.axis() == X ? spot.x() : spot.z();
            int across = way.axis() == X ? spot.z() : spot.x();
            return along >= low && along <= high && across >= way.strip() && across <= strip1 && spot.y() >= y0 - 3 && spot.y() <= y0 + rise + 2;
        });
        laid.add(stair);
        flights.add(way.axis() == X
                ? new CellPlan.Flight(way.foot(), y0, way.strip(), way.sense(), 0, FLIGHT_WIDTH, 0, 1, rise)
                : new CellPlan.Flight(way.strip(), y0, way.foot(), 0, way.sense(), FLIGHT_WIDTH, 1, 0, rise));
        spots.add(PalatineVolumes.at(way.axis(), stair.top(), y0 + rise, way.strip() + FLIGHT_WIDTH / 2, stair.kind()));
    }

    /** Piers on one grid for the world, under a deck down to the nearest floor or roof below it, or into the abyss. */
    private void piers(Volume v, VolumeOrnament ornament)
    {
        // Piers further out than their own width are walked only for the kneeling places at their feet, which reach further
        int reach = PIER + KneelingPlace.OUT + KneelingPlace.REACH;
        int firstX = Math.ceilDiv(Math.max(v.x0() + PIER, minX - reach), PIER_GRID) * PIER_GRID;
        int firstZ = Math.ceilDiv(Math.max(v.z0() + PIER, minZ - reach), PIER_GRID) * PIER_GRID;
        int lastX = Math.min(v.x1() - PIER, maxX + reach);
        int lastZ = Math.min(v.z1() - PIER, maxZ + reach);
        for (int x = firstX; x <= lastX; x += PIER_GRID)
        {
            for (int z = firstZ; z <= lastZ; z += PIER_GRID)
            {
                if (inOpening(v, x, z, PIER) || inShaft(x, z))
                    continue;
                int under = v.y0() - DECK - 1;
                int surface = Palatine.MIN_Y - 1;
                // The floor it stands on, if it stands on one rather than on a roof
                Volume ground = null;
                for (var other : shells.near(x, z, x, z))
                {
                    if (other == v)
                        continue;
                    if (other.covers(x, z) && other.roof() < under && other.roof() > surface)
                    {
                        surface = other.roof();
                        ground = null;
                    }
                    if (other.floored() && other.holds(x, z) && other.y0() - 1 < under && other.y1() >= under && !inOpening(other, x, z, 0) && other.y0() - 1 > surface)
                    {
                        surface = other.y0() - 1;
                        ground = other;
                    }
                }
                if (under - surface < 6 || inRift(x, z, surface))
                    continue;
                int h = PIER / 2;
                if (onFlight(x - h, surface + 1, z - h, x + h - 1, under, z + h - 1) || inInterior(x - h, surface + 1, z - h, x + h - 1, under, z + h - 1)
                        || onColossus(x - h, surface + 1, z - h, x + h - 1, under, z + h - 1)
                        || inConfluence(x - h, surface + 1, z - h, x + h - 1, under, z + h - 1))
                    continue;
                if (x >= minX - PIER && x <= maxX + PIER && z >= minZ - PIER && z <= maxZ + PIER)
                {
                    piers.add(PlanBox.of(x - h, surface + 1, z - h, x + h - 1, under, z + h - 1, STONE));
                    ornament.deckPier(x, z, surface + 1, under, h, detail);
                }
                if (ground != null && snapped(ground, x, z, surface + 1, under))
                    continue;
                if (ground != null)
                    kneel(ground, x, z, surface + 1, under);
            }
        }
    }

    /** Keeps a machines' site whose hall or field meets the cell, with what it broke there but where a flight could climb through it. */
    private void wreck(Volume hall, HallInterior interior)
    {
        var site = interior.wrecks;
        if (!near(hall, WALL) && !site.meets(minX, Palatine.MIN_Y, minZ, maxX, Palatine.MAX_Y, maxZ))
            return;
        var broken = new ArrayList<>(interior.ruins);
        for (var wound : interior.wounds)
        {
            int[] room = wound.room();
            if (!near(room[0], room[2], room[3], room[5], 0) || onConsidered(room))
                continue;
            broken.addAll(wound.boxes());
            spots.removeIf(spot -> HallWays.meets(new int[] { spot.x(), spot.y() - 1, spot.z(), spot.x(), spot.y() + 1, spot.z() }, room));
        }
        if (site.titan() != null)
        {
            var rooms = site.titan().rooms();
            spots.removeIf(spot -> !interior.spots.contains(spot)
                    && rooms.stream().anyMatch(room -> HallWays.meets(new int[] { spot.x(), spot.y(), spot.z(), spot.x(), spot.y() + 1, spot.z() }, room)));
            flights.add(site.titan().flight());
        }
        sites.add(site);
        ruins.add(broken);
    }

    /**
     * A pier standing on the floor of a machines' site inside its fields, which holds no kneeling place, and may be snapped through: a stump, its top left
     * hanging from the deck, and rubble round its foot.
     */
    private boolean snapped(Volume ground, int x, int z, int floor, int top)
    {
        var interior = interiors.get(ground);
        if (interior == null || interior.wrecks == null || !interior.wrecks.holds(x, floor, z))
            return false;
        int index = sites.indexOf(interior.wrecks);
        if (index >= 0)
        {
            var wound = WreckGround.snap(seed, x, z, floor, top, PIER / 2, (cx, cz) -> floorAt(ground, cx, cz));
            if (wound != null && !onConsidered(wound.room()))
                ruins.get(index).addAll(wound.boxes());
        }
        return true;
    }

    /**
     * A kneeling place at a pier's foot, if the pier is drawn to hold one and, facing one way or another, its floor is whole round the socket and no
     * flight that could be laid, interior, colossus or cut takes its room.
     */
    private void kneel(Volume ground, int x, int z, int floor, int top)
    {
        int first = KneelingPlace.drawn(seed, x, z);
        if (first < 0)
            return;
        int h = PIER / 2;
        for (int n = 0; n < 4; n++)
        {
            var place = new KneelingPlace(x, z, floor, top, (first + n) % 4);
            if (fits(place, ground, h))
            {
                place.lay(seed, h, piers, detail);
                spots.add(new CellPlan.Spot(place.socketX(), floor, place.socketZ(), "kneeling"));
                return;
            }
        }
    }

    private boolean fits(KneelingPlace place, Volume ground, int half)
    {
        int[] columns = place.ground();
        for (int cx = columns[0]; cx <= columns[2]; cx++)
        {
            for (int cz = columns[1]; cz <= columns[3]; cz++)
            {
                if (!floorAt(ground, cx, cz) || inShaft(cx, cz))
                    return false;
            }
        }
        for (int[] room : place.rooms(half))
        {
            if (onConsidered(room) || inInterior(room[0], room[1], room[2], room[3], room[4], room[5]) || onColossus(room[0], room[1], room[2], room[3], room[4], room[5]))
                return false;
            for (var cut : cutsNear(room[0], room[2], room[3], room[5]))
            {
                if (cut.bottom() <= room[4] && cut.top() >= room[1])
                    return false;
            }
            // No other space's walls or decks stand in it: it lies wholly in the air of every space it meets, on the same floor or under its deck
            for (var other : shells.near(room[0], room[2], room[3], room[5]))
            {
                if (other == ground || other.shellBottom() > room[4] || other.roof() < room[1])
                    continue;
                boolean inside = other.holds(room[0], room[2]) && other.holds(room[3], room[5]) && other.y1() >= room[4]
                        && (!other.floored() || other.y0() == place.floor() || other.y0() - DECK > room[4]);
                if (!inside)
                    return false;
            }
        }
        return true;
    }

    /** Whether a box takes room any flight laid climbs through, the step before its foot and the one past its top counted. */
    private boolean onFlight(int x0, int y0, int z0, int x1, int y1, int z1)
    {
        for (var stair : laid)
        {
            for (int t = -1; t <= stair.past(); t++)
            {
                if (step(stair, t, 0) <= x1 && x0 <= step(stair, t, 3) && step(stair, t, 1) <= y1 && y0 <= step(stair, t, 4)
                        && step(stair, t, 2) <= z1 && z0 <= step(stair, t, 5))
                    return true;
            }
        }
        return false;
    }

    private boolean inOpening(Volume v, int x, int z, int margin)
    {
        for (var hanging : rings.getOrDefault(v, List.of()))
        {
            if (hanging.overlap().inset(hanging.rim() - margin).holds(x, z))
                return true;
        }
        return false;
    }

    /**
     * The pieces of a volume's deck a cut can part: the whole of it, and the rim on each side of every opening in it, so that a ring cut twice along one
     * side is bridged too.
     */
    private List<Rect> pieces(Volume v)
    {
        var pieces = new ArrayList<Rect>();
        pieces.add(new Rect(v.x0(), v.z0(), v.x1(), v.z1()));
        for (var hanging : rings.getOrDefault(v, List.of()))
        {
            var o = hanging.overlap();
            int rim = hanging.rim();
            pieces.add(new Rect(o.x0(), o.z0(), o.x1(), o.z0() + rim - 1));
            pieces.add(new Rect(o.x0(), o.z1() - rim + 1, o.x1(), o.z1()));
            pieces.add(new Rect(o.x0(), o.z0(), o.x0() + rim - 1, o.z1()));
            pieces.add(new Rect(o.x1() - rim + 1, o.z0(), o.x1(), o.z1()));
        }
        return pieces;
    }

    /** Whether a pier would stand in a shaft, whose bridges hang free. */
    private boolean inShaft(int x, int z)
    {
        return rects.any(x - PIER, z - PIER, x + PIER, z + PIER, v -> v.kind() == Kind.SHAFT);
    }

    /** Whether a pier in this box would stand through a confluence hung in one of the wells there. */
    private boolean inConfluence(int x0, int y0, int z0, int x1, int y1, int z1)
    {
        for (var well : rects.near(x0, z0, x1, z1))
        {
            var confluence = well.kind() == Kind.WELL ? Confluence.in(seed, well) : null;
            if (confluence != null && confluence.meets(x0, y0, z0, x1, y1, z1))
                return true;
        }
        return false;
    }

    /** Whether a pier standing on the surface given would be cut by a rift. */
    private boolean inRift(int x, int z, int surface)
    {
        for (var rift : rifts)
        {
            if (rift.top() > surface && rift.rect().inset(-PIER).holds(x, z))
                return true;
        }
        return false;
    }

    /**
     * The lightwells that open two floors or more, and the rifts, each cleaving down from its top through every deck and wall under it, a lightwell to
     * the floor over its lowest storey and a rift into the abyss.
     */
    private void planCuts()
    {
        for (var lightwell : lightwells)
        {
            var r = lightwell.rect();
            int floors = 0;
            for (var v : rects.near(r.x0(), r.z0(), r.x1(), r.z1()))
            {
                if (v.floored() && v.floorStorey() > lightwell.lowStorey() && v.floorStorey() <= lightwell.highStorey())
                    floors++;
            }
            if (floors >= 2)
                cuts.add(new Cut(r, lightwell.lowStorey() * STOREY, lightwell.highStorey() * STOREY + STOREY - PalatineVolumes.ROOF - 1, false));
        }
        for (var rift : rifts)
            cuts.add(new Cut(rift.rect(), Palatine.MIN_Y, rift.top(), true));
        for (var cut : cuts)
        {
            var r = cut.rect();
            for (int cz = Math.floorDiv(r.z0(), CUT_CELL); cz <= Math.floorDiv(r.z1(), CUT_CELL); cz++)
            {
                for (int cx = Math.floorDiv(r.x0(), CUT_CELL); cx <= Math.floorDiv(r.x1(), CUT_CELL); cx++)
                    cutGrid.computeIfAbsent(cellKey(cx, cz), key -> new ArrayList<>()).add(cut);
            }
        }
    }

    /**
     * Carves a cut, lights the lips of each deck it takes, and wherever it would part a floor in two, spans it with a bridge: across the middle, or across
     * each end of a ring round an opening. A rift's lips run its length; a lightwell is curbed all round at each storey.
     */
    private void cut(Cut cut)
    {
        var c = cut.rect();
        wells.add(PlanBox.of(c.x0(), cut.bottom(), c.z0(), c.x1(), cut.top(), c.z1(), AIR));
        if (!cut.rift())
        {
            for (int storey = Math.floorDiv(cut.bottom(), STOREY) + 1; storey * STOREY - 1 <= cut.top(); storey++)
                ring(detail, c.x0() - 1, c.z0() - 1, c.x1() + 1, c.z1() + 1, storey * STOREY - 1, LIGHT, PlanBox.INLAY);
            spots.add(new CellPlan.Spot(c.x0() - 3, Math.floorDiv(cut.top(), STOREY) * STOREY, (c.z0() + c.z1()) / 2, "lightwell"));
        }
        for (var v : rects.near(c.x0(), c.z0(), c.x1(), c.z1()))
        {
            if (!cut.takes(v))
                continue;
            int top = v.y0() - 1;
            if (cut.rift())
            {
                int axis = c.x1() - c.x0() >= c.z1() - c.z0() ? X : Z;
                int a0 = Math.max(c.along0(axis), v.along0(axis));
                int a1 = Math.min(c.along1(axis), v.along1(axis));
                for (int lip : new int[] { c.across0(axis) - 1, c.across1(axis) + 1 })
                {
                    if (lip >= v.across0(axis) && lip <= v.across1(axis))
                        detail.add(slab(axis, a0, top, lip, a1, top, lip, LIGHT, PlanBox.INLAY));
                }
            }
            for (var piece : pieces(v))
            {
                for (int axis = X; axis <= Z; axis++)
                {
                    boolean covers = c.along0(axis) <= piece.along0(axis) && c.along1(axis) >= piece.along1(axis);
                    boolean inside = c.across0(axis) > piece.across0(axis) && c.across1(axis) < piece.across1(axis);
                    if (!covers || !inside)
                        continue;
                    int across = (c.across0(axis) + c.across1(axis)) / 2;
                    int p = (piece.along0(axis) + piece.along1(axis)) / 2;
                    if (inOpening(v, axis == X ? p : across, axis == X ? across : p, 0))
                        continue;
                    int s0 = p - RIFT_SPAN / 2;
                    int s1 = s0 + RIFT_SPAN - 1;
                    spans.add(slab(axis, s0, v.y0() - DECK, c.across0(axis) - 1, s1, top, c.across1(axis) + 1, PalatineMaterial.DECK, PlanBox.SET));
                    detail.add(slab(axis, s0, top, c.across0(axis), s0, top, c.across1(axis), LIGHT, PlanBox.INLAY));
                    detail.add(slab(axis, s1, top, c.across0(axis), s1, top, c.across1(axis), LIGHT, PlanBox.INLAY));
                    spots.add(PalatineVolumes.at(axis, p, v.y0(), across, cut.rift() ? "rift" : "span"));
                }
            }
        }
    }

    /** A box given along and across an axis. */
    static PlanBox slab(int axis, int a0, int y0, int b0, int a1, int y1, int b1, PalatineMaterial material, int mode)
    {
        return axis == X ? PlanBox.of(a0, y0, b0, a1, y1, b1, material, mode) : PlanBox.of(b0, y0, a0, b1, y1, a1, material, mode);
    }

    /**
     * Where b's space cuts clean through a wall or the roof of a, the cut is framed in carved stone: jambs, lintel and sill; a gallery coming out into a
     * tall space through its wall is dressed at its mouth.
     */
    private void seams(Volume a, Volume b, VolumeOrnament ornament)
    {
        int bottom = a.bottom();
        int[][] slabs = {
                { a.x0() - WALL, bottom, a.z0() - WALL, a.x0() - 1, a.roof(), a.z1() + WALL, X },
                { a.x1() + 1, bottom, a.z0() - WALL, a.x1() + WALL, a.roof(), a.z1() + WALL, X },
                { a.x0() - WALL, bottom, a.z0() - WALL, a.x1() + WALL, a.roof(), a.z0() - 1, Z },
                { a.x0() - WALL, bottom, a.z1() + 1, a.x1() + WALL, a.roof(), a.z1() + WALL, Z },
                { a.x0() - WALL, a.y1() + 1, a.z0() - WALL, a.x1() + WALL, a.roof(), a.z1() + WALL, 2 },
        };
        PalatineMaterial carved = null;
        for (int index = 0; index < slabs.length; index++)
        {
            int[] slab = slabs[index];
            int cx0 = Math.max(slab[0], b.x0());
            int cy0 = Math.max(slab[1], b.y0());
            int cz0 = Math.max(slab[2], b.z0());
            int cx1 = Math.min(slab[3], b.x1());
            int cy1 = Math.min(slab[4], b.y1());
            int cz1 = Math.min(slab[5], b.z1());
            if (cx0 > cx1 || cy0 > cy1 || cz0 > cz1)
                continue;
            boolean through = switch (slab[6])
            {
                case X -> cx0 == slab[0] && cx1 == slab[3];
                case Z -> cz0 == slab[2] && cz1 == slab[5];
                default -> cy0 == slab[1] && cy1 == slab[4];
            };
            if (!through)
                continue;
            if (carved == null)
                carved = PalatineRandom.unit(PalatineRandom.hash(seed, PAIR_SALT, a.hash(), b.hash())) < LIT_SEAMS ? CARVED : CARVED_DARK;
            int fx0 = Math.max(slab[0], b.x0() - 1);
            int fy0 = Math.max(slab[1], b.y0() - 1);
            int fz0 = Math.max(slab[2], b.z0() - 1);
            int fx1 = Math.min(slab[3], b.x1() + 1);
            int fy1 = Math.min(slab[4], b.y1() + 1);
            int fz1 = Math.min(slab[5], b.z1() + 1);
            detail.add(PlanBox.of(fx0, fy0, fz0, fx1, fy1, fz1, carved, PlanBox.DRESS_STONE));
            if (index < 4)
                ornament.mouth(a, b, index, detail);
        }
    }

    // Processionals and reliquaries

    /**
     * The balcony past each processional's end toward the Seat, where that end comes out into nothing and no other space's shell nor any cut lies where
     * it would run, from a storey under its floor to well over a player's head.
     */
    private void planBalconies()
    {
        for (var v : volumes)
        {
            if (v.kind() != Kind.PROCESSIONAL || !near(v, Processional.BALCONY + WALL + 64))
                continue;
            int[] b = Processional.balcony(seed, v);
            if (!openEnd(v, Processional.seatAtHigh(seed) ? 1 : 0))
                continue;
            int y0 = v.y0() - DECK - STOREY;
            int y1 = v.y0() + 16;
            if (shells.any(b[0], b[1], b[2], b[3], other -> other != v && other.shellBottom() <= y1 && other.roof() >= y0))
                continue;
            boolean cut = false;
            for (var c : cutsNear(b[0], b[1], b[2], b[3]))
                cut |= c.bottom() <= y1 && c.top() >= y0;
            if (!cut)
                balconies.add(new int[] { b[0], b[1], b[2], b[3], v.y0() });
        }
    }

    /** Whether a pier, conduit or girder in this box would stand in a threshold's hall, on its road or before the Seat as seen from it. */
    boolean beforeSeat(int x0, int y0, int z0, int x1, int y1, int z1)
    {
        for (var threshold : thresholds)
        {
            if (threshold.closes(x0, y0, z0, x1, y1, z1, false))
                return true;
        }
        return false;
    }

    /** Whether any balcony, widened this much, meets the columns given. */
    boolean onBalcony(int x0, int z0, int x1, int z1, int margin)
    {
        for (int[] b : balconies)
        {
            if (b[0] - margin <= x1 && b[2] + margin >= x0 && b[1] - margin <= z1 && b[3] + margin >= z0)
                return true;
        }
        return false;
    }

    /** A balcony's deck, lit round its sides as every deck is, a green line along its lip, and a spot at its lip looking toward the Seat. */
    private void balcony(int[] b)
    {
        int floor = b[4];
        crossings.add(PlanBox.of(b[0], floor - DECK, b[1], b[2], floor - 1, b[3], PalatineMaterial.DECK));
        ring(detail, b[0], b[1], b[2], b[3], floor - 2, LIGHT, PlanBox.INLAY);
        ring(detail, b[0], b[1], b[2], b[3], floor - 1, MOSAIC_SLATE, PlanBox.DRESS_DECK);
        ring(detail, b[0] + 1, b[1] + 1, b[2] - 1, b[3] - 1, floor - 1, MOSAIC_GREEN, PlanBox.DRESS_DECK);
        int axis = PalatineSeat.axis(seed);
        int lip = Processional.seatAtHigh(seed) ? (axis == X ? b[2] : b[3]) - 3 : (axis == X ? b[0] : b[1]) + 3;
        int across = axis == X ? (b[1] + b[3]) / 2 : (b[0] + b[2]) / 2;
        spots.add(PalatineVolumes.at(axis, lip, floor, across, "balcony"));
    }

    /**
     * The colossi along each processional meeting the cell: a pair at each site, each standing where no other space's shell, no cut and no flight that
     * could be laid takes any of its room.
     */
    private void colossi()
    {
        for (var v : volumes)
        {
            if (v.kind() != Kind.PROCESSIONAL || !near(v, 0))
                continue;
            int axis = VolumeOrnament.longAxis(v);
            for (int site : Processional.sites(v, axis))
            {
                int u0 = site - Processional.COLOSSUS_HALF - Processional.SLIDE;
                int u1 = site + Processional.COLOSSUS_HALF + Processional.SLIDE - 1;
                if (axis == X ? !near(u0, v.z0(), u1, v.z1(), PIER) : !near(v.x0(), u0, v.x1(), u1, PIER))
                    continue;
                // The pair slides along together to the nearest stretch where both stand, else each to its own
                Integer both = null;
                for (int slide : Processional.SLIDES)
                {
                    if (both == null && colossusFits(new Processional.Colossus(v, axis, 0, site + slide)) && colossusFits(new Processional.Colossus(v, axis, 1, site + slide)))
                        both = slide;
                }
                for (int side = 0; side < 2; side++)
                {
                    Processional.Colossus colossus = null;
                    if (both != null)
                        colossus = new Processional.Colossus(v, axis, side, site + both);
                    else
                    {
                        for (int slide : Processional.SLIDES)
                        {
                            var candidate = new Processional.Colossus(v, axis, side, site + slide);
                            if (colossus == null && colossusFits(candidate))
                                colossus = candidate;
                        }
                    }
                    if (colossus == null)
                        continue;
                    int[] room = colossus.room();
                    colossi.add(colossus);
                    colossus.lay(statues);
                    spots.removeIf(spot -> HallWays.meets(new int[] { spot.x(), spot.y(), spot.z(), spot.x(), spot.y() + 1, spot.z() }, room));
                    spots.add(colossus.before());
                }
            }
        }
    }

    /** Whether no other space's shell, no cut and no flight that could be laid takes any of a colossus's room. */
    private boolean colossusFits(Processional.Colossus colossus)
    {
        var v = colossus.processional();
        int[] room = colossus.room();
        if (shells.any(room[0], room[2], room[3], room[5], other -> other != v && other.shellBottom() <= room[4] && other.roof() >= room[1]))
            return false;
        for (var c : cutsNear(room[0], room[2], room[3], room[5]))
        {
            if (c.bottom() <= room[4] && c.top() >= room[1])
                return false;
        }
        return !onConsidered(room);
    }

    /** Whether a box takes any of a colossus's room, so a pier from a deck hung over the processional stands clear of it. */
    private boolean onColossus(int x0, int y0, int z0, int x1, int y1, int z1)
    {
        int[] box = { x0, y0, z0, x1, y1, z1 };
        for (var colossus : colossi)
        {
            if (HallWays.meets(box, colossus.room()))
                return true;
        }
        return false;
    }

    /** Whether any flight that could be laid round the cell, laid or not, takes room in the box given, {x0, y0, z0, x1, y1, z1}. */
    private boolean onConsidered(int[] box)
    {
        for (var stair : considered)
        {
            if (stair.x0() - 1 > box[3] || stair.x1() + 1 < box[0] || stair.z0() - 1 > box[5] || stair.z1() + 1 < box[2])
                continue;
            for (int t = -1; t <= stair.past(); t++)
            {
                if (step(stair, t, 0) <= box[3] && box[0] <= step(stair, t, 3) && step(stair, t, 1) <= box[4] && box[1] <= step(stair, t, 4)
                        && step(stair, t, 2) <= box[5] && box[2] <= step(stair, t, 5))
                    return true;
            }
        }
        return false;
    }

    /** Lays a reliquary: its niche with the walls' openings, the rest over everything, its steps as a flight and a spot on its dais. */
    private void reliquary(Reliquary reliquary)
    {
        reliquaries.add(reliquary);
        reliquary.cut(walls);
        reliquary.lay(statues);
        int[] room = reliquary.room();
        spots.removeIf(spot -> HallWays.meets(new int[] { spot.x(), spot.y(), spot.z(), spot.x(), spot.y() + 1, spot.z() }, room));
        flights.add(reliquary.flight());
        spots.add(reliquary.spot());
    }

    // Cells

    /** The cell of a node, laid from the volumes round it. */
    static CellPlan cell(long key, NodePos node)
    {
        return cell(key, node, CONTEXT);
    }

    /** The cell of a node, laid from the volumes within {@code context} of it, which tests widen to show nothing further changes it. */
    static CellPlan cell(long key, NodePos node, int context)
    {
        var reserved = PalatineReserve.cell(key, node);
        if (reserved != null)
            return reserved;
        int minX = node.minX();
        int minZ = node.minZ();
        int maxX = node.maxX();
        int maxZ = node.maxZ();
        var field = PalatineVolumes.scatter(key, minX - context, minZ - context, maxX + context, maxZ + context);
        var settled = settle(field, v -> PalatineReach.fate(key, v));
        var planned = new ArrayList<Stair>();
        var placed = new ArrayList<SealedDoor>();
        for (int rz = PalatineReach.regionOf(minZ - STAIR_REACH); rz <= PalatineReach.regionOf(maxZ + STAIR_REACH); rz++)
        {
            for (int rx = PalatineReach.regionOf(minX - STAIR_REACH); rx <= PalatineReach.regionOf(maxX + STAIR_REACH); rx++)
            {
                var decisions = PalatineReach.of(key, rx, rz);
                for (var stair : decisions.stairs())
                {
                    if (!stair.low().meets(minX, minZ, maxX, maxZ, CROSSING_REACH))
                        continue;
                    var low = settled.fromOriginal().get(stair.low());
                    var high = settled.fromOriginal().get(stair.high());
                    var drawn = stair.on(low, high);
                    if (low != null && high != null && drawn.x1() >= minX - CROSSING_REACH && drawn.x0() <= maxX + CROSSING_REACH
                            && drawn.z1() >= minZ - CROSSING_REACH && drawn.z0() <= maxZ + CROSSING_REACH)
                        planned.add(drawn);
                }
                for (var door : decisions.doors())
                {
                    var gallery = settled.fromOriginal().get(door.gallery());
                    if (gallery != null && door.meets(minX, minZ, maxX, maxZ, DRESS_REACH))
                        placed.add(door.in(gallery));
                }
            }
        }
        planned.sort(Comparator.comparing(Stair::late).thenComparingLong(stair -> stair.low().order()).thenComparingLong(stair -> stair.high().order()));
        placed.sort(Comparator.comparingLong(door -> door.gallery().order()));
        var plan = new VolumePlan(key, true, minX, minZ, maxX, maxZ, settled, field.lightwells(), field.rifts());
        plan.spots.addAll(field.spots());
        plan.ways.addAll(NarrowWay.near(key, minX, minZ, maxX, maxZ));
        plan.lay(planned, placed);
        var spots = plan.spots.stream().filter(spot -> spot.x() >= minX && spot.x() <= maxX && spot.z() >= minZ && spot.z() <= maxZ).toList();
        var flights = plan.flights.stream().filter(flight -> meets(flight, minX, minZ, maxX, maxZ)).toList();
        var doors = plan.doors.stream().filter(door -> door.meets(minX, minZ, maxX, maxZ, 0)).toList();
        var spaces = settled.volumes().stream().filter(v -> v.kind() != Kind.TIER && v.meets(minX, minZ, maxX, maxZ, 0)).toList();
        var sleepers = plan.sleepers.stream().filter(sleeper -> sleeper.x() >= minX && sleeper.x() <= maxX && sleeper.z() >= minZ && sleeper.z() <= maxZ).toList();
        var reliquaries = plan.reliquaries.stream().map(Reliquary::site).filter(site -> site.x() >= minX && site.x() <= maxX && site.z() >= minZ && site.z() <= maxZ).toList();
        var steles = plan.steles.stream().filter(stele -> stele.x() >= minX && stele.x() <= maxX && stele.z() >= minZ && stele.z() <= maxZ).toList();
        var balances = plan.balances.stream().filter(balance -> balance.meets(minX, minZ, maxX, maxZ)).toList();
        var worn = plan.colossi.stream().map(Processional.Colossus::statue).filter(statue -> {
            double[] middle = statue.at(0, 0, 0);
            return middle[0] >= minX && middle[0] < maxX + 1 && middle[2] >= minZ && middle[2] < maxZ + 1;
        }).toList();
        return new CellPlan(node, plan.boxes(), spots, flights, doors, spaces, sleepers, reliquaries, steles, balances, worn, plan.sites, plan.ruins());
    }

    private static boolean meets(CellPlan.Flight flight, int minX, int minZ, int maxX, int maxZ)
    {
        int ex = flight.treadX(flight.rise() - 1, flight.width() - 1);
        int ez = flight.treadZ(flight.rise() - 1, flight.width() - 1);
        return Math.max(flight.x(), ex) >= minX && Math.min(flight.x(), ex) <= maxX && Math.max(flight.z(), ez) >= minZ && Math.min(flight.z(), ez) <= maxZ;
    }

    private static int find(int[] parent, int i)
    {
        while (parent[i] != i)
        {
            parent[i] = parent[parent[i]];
            i = parent[i];
        }
        return i;
    }

    private static void union(int[] parent, int a, int b)
    {
        parent[find(parent, a)] = find(parent, b);
    }
}
