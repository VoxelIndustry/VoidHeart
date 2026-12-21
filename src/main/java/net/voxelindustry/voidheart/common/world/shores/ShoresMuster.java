package net.voxelindustry.voidheart.common.world.shores;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

import static net.voxelindustry.voidheart.common.world.shores.ShoresBuild.*;

/**
 * A dominion's muster, where its pilgrim's army is made: a walled camp on terraces stepping up from the strand to the foot of the processional way. A road
 * runs from the tide's edge through the camp's gatehouse and up the terraces by flights of stairs cut into their walls, to a drill yard paved before the
 * way's first gate. Either side of the road each terrace holds barracks, pens dug as pits, or a kiln yard, three kilns to a muster, whose domes stand empty
 * for what the army is made in. Pure.
 * <p>
 * Like the citadel's, distances inland are {@code -z} and {@code u} is across from the axis; heights in the camp are {@code h}, up from the floor of the
 * terrace a column stands on.
 */
public final class ShoresMuster implements ShoresStructure
{
    // The road down to the sea
    /** Where the road ends, at the tide zone's edge. */
    public static final int ROAD_START    = ShoresTerrain.TIDE;
    public static final int ROAD_HALF     = 2;
    public static final int KERB          = ROAD_HALF + 1;
    static final int        SHOULDER      = 6;
    static final int        BLEND         = 8;
    static final int        CAUSEWAY_FILL = ShoresCitadel.CAUSEWAY_FILL;
    /** The pair of stelae standing where the road ends. */
    static final int        END_STELE_U   = 5;

    // The camp
    public static final int CAMP_START    = ShoresTerrain.STRAND + 16;
    /** The camp ends where the processional way starts. */
    public static final int CAMP_END      = ShoresCitadel.WAY_START;
    public static final int CAMP_HALF     = 64;
    /** Over how many blocks past its walls the land goes back to its own height. */
    public static final int CAMP_BLEND    = 12;
    static final int        WALL          = 2;
    static final int        WALL_TOP      = 3;
    static final int        CORNER        = 5;
    static final int        CORNER_TOP    = 7;
    /** The north wall stops short of the way's first gate, whose piers stand this far from the axis. */
    static final int        NORTH_OPEN    = ShoresCitadel.KERB + 1;
    static final int        GATE_TOWER_U0 = KERB, GATE_TOWER_U1 = KERB + 4, GATE_TOWER_TOP = 9;
    /** The gate's opening is its full width up to here, and closes a block each way per block up from there. */
    static final int        GATE_SPRING   = 4;
    static final int        GATE_TOP      = 7;
    static final int        YARD_DEPTH    = 40;
    static final int        YARD_HALF     = 36;
    static final int        YARD_STELE    = 8;
    static final int        TERRACE_MIN   = 30, TERRACE_MAX = 40;
    /** A terrace left shallower than this at the camp's south end is joined to the one north of it. */
    static final int        TERRACE_LEAST = 24;
    static final int        MAX_RISE      = 6;
    /** Ground left clear between a lot and its terrace's edges. */
    static final int        MARGIN        = 3;
    /** The lots either side of the road, across from the axis: a street runs between the kerb and the near edge. */
    public static final int LOT_NEAR      = KERB + 6;
    static final int        LOT_FAR       = CAMP_HALF - WALL - 3;

    // Barracks
    static final int BARRACK_DEPTH = 9, BARRACK_WALL_TOP = 5, BARRACK_MIN = 27, BARRACK_MAX = 45, BARRACK_ALLEY = 4;
    // Pens, dug as pits
    static final int        PIT = 9, PIT_GAP = 3;
    public static final int PIT_DEEP = 4;
    // Kilns
    public static final int KILNS = 3;
    static final int        KILN_YARD = 21, KILN_YARD_TOP = 3;
    /** The kiln, a bottle narrowing to its chimney, its radius at each height up from its floor; it is hollow a shell's width in, open up its flue. */
    private static final float[] DOME       = { 4.6F, 4.6F, 4.6F, 4.6F, 4.3F, 4.0F, 3.6F, 3.2F, 2.8F, 2.3F, 1.6F, 1.6F, 1.6F, 1.6F };
    private static final float   DOME_SHELL = 1.1F;
    /** How far from a kiln's hearth toward its yard's gate the outside of its dome's mouth lies. */
    public static final int      KILN_MOUTH = (int) Math.ceil(DOME[0]);
    static final int             DOME_RUNES = 2;
    public static final int      KILN_HEIGHT = DOME.length;
    /** One stain in this many on a pit's walls, and one rune in {@link ShoresCitadel#BLEED_ONE_IN} bleeding. */
    private static final int     STAIN_ONE_IN = 8;

