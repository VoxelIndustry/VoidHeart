package net.voxelindustry.voidheart.common.invasion.keep;

import it.unimi.dsi.fastutil.ints.Int2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.voxelindustry.voidheart.common.invasion.keep.apostle.HallUnmaking;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The fortress a keep raises round its tear, laid out from its seed alone: the keep over the tear, its halls four high and its top chamber holding the
 * tear, then the curtain wall with its towers and gatehouse, the spiked pits before it, the inner wall, barracks, forge and stores, and last the hangar.
 * Every piece is tagged with the stage it rises at, and pieces rise in the order they are listed. An {@link #outpost} is smaller: a tower of two halls
 * whose roof holds its beacon, in a low ring wall, both rising at once.
 * <p>
 * Places are relative to the tear's column, {@code y} 0 where feet stand on the courtyard, the ground at -1. The seed turns the whole a quarter at a time,
 * so the gate may face any way. A piece's cut never clears what an earlier piece built, and its blocks never replace them. Pure.
 */
public final class KeepPlan
{
    public static final int KEEP_HALF      = 6;
    /** From one hall's floor to the next: halls four high under a floor a block thick. */
    public static final int LEVEL_PITCH    = 5;
    public static final int HALLS          = 5;
    public static final int CHAMBER_FEET   = HALLS * LEVEL_PITCH;
    public static final int CHAMBER_HEIGHT = 7;
    public static final int KEEP_ROOF      = CHAMBER_FEET + CHAMBER_HEIGHT;
    public static final int TEAR_Y         = CHAMBER_FEET + 3;
    static final int        APRON          = 8;
    static final int        FOUNDATION     = 6;

    /** The curtain's outer face; it is {@link #CURTAIN_THICK} thick, its walk on top at {@link #WALK}. */
    public static final int CURTAIN       = 34;
    static final int        CURTAIN_THICK = 3;
    static final int        CURTAIN_INNER = CURTAIN - CURTAIN_THICK + 1;
    static final int        WALK          = 8;
    static final int        TOWER_HALF    = 4;
    static final int        TOWER_ROOF    = 14;
    static final int        GATE_HALF     = 6;
    static final int        GATE_ROOF     = 14;
    static final int        PASSAGE_TOP   = 4;
    /** The courtyard levelled inside the curtain, and how high it is cleared. */
    public static final int WARD          = CURTAIN_INNER - 1;
    static final int        CUT           = 24;
    static final int        CAUSEWAY_END  = CURTAIN + 10;
    /** How far out from the tear a sortie walks round the fortress, clear of the towers and past the pits. */
    public static final int OUTSIDE       = CURTAIN + 16;
    /** Where the walk up to the curtain's walk starts along each side, from the side's middle. */
    static final int        WALL_STAIR    = 8;

    static final int   PIT_ROW_NEAR = CURTAIN + 7;
    static final int   PIT_ROW_FAR  = CURTAIN + 11;
    static final int   PIT_STEP     = 6;
    static final int   PIT_DEPTH    = 3;
    public static final int REACH   = PIT_ROW_FAR + 2;

    static final int INNER       = 16;
    static final int INNER_TOP   = 5;

    /** An outpost's tower, its halls as the keep's. */
    public static final int OUTPOST_HALF  = 4;
    public static final int OUTPOST_HALLS = 2;
    /** Where feet stand on an outpost tower's roof, beside its beacon. */
    public static final int OUTPOST_TOP   = OUTPOST_HALLS * LEVEL_PITCH;
    /** An outpost's ring wall's outer face, and how high it stands to its merlons. */
    public static final int OUTPOST_RING  = 9;
    static final int        RING_TOP      = 3;
    static final int        OUTPOST_CUT   = 16;

    private static final int CACHED = 4;
    private static final Map<Long, KeepPlan> CACHE          = cache();
    private static final Map<Long, KeepPlan> OUTPOST_CACHE  = cache();

    private static Map<Long, KeepPlan> cache()
    {
        return new LinkedHashMap<>(CACHED, 0.75F, true)
        {
            @Override
            protected boolean removeEldestEntry(Map.Entry<Long, KeepPlan> eldest)
            {
                return size() > CACHED;
            }
        };
    }

    private final long                 seed;
    private final boolean              outpost;
    private final int                  turns;
    private final List<KeepPiece>      pieces    = new ArrayList<>();
    private final List<KeepPost>       posts     = new ArrayList<>();
    private final Int2IntOpenHashMap   composite = new Int2IntOpenHashMap();
    private volatile int[]             span;

    private KeepPlan(long seed, boolean outpost)
    {
        this.seed = seed;
        this.outpost = outpost;
        turns = (int) Math.floorMod(seed ^ seed >>> 29, 4L);
        if (outpost)
        {
            layOutpostTower();
            layOutpostRing();
            return;
        }
        layKeep();
        layCurtain();
        layPits();
        layCity();
        layHangar();
    }

    public static KeepPlan of(long seed)
    {
        synchronized (CACHE)
        {
            return CACHE.computeIfAbsent(seed, each -> new KeepPlan(each, false));
        }
    }

    /** The smaller fortress of an outpost a keep plants. */
    public static KeepPlan outpost(long seed)
    {
        synchronized (OUTPOST_CACHE)
        {
            return OUTPOST_CACHE.computeIfAbsent(seed, each -> new KeepPlan(each, true));
        }
    }

    /** A seed like another but turning its fortress a given number of quarters, its gate facing south, west, north or east. */
    public static long seedTurned(long seed, int turns)
    {
        return seed & ~3L | (turns ^ seed >>> 29) & 3L;
    }

    public boolean isOutpost()
    {
        return outpost;
    }

    public long seed()
    {
        return seed;
    }

    /** How many quarters clockwise the whole is turned from its gate facing south. */
    public int turns()
    {
        return turns;
    }

    /** The lowest and the highest block any of its pieces sets, from the ground. */
    public int[] span()
    {
        var known = span;
        if (known == null)
        {
            int bottom = 0, top = 0;
            for (var piece : pieces)
            {
                bottom = Math.min(bottom, piece.bottom());
                top = Math.max(top, piece.top());
            }
            span = known = new int[] { bottom, top };
        }
        return known;
    }

    public List<KeepPiece> pieces()
    {
        return Collections.unmodifiableList(pieces);
    }

    public List<KeepPost> posts()
    {
        return Collections.unmodifiableList(posts);
    }

    /** The code of the whole fortress's block at a place, every piece risen, read with {@link KeepBlock}, or 0 where it leaves the land alone. */
    public int code(int x, int y, int z)
    {
        return composite.get(pack(x, y, z));
    }

    /** How many of its pieces have risen by the start of a stage's own. */
    public int piecesBefore(KeepStage stage)
    {
        int count = 0;
        for (var piece : pieces)
        {
            if (piece.stage().compareTo(stage) < 0)
                count++;
        }
        return count;
    }

    /** Where an outpost's beacon stands, in the middle of its tower's roof. */
    public int[] beacon()
    {
        return new int[] { 0, OUTPOST_TOP, 0 };
    }

    /** Where feet stand before an outpost's gate, outside its ring wall, facing in. */
    public int[] outpostGate()
    {
        return turn(0, 0, OUTPOST_RING + 2);
    }

    /** Where the tear hangs in the top chamber. */
    public int[] tear()
    {
        return new int[] { 0, TEAR_Y, 0 };
    }

    /** Where feet stand on the causeway before the gate, facing in. */
    public int[] gate()
    {
        return turn(0, 0, CAUSEWAY_END - 2);
    }

    /** Where a sortie forms in the courtyard, a few steps inside the gatehouse, before it marches out. */
    public int[] muster()
    {
        return turn(0, 0, CURTAIN_INNER - 7);
    }

    /** The way out through the gate, one block along it. */
    public int[] outward()
    {
        return turn(0, 0, 1);
    }

    /** Where feet stand in the top chamber, beside the tear. */
    public int[] chamber()
    {
        return turn(0, CHAMBER_FEET, -3);
    }

    /** Where feet stand in the courtyard before the keep's door, facing in. */
    public int[] door()
    {
        return turn(0, 0, KEEP_HALF + 2);
    }

    /**
     * The way up the keep from before its door to the top chamber: in at the door, then the foot and the head of each hall's flight, ending beside the
     * tear. Each stop is near enough the last for a troop to find its way between them.
     */
    public List<int[]> climb()
    {
        var stops = new ArrayList<int[]>();
        stops.add(door());
        stops.add(turn(0, 0, KEEP_HALF - 2));
        int row = -(KEEP_HALF - 1);
        for (int level = 0; level < HALLS; level++)
        {
            int floor = level * LEVEL_PITCH;
            stops.add(turn(-5, floor, row, level & 3));
            stops.add(turn(1, floor + LEVEL_PITCH, row, level & 3));
        }
        stops.add(turn(0, CHAMBER_FEET, 2));
        return stops;
    }

    /** Whether a place, from the tear's column at the keep's base, lies in the top chamber where its holders stand. */
    public static boolean inChamber(double dx, double dy, double dz)
    {
        return Math.abs(dx) < KEEP_HALF && Math.abs(dz) < KEEP_HALF && dy >= CHAMBER_FEET - 0.5 && dy < KEEP_ROOF;
    }

    private int[] turn(int u, int y, int v)
    {
        return turn(u, y, v, 0);
    }

    private int[] turn(int u, int y, int v, int quarters)
    {
        int[] at = turned(u, v, turns + quarters);
        return new int[] { at[0], y, at[1] };
    }

    public static int[] turned(int u, int v, int quarters)
    {
        return switch (quarters & 3)
        {
            case 1 -> new int[] { -v, u };
            case 2 -> new int[] { -u, -v };
            case 3 -> new int[] { v, -u };
            default -> new int[] { u, v };
        };
    }

    public static int pack(int x, int y, int z)
    {
        return (x + 128 & 0xFF) << 16 | (z + 128 & 0xFF) << 8 | y + 64 & 0xFF;
    }

    public static int x(int packed)
    {
        return (packed >> 16 & 0xFF) - 128;
    }

    public static int z(int packed)
    {
        return (packed >> 8 & 0xFF) - 128;
    }

    public static int y(int packed)
    {
        return (packed & 0xFF) - 64;
    }

    // The keep

    private void layKeep()
    {
        var keep = new Laying("keep", KeepStage.KEEP, false);
        for (int u = -APRON; u <= APRON; u++)
        {
            for (int v = -APRON; v <= APRON; v++)
            {
                for (int h = 0; h <= KEEP_ROOF + 1; h++)
                    keep.put(u, h, v, KeepBlock.AIR.code());
                if (Math.abs(u) > KEEP_HALF || Math.abs(v) > KEEP_HALF)
                {
                    keep.put(u, -1, v, KeepBlock.PAVING.code());
                    keep.put(u, -2, v, KeepBlock.FOUNDATION.code());
                    keep.put(u, -3, v, KeepBlock.FOUNDATION.code());
                }
            }
        }

        for (int u = -KEEP_HALF; u <= KEEP_HALF; u++)
        {
            for (int v = -KEEP_HALF; v <= KEEP_HALF; v++)
            {
                for (int h = -FOUNDATION; h <= -2; h++)
                    keep.put(u, h, v, KeepBlock.FOUNDATION.code());
                boolean edge = Math.abs(u) == KEEP_HALF || Math.abs(v) == KEEP_HALF;
                boolean corner = Math.abs(u) == KEEP_HALF && Math.abs(v) == KEEP_HALF;
                keep.put(u, -1, v, (edge ? KeepBlock.MASONRY : KeepBlock.FLOOR).code());
                if (edge)
                {
                    for (int h = 0; h < KEEP_ROOF; h++)
                    {
                        var block = corner ? KeepBlock.TRIM
                                : h % LEVEL_PITCH == LEVEL_PITCH - 1 && h < CHAMBER_FEET ? KeepBlock.BAND : KeepBlock.MASONRY;
                        keep.put(u, h, v, block.code());
                    }
                    if ((u + v & 1) == 0)
                        keep.put(u, KEEP_ROOF + 1, v, KeepBlock.MASONRY.code());
                }
                else
                {
                    for (int level = 1; level <= HALLS; level++)
                        keep.put(u, level * LEVEL_PITCH - 1, v, KeepBlock.FLOOR.code());
                }
                keep.put(u, KEEP_ROOF, v, KeepBlock.MASONRY.code());
            }
        }

        for (int side = 0; side < 4; side++)
        {
            keep.turns = side;
            for (int level = 0; level < HALLS; level++)
            {
                for (int along : new int[] { -4, 4 })
                {
                    keep.put(along, level * LEVEL_PITCH + 1, -KEEP_HALF, KeepBlock.BARS.code());
                    keep.put(along, level * LEVEL_PITCH + 2, -KEEP_HALF, KeepBlock.BARS.code());
                }
            }
            for (int along = -2; along <= 2; along++)
            {
                for (int h = CHAMBER_FEET + 1; h <= CHAMBER_FEET + 4; h++)
                    keep.put(along, h, -KEEP_HALF, KeepBlock.AIR.code());
            }
            for (int h = CHAMBER_FEET; h < KEEP_ROOF; h++)
                keep.put(KEEP_HALF - 1, h, -(KEEP_HALF - 1), KeepBlock.PILLAR.code());
        }

        keep.turns = 0;
        for (int along = -1; along <= 1; along++)
        {
            for (int h = 0; h <= 3; h++)
                keep.put(along, h, KEEP_HALF, KeepBlock.AIR.code());
        }

        for (int level = 0; level < HALLS; level++)
            layFlight(keep, level, KEEP_HALF);

        for (int level = 0; level <= HALLS; level++)
        {
            int h = level == HALLS ? TEAR_Y : level * LEVEL_PITCH + 2;
            for (int side = 0; side < 4; side++)
            {
                keep.turns = side;
                keep.lamp(3, h, -(KEEP_HALF - 1), Compass.SOUTH);
            }
        }
        keep.turns = 0;

        for (int level = 0; level < HALLS; level++)
            post(KeepPost.Kind.HALL, KeepStage.KEEP, 2, level * LEVEL_PITCH, 2, Compass.SOUTH);
        post(KeepPost.Kind.KNIGHT, KeepStage.KEEP, 0, CHAMBER_FEET, -3, Compass.SOUTH);
        // The turret stands on the roof's corner over the gate, its merlon left out, so its beam clears the parapet down to the courtyard
        keep.put(KEEP_HALF, KEEP_ROOF + 1, KEEP_HALF, KeepBlock.AIR.code());
        post(KeepPost.Kind.TURRET, KeepStage.ARMAMENT, KEEP_HALF, KEEP_ROOF + 1, KEEP_HALF, Compass.SOUTH);
        keep.finish();
    }

    /**
     * The flight from one hall to the next, along the inside of a wall that turns a quarter each level, so the keep is climbed round. Each tread has three
     * blocks clear over it, the floor above opened where it would be closer, and the top one is set in the floor it leads onto. The opening is railed.
     */
    private void layFlight(Laying keep, int level, int half)
    {
        keep.turns = level & 3;
        int floor = level * LEVEL_PITCH;
        int row = -(half - 1);
        int start = -(half - 2);
        for (int step = 0; step < LEVEL_PITCH; step++)
            keep.put(start + step, floor + step, row, KeepBlock.STAIRS.code(Compass.EAST));
        for (int step = 1; step < LEVEL_PITCH - 1; step++)
            keep.put(start + step, floor + LEVEL_PITCH - 1, row, KeepBlock.AIR.code());
        for (int along = start; along <= start + 3; along++)
            keep.put(along, floor + LEVEL_PITCH, row + 1, KeepBlock.RAIL.code());
        keep.put(start, floor + LEVEL_PITCH, row, KeepBlock.RAIL.code());
        keep.turns = 0;
    }

    // An outpost

    /**
     * An outpost's tower: two halls climbed round as the keep's are, slit on the three sides away from its door, and a crenellated roof with its beacon
     * in the middle, a ballista on the corner over the door and a knight and a sentry keeping the beacon. The ground round it is paved out to its ring.
     */
    private void layOutpostTower()
    {
        var tower = new Laying("outpost_tower", KeepStage.KEEP, false);
        int apron = OUTPOST_RING - 1;
        int half = OUTPOST_HALF;
        for (int u = -apron; u <= apron; u++)
        {
            for (int v = -apron; v <= apron; v++)
            {
                for (int h = 0; h <= OUTPOST_CUT; h++)
                    tower.put(u, h, v, KeepBlock.AIR.code());
                if (Math.abs(u) > half || Math.abs(v) > half)
                {
                    tower.put(u, -1, v, KeepBlock.PAVING.code());
                    tower.put(u, -2, v, KeepBlock.FOUNDATION.code());
                    tower.put(u, -3, v, KeepBlock.FOUNDATION.code());
                }
            }
        }
        for (int u = -half; u <= half; u++)
        {
            for (int v = -half; v <= half; v++)
            {
                for (int h = -FOUNDATION; h <= -2; h++)
                    tower.put(u, h, v, KeepBlock.FOUNDATION.code());
                boolean edge = Math.abs(u) == half || Math.abs(v) == half;
                boolean corner = Math.abs(u) == half && Math.abs(v) == half;
                tower.put(u, -1, v, (edge ? KeepBlock.MASONRY : KeepBlock.FLOOR).code());
                if (edge)
                {
                    for (int h = 0; h < OUTPOST_TOP - 1; h++)
                    {
                        var block = corner ? KeepBlock.TRIM : h % LEVEL_PITCH == LEVEL_PITCH - 1 ? KeepBlock.BAND : KeepBlock.MASONRY;
                        tower.put(u, h, v, block.code());
                    }
                    tower.put(u, OUTPOST_TOP - 1, v, KeepBlock.MASONRY.code());
                    if ((u + v & 1) == 0)
                        tower.put(u, OUTPOST_TOP, v, KeepBlock.MASONRY.code());
                }
                else
                {
                    for (int level = 1; level < OUTPOST_HALLS; level++)
                        tower.put(u, level * LEVEL_PITCH - 1, v, KeepBlock.FLOOR.code());
                    tower.put(u, OUTPOST_TOP - 1, v, KeepBlock.ROOF.code());
                }
            }
        }
        // Slits on every side but the door's, the south once turned two quarters
        for (int side : new int[] { 0, 1, 3 })
        {
            tower.turns = side;
            for (int level = 0; level < OUTPOST_HALLS; level++)
            {
                tower.put(0, level * LEVEL_PITCH + 1, -half, KeepBlock.BARS.code());
                tower.put(0, level * LEVEL_PITCH + 2, -half, KeepBlock.BARS.code());
            }
        }
        tower.turns = 0;
        tower.door(half, -1, 1, 2, false);
        for (int level = 0; level < OUTPOST_HALLS; level++)
            layFlight(tower, level, half);

        tower.lamp(-2, 2, half - 1, Compass.NORTH);
        tower.lamp(2, 2, half - 1, Compass.NORTH);
        tower.lamp(-(half - 1), LEVEL_PITCH + 2, 0, Compass.EAST);
        tower.lamp(0, LEVEL_PITCH + 2, half - 1, Compass.NORTH);

        tower.put(0, OUTPOST_TOP, 0, KeepBlock.BEACON.code());
        for (int level = 0; level < OUTPOST_HALLS; level++)
            post(KeepPost.Kind.HALL, KeepStage.KEEP, 0, level * LEVEL_PITCH, 1, Compass.SOUTH);
        post(KeepPost.Kind.KNIGHT, KeepStage.KEEP, -2, OUTPOST_TOP, -2, Compass.SOUTH);
        post(KeepPost.Kind.SENTRY, KeepStage.KEEP, -2, OUTPOST_TOP, 2, Compass.SOUTH);
        // The ballista stands on the roof's corner over the door, its merlon left out, as the keep's turret does
        tower.put(half, OUTPOST_TOP, half, KeepBlock.AIR.code());
        post(KeepPost.Kind.BALLISTA, KeepStage.KEEP, half, OUTPOST_TOP, half, Compass.SOUTH);
        tower.finish();
    }

    /** An outpost's ring wall, low and crenellated, its gate before the tower's door held by two guards. */
    private void layOutpostRing()
    {
        var ring = new Laying("outpost_wall", KeepStage.KEEP, false);
        for (int u = -OUTPOST_RING; u <= OUTPOST_RING; u++)
        {
            for (int v = -OUTPOST_RING; v <= OUTPOST_RING; v++)
            {
                if (Math.max(Math.abs(u), Math.abs(v)) != OUTPOST_RING)
                    continue;
                boolean corner = Math.abs(u) == OUTPOST_RING && Math.abs(v) == OUTPOST_RING;
                for (int h = -3; h <= -1; h++)
                    ring.put(u, h, v, KeepBlock.FOUNDATION.code());
                for (int h = 0; h < RING_TOP; h++)
                    ring.put(u, h, v, (corner ? KeepBlock.TRIM : KeepBlock.MASONRY).code());
                if ((u + v & 1) == 0)
                    ring.put(u, RING_TOP, v, KeepBlock.MASONRY.code());
            }
        }
        for (int u = -1; u <= 1; u++)
        {
            for (int h = 0; h <= RING_TOP; h++)
                ring.put(u, h, OUTPOST_RING, KeepBlock.AIR.code());
            for (int v = OUTPOST_RING; v <= OUTPOST_RING + 2; v++)
                ring.put(u, -1, v, KeepBlock.PAVING.code());
        }
        post(KeepPost.Kind.GATE_GUARD, KeepStage.KEEP, -2, 0, OUTPOST_RING - 1, Compass.SOUTH);
        post(KeepPost.Kind.GATE_GUARD, KeepStage.KEEP, 2, 0, OUTPOST_RING - 1, Compass.SOUTH);
        ring.finish();
    }

    // The curtain

    private void layCurtain()
    {
        var courtyard = new Laying("courtyard", KeepStage.CURTAIN, false);
        for (int u = -WARD; u <= WARD; u++)
        {
            for (int v = -WARD; v <= WARD; v++)
            {
                courtyard.put(u, -1, v, KeepBlock.PAVING.code());
                courtyard.put(u, -2, v, KeepBlock.FOUNDATION.code());
                courtyard.put(u, -3, v, KeepBlock.FOUNDATION.code());
                for (int h = 0; h <= CUT; h++)
                    courtyard.put(u, h, v, KeepBlock.AIR.code());
            }
        }
        courtyard.finish();

        layGatehouse();
        for (int side = 0; side < 4; side++)
            layTower(side);
        for (int side = 0; side < 4; side++)
        {
            int[][] spans = side == 0
                    ? new int[][] { { GATE_HALF + 1, CURTAIN - TOWER_HALF - 1 }, { -(CURTAIN - TOWER_HALF - 1), -(GATE_HALF + 1) } }
                    : new int[][] { { 0, CURTAIN - TOWER_HALF - 1 }, { -(CURTAIN - TOWER_HALF - 1), -1 } };
            for (int[] span : spans)
                layWall(side, span[0], span[1]);
        }
    }

    private static final String[] SIDES = { "south", "west", "north", "east" };

    /** A stretch of the curtain along one side between two of its towers, its walk on top and, in its eastern half, the stair up to it. */
    private void layWall(int side, int from, int to)
    {
        var wall = new Laying("wall_" + SIDES[side] + (Math.max(from, to) > 0 ? "_right" : "_left"), KeepStage.CURTAIN, false);
        wall.turns = side;
        int low = Math.min(from, to);
        int high = Math.max(from, to);
        for (int u = low; u <= high; u++)
        {
            for (int v = CURTAIN_INNER; v <= CURTAIN; v++)
            {
                for (int h = -4; h <= -1; h++)
                    wall.put(u, h, v, KeepBlock.FOUNDATION.code());
                for (int h = 0; h < WALK; h++)
                    wall.put(u, h, v, KeepBlock.MASONRY.code());
                boolean parapet = v == CURTAIN;
                wall.put(u, WALK, v, (parapet ? KeepBlock.MASONRY : KeepBlock.FLOOR).code());
                if (parapet)
                {
                    wall.put(u, WALK + 1, v, KeepBlock.MASONRY.code());
                    if ((u & 1) == 0)
                        wall.put(u, WALK + 2, v, KeepBlock.MASONRY.code());
                }
                else
                {
                    for (int h = WALK + 1; h <= WALK + 4; h++)
                        wall.put(u, h, v, KeepBlock.AIR.code());
                }
            }
        }

        if (low <= WALL_STAIR && WALL_STAIR + WALK <= high)
        {
            int row = CURTAIN_INNER - 1;
            for (int step = 0; step <= WALK; step++)
            {
                int u = WALL_STAIR + step;
                for (int h = 0; h < step; h++)
                    wall.put(u, h, row, KeepBlock.MASONRY.code());
                wall.put(u, step, row, KeepBlock.STAIRS.code(Compass.EAST));
            }
            // A landing level with the walk, so the top stair leads straight onto a floor
            int landing = WALL_STAIR + WALK + 1;
            for (int h = 0; h < WALK; h++)
                wall.put(landing, h, row, KeepBlock.MASONRY.code());
            wall.put(landing, WALK, row, KeepBlock.FLOOR.code());
        }

        int lamp = high > 0 ? high - 5 : low + 5;
        wall.lamp(lamp, 5, CURTAIN_INNER - 1, Compass.NORTH);
        post(KeepPost.Kind.SENTRY, KeepStage.CURTAIN, (low + high) / 2, WALK + 1, CURTAIN_INNER + 1, Compass.SOUTH, side);
        wall.finish();
    }

    /**
     * A tower on a corner of the curtain: solid to the walk, a room at the walk's height with a door onto each stretch of wall it joins, and a stair up to
     * its roof, where its ballista stands.
     */
    private void layTower(int side)
    {
        var tower = new Laying("tower_" + SIDES[side], KeepStage.CURTAIN, false);
        tower.turns = side;
        int centre = CURTAIN;
        for (int p = -TOWER_HALF; p <= TOWER_HALF; p++)
        {
            for (int q = -TOWER_HALF; q <= TOWER_HALF; q++)
            {
                int u = centre + p;
                int v = centre + q;
                boolean edge = Math.abs(p) == TOWER_HALF || Math.abs(q) == TOWER_HALF;
                for (int h = -4; h <= -1; h++)
                    tower.put(u, h, v, KeepBlock.FOUNDATION.code());
                for (int h = 0; h < WALK; h++)
                    tower.put(u, h, v, KeepBlock.MASONRY.code());
                tower.put(u, WALK, v, (edge ? KeepBlock.BAND : KeepBlock.FLOOR).code());
                for (int h = WALK + 1; h < TOWER_ROOF; h++)
                    tower.put(u, h, v, (edge ? KeepBlock.MASONRY : KeepBlock.AIR).code());
                tower.put(u, TOWER_ROOF, v, (edge ? KeepBlock.MASONRY : KeepBlock.FLOOR).code());
                for (int h = TOWER_ROOF + 1; h <= TOWER_ROOF + 4; h++)
                    tower.put(u, h, v, KeepBlock.AIR.code());
                if (edge && (p + q & 1) == 0)
                    tower.put(u, TOWER_ROOF + 1, v, KeepBlock.MASONRY.code());
            }
        }
        for (int h = WALK + 1; h <= WALK + 3; h++)
        {
            tower.put(centre - TOWER_HALF, h, centre - 1, KeepBlock.AIR.code());
            tower.put(centre - 1, h, centre - TOWER_HALF, KeepBlock.AIR.code());
        }
        int row = centre + TOWER_HALF - 1;
        for (int step = 0; step <= TOWER_ROOF - WALK - 1; step++)
        {
            int u = centre - (TOWER_HALF - 1) + step;
            tower.put(u, WALK + 1 + step, row, KeepBlock.STAIRS.code(Compass.EAST));
            if (step >= 2 && step < TOWER_ROOF - WALK - 1)
                tower.put(u, TOWER_ROOF, row, KeepBlock.AIR.code());
        }
        tower.lamp(centre + TOWER_HALF - 1, WALK + 3, centre, Compass.WEST);
        // The ballista stands on the roof's outer corner, its merlon left out, so it lays clear of the parapet down the tower's face
        tower.put(centre + TOWER_HALF, TOWER_ROOF + 1, centre + TOWER_HALF, KeepBlock.AIR.code());
        post(KeepPost.Kind.BALLISTA, KeepStage.ARMAMENT, centre + TOWER_HALF, TOWER_ROOF + 1, centre + TOWER_HALF, Compass.SOUTH, side);
        tower.finish();
    }

    /** The gatehouse astride the curtain's south stretch: its passage four high under the portcullis, the walk through it and a causeway before it. */
    private void layGatehouse()
    {
        var gate = new Laying("gatehouse", KeepStage.CURTAIN, false);
        int near = CURTAIN_INNER - 3;
        int far = CURTAIN + 3;
        for (int u = -3; u <= 3; u++)
        {
            for (int v = far + 1; v <= CAUSEWAY_END; v++)
            {
                gate.put(u, -1, v, KeepBlock.PAVING.code());
                gate.put(u, -2, v, KeepBlock.FOUNDATION.code());
                gate.put(u, -3, v, KeepBlock.FOUNDATION.code());
                for (int h = 0; h <= 6; h++)
                    gate.put(u, h, v, KeepBlock.AIR.code());
            }
        }
        for (int u = -GATE_HALF; u <= GATE_HALF; u++)
        {
            for (int v = near; v <= far; v++)
            {
                boolean edge = Math.abs(u) == GATE_HALF || v == near || v == far;
                for (int h = -4; h <= -1; h++)
                    gate.put(u, h, v, KeepBlock.FOUNDATION.code());
                for (int h = 0; h <= GATE_ROOF; h++)
                    gate.put(u, h, v, (h == WALK && edge ? KeepBlock.BAND : KeepBlock.MASONRY).code());
                if (edge && (u + v & 1) == 0)
                    gate.put(u, GATE_ROOF + 1, v, KeepBlock.MASONRY.code());
            }
        }
        for (int u = -1; u <= 1; u++)
        {
            for (int v = near; v <= far; v++)
            {
                gate.put(u, -1, v, KeepBlock.PAVING.code());
                for (int h = 0; h <= PASSAGE_TOP; h++)
                    gate.put(u, h, v, KeepBlock.AIR.code());
            }
            gate.put(u, PASSAGE_TOP, CURTAIN + 1, KeepBlock.BARS.code());
        }
        for (int u = -GATE_HALF; u <= GATE_HALF; u++)
        {
            for (int v = CURTAIN_INNER; v < CURTAIN; v++)
            {
                for (int h = WALK + 1; h <= WALK + 3; h++)
                    gate.put(u, h, v, KeepBlock.AIR.code());
            }
        }
        for (int u : new int[] { -3, 3 })
        {
            gate.lamp(u, 3, far + 1, Compass.SOUTH);
            gate.lamp(u, 3, near - 1, Compass.NORTH);
        }
        for (int u : new int[] { -2, 2 })
        {
            post(KeepPost.Kind.GATE_GUARD, KeepStage.CURTAIN, u, 0, far + 2, Compass.SOUTH);
            post(KeepPost.Kind.GATE_GUARD, KeepStage.CURTAIN, u, 0, near - 2, Compass.NORTH);
        }
        // On the gatehouse roof's outer corner, between merlons, over the causeway
        gate.put(GATE_HALF, GATE_ROOF + 1, far, KeepBlock.AIR.code());
        post(KeepPost.Kind.TURRET, KeepStage.ARMAMENT, GATE_HALF, GATE_ROOF + 1, far, Compass.SOUTH);
        gate.finish();
    }

    // Arms

    /** Two staggered rows of spiked pits before each side of the curtain, leaving the causeway clear. */
    private void layPits()
    {
        for (int side = 0; side < 4; side++)
        {
            var pits = new Laying("pits_" + SIDES[side], KeepStage.ARMAMENT, true);
            pits.turns = side;
            int span = CURTAIN + TOWER_HALF - 1;
            for (int row = 0; row < 2; row++)
            {
                int v = row == 0 ? PIT_ROW_NEAR : PIT_ROW_FAR;
                int first = row == 0 ? 0 : PIT_STEP / 2;
                for (int u = first - span / PIT_STEP * PIT_STEP; u <= span; u += PIT_STEP)
                {
                    if (side == 0 && Math.abs(u) <= 4)
                        continue;
                    layPit(pits, u, v);
                }
            }
            pits.finish();
        }
    }

    private static void layPit(Laying pits, int centreU, int centreV)
    {
        for (int u = centreU - 2; u <= centreU + 2; u++)
        {
            for (int v = centreV - 2; v <= centreV + 2; v++)
            {
                boolean rim = Math.abs(u - centreU) == 2 || Math.abs(v - centreV) == 2;
                pits.put(u, -PIT_DEPTH - 1, v, KeepBlock.FOUNDATION.code());
                for (int h = -PIT_DEPTH; h <= -1; h++)
                    pits.put(u, h, v, (rim ? KeepBlock.MASONRY : h == -PIT_DEPTH ? KeepBlock.SPIKE : KeepBlock.AIR).code());
                if (!rim)
                {
                    for (int h = 0; h <= 3; h++)
                        pits.put(u, h, v, KeepBlock.AIR.code());
                }
            }
        }
    }

    // The city

    private void layCity()
    {
        for (int side = 0; side < 4; side++)
        {
            var wall = new Laying("inner_wall_" + SIDES[side], KeepStage.CITY, false);
            wall.turns = side;
            for (int u = -INNER; u <= INNER; u++)
            {
                for (int v = INNER - 1; v <= INNER; v++)
                {
                    for (int h = -3; h <= -1; h++)
                        wall.put(u, h, v, KeepBlock.FOUNDATION.code());
                    for (int h = 0; h <= INNER_TOP; h++)
                        wall.put(u, h, v, (h == INNER_TOP ? KeepBlock.TRIM : KeepBlock.MASONRY).code());
                    if (v == INNER && (u & 1) == 0)
                        wall.put(u, INNER_TOP + 1, v, KeepBlock.MASONRY.code());
                }
            }
            if (side == 0)
            {
                for (int u = -1; u <= 1; u++)
                {
                    for (int v = INNER - 1; v <= INNER; v++)
                    {
                        wall.put(u, -1, v, KeepBlock.PAVING.code());
                        for (int h = 0; h <= 3; h++)
                            wall.put(u, h, v, KeepBlock.AIR.code());
                    }
                }
                for (int u : new int[] { -3, 3 })
                    wall.lamp(u, 2, INNER - 2, Compass.NORTH);
                post(KeepPost.Kind.GATE_GUARD, KeepStage.CITY, -2, 0, INNER + 2, Compass.SOUTH);
                post(KeepPost.Kind.GATE_GUARD, KeepStage.CITY, 2, 0, INNER + 2, Compass.SOUTH);
            }
            wall.finish();
        }

        var barracks = building("barracks", KeepStage.CITY, 19, 29, -12, 12, 4);
        barracks.door(19, -1, 1, 2, true);
        for (int v : new int[] { -8, 0, 8 })
            barracks.lamp(28, 2, v, Compass.WEST);
        post(KeepPost.Kind.KNIGHT, KeepStage.CITY, 24, 0, -8, Compass.WEST);
        post(KeepPost.Kind.HALL, KeepStage.CITY, 24, 0, 0, Compass.WEST);
        post(KeepPost.Kind.HALL, KeepStage.CITY, 24, 0, 8, Compass.WEST);
        barracks.finish();

        var forge = building("forge", KeepStage.CITY, -29, -19, -9, 9, 6);
        forge.door(-19, -1, 1, 3, true);
        for (int u = -27; u <= -25; u++)
        {
            for (int v = -1; v <= 1; v++)
            {
                for (int h = 6; h <= 14; h++)
                    forge.put(u, h, v, (h == 14 ? KeepBlock.GRATING : KeepBlock.MASONRY).code());
            }
        }
        for (int v : new int[] { -6, 6 })
            forge.lamp(-28, 3, v, Compass.EAST);
        post(KeepPost.Kind.RAM, KeepStage.CITY, -24, 0, 12, Compass.EAST);
        forge.finish();

        for (int sign : new int[] { 1, -1 })
        {
            var store = building("store_" + (sign > 0 ? "east" : "west"), KeepStage.CITY, sign > 0 ? 6 : -13, sign > 0 ? 13 : -6, 20, 27, 4);
            store.door(sign * 6, 23, 24, 2, true);
            store.lamp(sign * 12, 2, 23, sign > 0 ? Compass.WEST : Compass.EAST);
            store.finish();
        }

        // The Apostle's court: screens standing in the keep's top hall, which it swings about as it folds the hall
        var court = new Laying("court", KeepStage.CITY, false);
        for (int[] cell : HallUnmaking.screenCells())
        {
            for (int height = 0; height < HallUnmaking.SCREEN_HEIGHT; height++)
                court.put(cell[0], HallUnmaking.FEET + height, cell[1], HallUnmaking.screenCode(height));
        }
        court.finish();
    }

    private void layHangar()
    {
        var hangar = building("hangar", KeepStage.HANGAR, -14, 14, -29, -19, 9);
        int front = -19;
        for (int u = -13; u <= 13; u++)
        {
            for (int h = 0; h <= 7; h++)
                hangar.put(u, h, front, KeepBlock.AIR.code());
        }
        for (int u = -14; u <= 14; u += 7)
        {
            for (int h = 0; h <= 8; h++)
                hangar.put(u, h, front, KeepBlock.PILLAR.code());
        }
        for (int bay : new int[] { -10, -4, 4, 10 })
        {
            hangar.lamp(bay, 6, -28, Compass.SOUTH);
            post(KeepPost.Kind.WYVERN_BAY, KeepStage.HANGAR, bay, 0, -24, Compass.SOUTH);
        }
        hangar.finish();
    }

    /** A hall with walls a block thick, floored at the ground and roofed at a height, slits along its long sides. */
    private Laying building(String name, KeepStage stage, int u0, int u1, int v0, int v1, int height)
    {
        var building = new Laying(name, stage, false);
        for (int u = u0; u <= u1; u++)
        {
            for (int v = v0; v <= v1; v++)
            {
                boolean edge = u == u0 || u == u1 || v == v0 || v == v1;
                building.put(u, -3, v, KeepBlock.FOUNDATION.code());
                building.put(u, -2, v, KeepBlock.FOUNDATION.code());
                building.put(u, -1, v, (edge ? KeepBlock.MASONRY : KeepBlock.FLOOR).code());
                for (int h = 0; h < height; h++)
                    building.put(u, h, v, (edge ? (u == u0 || u == u1) && (v == v0 || v == v1) ? KeepBlock.TRIM : KeepBlock.MASONRY : KeepBlock.AIR).code());
                building.put(u, height, v, KeepBlock.ROOF.code());
                if (edge && (u + v & 1) == 0)
                    building.put(u, height + 1, v, KeepBlock.MASONRY.code());
            }
        }
        boolean alongU = u1 - u0 >= v1 - v0;
        for (int at = (alongU ? u0 : v0) + 3; at <= (alongU ? u1 : v1) - 3; at += 4)
        {
            for (int side : alongU ? new int[] { v0, v1 } : new int[] { u0, u1 })
            {
                if (alongU)
                    building.put(at, 2, side, KeepBlock.BARS.code());
                else
                    building.put(side, 2, at, KeepBlock.BARS.code());
            }
        }
        return building;
    }

    private void post(KeepPost.Kind kind, KeepStage stage, int u, int y, int v, int facing)
    {
        post(kind, stage, u, y, v, facing, 0);
    }

    /** A post in the piece being laid, which must be finished after it. */
    private void post(KeepPost.Kind kind, KeepStage stage, int u, int y, int v, int facing, int side)
    {
        int[] at = turned(u, v, side + turns);
        posts.add(new KeepPost(kind, stage, pieces.size(), at[0], y, at[1], facing + side + turns & 3));
    }

    /** One piece being laid, in the frame of its gate facing south, turned by {@link #turns} more quarters for the side it is laying. */
    private final class Laying
    {
        private final String                    name;
        private final KeepStage                 stage;
        private final boolean                   sinks;
        private final Int2IntLinkedOpenHashMap  blocks = new Int2IntLinkedOpenHashMap();
        private final IntArrayList              lamps  = new IntArrayList();
        int turns;

        Laying(String name, KeepStage stage, boolean sinks)
        {
            this.name = name;
            this.stage = stage;
            this.sinks = sinks;
        }

        void put(int u, int h, int v, int code)
        {
            int quarters = turns + KeepPlan.this.turns;
            int[] at = turned(u, v, quarters);
            var block = KeepBlock.of(code);
            if (block == KeepBlock.STAIRS || block == KeepBlock.LAMP)
                code = KeepBlock.turned(code, quarters);
            int place = pack(at[0], h, at[1]);
            blocks.remove(place);
            blocks.put(place, code);
        }

        /** A lamp hung facing a way, so the wall behind it is the other way. */
        void lamp(int u, int h, int v, int facing)
        {
            put(u, h, v, KeepBlock.LAMP.code(facing));
            int[] at = turned(u, v, turns + KeepPlan.this.turns);
            lamps.add(pack(at[0], h, at[1]));
        }

        /** A doorway through a wall standing along v at u, or along u at v, from one place to another along it. */
        void door(int wall, int from, int to, int height, boolean wallAlongV)
        {
            for (int along = from; along <= to; along++)
            {
                for (int h = 0; h <= height; h++)
                {
                    if (wallAlongV)
                        put(wall, h, along, KeepBlock.AIR.code());
                    else
                        put(along, h, wall, KeepBlock.AIR.code());
                }
            }
        }

        void finish()
        {
            var places = new IntArrayList(blocks.size());
            var codes = new IntArrayList(blocks.size());
            int bottom = Integer.MAX_VALUE;
            int top = Integer.MIN_VALUE;
            for (var entry : blocks.int2IntEntrySet())
            {
                int place = entry.getIntKey();
                int code = entry.getIntValue();
                int earlier = composite.get(place);
                // A piece never undoes what an earlier one built, nor cuts again what one cleared
                if (earlier != 0 && (code == KeepBlock.AIR.code() || KeepBlock.of(earlier) != KeepBlock.AIR))
                    continue;
                composite.put(place, code);
                places.add(place);
                codes.add(code);
                if (code != KeepBlock.AIR.code())
                {
                    bottom = Math.min(bottom, y(place));
                    top = Math.max(top, y(place));
                }
            }
            var lit = new IntArrayList();
            for (int lamp : lamps)
            {
                if (KeepBlock.of(composite.get(lamp)) == KeepBlock.LAMP && places.contains(lamp))
                    lit.add(lamp);
            }
            if (bottom > top)
                bottom = top = 0;
            pieces.add(new KeepPiece(pieces.size(), name, stage, sinks, places.toIntArray(), codes.toIntArray(), lit.toIntArray(), bottom, top));
        }
    }

    /** Ways as {@code Compass} counts them, kept here so the plan stays apart from the Daedalus's. */
    static final class Compass
    {
        static final int NORTH = 0;
        static final int EAST  = 1;
        static final int SOUTH = 2;
        static final int WEST  = 3;

        private Compass()
        {
        }
    }
}
