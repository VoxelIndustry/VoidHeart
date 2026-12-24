package net.voxelindustry.voidheart.common.world.palatine;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

/**
 * The volumes the halls are carved from, scattered from the key on grids of their own. Halls, courts and wells lie on one grid; galleries on a finer
 * one, each starting inside the tall space nearest its point at a storey of its own and running out through whatever lies in its way, into the next
 * space ahead or out a length of their own, folding back over themselves a storey or two up or down, or turning; galleries cross them on a grid of
 * their own, and bays open off their sides on a finer one still. A loft is a hall hung half into a tall space. A scala is a gallery that climbs or
 * falls a storey at a time along its run. A shaft runs from the abyss to the world's top, crossed by a gallery at every storey or two. Lightwells drop
 * through floors, and rifts gash down from a storey high up into the abyss. Every pitch differs, so nothing lines up twice.
 * <p>
 * {@link #scatter} gives exactly the volumes that meet a window, whatever the window: each grid is walked far enough round it to find every volume
 * that could reach into it, and everything that volume depends on. Volumes keep one order wherever they are scattered from, the order they are laid in.
 */
public final class PalatineVolumes
{
    public static final int STOREY = Palatine.STOREY;
    public static final int DECK = Palatine.DECK;
    public static final int WALL = Palatine.WALL;
    public static final int ROOF = 4;
    public static final int LOWEST_FLOOR = -7;
    public static final int HIGHEST_ROOF = (Palatine.MAX_Y + 1) / Palatine.STOREY;

    public static final int X = 0;
    public static final int Z = 1;

    static final int HALL_PITCH = 232;
    static final int HALL_JITTER = 48;
    static final double HALL_ODDS = 0.9;
    static final double WELL_SHARE = 0.15;
    static final double COURT_SHARE = 0.10;
    /** Each storey of a tall space over its floor holds a tier, a ring of deck round its walls, this often, and no more than two storeys apart. */
    static final double TIER_ODDS = 0.5;

    static final int GALLERY_PITCH = 120;
    static final double GALLERY_ODDS = 0.85;
    static final int ANCHOR_REACH = 220;
    /** How far ahead a gallery looks for another space to run into. */
    static final int TARGET_REACH = 640;
    static final int CROSS_PITCH = 152;
    static final double CROSS_ODDS = 0.6;
    static final int CROSS_REACH = 96;
    static final int[] GALLERY_WIDTHS = { 20, 28, 36 };
    static final double FOLD_ODDS = 0.35;
    static final double TURN_ODDS = 0.25;

    static final int BAY_PITCH = 88;
    static final double BAY_ODDS = 0.55;
    static final int BAY_REACH = 40;

    static final int LIGHTWELL_PITCH = 152;
    static final double LIGHTWELL_ODDS = 0.5;

    /** How often a tall space has a loft hung half into it. */
    static final double LOFT_ODDS = 0.5;
    /** How often a gallery climbs or falls as a scala, and the shortest reach of one at each storey. */
    static final double SCALA_ODDS = 0.35;
    static final int SCALA_REACH = 96;
    /** How far each reach of a scala runs on over the next, room for the flight between them. */
    static final int SCALA_OVERLAP = STOREY + 24;
    /** Shafts from the abyss to the world's top, and how often each storey holds a gallery crossing one rather than the next. */
    static final int SHAFT_PITCH = 360;
    static final double SHAFT_ODDS = 0.7;
    static final double SHAFT_EVERY_STOREY = 0.6;
    static final int RIFT_PITCH = 280;
    static final double RIFT_ODDS = 0.5;
    /**
     * Processionals: one straight gallery a tile of this size, laid along the axis the Seat lies on, so one is always somewhere on the horizon pointing
     * the way to it; and how long, wide and tall one is.
     */
    static final int PROCESSIONAL_PITCH = 4096;
    static final double PROCESSIONAL_ODDS = 0.8;
    public static final int PROCESSIONAL_WIDTH = 64;
    public static final int PROCESSIONAL_STOREYS = 4;
    static final int PROCESSIONAL_SHORTEST = 1600;
    static final int PROCESSIONAL_LONGEST = 2800;

    /**
     * How far each kind of volume reaches from the point it is scattered from, and so how far round a window each grid is walked. A tall space or loft
     * stays within {@link #ANCHOR_SPREAD} of its hall's grid point; a gallery within {@link #GALLERY_SPREAD} of its point, its anchor within
     * {@link #ANCHOR_REACH} and the space it runs into within {@link #TARGET_REACH} past the anchor; a crossing gallery within {@link #CROSS_SPREAD}
     * of its point; a bay within {@link #BAY_SPREAD}.
     */
    private static final int ANCHOR_SPREAD = 300;
    private static final int GALLERY_SPREAD = 1450;
    private static final int CROSS_SPREAD = 500;
    private static final int BAY_SPREAD = 120;
    private static final int BAY_MARGIN = BAY_SPREAD;
    private static final int CROSS_MARGIN = BAY_MARGIN + BAY_REACH + CROSS_SPREAD;
    private static final int GALLERY_MARGIN = CROSS_MARGIN + CROSS_REACH + GALLERY_SPREAD;
    private static final int ANCHOR_MARGIN = GALLERY_MARGIN + GALLERY_SPREAD + ANCHOR_SPREAD;
    private static final int SHAFT_MARGIN = GALLERY_MARGIN + GALLERY_SPREAD + SHAFT_PITCH;
    private static final int RIFT_MARGIN = RIFT_PITCH + 16 * 28;