    // Each column's built blocks are kept from LOW under its terrace's floor to HIGH over it
    static final int         LOW        = 10;
    static final int         HIGH       = 18;
    private static final int GRID_SOUTH = CAMP_START - 2;
    /** The gate's towers are square, standing out of the wall toward the sea. */
    private static final int GATE_TOWER_NORTH = GRID_SOUTH + GATE_TOWER_U1 - GATE_TOWER_U0;
    private static final int ROAD_BELOW = 16;

    private static final long MUSTER_SALT = 0x3057_E5L;

    /** A level stretch of the camp, inland from south to north inclusive, and the height feet stand at on it. */
    public record Terrace(int south, int north, int level)
    {
    }

    /** Where one of the army stands in a barrack, before a niche, in world coordinates: feet on the floor, facing across the hall, inland or seaward. */
    public record Stand(int x, int y, int z, boolean facingInland)
    {
    }

    /** What stands on a lot either side of the road. */
    public enum Lot
    {
        BARRACKS,
        PENS,
        KILN
    }

    private final ShoresPlan     plan;
    private final ShoresCitadel  citadel;
    private final int            dominion;
    private final int            axis;
    private final List<Terrace>  terraces;
    /** The terrace each depth inland of the camp stands on. */
    private final byte[]         terraceAt = new byte[CAMP_END - CAMP_START];
    /** Feet height on the road's axis, from {@link #ROAD_START} to the camp's end. */
    private final int[]          floor     = new int[CAMP_END - ROAD_START];
    private final List<int[]>    kilns     = new ArrayList<>();
    private final List<int[]>    pits      = new ArrayList<>();
    private final List<int[]>    barracks  = new ArrayList<>();
    private final List<Stand>    niches    = new ArrayList<>();
    private final List<Lot>      lots      = new ArrayList<>();
    private final byte[]         grid;

    ShoresMuster(ShoresPlan plan, ShoresCitadel citadel)
    {
        this.plan = plan;
        this.citadel = citadel;
        this.dominion = citadel.dominion();
        this.axis = citadel.axis();
        var random = new SplittableRandom(plan.seed() ^ MUSTER_SALT ^ dominion * 0x9E37_79B9L);
        terraces = layTerraces(random, citadel.floorAt(CAMP_END));
        for (int index = 0; index < terraces.size(); index++)
        {
            var terrace = terraces.get(index);
            for (int inland = terrace.south(); inland <= terrace.north(); inland++)
                terraceAt[inland - CAMP_START] = (byte) index;
        }
        layRoad();
        grid = new byte[(2 * CAMP_HALF + 1) * (CAMP_END - GRID_SOUTH) * (LOW + HIGH)];
        paint(random);
    }

    public int dominion()
    {
        return dominion;
    }

    public int axis()
    {
        return axis;
    }

    /** The camp's terraces from south to north, the drill yard last. */
    public List<Terrace> terraces()
    {
        return terraces;
    }

    /** What stands on each lot, two to a terrace below the yard, west then east. */
    public List<Lot> lots()
    {
        return Collections.unmodifiableList(lots);
    }

    /** Where each kiln stands, in world coordinates: x, feet y, z on its hearth's middle. */
    public List<int[]> kilns()
    {
        return copies(kilns);
    }

    /** The middle of each pen's floor, in world coordinates: x, feet y, z. */
    public List<int[]> pits()
    {
        return copies(pits);
    }

    /** The middle of each barrack's floor, in world coordinates: x, feet y, z. */
    public List<int[]> barracks()
    {
        return copies(barracks);
    }

    private static List<int[]> copies(List<int[]> places)
    {
        return places.stream().map(int[]::clone).toList();
    }

    /** Where the army stands before each niche of every barrack. */
    public List<Stand> niches()
    {
        return Collections.unmodifiableList(niches);
    }

    /** Where a player stands on the road before the camp's gate, in world coordinates: x, feet y, z. */
    public int[] beforeGate()
    {
        int inland = CAMP_START - 8;
        return new int[] { axis, floorAt(inland), -inland };
    }

    /**
     * Where a player stands in a kiln's yard, inside its gate and facing the kiln's mouth: x, feet y, z, and 1 if the mouth is east of them or -1 if west.
     */
    public int[] beforeKiln(int index)
    {
        var kiln = kilns.get(index);
        int sign = Integer.signum(kiln[0] - axis);
        return new int[] { axis + sign * (LOT_NEAR + 2), kiln[1], kiln[2], sign };
    }

    /** The height feet stand at on the road's axis at a depth inland, from the tide's edge to the drill yard's north end. */
    public int floorAt(int inland)
    {
        return floor[Math.clamp(inland, ROAD_START, CAMP_END - 1) - ROAD_START];
    }

    /** Whether the road climbs a step onto this depth inland from the one south of it. */
    public boolean rises(int inland)
    {
        return inland > ROAD_START && inland < CAMP_END && floorAt(inland) > floorAt(inland - 1);
    }

    /** The height feet stand at on the terrace a depth inland stands on, the lowest one south of the camp. */
    public int levelAt(int inland)
    {
        if (inland < CAMP_START)
            return terraces.getFirst().level();
        return terraces.get(terraceAt[Math.min(inland, CAMP_END - 1) - CAMP_START]).level();
    }

    // ---- The land under it

    @Override
    public int groundTop(int x, int z, int top)
    {
        int inland = -z;
        if (top == ShoresTerrain.NONE || inland < ROAD_START || inland >= CAMP_END)
            return top;
        int u = x - axis;
        int across = Math.abs(u);
        if (inland >= CAMP_START && across <= CAMP_HALF)
            return (across <= ROAD_HALF ? floorAt(inland) : levelAt(inland)) - 1;

        // Past its walls the land goes back to its own height, unless the camp stands well over it
        int out = Math.max(across - CAMP_HALF, CAMP_START - inland);
        if (out <= CAMP_BLEND)
        {
            int edge = levelAt(Math.max(inland, CAMP_START)) - 1;
            if (edge - top <= CAUSEWAY_FILL)
                top = Math.round(edge + (top - edge) * out / (float) (CAMP_BLEND + 1));
        }
        if (inland >= CAMP_START || across > SHOULDER + BLEND)
            return top;

        // The road down to the sea, levelled either side and blended back
        int road = floorAt(inland) - 1;
        if (across <= KERB)
            return road;
        if (road - top > CAUSEWAY_FILL)
            return top;
        if (across <= SHOULDER)
            return road;
        float share = (across - SHOULDER) / (float) (BLEND + 1);
        return Math.round(road + (top - road) * share);
    }

    @Override
    public ShoresBuild at(int x, int y, int z, int land)
    {
        int inland = -z;
        if (inland < ROAD_START || inland >= CAMP_END)
            return EMPTY;
        int u = x - axis;
        if (inland < GRID_SOUTH)
            return roadAt(u, inland, y, land);
        if (Math.abs(u) > CAMP_HALF)
            return EMPTY;
        int h = y - levelAt(inland);
        if (h < -LOW || h >= HIGH)
            return EMPTY;
        return ShoresBuild.of(grid[index(u, inland, h)]);
    }

    @Override
    public int[] builtSpan(int x, int z)
    {
        int inland = -z;
        if (inland < ROAD_START || inland >= CAMP_END)
            return null;
        int across = Math.abs(x - axis);
        if (inland >= GRID_SOUTH)
        {
            if (across > CAMP_HALF)
                return null;
            int level = levelAt(inland);
            return new int[] { level - LOW, level + HIGH - 1 };
        }
        if (across > END_STELE_U + 1)
            return null;
        int feet = floorAt(inland);
        return new int[] { feet - ROAD_BELOW, feet + ShoresCitadel.STELE_HEIGHT };
    }

    /** The muster's stone can be quarried, its kilns broken. */
    @Override
    public boolean sealed(int x, int z)
    {
        return false;
    }

    // ---- Laying out

    private float landAt(int x, int inland)
    {
        return ShoresTerrain.height(plan, x, -inland);
    }

    private int landTop(int x, int inland)
    {
        float height = landAt(x, inland);
        return Float.isNaN(height) ? ShoresTerrain.NONE : Math.round(height);
    }

    /**
     * The drill yard stands level with the way's first step, and each terrace south of it at the land's mean height over it, never higher than the one
     * north of it nor more than {@link #MAX_RISE} lower.
     */
    private List<Terrace> layTerraces(SplittableRandom random, int yardLevel)
    {
        var laid = new ArrayList<Terrace>();
        int level = yardLevel;
        laid.add(new Terrace(CAMP_END - YARD_DEPTH, CAMP_END - 1, level));
        int north = CAMP_END - YARD_DEPTH - 1;
        while (north >= CAMP_START)
        {
            int south = north - random.nextInt(TERRACE_MIN, TERRACE_MAX + 1) + 1;
            if (south - CAMP_START < TERRACE_LEAST)
                south = CAMP_START;
            level = Math.clamp(meanFeet(south, north, level), level - MAX_RISE, level);
            laid.add(new Terrace(south, north, level));
            north = south - 1;
        }
        Collections.reverse(laid);
        return List.copyOf(laid);
    }

    private int meanFeet(int south, int north, int fallback)
    {
        float sum = 0;
        int count = 0;
        for (int inland = south; inland <= north; inland += 4)
        {
            for (int u = -CAMP_HALF; u <= CAMP_HALF; u += 4)
            {
                float height = landAt(axis + u, inland);
                if (!Float.isNaN(height))
                {
                    sum += height;
                    count++;
                }
            }
        }
        return count == 0 ? fallback : Math.round(sum / count) + 1;
    }