    private static final long HALL_SALT = 0x68616C6C566F6CL;
    private static final long GALLERY_SALT = 0x67616C6C566F6CL;
    private static final long BAY_SALT = 0x626179566F6C75L;
    private static final long LIGHTWELL_SALT = 0x7368616674566FL;
    static final long TIER_SALT = 0x74696572566F6CL;
    private static final long CROSS_SALT = 0x63726F7373566FL;
    private static final long LOFT_SALT = 0x6C6F6674566F6CL;
    private static final long RIFT_SALT = 0x72696674566F6CL;
    private static final long SHAFT_SALT = 0x7370696E65566FL;
    private static final long THRESHOLD_SALT = 0x7468726573686FL;
    private static final long PROCESSIONAL_SALT = 0x70726F6365737356L;
    private static final int[][] SPILLS = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 }, { 1, 1 }, { 1, -1 }, { -1, 1 }, { -1, -1 } };

    // The order volumes are laid in: by what scattered them, then the grid point, then which of its volumes
    private static final int HALL_TIERS = 0;
    private static final int LOFT_TIERS = 1;
    private static final int HALLS = 2;
    private static final int LOFTS = 3;
    private static final int SHAFTS = 4;
    private static final int SHAFT_GALLERIES = 5;
    private static final int GALLERIES = 6;
    private static final int CROSSES = 7;
    private static final int BAYS = 8;
    private static final int PROCESSIONALS = 9;
    // Then the thresholds' halls, by Threshold.ORDER, and the ways out of them
    private static final int THRESHOLD_WAYS = Threshold.ORDER + 1;

    public enum Kind
    {
        HALL, COURT, WELL, GALLERY, TURN, BAY,
        /** A ring of deck round a tall space's walls, at one of its storeys: its own interior is the space's above it. */
        TIER,
        /** A hall hung half into a tall space. */
        LOFT,
        /** One reach of a gallery climbing or falling a storey at a time. */
        SCALA,
        /** A shaft from the abyss to the world's top, crossed by galleries at storey after storey. */
        SHAFT,
        /** A gallery kilometres long on the axis the Seat lies on, its end toward the Seat opening onto a balcony, seated colossi along its walls. */
        PROCESSIONAL;

        public String id()
        {
            return name().toLowerCase(Locale.ROOT);
        }

        /** The kinds one can be stood in by name, for review. */
        public static List<Kind> visitable()
        {
            return List.of(HALL, COURT, WELL, LOFT, SHAFT, GALLERY, SCALA, BAY, PROCESSIONAL);
        }
    }

    /**
     * The air a volume holds, bounds inclusive, its deck under y0 when floored. A well and a shaft have no floor and reach down into the abyss.
     *
     * @param order where it comes in the order volumes are laid in, the same wherever it is scattered from
     */
    public record Volume(Kind kind, int x0, int y0, int z0, int x1, int y1, int z1, boolean floored, long order)
    {
        public int roof()
        {
            return y1 + ROOF;
        }

        /** The lowest its deck or its air goes: open to the abyss, it is carved down to the world's floor. */
        public int bottom()
        {
            return floored ? y0 - DECK : Palatine.MIN_Y;
        }

        /** The lowest of its air. */
        public int airBottom()
        {
            return floored ? y0 : Palatine.MIN_Y;
        }

        /** The lowest its shell goes: its deck's underside, or the world's floor. */
        public int shellBottom()
        {
            return floored ? y0 - DECK : Palatine.MIN_Y;
        }

        public int floorStorey()
        {
            return Math.floorDiv(y0, STOREY);
        }

        public int storeys()
        {
            return (roof() + 1 - y0) / STOREY;
        }

        public boolean holds(int x, int z)
        {
            return x >= x0 && x <= x1 && z >= z0 && z <= z1;
        }

        public boolean covers(int x, int z)
        {
            return x >= x0 - WALL && x <= x1 + WALL && z >= z0 - WALL && z <= z1 + WALL;
        }

        public int along0(int axis)
        {
            return axis == X ? x0 : z0;
        }

        public int along1(int axis)
        {
            return axis == X ? x1 : z1;
        }

        public int across0(int axis)
        {
            return axis == X ? z0 : x0;
        }

        public int across1(int axis)
        {
            return axis == X ? z1 : x1;
        }

        public int centreX()
        {
            return Math.floorDiv(x0 + x1, 2);
        }

        public int centreZ()
        {
            return Math.floorDiv(z0 + z1, 2);
        }

        /** Whether its shell, reached out this much further, meets the columns given. */
        public boolean meets(int minX, int minZ, int maxX, int maxZ, int reach)
        {
            return x0 - WALL - reach <= maxX && x1 + WALL + reach >= minX && z0 - WALL - reach <= maxZ && z1 + WALL + reach >= minZ;
        }

        double distanceTo(int x, int z)
        {
            int dx = Math.max(0, Math.max(x0 - x, x - x1));
            int dz = Math.max(0, Math.max(z0 - z, z - z1));
            return Math.hypot(dx, dz);
        }

        public long hash()
        {
            return PalatineRandom.hash(x0, y0, z0, x1, y1, z1, kind.ordinal());
        }

        /** This volume with its floor taken out, open down to the abyss as a well is. */
        Volume opened()
        {
            return new Volume(kind, x0, y0, z0, x1, y1, z1, false, order);
        }
    }

    public record Rect(int x0, int z0, int x1, int z1)
    {
        static Rect overlap(Volume a, Volume b)
        {
            int x0 = Math.max(a.x0(), b.x0());
            int z0 = Math.max(a.z0(), b.z0());
            int x1 = Math.min(a.x1(), b.x1());
            int z1 = Math.min(a.z1(), b.z1());
            return x0 > x1 || z0 > z1 ? null : new Rect(x0, z0, x1, z1);
        }

        static Rect overlap(Volume a, Rect b)
        {
            int x0 = Math.max(a.x0(), b.x0());
            int z0 = Math.max(a.z0(), b.z0());
            int x1 = Math.min(a.x1(), b.x1());
            int z1 = Math.min(a.z1(), b.z1());
            return x0 > x1 || z0 > z1 ? null : new Rect(x0, z0, x1, z1);
        }

        int width()
        {
            return x1 - x0 + 1;
        }

        int depth()
        {
            return z1 - z0 + 1;
        }

        Rect inset(int by)
        {
            return new Rect(x0 + by, z0 + by, x1 - by, z1 - by);
        }

        boolean holds(int x, int z)
        {
            return x >= x0 && x <= x1 && z >= z0 && z <= z1;
        }

        boolean meets(int minX, int minZ, int maxX, int maxZ)
        {
            return x0 <= maxX && x1 >= minX && z0 <= maxZ && z1 >= minZ;
        }

        int along0(int axis)
        {
            return axis == X ? x0 : z0;
        }

        int along1(int axis)
        {
            return axis == X ? x1 : z1;
        }

        int across0(int axis)
        {
            return axis == X ? z0 : x0;
        }

        int across1(int axis)
        {
            return axis == X ? z1 : x1;
        }
    }

    /** A shaft of air down through two floors or more, from the storey over the lowest to the highest. */
    public record Lightwell(Rect rect, int lowStorey, int highStorey)
    {
    }

    /** A gash long along its axis, open from the abyss up to its top. */
    public record Rift(int axis, Rect rect, int top)
    {
    }

    /**
     * Every volume, lightwell and rift meeting a window, the volumes in the order they are laid in, and the storeys one can stand on in each tall space
     * as scattered, before any is left out.
     */
    public record Field(List<Volume> volumes, Map<Volume, List<Integer>> levels, List<Lightwell> lightwells, List<Rift> rifts, List<CellPlan.Spot> spots)
    {
    }

    private PalatineVolumes()
    {
    }

    private static long order(int category, int i, int j, int sub)
    {
        return (long) category << 56 | ((long) (j + 0x800000) & 0xFFFFFF) << 32 | ((long) (i + 0x800000) & 0xFFFFFF) << 8 | (sub & 0xFF);
    }

    /** Every volume whose shell meets the columns given, every lightwell and rift meeting them, and where a player arriving might stand there. */
    public static Field scatter(long seed, int minX, int minZ, int maxX, int maxZ)
    {
        return new Scatter(seed).plan(minX, minZ, maxX, maxZ);
    }

    /** The processionals meeting the columns given, as {@link #scatter} finds them, without scattering anything else. */
    public static List<Volume> processionals(long seed, int minX, int minZ, int maxX, int maxZ)
    {
        var all = new ArrayList<Volume>();
        new Scatter(seed).processionals(minX, minZ, maxX, maxZ, all);
        return all.stream().filter(v -> v.meets(minX, minZ, maxX, maxZ, 0)).sorted(Comparator.comparingLong(Volume::order)).toList();
    }

    /** The wells whose middles lie in the columns given, as {@link #scatter} finds them, without scattering anything else. */
    static List<Volume> wells(long seed, int minX, int minZ, int maxX, int maxZ)
    {
        var scatter = new Scatter(seed);
        scatter.thresholds = Threshold.near(seed, minX - HALL_PITCH, minZ - HALL_PITCH, maxX + HALL_PITCH, maxZ + HALL_PITCH);
        var wells = new ArrayList<Volume>();
        for (int j = Math.floorDiv(minZ - HALL_JITTER, HALL_PITCH); j <= Math.floorDiv(maxZ + HALL_JITTER, HALL_PITCH) + 1; j++)
        {
            for (int i = Math.floorDiv(minX - HALL_JITTER, HALL_PITCH); i <= Math.floorDiv(maxX + HALL_JITTER, HALL_PITCH) + 1; i++)
            {
                var hall = scatter.hall(i, j);
                if (hall != null && hall.kind() == Kind.WELL && hall.centreX() >= minX && hall.centreX() <= maxX && hall.centreZ() >= minZ && hall.centreZ() <= maxZ
                        && !scatter.closed(hall))
                    wells.add(hall);
            }
        }
        return wells;
    }

    /** Volumes filed by the 64-block squares their shells reach, widened by a reach of their own. */
    static final class Index
    {
        private static final int CELL = 64;
        private final Long2ObjectOpenHashMap<List<Volume>> grid = new Long2ObjectOpenHashMap<>();
        private final int reach;

        Index(Collection<Volume> volumes, int reach)
        {
            this.reach = reach;
            for (var v : volumes)
            {
                for (int cz = Math.floorDiv(v.z0() - reach, CELL); cz <= Math.floorDiv(v.z1() + reach, CELL); cz++)
                {
                    for (int cx = Math.floorDiv(v.x0() - reach, CELL); cx <= Math.floorDiv(v.x1() + reach, CELL); cx++)
                        grid.computeIfAbsent(key(cx, cz), k -> new ArrayList<>()).add(v);
                }
            }
        }

        private static long key(int a, int b)
        {
            return ((long) a << 32) ^ (b & 0xFFFFFFFFL);
        }

        /** Every volume whose rect, widened by the index's reach, meets the columns given, in order. */
        List<Volume> near(int x0, int z0, int x1, int z1)
        {
            var found = new ArrayList<Volume>();
            for (int cz = Math.floorDiv(z0, CELL); cz <= Math.floorDiv(z1, CELL); cz++)
            {
                for (int cx = Math.floorDiv(x0, CELL); cx <= Math.floorDiv(x1, CELL); cx++)
                {
                    var list = grid.get(key(cx, cz));
                    if (list == null)
                        continue;
                    for (var v : list)
                    {
                        // Kept only from the first square both share, so none is found twice
                        int firstX = Math.max(Math.floorDiv(v.x0() - reach, CELL), Math.floorDiv(x0, CELL));
                        int firstZ = Math.max(Math.floorDiv(v.z0() - reach, CELL), Math.floorDiv(z0, CELL));
                        if (cx == firstX && cz == firstZ && v.x0() - reach <= x1 && v.x1() + reach >= x0 && v.z0() - reach <= z1 && v.z1() + reach >= z0)
                            found.add(v);
                    }
                }
            }
            found.sort(Comparator.comparingLong(Volume::order));
            return found;
        }

        /** Whether any volume whose rect, widened by the index's reach, meets the columns given passes the test. */
        boolean any(int x0, int z0, int x1, int z1, Predicate<Volume> test)
        {
            for (int cz = Math.floorDiv(z0, CELL); cz <= Math.floorDiv(z1, CELL); cz++)
            {
                for (int cx = Math.floorDiv(x0, CELL); cx <= Math.floorDiv(x1, CELL); cx++)
                {
                    var list = grid.get(key(cx, cz));
                    if (list == null)
                        continue;
                    for (var v : list)
                    {
                        if (v.x0() - reach <= x1 && v.x1() + reach >= x0 && v.z0() - reach <= z1 && v.z1() + reach >= z0 && test.test(v))
                            return true;
                    }
                }
            }
            return false;
        }
    }

    private static final class Scatter
    {
        private final long seed;
        private final Map<Volume, List<Integer>> levels = new HashMap<>();
        private final List<CellPlan.Spot> spots = new ArrayList<>();
        /** The thresholds near the window, whose halls are scattered with the rest and before whose sight nothing may stand. */
        private List<Threshold> thresholds = List.of();

        Scatter(long seed)
        {
            this.seed = seed;
        }

        /** Whether a volume would stand past the halls' end, or in a threshold's hall, on its road or before the Seat as seen from it, and so isn't scattered. */
        private boolean closed(Volume v)
        {
            if (PalatineReserve.past(v.x1()))
                return true;
            for (var threshold : thresholds)
            {
                if (threshold.closes(v))
                    return true;
            }
            return false;
        }

        Field plan(int minX, int minZ, int maxX, int maxZ)
        {
            // As far out as the furthest a volume met here may be scattered from, and reach
            int sight = ANCHOR_MARGIN + GALLERY_SPREAD;
            thresholds = Threshold.near(seed, minX - sight, minZ - sight, maxX + sight, maxZ + sight);
            var all = new ArrayList<Volume>();
            var halls = new ArrayList<Volume>();
            var hallGrid = new ArrayList<int[]>();
            for (int j = Math.floorDiv(minZ - ANCHOR_MARGIN, HALL_PITCH); j <= Math.floorDiv(maxZ + ANCHOR_MARGIN, HALL_PITCH); j++)
            {
                for (int i = Math.floorDiv(minX - ANCHOR_MARGIN, HALL_PITCH); i <= Math.floorDiv(maxX + ANCHOR_MARGIN, HALL_PITCH); i++)
                {
                    var hall = hall(i, j);
                    if (hall == null || closed(hall))
                        continue;
                    halls.add(hall);
                    hallGrid.add(new int[] { i, j });
                    levels.put(hall, standing(hall));
                }
            }
            for (var threshold : thresholds)
            {
                var hall = threshold.hall();
                if (!hall.meets(minX, minZ, maxX, maxZ, ANCHOR_MARGIN))
                    continue;
                halls.add(hall);
                hallGrid.add(new int[] { 0, 0 });
                levels.put(hall, List.of(hall.floorStorey()));
            }
            var anchors = new ArrayList<>(halls);
            var lofts = new ArrayList<Volume>();
            var loftGrid = new ArrayList<int[]>();
            for (int k = 0; k < halls.size(); k++)
            {
                int[] at = hallGrid.get(k);
                var loft = Threshold.isHall(halls.get(k)) ? null : loft(halls.get(k), at[0], at[1]);
                if (loft == null || closed(loft))
                    continue;
                lofts.add(loft);
                loftGrid.add(at);
                levels.put(loft, standing(loft));
            }
            anchors.addAll(lofts);
            var shaftGalleries = new ArrayList<Volume>();
            for (int j = Math.floorDiv(minZ - SHAFT_MARGIN, SHAFT_PITCH); j <= Math.floorDiv(maxZ + SHAFT_MARGIN, SHAFT_PITCH); j++)
            {
                for (int i = Math.floorDiv(minX - SHAFT_MARGIN, SHAFT_PITCH); i <= Math.floorDiv(maxX + SHAFT_MARGIN, SHAFT_PITCH); i++)
                {
                    int before = spots.size();
                    var own = new ArrayList<Volume>();
                    var shaft = shaft(i, j, own);
                    if (shaft == null)
                        continue;
                    if (closed(shaft))
                    {
                        spots.subList(before, spots.size()).clear();
                        continue;
                    }
                    anchors.add(shaft);
                    shaftGalleries.addAll(own);
                }
            }
            shaftGalleries.removeIf(this::closed);
            var anchorIndex = new Index(anchors, 0);

            var galleries = new ArrayList<Volume>();
            for (int j = Math.floorDiv(minZ - GALLERY_MARGIN, GALLERY_PITCH); j <= Math.floorDiv(maxZ + GALLERY_MARGIN, GALLERY_PITCH); j++)
            {
                for (int i = Math.floorDiv(minX - GALLERY_MARGIN, GALLERY_PITCH); i <= Math.floorDiv(maxX + GALLERY_MARGIN, GALLERY_PITCH); i++)
                    gallery(i, j, anchorIndex, galleries);
            }
            for (var threshold : thresholds)
            {
                if (threshold.hall().meets(minX, minZ, maxX, maxZ, GALLERY_MARGIN + TARGET_REACH))
                    waysOut(threshold, anchorIndex, galleries);
            }
            galleries.removeIf(this::closed);
            var legs = new ArrayList<Volume>();
            for (var v : shaftGalleries)
                legs.add(v);
            for (var v : galleries)
            {
                if (v.kind() == Kind.GALLERY)
                    legs.add(v);
            }
            var legIndex = new Index(legs, 0);
            var crosses = new ArrayList<Volume>();
            for (int j = Math.floorDiv(minZ - CROSS_MARGIN, CROSS_PITCH); j <= Math.floorDiv(maxZ + CROSS_MARGIN, CROSS_PITCH); j++)
            {
                for (int i = Math.floorDiv(minX - CROSS_MARGIN, CROSS_PITCH); i <= Math.floorDiv(maxX + CROSS_MARGIN, CROSS_PITCH); i++)
                    cross(i, j, legIndex, crosses);
            }
            crosses.removeIf(this::closed);
            var allLegs = new ArrayList<>(legs);
            allLegs.addAll(crosses);
            var allLegIndex = new Index(allLegs, 0);
            var bays = new ArrayList<Volume>();
            for (int j = Math.floorDiv(minZ - BAY_MARGIN, BAY_PITCH); j <= Math.floorDiv(maxZ + BAY_MARGIN, BAY_PITCH); j++)
            {
                for (int i = Math.floorDiv(minX - BAY_MARGIN, BAY_PITCH); i <= Math.floorDiv(maxX + BAY_MARGIN, BAY_PITCH); i++)
                {
                    var bay = bay(i, j, allLegIndex);
                    if (bay != null && !closed(bay))
                        bays.add(bay);
                }
            }

            // The tiers, only for the spaces that reach the window, since their storeys are all anything else needs of them
            for (int k = 0; k < halls.size(); k++)
                tiers(halls.get(k), HALL_TIERS, hallGrid.get(k), minX, minZ, maxX, maxZ, all);
            for (int k = 0; k < lofts.size(); k++)
                tiers(lofts.get(k), LOFT_TIERS, loftGrid.get(k), minX, minZ, maxX, maxZ, all);
            all.addAll(anchors);
            all.addAll(shaftGalleries);
            all.addAll(galleries);
            all.addAll(crosses);
            all.addAll(bays);
            processionals(minX, minZ, maxX, maxZ, all);
            var volumes = new ArrayList<Volume>();
            var kept = new HashMap<Volume, List<Integer>>();
            for (var v : all)
            {
                if (!v.meets(minX, minZ, maxX, maxZ, 0))
                    continue;
                volumes.add(v);
                var standing = levels.get(v);
                if (standing != null)
                    kept.put(v, standing);
            }
            volumes.sort(Comparator.comparingLong(Volume::order));

            var lightwells = new ArrayList<Lightwell>();
            for (int j = Math.floorDiv(minZ - LIGHTWELL_PITCH, LIGHTWELL_PITCH); j <= Math.floorDiv(maxZ, LIGHTWELL_PITCH); j++)
            {
                for (int i = Math.floorDiv(minX - LIGHTWELL_PITCH, LIGHTWELL_PITCH); i <= Math.floorDiv(maxX, LIGHTWELL_PITCH); i++)
                {
                    var lightwell = lightwell(i, j);
                    if (lightwell != null && !PalatineReserve.past(lightwell.rect().x1()) && lightwell.rect().meets(minX - WALL, minZ - WALL, maxX + WALL, maxZ + WALL)
                            && thresholds.stream().noneMatch(threshold -> threshold.cutBy(lightwell.rect(), (lightwell.highStorey() + 1) * STOREY)))
                        lightwells.add(lightwell);
                }
            }
            var rifts = new ArrayList<Rift>();
            for (int j = Math.floorDiv(minZ - RIFT_MARGIN, RIFT_PITCH); j <= Math.floorDiv(maxZ + RIFT_MARGIN, RIFT_PITCH); j++)
            {
                for (int i = Math.floorDiv(minX - RIFT_MARGIN, RIFT_PITCH); i <= Math.floorDiv(maxX + RIFT_MARGIN, RIFT_PITCH); i++)
                {
                    var rift = rift(i, j);
                    if (rift != null && !PalatineReserve.past(rift.rect().x1()) && rift.rect().meets(minX - WALL, minZ - WALL, maxX + WALL, maxZ + WALL)
                            && thresholds.stream().noneMatch(threshold -> threshold.cutBy(rift.rect(), rift.top())))
                        rifts.add(rift);
                }
            }
            var inside = spots.stream().filter(spot -> spot.x() >= minX && spot.x() <= maxX && spot.z() >= minZ && spot.z() <= maxZ).toList();
            return new Field(List.copyOf(volumes), kept, List.copyOf(lightwells), List.copyOf(rifts), inside);
        }

        /** A tall space: a hall several storeys high, a court larger still, or a well open to the abyss. */
        private Volume hall(int i, int j)
        {
            var random = new PalatineRandom(seed, HALL_SALT, i, j);
            if (!random.chance(HALL_ODDS))
                return null;
            int cx = i * HALL_PITCH + random.between(-HALL_JITTER, HALL_JITTER);
            int cz = j * HALL_PITCH + random.between(-HALL_JITTER, HALL_JITTER);
            double roll = PalatineRandom.unit(random.nextLong());
            long order = order(HALLS, i, j, 0);
            if (roll < WELL_SHARE)
            {
                int half = 8 * random.between(4, 8);
                int top = STOREY * random.between(4, 8) - ROOF - 1;
                return new Volume(Kind.WELL, cx - half, Palatine.MIN_Y, cz - half, cx + half - 1, top, cz + half - 1, false, order);
            }
            if (roll < WELL_SHARE + COURT_SHARE)
            {
                int halfX = 16 * random.between(6, 8);
                int halfZ = 16 * random.between(6, 8);
                return box(Kind.COURT, cx - halfX, cz - halfZ, cx + halfX - 1, cz + halfZ - 1, random.between(-5, -3), random.between(8, 11), order);
            }
            int halfA = 8 * random.between(5, 10);
            int halfB = 8 * random.between(6, 12);
            boolean turned = random.chance(0.5);
            int halfX = turned ? halfB : halfA;
            int halfZ = turned ? halfA : halfB;
            return box(Kind.HALL, cx - halfX, cz - halfZ, cx + halfX - 1, cz + halfZ - 1, random.between(-4, 0), random.between(5, 9), order);
        }

        /** The storeys one can stand on in a tall space: its floor, if it has one, and its tiers, never more than two storeys apart, the topmost a storey under its roof. */
        private List<Integer> standing(Volume hall)
        {
            var random = new PalatineRandom(seed, TIER_SALT, hall.hash());
            var standing = new ArrayList<Integer>();
            int first = hall.floored() ? hall.floorStorey() + 1 : -4;
            int last = (hall.y1() + 1) / STOREY - 2;
            int previous = hall.floored() ? hall.floorStorey() : first - 1;
            if (hall.floored())
                standing.add(hall.floorStorey());
            for (int storey = first; storey <= last; storey++)
            {
                if (!random.chance(TIER_ODDS) && storey - previous < 2 && !(storey == first && !hall.floored()))
                    continue;
                standing.add(storey);
                previous = storey;
            }
            return standing;
        }

        /** The tiers of a tall space reaching the window: one at each storey it stands at but its floor. */
        private void tiers(Volume hall, int category, int[] at, int minX, int minZ, int maxX, int maxZ, List<Volume> out)
        {
            if (!hall.meets(minX, minZ, maxX, maxZ, 0))
                return;
            int k = 0;
            for (int storey : levels.get(hall))
            {
                if (hall.floored() && storey == hall.floorStorey())
                    continue;
                out.add(new Volume(Kind.TIER, hall.x0(), storey * STOREY, hall.z0(), hall.x1(), hall.y1(), hall.z1(), true, order(category, at[0], at[1], k++)));
            }
        }

        /** A hall hung half into a tall space, its floor at one of the host's levels or a storey or two over its floor, spilling out past a side or a corner. */
        private Volume loft(Volume host, int i, int j)
        {
            var random = new PalatineRandom(seed, LOFT_SALT, host.hash());
            if (!random.chance(LOFT_ODDS))
                return null;
            int top = Math.floorDiv(host.roof() + 1, STOREY);
            int lowest = host.floored() ? host.floorStorey() + 1 : LOWEST_FLOOR;
            var floors = new ArrayList<Integer>();
            for (int storey : levels.get(host))
            {
                if (storey >= lowest && storey <= top - 2)
                    floors.add(storey);
            }
            if (host.floored())
            {
                for (int storey = lowest; storey <= Math.min(lowest + 1, top - 2); storey++)
                {
                    if (!floors.contains(storey))
                        floors.add(storey);
                }
            }
            if (floors.isEmpty())
                return null;
            int floor = floors.get(random.nextInt(floors.size()));
            int[] spill = SPILLS[random.nextInt(SPILLS.length)];
            int hostHalfX = (host.x1() - host.x0() + 1) / 2;
            int hostHalfZ = (host.z1() - host.z0() + 1) / 2;
            int halfX = 8 * Math.max(4, hostHalfX * random.between(45, 80) / 800);
            int halfZ = 8 * Math.max(4, hostHalfZ * random.between(45, 80) / 800);
            int cx = (host.x0() + host.x1() + 1) / 2 + spill[0] * (hostHalfX + halfX * random.between(-60, 10) / 100);
            int cz = (host.z0() + host.z1() + 1) / 2 + spill[1] * (hostHalfZ + halfZ * random.between(-60, 10) / 100);
            int storeys = Math.max(3, top - floor + random.between(-1, 3));
            return box(Kind.LOFT, cx - halfX, cz - halfZ, cx + halfX - 1, cz + halfZ - 1, floor, storeys, order(LOFTS, i, j, 0));
        }

        /**
         * A shaft from the abyss to the world's top, unfloored and roofed under the top, crossed by a gallery at every storey or every other one from
         * the lowest floor up, each turned across the one under it and running on out of the shaft either side.
         */
        private Volume shaft(int i, int j, List<Volume> out)
        {
            var random = new PalatineRandom(seed, SHAFT_SALT, i, j);
            if (!random.chance(SHAFT_ODDS))
                return null;
            int sizeX = 8 * random.between(8, 14);
            int sizeZ = 8 * random.between(8, 14);
            int x0 = i * SHAFT_PITCH + random.nextInt(SHAFT_PITCH - sizeX);
            int z0 = j * SHAFT_PITCH + random.nextInt(SHAFT_PITCH - sizeZ);
            var shaft = new Volume(Kind.SHAFT, x0, Palatine.MIN_Y, z0, x0 + sizeX - 1, Palatine.MAX_Y - ROOF, z0 + sizeZ - 1, false, order(SHAFTS, i, j, 0));
            var standing = new ArrayList<Integer>();
            int axis = random.nextInt(2);
            int storey = LOWEST_FLOOR;
            int k = 0;
            while (storey <= HIGHEST_ROOF - 2)
            {
                int next = storey + (random.chance(SHAFT_EVERY_STOREY) ? 1 : 2);
                int storeys = next > HIGHEST_ROOF - 2 ? 2 : next - storey + 1;
                int width = GALLERY_WIDTHS[random.nextInt(GALLERY_WIDTHS.length)];
                int half = width / 2;
                int centre = random.between(shaft.across0(axis) + half + 4, shaft.across1(axis) - half - 4);
                int from = shaft.along0(axis) - WALL - 16 * random.between(3, 10);
                int to = shaft.along1(axis) + WALL + 16 * random.between(3, 10);
                out.add(run(Kind.GALLERY, axis, from, to, centre - half, centre - half + width - 1, storey, storeys, order(SHAFT_GALLERIES, i, j, k++)));
                if (standing.isEmpty())
                    spots.add(at(axis, (shaft.along0(axis) + shaft.along1(axis)) / 2, storey * STOREY, centre, "shaft_foot"));
                standing.add(storey);
                storey = next;
                axis = 1 - axis;
            }
            levels.put(shaft, standing);
            return shaft;
        }

        /**
         * The processionals whose tiles lie near the window: each a straight gallery {@link #PROCESSIONAL_WIDTH} wide on the axis the Seat lies on, at a
         * storey near the arrival's, its line and ends on the world's 16-block grid so its bays and colossi fall on the walls' grid.
         */
        private void processionals(int minX, int minZ, int maxX, int maxZ, List<Volume> out)
        {
            int axis = PalatineSeat.axis(seed);
            int along0 = axis == X ? minX : minZ;
            int along1 = axis == X ? maxX : maxZ;
            int across0 = axis == X ? minZ : minX;
            int across1 = axis == X ? maxZ : maxX;
            for (int j = Math.floorDiv(along0 - WALL - PROCESSIONAL_PITCH, PROCESSIONAL_PITCH); j <= Math.floorDiv(along1 + WALL, PROCESSIONAL_PITCH); j++)
            {
                for (int i = Math.floorDiv(across0 - WALL - PROCESSIONAL_PITCH, PROCESSIONAL_PITCH); i <= Math.floorDiv(across1 + WALL, PROCESSIONAL_PITCH); i++)
                {
                    var processional = processional(axis, i, j);
                    if (processional != null && !PalatineReserve.past(processional.x1()))
                        out.add(processional);
                }
            }
        }

        /** The processional of one tile, {@code i} across the Seat's axis and {@code j} along it, or null. */
        private Volume processional(int axis, int i, int j)
        {
            var random = new PalatineRandom(seed, PROCESSIONAL_SALT, i, j);
            if (!random.chance(PROCESSIONAL_ODDS))
                return null;
            int length = 16 * random.between(PROCESSIONAL_SHORTEST / 16, PROCESSIONAL_LONGEST / 16);
            int start = j * PROCESSIONAL_PITCH + 16 * random.between(0, (PROCESSIONAL_PITCH - length) / 16);
            int across = i * PROCESSIONAL_PITCH + 16 * random.between(16, PROCESSIONAL_PITCH / 16 - 16);
            int floor = random.between(-3, 2);
            int half = PROCESSIONAL_WIDTH / 2;
            return run(Kind.PROCESSIONAL, axis, start, start + length - 1, across - half, across + half - 1, floor, PROCESSIONAL_STOREYS,
                    order(PROCESSIONALS, i, j, 0));
        }

        private Rift rift(int i, int j)
        {
            var random = new PalatineRandom(seed, RIFT_SALT, i, j);
            if (!random.chance(RIFT_ODDS))
                return null;
            int axis = random.nextInt(2);
            int length = 16 * random.between(10, 28);
            int width = 8 * random.between(2, 3);
            int a = (axis == X ? i : j) * RIFT_PITCH + random.nextInt(RIFT_PITCH) - length / 2;
            int b = (axis == X ? j : i) * RIFT_PITCH + random.nextInt(RIFT_PITCH - width);
            int top = STOREY * random.between(1, 8) + STOREY - ROOF - 1;
            var rect = axis == X ? new Rect(a, b, a + length - 1, b + width - 1) : new Rect(b, a, b + width - 1, a + length - 1);
            return new Rift(axis, rect, top);
        }

        private Lightwell lightwell(int i, int j)
        {
            var random = new PalatineRandom(seed, LIGHTWELL_SALT, i, j);
            if (!random.chance(LIGHTWELL_ODDS))
                return null;
            int size = 8 * random.between(2, 5);
            int x0 = i * LIGHTWELL_PITCH + random.nextInt(LIGHTWELL_PITCH - size);
            int z0 = j * LIGHTWELL_PITCH + random.nextInt(LIGHTWELL_PITCH - size);
            int high = random.between(-1, HIGHEST_ROOF - 3);
            int low = Math.max(LOWEST_FLOOR, high - random.between(3, 7));
            return new Lightwell(new Rect(x0, z0, x0 + size - 1, z0 + size - 1), low, high);
        }

        /** The tall space nearest a point within reach, the first in order of any as near. */
        private static Volume nearest(Index anchors, int x, int z)
        {
            Volume best = null;
            double distance = ANCHOR_REACH;
            for (var hall : anchors.near(x - ANCHOR_REACH, z - ANCHOR_REACH, x + ANCHOR_REACH, z + ANCHOR_REACH))
            {
                double d = hall.distanceTo(x, z);
                if (d < distance)
                {
                    distance = d;
                    best = hall;
                }
            }
            return best;
        }

        /**
         * A gallery from inside the tall space nearest its point, running out the way of the point into the next space ahead on a line both share, at a
         * storey one can stand on in both; or, with none ahead, out a length of its own, folding back on itself or turning at its end.
         */
        private void gallery(int i, int j, Index anchors, List<Volume> out)
        {
            var random = new PalatineRandom(seed, GALLERY_SALT, i, j);
            if (!random.chance(GALLERY_ODDS))
                return;
            int px = i * GALLERY_PITCH + random.nextInt(GALLERY_PITCH);
            int pz = j * GALLERY_PITCH + random.nextInt(GALLERY_PITCH);
            var anchor = nearest(anchors, px, pz);
            if (anchor == null)
                return;
            var parts = new Parts(GALLERIES, i, j, out);
            int axis = random.nextInt(2);
            int width = GALLERY_WIDTHS[random.nextInt(GALLERY_WIDTHS.length)];
            int half = width / 2;
            int along0 = anchor.along0(axis);
            int along1 = anchor.along1(axis);
            int dir = (axis == X ? px : pz) >= (along0 + along1) / 2 ? 1 : -1;
            if (random.chance(0.2))
                dir = -dir;
            Volume target = null;
            int nearest = TARGET_REACH;
            int lowAhead = dir > 0 ? along1 + 1 : along0 - TARGET_REACH - 1;
            int highAhead = dir > 0 ? along1 + TARGET_REACH + 1 : along0 - 1;
            int c0 = anchor.across0(axis) + half + 4;
            int c1 = anchor.across1(axis) - half - 4;
            var candidates = axis == X ? anchors.near(lowAhead, c0, highAhead, c1) : anchors.near(c0, lowAhead, c1, highAhead);
            for (var other : candidates)
            {
                if (other == anchor || Math.max(anchor.across0(axis), other.across0(axis)) + half + 4 > Math.min(anchor.across1(axis), other.across1(axis)) - half - 4)
                    continue;
                boolean ahead = dir > 0 ? other.along1(axis) > along1 + 16 : other.along0(axis) < along0 - 16;
                int gap = dir > 0 ? other.along0(axis) - along1 : along0 - other.along1(axis);
                if (ahead && Math.max(0, gap) < nearest)
                {
                    nearest = Math.max(0, gap);
                    target = other;
                }
            }
            int storeys = random.chance(0.15) ? 4 : random.between(2, 3);
            int start = random.chance(0.35) || along1 - along0 < 48 ? (dir > 0 ? along0 : along1) : random.between(along0 + 16, along1 - 16);
            int centre;
            int end;
            int floor;
            if (target != null)
            {
                int low = Math.max(anchor.across0(axis), target.across0(axis)) + half + 4;
                int high = Math.min(anchor.across1(axis), target.across1(axis)) - half - 4;
                centre = Math.clamp(8 * Math.round(random.between(low, high) / 8.0), low, high);
                end = dir > 0 ? random.between(target.along0(axis) + 16, Math.max(target.along0(axis) + 16, target.along1(axis) - 16))
                        : random.between(Math.min(target.along1(axis) - 16, target.along0(axis) + 16), target.along1(axis) - 16);
                if (random.chance(SCALA_ODDS) && scalaBetween(random, axis, start, end, centre - half, centre - half + width - 1, levels.get(anchor), levels.get(target), storeys, parts))
                    return;
                var shared = new ArrayList<>(levels.get(anchor));
                shared.retainAll(levels.get(target));
                var choices = shared.isEmpty() ? levels.get(anchor) : shared;
                floor = clampFloor(choices.isEmpty() ? anchor.floorStorey() : choices.get(random.nextInt(choices.size())), storeys);
            }
            else
            {
                int across0 = anchor.across0(axis);
                int across1 = anchor.across1(axis);
                centre = across1 - across0 + 1 < width + 16 || random.chance(0.5) ? (across0 + across1 + 1) / 2 : random.chance(0.5) ? across0 + half : across1 + 1 - half;
                end = start + dir * 16 * random.between(10, 28);
                var choices = levels.get(anchor);
                floor = clampFloor(choices.isEmpty() ? -2 : choices.get(random.nextInt(choices.size())), storeys);
                if (random.chance(SCALA_ODDS))
                {
                    int to = clampFloor(floor + random.between(1, 3) * (random.chance(0.5) ? 1 : -1), storeys);
                    if (to != floor)
                    {
                        int length = (Math.abs(to - floor) + 1) * 16 * random.between(6, 9);
                        scala(axis, start, start + dir * length, centre - half, centre - half + width - 1, floor, to, storeys, parts);
                        return;
                    }
                }
            }
            var leg = parts.add(Kind.GALLERY, axis, start, end, centre - half, centre - half + width - 1, floor, storeys);
            if (target != null)
                return;
            double shape = PalatineRandom.unit(random.nextLong());
            if (shape < FOLD_ODDS / (FOLD_ODDS + TURN_ODDS))
                fold(random, leg, axis, dir, end, centre, width, parts);
            else
                turn(random, leg, axis, dir, end, centre, width, parts);
        }

        /**
         * The ways out of a threshold's hall, which stands higher than most of what lies round it: from each of its walls beside the way to the Seat, into
         * the nearest space ahead that one can stand in level with it, or a scala's climb or fall from it.
         */
        private void waysOut(Threshold threshold, Index anchors, List<Volume> out)
        {
            var hall = threshold.hall();
            int axis = 1 - threshold.axis();
            var random = new PalatineRandom(seed, THRESHOLD_SALT, hall.hash());
            var parts = new Parts(THRESHOLD_WAYS, gridOf(hall.order() >>> 8), gridOf(hall.order() >>> 32), out);
            int width = GALLERY_WIDTHS[1];
            int half = width / 2;
            // Across the hall between the foot of the dais's flight and the mouth
            int a = threshold.along(Threshold.DAIS_DEPTH + Threshold.DAIS_RISE + 8 + half);
            int b = threshold.along(Threshold.DEPTH - 8 - half);
            var own = levels.get(hall);
            for (int dir : new int[] { -1, 1 })
            {
                int edge = dir > 0 ? hall.along1(axis) : hall.along0(axis);
                int ahead0 = dir > 0 ? edge + 1 : edge - TARGET_REACH;
                int ahead1 = dir > 0 ? edge + TARGET_REACH : edge - 1;
                int line0 = Math.min(a, b);
                int line1 = Math.max(a, b);
                var candidates = new ArrayList<>(axis == X ? anchors.near(ahead0, line0, ahead1, line1) : anchors.near(line0, ahead0, line1, ahead1));
                candidates.removeIf(other -> other.kind() == Kind.SHAFT || Threshold.isHall(other));
                candidates.sort(Comparator.<Volume>comparingInt(other -> dir > 0 ? other.along0(axis) - edge : edge - other.along1(axis)).thenComparingLong(Volume::order));
                for (var other : candidates)
                {
                    int low = Math.max(line0, other.across0(axis) + half + 4);
                    int high = Math.min(line1, other.across1(axis) - half - 4);
                    if (low > high || !way(random, axis, dir, edge, (low + high) / 2, width, own, other, parts))
                        continue;
                    break;
                }
            }
        }

        /** One way out of a threshold's hall into another space, level if it can be, or false if none can be laid between them. */
        private boolean way(PalatineRandom random, int axis, int dir, int edge, int centre, int width, List<Integer> own, Volume other, Parts parts)
        {
            int start = edge - dir * 24;
            int near = dir > 0 ? other.along0(axis) : other.along1(axis);
            int far = dir > 0 ? other.along1(axis) : other.along0(axis);
            int end = far - dir * 16;
            if ((end - near) * dir < 8 || (end - edge) * dir < 32)
                return false;
            int half = width / 2;
            var to = levels.get(other);
            if (to.contains(own.getFirst()))
            {
                parts.add(Kind.GALLERY, axis, start, end, centre - half, centre - half + width - 1, own.getFirst(), 2);
                return true;
            }
            return scalaBetween(random, axis, start, end, centre - half, centre - half + width - 1, own, to, 2, parts);
        }

        /** The grid place an order holds in its lowest 24 bits. */
        private static int gridOf(long bits)
        {
            return (int) (bits & 0xFFFFFF) - 0x800000;
        }

        /** The volumes one gallery point lays, numbered in the order they come. */
        private static final class Parts
        {
            private final int category;
            private final int i;
            private final int j;
            private final List<Volume> out;
            private int next;

            Parts(int category, int i, int j, List<Volume> out)
            {
                this.category = category;
                this.i = i;
                this.j = j;
                this.out = out;
            }

            Volume add(Kind kind, int axis, int from, int to, int across0, int across1, int floorStorey, int storeys)
            {
                var volume = run(kind, axis, from, to, across0, across1, floorStorey, storeys, order(category, i, j, next++));
                out.add(volume);
                return volume;
            }
        }

        /** A gallery across one already laid, through it whole: level with it as a crossing, or a storey or two over or under it. */
        private void cross(int i, int j, Index legs, List<Volume> out)
        {
            var random = new PalatineRandom(seed, CROSS_SALT, i, j);
            if (!random.chance(CROSS_ODDS))
                return;
            int px = i * CROSS_PITCH + random.nextInt(CROSS_PITCH);
            int pz = j * CROSS_PITCH + random.nextInt(CROSS_PITCH);
            Volume leg = null;
            double nearest = CROSS_REACH;
            for (var candidate : legs.near(px - CROSS_REACH, pz - CROSS_REACH, px + CROSS_REACH, pz + CROSS_REACH))
            {
                double distance = candidate.distanceTo(px, pz);
                if (distance < nearest)
                {
                    nearest = distance;
                    leg = candidate;
                }
            }
            if (leg == null)
                return;
            int legAxis = leg.x1() - leg.x0() >= leg.z1() - leg.z0() ? X : Z;
            int axis = 1 - legAxis;
            int width = GALLERY_WIDTHS[random.nextInt(GALLERY_WIDTHS.length)];
            int half = width / 2;
            if (leg.along1(legAxis) - leg.along0(legAxis) < width + 32)
                return;
            int centre = Math.clamp(8 * Math.round((legAxis == X ? px : pz) / 8.0), leg.along0(legAxis) + half + 16, leg.along1(legAxis) - half - 16);
            int dir = random.chance(0.5) ? 1 : -1;
            int start = dir > 0 ? leg.across0(legAxis) - 16 : leg.across1(legAxis) + 16;
            int storeys = random.between(2, 3);
            int[] deltas = { -1, 0, 0, 1, 2 };
            int floor = clampFloor(leg.floorStorey() + deltas[random.nextInt(deltas.length)], storeys);
            int end = start + dir * 16 * random.between(6, 20);
            out.add(run(Kind.GALLERY, axis, start, end, centre - half, centre - half + width - 1, floor, storeys, order(CROSSES, i, j, 0)));
        }

        /** A scala from a level of the space it starts in to another of the space it ends in, one to three storeys apart, if the run is long enough. */
        private boolean scalaBetween(PalatineRandom random, int axis, int start, int end, int across0, int across1, List<Integer> from, List<Integer> to, int storeys, Parts out)
        {
            var pairs = new ArrayList<int[]>();
            for (int a : from)
            {
                for (int b : to)
                {
                    int fa = clampFloor(a, storeys);
                    int fb = clampFloor(b, storeys);
                    int steps = Math.abs(fb - fa);
                    if (steps >= 1 && steps <= 3 && Math.abs(end - start) >= (steps + 1) * SCALA_REACH)
                        pairs.add(new int[] { fa, fb });
                }
            }
            if (pairs.isEmpty())
                return false;
            int[] pair = pairs.get(random.nextInt(pairs.size()));
            scala(axis, start, end, across0, across1, pair[0], pair[1], storeys, out);
            return true;
        }

        /**
         * A gallery from start to end climbing or falling a storey at a time: level reaches, each a storey from the last and running on over the next for
         * {@link #SCALA_OVERLAP}, where the higher one's deck hangs in the lower one's space and a flight climbs to it.
         */
        private void scala(int axis, int start, int end, int across0, int across1, int floorA, int floorB, int storeys, Parts out)
        {
            int steps = Math.abs(floorB - floorA);
            int sense = Integer.signum(floorB - floorA);
            int dir = end >= start ? 1 : -1;
            int total = Math.abs(end - start);
            for (int k = 0; k <= steps; k++)
            {
                int from = start + dir * (total * k / (steps + 1));
                int to = start + dir * (total * (k + 1) / (steps + 1)) + (k < steps ? dir * SCALA_OVERLAP : 0);
                out.add(Kind.SCALA, axis, from, to, across0, across1, floorA + sense * k, storeys);
            }
            spots.add(at(axis, start + dir * (total / (steps + 1) - 40), floorA * STOREY, (across0 + across1) / 2, "scala"));
        }

        /** Back alongside itself a storey or two up or down, overlapping it, sharing its wall or across a gap, joined at the end by a stair hall. */
        private void fold(PalatineRandom random, Volume leg, int axis, int dir, int end, int centre, int width, Parts out)
        {
            int half = width / 2;
            int widthB = GALLERY_WIDTHS[random.nextInt(GALLERY_WIDTHS.length)];
            int halfB = widthB / 2;
            int side = random.chance(0.5) ? 1 : -1;
            int offset = switch (random.nextInt(4))
            {
                case 0 -> half;
                case 1 -> width * 2 / 3;
                case 2 -> half + halfB + WALL;
                default -> half + halfB + 2 * WALL + 16;
            };
            int centreB = centre + side * offset;
            int storeysB = random.between(2, 3);
            int[] deltas = { -2, -1, 1, 2 };
            int floorB = clampFloor(leg.floorStorey() + deltas[random.nextInt(deltas.length)], storeysB);
            if (floorB == leg.floorStorey())
                floorB = clampFloor(floorB + 1, storeysB);
            int lengthB = 16 * Math.max(6, (leg.along1(axis) - leg.along0(axis) + 1) * random.between(5, 10) / 160);
            var back = out.add(Kind.GALLERY, axis, end, end - dir * lengthB, centreB - halfB, centreB - halfB + widthB - 1, floorB, storeysB);
            int rise = Math.abs(floorB - leg.floorStorey()) * STOREY;
            int low = Math.min(leg.floorStorey(), back.floorStorey());
            int top = Math.max(leg.roof(), back.roof());
            int across0 = Math.min(leg.across0(axis), back.across0(axis));
            int across1 = Math.max(leg.across1(axis), back.across1(axis));
            out.add(Kind.TURN, axis, end - dir * (rise + 24), end + dir * 8, across0, across1, low, (top + 1 - low * STOREY) / STOREY);
            spots.add(at(axis, end - dir * (rise / 2 + 12), low * STOREY, (across0 + across1) / 2, "fold"));
        }

        /** Off at a right angle from a stair hall at its end, level or a storey up or down. */
        private void turn(PalatineRandom random, Volume leg, int axis, int dir, int end, int centre, int width, Parts out)
        {
            int half = width / 2;
            int widthB = GALLERY_WIDTHS[random.nextInt(GALLERY_WIDTHS.length)];
            int halfB = widthB / 2;
            int storeysB = random.between(2, 3);
            int[] deltas = { -1, 0, 0, 1 };
            int floorB = clampFloor(leg.floorStorey() + deltas[random.nextInt(deltas.length)], storeysB);
            int rise = Math.abs(floorB - leg.floorStorey()) * STOREY;
            int bay = Math.max(rise + 32 + Math.max(half, halfB), Math.max(width, widthB) + 24);
            int side = random.chance(0.5) ? 1 : -1;
            int across0 = side > 0 ? centre - half - 4 : centre + half + 4 - bay;
            int across1 = side > 0 ? centre - half - 4 + bay : centre + half + 4;
            int middle = end - dir * (bay / 2);
            int lengthB = 16 * random.between(8, 22);
            var off = out.add(Kind.GALLERY, 1 - axis, centre, centre + side * lengthB, middle - halfB, middle - halfB + widthB - 1, floorB, storeysB);
            int low = Math.min(leg.floorStorey(), off.floorStorey());
            int top = Math.max(leg.roof(), off.roof());
            out.add(Kind.TURN, axis, end - dir * bay, end + dir * 8, across0, across1, low, (top + 1 - low * STOREY) / STOREY);
            spots.add(at(axis, middle, low * STOREY, (across0 + across1) / 2, "turn"));
        }

        private Volume bay(int i, int j, Index legs)
        {
            var random = new PalatineRandom(seed, BAY_SALT, i, j);
            if (!random.chance(BAY_ODDS))
                return null;
            int px = i * BAY_PITCH + random.nextInt(BAY_PITCH);
            int pz = j * BAY_PITCH + random.nextInt(BAY_PITCH);
            Volume best = null;
            int bestAxis = X;
            int bestSide = 0;
            int bestDistance = BAY_REACH;
            for (var leg : legs.near(px - BAY_REACH, pz - BAY_REACH, px + BAY_REACH, pz + BAY_REACH))
            {
                int axis = leg.x1() - leg.x0() >= leg.z1() - leg.z0() ? X : Z;
                int along = axis == X ? px : pz;
                int across = axis == X ? pz : px;
                if (along < leg.along0(axis) + 32 || along > leg.along1(axis) - 32)
                    continue;
                int below = leg.across0(axis) - across;
                int above = across - leg.across1(axis);
                int distance = Math.max(below, above);
                if (distance >= 0 && distance < bestDistance)
                {
                    bestDistance = distance;
                    best = leg;
                    bestAxis = axis;
                    bestSide = above >= 0 ? 1 : -1;
                }
            }
            if (best == null)
                return null;
            int axis = bestAxis;
            int floor = best.floorStorey();
            double level = PalatineRandom.unit(random.nextLong());
            if (level > 0.7)
                floor += level > 0.85 ? 1 : -1;
            boolean shifted = floor != best.floorStorey();
            int storeys = shifted ? random.between(2, 3) : random.between(1, best.storeys());
            floor = clampFloor(floor, storeys);
            int size = shifted ? 8 * random.between(6, 8) : 8 * random.between(3, 5);
            int depth = 8 * random.between(2, 4);
            int lowest = best.along0(axis) + size / 2 + 8;
            int highest = best.along1(axis) - size / 2 - 8;
            if (lowest > highest)
                return null;
            int along = Math.clamp(8 * Math.round((axis == X ? px : pz) / 8.0), lowest, highest);
            int across0 = bestSide > 0 ? best.across1(axis) : best.across0(axis) - WALL - depth;
            int across1 = bestSide > 0 ? best.across1(axis) + WALL + depth : best.across0(axis);
            return run(Kind.BAY, axis, along - size / 2, along + size / 2 - 1, across0, across1, floor, storeys, order(BAYS, i, j, 0));
        }
    }

    static int clampFloor(int floor, int storeys)
    {
        return Math.clamp(floor, LOWEST_FLOOR, HIGHEST_ROOF - storeys);
    }

    private static Volume box(Kind kind, int x0, int z0, int x1, int z1, int floorStorey, int storeys, long order)
    {
        int floor = Math.max(LOWEST_FLOOR, floorStorey);
        int height = Math.max(1, Math.min(storeys, HIGHEST_ROOF - floor));
        int y0 = floor * STOREY;
        return new Volume(kind, x0, y0, z0, x1, y0 + height * STOREY - ROOF - 1, z1, true, order);
    }

    private static Volume run(Kind kind, int axis, int from, int to, int across0, int across1, int floorStorey, int storeys, long order)
    {
        int a0 = Math.min(from, to);
        int a1 = Math.max(from, to);
        return axis == X ? box(kind, a0, across0, a1, across1, floorStorey, storeys, order) : box(kind, across0, a0, across1, a1, floorStorey, storeys, order);
    }

    /** A spot given along and across an axis. */
    static CellPlan.Spot at(int axis, int along, int y, int across, String kind)
    {
        return axis == X ? new CellPlan.Spot(along, y, across, kind) : new CellPlan.Spot(across, y, along, kind);
    }
}