    /**
     * In the camp the road is each terrace's floor, climbed onto by a flight cut into the terrace's south edge. South of it, down to the sea, it follows the
     * land, never more than a step a block, cutting through the dunes and standing on a causeway over the hollows.
     */
    private void layRoad()
    {
        for (int index = 0; index < terraces.size(); index++)
        {
            var terrace = terraces.get(index);
            int rise = rise(index);
            for (int inland = terrace.south(); inland <= terrace.north(); inland++)
            {
                int step = inland - terrace.south();
                floor[inland - ROAD_START] = step < rise ? terrace.level() - rise + 1 + step : terrace.level();
            }
        }
        int feet = terraces.getFirst().level();
        for (int inland = CAMP_START - 1; inland >= ROAD_START; inland--)
        {
            feet = Math.clamp(feetOnRoad(inland), feet - 1, feet);
            floor[inland - ROAD_START] = feet;
        }
    }

    /** How far a terrace stands over the one south of it. */
    private int rise(int index)
    {
        return index == 0 ? 0 : terraces.get(index).level() - terraces.get(index - 1).level();
    }

    /** Where feet would stand on the land across the road's paving, the highest. */
    private int feetOnRoad(int inland)
    {
        int best = Integer.MIN_VALUE;
        for (int u = -ROAD_HALF; u <= ROAD_HALF; u++)
        {
            float height = landAt(axis + u, inland);
            if (!Float.isNaN(height))
                best = Math.max(best, Math.round(height) + 1);
        }
        return best == Integer.MIN_VALUE ? ShoresTerrain.STRAND_TOP + 1 : best;
    }

    /** The road south of the camp: paving between kerbs, walled where it stands on a causeway, two stelae where it ends. */
    private ShoresBuild roadAt(int u, int inland, int y, int land)
    {
        int across = Math.abs(u);
        int feet = floorAt(inland);
        int top = feet - 1;
        int h = y - feet;
        if (across <= ROAD_HALF)
            return y == top ? (rises(inland) ? STAIR : FLAGSTONE) : EMPTY;
        if (across == KERB)
        {
            if (y == top)
                return ASHLAR;
            boolean causeway = land != ShoresTerrain.NONE && top - land > CAUSEWAY_FILL;
            if (causeway && y < top && y >= land - 1)
                return ASHLAR;
            if (causeway && h == 0)
                return ASHLAR;
            return EMPTY;
        }
        if (inland < ROAD_START + 2 && (across == END_STELE_U || across == END_STELE_U + 1))
        {
            if (h < -1 || h >= ShoresCitadel.STELE_HEIGHT)
                return EMPTY;
            if (across == END_STELE_U && h >= ShoresCitadel.RUNE_LOW && h <= ShoresCitadel.RUNE_HIGH)
                return RUNE;
            return ASHLAR;
        }
        return EMPTY;
    }

    // ---- The grid

    private static int index(int u, int inland, int h)
    {
        return (u + CAMP_HALF) + (2 * CAMP_HALF + 1) * ((inland - GRID_SOUTH) + (CAMP_END - GRID_SOUTH) * (h + LOW));
    }

    private void set(int u, int inland, int h, ShoresBuild build)
    {
        if (Math.abs(u) > CAMP_HALF || inland < GRID_SOUTH || inland >= CAMP_END || h < -LOW || h >= HIGH)
            throw new IllegalStateException("Muster block out of its grid at " + u + ", " + inland + ", " + h);
        grid[index(u, inland, h)] = (byte) build.ordinal();
    }

    private ShoresBuild get(int u, int inland, int h)
    {
        return ShoresBuild.of(grid[index(u, inland, h)]);
    }

    private void box(int u0, int u1, int i0, int i1, int h0, int h1, ShoresBuild build)
    {
        for (int h = h0; h <= h1; h++)
            for (int inland = i0; inland <= i1; inland++)
                for (int u = Math.min(u0, u1); u <= Math.max(u0, u1); u++)
                    set(u, inland, h, build);
    }

    /** A box on one side of the road, {@code a} measured out from the axis on that side. */
    private void side(int sign, int a0, int a1, int i0, int i1, int h0, int h1, ShoresBuild build)
    {
        box(sign * a0, sign * a1, i0, i1, h0, h1, build);
    }

    /** A cap over a tower, stepping in a block every two up, to a point. */
    private void cap(int u0, int u1, int i0, int i1, int base)
    {
        for (int step = 0; ; step++)
        {
            int inset = step / 2 + 1;
            if (u0 + inset > u1 - inset || i0 + inset > i1 - inset)
            {
                // Rounded down either side of the middle, so towers west of the axis end in a point like those east of it
                int u = Math.floorDiv(u0 + u1, 2);
                int along = Math.floorDiv(i0 + i1, 2);
                box(u, Math.floorDiv(u0 + u1 + 1, 2), along, Math.floorDiv(i0 + i1 + 1, 2), base + step, base + step + 1, ASHLAR);
                return;
            }
            box(u0 + inset, u1 - inset, i0 + inset, i1 - inset, base + step, base + step, ASHLAR);
        }
    }

    private float roll(int u, int inland, int salt)
    {
        return ShoresNoise.hash(axis + u, inland * 131 + salt, plan.seed() + 67);
    }

    /** Black blood run down the stone under a rune, from some of them. */
    private void bleed(int u, int inland, int h)
    {
        float roll = roll(u, inland, h);
        if (roll * ShoresCitadel.BLEED_ONE_IN >= 1)
            return;
        int reach = 1 + (int) (roll * ShoresCitadel.BLEED_ONE_IN * 3);
        for (int step = 1; step <= reach && h - step >= 0; step++)
            set(u, inland, h - step, step == reach || h - step == 0 ? BLED_END : BLED);
    }

    // ---- Painting

    private void paint(SplittableRandom random)
    {
        paintRoad();
        paintTerraceEdges();
        paintYard();
        paintLots(random);
        paintWalls();
        paintGatehouse();
    }

    /** The road up through the camp: paving, a flight up each terrace's edge between ashlar cheeks, and the stretch before the gate. */
    private void paintRoad()
    {
        for (int inland = GRID_SOUTH; inland < CAMP_END; inland++)
        {
            int level = levelAt(inland);
            if (inland < CAMP_START)
            {
                for (int u = -KERB; u <= KERB; u++)
                {
                    int land = landTop(axis + u, inland);
                    for (int h = -LOW; h < HIGH; h++)
                    {
                        var build = roadAt(u, inland, level + h, land);
                        if (build != EMPTY)
                            set(u, inland, h, build);
                    }
                }
                continue;
            }
            int top = floorAt(inland) - 1 - level;
            for (int u = -ROAD_HALF; u <= ROAD_HALF; u++)
                set(u, inland, top, rises(inland) ? STAIR : FLAGSTONE);
            for (int sign = -1; sign <= 1; sign += 2)
                set(sign * KERB, inland, -1, ASHLAR);
        }
    }

    /** Where a terrace stands over the one south of it: an ashlar face, parapeted if it is more than a step, and the road's flight cut through it. */
    private void paintTerraceEdges()
    {
        for (int index = 1; index < terraces.size(); index++)
        {
            int rise = rise(index);
            if (rise == 0)
                continue;
            int south = terraces.get(index).south();
            for (int sign = -1; sign <= 1; sign += 2)
            {
                side(sign, KERB + 1, CAMP_HALF - WALL, south, south, -rise - 1, -1, ASHLAR);
                side(sign, KERB, KERB, south, south + rise - 1, -rise, -1, ASHLAR);
                if (rise >= 2)
                {
                    side(sign, KERB + 1, CAMP_HALF - WALL, south, south, 0, 0, ASHLAR);
                    side(sign, KERB, KERB, south, south + rise - 1, 0, 0, ASHLAR);
                }
            }
        }
    }

    /** The drill yard before the way: paved between ashlar edges, stelae down both sides. */
    private void paintYard()
    {
        int index = terraces.size() - 1;
        var yard = terraces.get(index);
        int rise = rise(index);
        int north = CAMP_END - WALL - 1;
        for (int inland = yard.south(); inland <= north; inland++)
        {
            for (int u = -YARD_HALF; u <= YARD_HALF; u++)
            {
                int across = Math.abs(u);
                if (across <= KERB && inland < yard.south() + rise)
                    continue;
                boolean edge = across == YARD_HALF || inland == yard.south() || inland == north;
                if (across <= ROAD_HALF && inland > yard.south())
                    continue;
                set(u, inland, -1, edge ? ASHLAR : FLAGSTONE);
            }
        }
        for (int inland = yard.south() + 4; inland + 1 <= north - 3; inland += YARD_STELE)
        {
            for (int sign = -1; sign <= 1; sign += 2)
            {
                side(sign, YARD_HALF + 2, YARD_HALF + 3, inland, inland + 1, -1, ShoresCitadel.STELE_HEIGHT - 1, ASHLAR);
                for (int row = inland; row <= inland + 1; row++)
                {
                    side(sign, YARD_HALF + 2, YARD_HALF + 2, row, row, ShoresCitadel.RUNE_LOW, ShoresCitadel.RUNE_HIGH, RUNE);
                    bleed(sign * (YARD_HALF + 2), row, ShoresCitadel.RUNE_LOW);
                }
            }
        }
    }

    /**
     * Two lots to each terrace below the yard. Three are kiln yards, on three terraces where there are enough; a third of the rest are pens and the others
     * barracks.
     */
    private void paintLots(SplittableRandom random)
    {
        int rows = terraces.size() - 1;
        var kinds = new Lot[rows * 2];
        var order = new ArrayList<Integer>();
        for (int row = 0; row < rows; row++)
            order.add(row);
        shuffle(order, random);
        for (int kiln = 0; kiln < KILNS; kiln++)
        {
            int row = order.get(kiln % rows);
            int lot = row * 2 + random.nextInt(2);
            if (kinds[lot] != null)
                lot ^= 1;
            kinds[lot] = Lot.KILN;
        }
        var rest = new ArrayList<Integer>();
        for (int lot = 0; lot < kinds.length; lot++)
            if (kinds[lot] == null)
                rest.add(lot);
        shuffle(rest, random);
        for (int index = 0; index < rest.size(); index++)
            kinds[rest.get(index)] = index < rest.size() / 3 ? Lot.PENS : Lot.BARRACKS;

        for (int lot = 0; lot < kinds.length; lot++)
        {
            var terrace = terraces.get(lot / 2);
            int sign = lot % 2 == 0 ? -1 : 1;
            int south = terrace.south() + MARGIN + (lot / 2 == 0 ? WALL : 0);
            int north = terrace.north() - MARGIN;
            lots.add(kinds[lot]);
            switch (kinds[lot])
            {
                case BARRACKS -> paintBarracks(random, sign, south, north, terrace.level());
                case PENS -> paintPens(sign, south, north, terrace.level());
                case KILN -> paintKiln(sign, (south + north) / 2, terrace.level());
            }
        }
    }

    private static <T> void shuffle(List<T> list, SplittableRandom random)
    {
        for (int index = list.size() - 1; index > 0; index--)
            Collections.swap(list, index, random.nextInt(index + 1));
    }

    /**
     * Long halls running out from the street, as many as the lot holds, each with a door at both ends, slit windows down its long walls and between them
     * the niches the army stands in, runes lighting it, under a roof stepping in to its ridge.
     */
    private void paintBarracks(SplittableRandom random, int sign, int south, int north, int level)
    {
        int depth = north - south + 1;
        int count = Math.max(1, (depth + BARRACK_ALLEY) / (BARRACK_DEPTH + BARRACK_ALLEY));
        int alley = count == 1 ? 0 : (depth - count * BARRACK_DEPTH) / (count - 1);
        for (int index = 0; index < count; index++)
        {
            int b0 = south + index * (BARRACK_DEPTH + alley);
            int b1 = b0 + BARRACK_DEPTH - 1;
            int mid = b0 + BARRACK_DEPTH / 2;
            int a0 = LOT_NEAR;
            int a1 = LOT_NEAR + random.nextInt(BARRACK_MIN, BARRACK_MAX + 1) - 1;
            int top = BARRACK_WALL_TOP;

            side(sign, a0, a1, b0, b1, -1, -1, FLAGSTONE);
            side(sign, a0, a1, b0, b1, 0, top, ASHLAR);
            side(sign, a0 + 1, a1 - 1, b0 + 1, b1 - 1, 0, top, AIR);
            side(sign, a0, a1, b0, b1, top + 1, top + 1, ASHLAR);
            side(sign, a0, a1, b0 + 2, b1 - 2, top + 2, top + 2, ASHLAR);
            side(sign, a0, a1, mid, mid, top + 3, top + 3, ASHLAR);
            for (int end : new int[] { a0, a1 })
            {
                side(sign, end, end, mid - 1, mid + 1, 0, 2, AIR);
                side(sign, end, end, mid, mid, 3, 3, AIR);
            }
            for (int a = a0 + 3; a <= a1 - 3; a += 3)
            {
                int bay = (a - a0) / 3;
                for (int wall : new int[] { b0, b1 })
                {
                    if (bay % 2 == 1)
                    {
                        side(sign, a, a, wall, wall, 1, 3, AIR);
                        continue;
                    }
                    set(sign * a, wall, 0, NICHE_BASE);
                    set(sign * a, wall, 1, NICHE_SHAFT);
                    set(sign * a, wall, 2, NICHE_ARCH);
                    niches.add(new Stand(axis + sign * a, level, -(wall == b0 ? b0 + 1 : b1 - 1), wall == b0));
                    if (bay % 4 == 0)
                        set(sign * a, wall, 4, RUNE);
                }
            }
            barracks.add(new int[] { axis + sign * (a0 + a1) / 2, level, -mid });
        }
    }

    /**
     * Rows of pits sunk in the terrace, each walled in ashlar with a parapet round its rim and a stair down its near side, black blood on its walls.
     */
    private void paintPens(int sign, int south, int north, int level)
    {
        int depth = north - south + 1;
        int rows = Math.max(1, (depth + PIT_GAP) / (PIT + PIT_GAP));
        int columns = (LOT_FAR - LOT_NEAR + 1 + PIT_GAP) / (PIT + PIT_GAP);
        for (int row = 0; row < rows; row++)
        {
            int b0 = south + row * (PIT + PIT_GAP);
            for (int column = 0; column < columns; column++)
                paintPit(sign, LOT_NEAR + column * (PIT + PIT_GAP), b0, level);
        }
    }

    private void paintPit(int sign, int a0, int b0, int level)
    {
        int a1 = a0 + PIT - 1;
        int b1 = b0 + PIT - 1;
        side(sign, a0, a1, b0, b1, -PIT_DEEP - 1, -1, ASHLAR);
        side(sign, a0 + 1, a1 - 1, b0 + 1, b1 - 1, -PIT_DEEP, -1, AIR);
        side(sign, a0 + 1, a1 - 1, b0 + 1, b1 - 1, -PIT_DEEP - 1, -PIT_DEEP - 1, FILL);
        side(sign, a0, a1, b0, b0, 0, 0, ASHLAR);
        side(sign, a0, a1, b1, b1, 0, 0, ASHLAR);
        side(sign, a0, a0, b0, b1, 0, 0, ASHLAR);
        side(sign, a1, a1, b0, b1, 0, 0, ASHLAR);

        // The stair down the side nearest the road, climbed out to the south, the parapet open over its head
        int stair = a0 + 1;
        set(sign * stair, b0, 0, AIR);
        for (int step = 0; step < PIT_DEEP; step++)
        {
            int inland = b0 + 1 + step;
            set(sign * stair, inland, -1 - step, STAIR_SOUTH);
            side(sign, stair, stair, inland, inland, -PIT_DEEP - 1, -2 - step, ASHLAR);
        }

        for (int a = a0 + 2; a < a1; a++)
        {
            stain(sign * a, b0, a0 * 7 + b0);
            stain(sign * a, b1, a0 * 7 + b1);
        }
        for (int b = b0 + 1; b < b1; b++)
        {
            stain(sign * a1, b, a1 * 11 + b);
            if (b > b0 + PIT_DEEP)
                stain(sign * a0, b, a0 * 11 + b);
        }
        pits.add(new int[] { axis + sign * (a0 + PIT / 2), level - PIT_DEEP, -(b0 + PIT / 2) });
    }

    /** Black blood run down a pit's wall from its rim, on some of its stones. */
    private void stain(int u, int inland, int salt)
    {
        float roll = roll(u, inland, salt);
        if (roll * STAIN_ONE_IN >= 1)
            return;
        int reach = 2 + (int) (roll * STAIN_ONE_IN * 2);
        for (int h = -1; h >= -reach; h--)
            set(u, inland, h, h == -reach ? BLED_END : BLED);
    }

    /**
     * A walled yard with its gate on the street, and in it a kiln: a bottle of ashlar narrowing to a chimney over a hearth of bare rock, its mouth toward the
     * gate and a band of runes round it, and on the hearth's middle the crucible the Taken are made in, whose place is kept in {@link #kilns()}.
     */
    private void paintKiln(int sign, int mid, int level)
    {
        int a0 = LOT_NEAR;
        int a1 = a0 + KILN_YARD - 1;
        int b0 = mid - KILN_YARD / 2;
        int b1 = mid + KILN_YARD / 2;
        side(sign, a0, a1, b0, b1, -1, -1, FLAGSTONE);
        for (int[] wall : new int[][] { { a0, a1, b0, b0 }, { a0, a1, b1, b1 }, { a0, a0, b0, b1 }, { a1, a1, b0, b1 } })
        {
            side(sign, wall[0], wall[1], wall[2], wall[3], 0, KILN_YARD_TOP, ASHLAR);
            for (int a = wall[0]; a <= wall[1]; a++)
                for (int b = wall[2]; b <= wall[3]; b++)
                    if (((a + b) & 1) == 0)
                        set(sign * a, b, KILN_YARD_TOP + 1, ASHLAR);
        }
        side(sign, a0, a0, mid - 1, mid + 1, 0, 2, AIR);
        side(sign, a0, a0, mid - 1, mid + 1, KILN_YARD_TOP + 1, KILN_YARD_TOP + 1, AIR);
        side(sign, a0, a0, mid, mid, 3, 3, AIR);

        int centre = a0 + KILN_YARD / 2;
        int reach = KILN_MOUTH;
        for (int h = 0; h < DOME.length; h++)
        {
            float radius = DOME[h];
            for (int da = -reach; da <= reach; da++)
            {
                for (int db = -reach; db <= reach; db++)
                {
                    float distance = (float) Math.sqrt(da * da + db * db);
                    if (distance > radius)
                        continue;
                    boolean hollow = distance <= radius - DOME_SHELL;
                    boolean band = h == DOME_RUNES && !hollow && (da == 0 || db == 0 || Math.abs(da) == Math.abs(db));
                    set(sign * (centre + da), mid + db, h, hollow ? AIR : band ? RUNE : ASHLAR);
                }
            }
        }
        // Its mouth toward the gate, then black blood under some of the band's runes
        side(sign, centre - reach, centre - reach + 2, mid - 1, mid + 1, 0, 2, AIR);
        side(sign, centre - reach, centre - reach + 2, mid, mid, 3, 3, AIR);
        for (int da = -reach; da <= reach; da++)
            for (int db = -reach; db <= reach; db++)
                if (get(sign * (centre + da), mid + db, DOME_RUNES) == RUNE)
                    bleed(sign * (centre + da), mid + db, DOME_RUNES);
        side(sign, centre - 1, centre + 1, mid - 1, mid + 1, -1, -1, FILL);
        set(sign * centre, mid, 0, KILN);
        kilns.add(new int[] { axis + sign * centre, level, -mid });
    }

    /**
     * The camp's wall, two blocks thick with merlons along its outer face, stepping with the terraces and faced down to the land outside it, a tower at
     * each corner. The north side stops short of the way's first gate.
     */
    private void paintWalls()
    {
        for (int sign = -1; sign <= 1; sign += 2)
        {
            for (int inland = CAMP_START; inland < CAMP_END; inland++)
            {
                int foot = foot(sign * (CAMP_HALF + 1), inland, inland);
                side(sign, CAMP_HALF - WALL + 1, CAMP_HALF, inland, inland, foot, WALL_TOP, ASHLAR);
                if ((inland & 1) == 0)
                    set(sign * CAMP_HALF, inland, WALL_TOP + 1, ASHLAR);
            }
            for (int a = GATE_TOWER_U1 + 1; a <= CAMP_HALF; a++)
            {
                side(sign, a, a, CAMP_START, CAMP_START + WALL - 1, foot(sign * a, CAMP_START - 1, CAMP_START), WALL_TOP, ASHLAR);
                if ((a & 1) == 0)
                    set(sign * a, CAMP_START, WALL_TOP + 1, ASHLAR);
            }
            for (int a = NORTH_OPEN + 1; a <= CAMP_HALF; a++)
            {
                side(sign, a, a, CAMP_END - WALL, CAMP_END - 1, foot(sign * a, CAMP_END, CAMP_END - 1), WALL_TOP, ASHLAR);
                if ((a & 1) == 0)
                    set(sign * a, CAMP_END - 1, WALL_TOP + 1, ASHLAR);
            }
            for (int b0 : new int[] { CAMP_START, CAMP_END - CORNER })
            {
                int foot = Math.min(foot(sign * (CAMP_HALF + 1), b0, b0), foot(sign * (CAMP_HALF + 1), b0 + CORNER - 1, b0 + CORNER - 1));
                side(sign, CAMP_HALF - CORNER + 1, CAMP_HALF, b0, b0 + CORNER - 1, foot, CORNER_TOP, ASHLAR);
                int u0 = sign < 0 ? -CAMP_HALF : CAMP_HALF - CORNER + 1;
                cap(u0, u0 + CORNER - 1, b0, b0 + CORNER - 1, CORNER_TOP + 1);
            }
        }
    }

    /** How far under a wall column's floor its face goes down, to the ground outside it. */
    private int foot(int u, int outside, int inland)
    {
        int x = axis + u;
        int land = landTop(x, outside);
        int ground = land == ShoresTerrain.NONE ? Integer.MIN_VALUE : citadel.groundTop(x, -outside, groundTop(x, -outside, land));
        return Math.clamp((long) ground - levelAt(inland), -LOW, -1);
    }

    /** Two towers flanking the road where it enters the camp, the pointed gate between them under a battlement, runes facing the sea. */
    private void paintGatehouse()
    {
        for (int sign = -1; sign <= 1; sign += 2)
        {
            side(sign, GATE_TOWER_U0, GATE_TOWER_U1, GRID_SOUTH, GATE_TOWER_NORTH, -3, GATE_TOWER_TOP, ASHLAR);
            int u0 = sign < 0 ? -GATE_TOWER_U1 : GATE_TOWER_U0;
            cap(u0, u0 + GATE_TOWER_U1 - GATE_TOWER_U0, GRID_SOUTH, GATE_TOWER_NORTH, GATE_TOWER_TOP + 1);
            int face = (GATE_TOWER_U0 + GATE_TOWER_U1) / 2;
            side(sign, face, face, GRID_SOUTH, GRID_SOUTH, 4, 6, RUNE);
            bleed(sign * face, GRID_SOUTH, 4);
        }
        for (int u = -ROAD_HALF; u <= ROAD_HALF; u++)
        {
            box(u, u, CAMP_START, CAMP_START + WALL - 1, GATE_SPRING + ROAD_HALF - Math.abs(u), GATE_TOP, ASHLAR);
            if ((u & 1) == 0)
                set(u, CAMP_START, GATE_TOP + 1, ASHLAR);
        }
    }
}
