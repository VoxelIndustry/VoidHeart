package net.voxelindustry.voidheart.common.invasion.keep.apostle;

import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBlock;
import net.voxelindustry.voidheart.common.invasion.keep.KeepPlan;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * How the Apostle folds its hall, the keep's top one: slabs of its floor turning down on a hinge into the hall below, the court's partition screens
 * swinging a quarter round their middles, and the flights in and out turning over so they climb the other way. Each is a unit whose blocks change from
 * the plan's to its turned ones and back, and whose moving body is drawn turning about a pivot between the two.
 * <p>
 * No unit touches the way along the walls from the flight in to the flight out, and {@link #whole} walks the two halls and the stairs between them to
 * say whether a set of turned units would leave anyone with no way back down or up. The hall is laid in the keep's own frame, its gate to the south,
 * and turned with the plan. Pure.
 */
public final class HallUnmaking
{
    /** The hall it folds, the keep's top one, and the one it drops into. */
    public static final int HALL       = KeepPlan.HALLS - 1;
    public static final int FEET       = HALL * KeepPlan.LEVEL_PITCH;
    public static final int BELOW_FEET = FEET - KeepPlan.LEVEL_PITCH;
    /** The court's tiles, three by three cells, cover the hall but for the two rows along the walls its stairs keep to. */
    static final int TILE_FROM = -3;
    static final int TILE      = 3;
    /** How high the court's screens stand, from the hall's floor, leaving a gap under the ceiling. */
    public static final int SCREEN_HEIGHT = 3;
    private static final int MAX_DROP = KeepPlan.LEVEL_PITCH;
    private static final int[] DX = { 0, 1, 0, -1 };
    private static final int[] DZ = { -1, 0, 1, 0 };

    /** Tiles whose floor drops, as their column and row from the north-west, with the side its hinge is on: 0 north, 1 east, 2 south, 3 west. */
    private static final int[][] SLABS = {
            { 0, 0, 1 },
            { 2, 0, 2 },
            { 1, 1, 0 },
            { 0, 2, 0 },
            { 2, 2, 3 },
    };
    /** Tiles holding a screen, with whether it stands along x before it turns. */
    private static final int[][] SCREENS = {
            { 1, 0, 1 },
            { 0, 1, 0 },
            { 2, 1, 0 },
            { 1, 2, 1 },
    };

    private static final int CACHED = 4;
    private static final Map<Long, HallUnmaking> CACHE = Collections.synchronizedMap(new LinkedHashMap<>(CACHED, 0.75F, true)
    {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, HallUnmaking> eldest)
        {
            return size() > CACHED;
        }
    });

    public enum Kind
    {
        FLOOR,
        SCREEN,
        FLIGHT
    }

    /**
     * One part of the hall that turns.
     *
     * @param places     the plan's places it changes, packed with {@link KeepPlan#pack}
     * @param from       the plan's code at each
     * @param to         its code turned
     * @param pivot      the point it turns about, in blocks from the tear's column at the courtyard
     * @param axis       the line it turns about, as a unit vector
     * @param degrees    how far it turns from the plan's way to its own, right-handed about the axis
     */
    public record Unit(int index, Kind kind, int[] places, int[] from, int[] to, double[] pivot, double[] axis, float degrees)
    {
        /**
         * Which of its places hold its moving body as it stands one way, the plan's or turned, by index: all it builds, but only the treads of a flight,
         * whose floor and rails change in place.
         */
        public int[] body(boolean turned)
        {
            var body = new IntArrayList();
            int[] codes = turned ? to : from;
            for (int at = 0; at < places.length; at++)
            {
                var block = KeepBlock.of(codes[at]);
                if (kind == Kind.FLIGHT ? block == KeepBlock.STAIRS : block != KeepBlock.AIR)
                    body.add(at);
            }
            return body.toIntArray();
        }
    }

    private final KeepPlan   plan;
    private final List<Unit> units = new ArrayList<>();
    private final int[]      entry;

    private HallUnmaking(KeepPlan plan)
    {
        this.plan = plan;
        for (var slab : SLABS)
            slab(slab[0], slab[1], slab[2]);
        for (var screen : SCREENS)
            screen(screen[0], screen[1], screen[2] == 1);
        flight(HALL - 1);
        flight(HALL);
        int[] head = KeepPlan.turned(1, -(KeepPlan.KEEP_HALF - 1), HALL - 2 + plan.turns());
        entry = new int[] { head[0], BELOW_FEET, head[1] };
    }

    public static HallUnmaking of(KeepPlan plan)
    {
        return CACHE.computeIfAbsent(plan.seed(), seed -> new HallUnmaking(plan));
    }

    public List<Unit> units()
    {
        return Collections.unmodifiableList(units);
    }

    /** Where feet stand coming up into the hall below it, from which every part of both halls must be reached and reach back. */
    public int[] entry()
    {
        return entry.clone();
    }

    /** The cells of a court's screens as they stand in the plan, in the keep's own frame, for the plan to lay them: x, z and the code of each height. */
    public static List<int[]> screenCells()
    {
        var cells = new ArrayList<int[]>();
        for (var screen : SCREENS)
        {
            int cx = TILE_FROM + screen[0] * TILE + 1;
            int cz = TILE_FROM + screen[1] * TILE + 1;
            for (int along = -1; along <= 1; along++)
                cells.add(screen[2] == 1 ? new int[] { cx + along, cz } : new int[] { cx, cz + along });
        }
        return cells;
    }

    /** What a screen is built of at a height over the hall's floor: polished stone with an iron band. */
    public static int screenCode(int height)
    {
        return (height == 1 ? KeepBlock.BAND : KeepBlock.TRIM).code();
    }

    /** Where the court's figures appear in the hall, one at the inner corner of each screen's tile, never under a screen or over a pit. */
    public List<int[]> spots()
    {
        int[][] local = { { 2, -1 }, { 3, 2 }, { 0, 3 }, { -1, 0 } };
        var spots = new ArrayList<int[]>();
        for (int[] at : local)
        {
            int[] turned = KeepPlan.turned(at[0], at[1], plan.turns());
            spots.add(new int[] { turned[0], FEET, turned[1] });
        }
        return spots;
    }

    // Laying the units

    /** A tile of the hall's floor, turning down a quarter about its hinge's edge to hang in the hall below from the row by it. */
    private void slab(int column, int row, int hinge)
    {
        int x0 = TILE_FROM + column * TILE;
        int z0 = TILE_FROM + row * TILE;
        int floor = FEET - 1;
        var unit = new Builder(Kind.FLOOR);
        for (int x = x0; x < x0 + TILE; x++)
        {
            for (int z = z0; z < z0 + TILE; z++)
                unit.change(x, floor, z, KeepBlock.AIR.code());
        }
        // The hinge's edge, and the way from it across the slab
        int ex = hinge == 1 ? 1 : hinge == 3 ? -1 : 0;
        int ez = hinge == 2 ? 1 : hinge == 0 ? -1 : 0;
        for (int along = 0; along < TILE; along++)
        {
            int x = ex != 0 ? (ex > 0 ? x0 + TILE - 1 : x0) : x0 + along;
            int z = ez != 0 ? (ez > 0 ? z0 + TILE - 1 : z0) : z0 + along;
            for (int down = 1; down <= TILE; down++)
                unit.change(x, floor - down, z, KeepBlock.FLOOR.code());
        }
        double px = ex > 0 ? x0 + TILE : ex < 0 ? x0 : x0 + TILE / 2D;
        double pz = ez > 0 ? z0 + TILE : ez < 0 ? z0 : z0 + TILE / 2D;
        // Turning the slab's far side, away from the hinge, down: about up crossed with that way
        unit.turn(px, floor, pz, -ez, 0, ex, 90);
        units.add(unit.build());
    }

    /** One of the court's screens, swinging a quarter round its middle to stand across its tile. */
    private void screen(int column, int row, boolean alongX)
    {
        int cx = TILE_FROM + column * TILE + 1;
        int cz = TILE_FROM + row * TILE + 1;
        var unit = new Builder(Kind.SCREEN);
        for (int along = -1; along <= 1; along++)
        {
            if (along == 0)
                continue;
            for (int height = 0; height < SCREEN_HEIGHT; height++)
            {
                int code = screenCode(height);
                if (alongX)
                {
                    unit.change(cx + along, FEET + height, cz, KeepBlock.AIR.code());
                    unit.change(cx, FEET + height, cz + along, code);
                }
                else
                {
                    unit.change(cx, FEET + height, cz + along, KeepBlock.AIR.code());
                    unit.change(cx + along, FEET + height, cz, code);
                }
            }
        }
        unit.turn(cx + 0.5, FEET, cz + 0.5, 0, 1, 0, alongX ? -90 : 90);
        units.add(unit.build());
    }

    /**
     * A hall's flight turning over a quarter about a line across its middle, so it climbs the other way along the same wall into the same opening; its
     * rails at the top go to the other end with it.
     */
    private void flight(int level)
    {
        int half = KeepPlan.KEEP_HALF;
        int floor = level * KeepPlan.LEVEL_PITCH;
        int row = -(half - 1);
        int start = -(half - 2);
        int quarters = (level & 3) + plan.turns();
        var unit = new Builder(Kind.FLIGHT);
        for (int u = start; u <= start + 4; u++)
        {
            for (int v = row; v <= row + 1; v++)
            {
                for (int h = floor; h <= floor + KeepPlan.LEVEL_PITCH; h++)
                {
                    int[] at = KeepPlan.turned(u, v, quarters);
                    int[] mirror = KeepPlan.turned(2 * start + 4 - u, v, quarters);
                    int code = plan.code(mirror[0], h, mirror[1]);
                    if (KeepBlock.of(code) == KeepBlock.STAIRS)
                        code = KeepBlock.turned(code, 2);
                    unit.change(at[0], h, at[1], code);
                }
            }
        }
        double[] pivot = turnedPoint(start + 2.5, row + 0.5, quarters);
        double[] axis = turnedWay(0, 1, quarters);
        unit.turn(pivot[0], floor + 2.5, pivot[1], axis[0], 0, axis[1], 90);
        units.add(unit.build());
    }

    /** A point within the plan's frame turned as {@link KeepPlan#turned} turns cells, about the middle of the cell at the origin. */
    static double[] turnedPoint(double u, double v, int quarters)
    {
        double[] way = turnedWay(u - 0.5, v - 0.5, quarters);
        return new double[] { way[0] + 0.5, way[1] + 0.5 };
    }

    static double[] turnedWay(double u, double v, int quarters)
    {
        return switch (quarters & 3)
        {
            case 1 -> new double[] { -v, u };
            case 2 -> new double[] { -u, -v };
            case 3 -> new double[] { v, -u };
            default -> new double[] { u, v };
        };
    }

    private final class Builder
    {
        private final Kind               kind;
        private final Int2IntOpenHashMap to     = new Int2IntOpenHashMap();
        private final IntArrayList       places = new IntArrayList();
        private double[] pivot;
        private double[] axis;
        private float    degrees;

        Builder(Kind kind)
        {
            this.kind = kind;
        }

        /** A change at a place in the keep's own frame, for every unit but a flight, which turns its own. */
        void change(int x, int y, int z, int code)
        {
            int[] at = kind == Kind.FLIGHT ? new int[] { x, z } : KeepPlan.turned(x, z, plan.turns());
            if (kind != Kind.FLIGHT && (KeepBlock.of(code) == KeepBlock.STAIRS))
                code = KeepBlock.turned(code, plan.turns());
            int place = KeepPlan.pack(at[0], y, at[1]);
            if (!to.containsKey(place))
                places.add(place);
            to.put(place, code);
        }

        void turn(double x, double y, double z, double ax, double ay, double az, float degrees)
        {
            if (kind == Kind.FLIGHT)
            {
                pivot = new double[] { x, y, z };
                axis = new double[] { ax, ay, az };
            }
            else
            {
                double[] at = turnedPoint(x, z, plan.turns());
                double[] way = turnedWay(ax, az, plan.turns());
                pivot = new double[] { at[0], y, at[1] };
                axis = new double[] { way[0], ay, way[1] };
            }
            this.degrees = degrees;
        }

        Unit build()
        {
            var kept = new IntArrayList();
            var from = new IntArrayList();
            var turned = new IntArrayList();
            for (int place : places)
            {
                int was = plan.code(KeepPlan.x(place), KeepPlan.y(place), KeepPlan.z(place));
                int now = to.get(place);
                if (was == now || KeepBlock.of(was) == KeepBlock.NONE)
                    continue;
                kept.add(place);
                from.add(was);
                turned.add(now);
            }
            return new Unit(units.size(), kind, kept.toIntArray(), from.toIntArray(), turned.toIntArray(), pivot, axis, degrees);
        }
    }

    // Walking it

    /**
     * Whether, with a set of units turned, the way from the hall below still climbs to the top chamber and everyone standing anywhere in either hall or
     * on their stairs can still get back to where they came in, walking, climbing a block, or dropping through a pit.
     *
     * @param turned a bit for each unit turned, by index
     */
    public boolean whole(int turned)
    {
        return stranded(turned) == null;
    }

    /** Somewhere a walker would be stuck with a set of units turned, or the way in if it no longer climbs to the chamber; null if the hall is whole. */
    int[] stranded(int turned)
    {
        var codes = new Int2IntOpenHashMap();
        for (var unit : units)
        {
            if ((turned & 1 << unit.index()) == 0)
                continue;
            for (int at = 0; at < unit.places().length; at++)
                codes.put(unit.places()[at], unit.to()[at]);
        }
        var walk = new Walk(codes);
        if (!walk.canStand(entry[0], entry[1], entry[2]))
            return entry();

        // Up from the way in to the chamber
        var reached = walk.from(entry);
        boolean chamber = false;
        for (long cell : reached)
        {
            if (y(cell) >= KeepPlan.CHAMBER_FEET)
                chamber = true;
        }
        if (!chamber)
            return entry();

        // Back to the way in from anywhere in the halls, by walking every standing place and checking what it reaches
        var home = walk.backTo(entry);
        int half = KeepPlan.KEEP_HALF - 1;
        for (int x = -half; x <= half; x++)
        {
            for (int z = -half; z <= half; z++)
            {
                for (int y = BELOW_FEET; y < KeepPlan.CHAMBER_FEET; y++)
                {
                    if (walk.canStand(x, y, z) && !home.contains(key(x, y, z)))
                        return new int[] { x, y, z };
                }
            }
        }
        return null;
    }

    /**
     * A unit that can turn now: one not turned or moving whose turning with the others still leaves the hall {@link #whole}, picked by a roll; -1 if none.
     *
     * @param busy a bit for each unit turned or moving
     * @param skip a bit for each unit not to pick now, such as a floor under the Apostle
     */
    public int pick(int busy, int skip, long roll)
    {
        var free = new IntArrayList();
        for (var unit : units)
        {
            int bit = 1 << unit.index();
            if ((busy & bit) == 0 && (skip & bit) == 0 && whole(busy | bit))
                free.add(unit.index());
        }
        return free.isEmpty() ? -1 : free.getInt((int) Math.floorMod(roll, (long) free.size()));
    }

    private static long key(int x, int y, int z)
    {
        return (long) (x & 0xFFFF) << 32 | (long) (z & 0xFFFF) << 16 | y & 0xFFFF;
    }

    private static int y(long key)
    {
        return (short) (key & 0xFFFF);
    }

    /** Walking the keep's top halls with some places changed. */
    private final class Walk
    {
        private final Int2IntOpenHashMap changed;

        Walk(Int2IntOpenHashMap changed)
        {
            this.changed = changed;
        }

        int code(int x, int y, int z)
        {
            int place = KeepPlan.pack(x, y, z);
            return changed.containsKey(place) ? changed.get(place) : plan.code(x, y, z);
        }

        boolean open(int x, int y, int z)
        {
            return KeepBlock.of(code(x, y, z)) == KeepBlock.AIR;
        }

        /** Whether feet find something to stand on: a wall lamp is a ledge to drop off, as a rail or slit is not. */
        boolean footing(int x, int y, int z)
        {
            var block = KeepBlock.of(code(x, y, z));
            return block == KeepBlock.LAMP || block.isSolid() && block != KeepBlock.RAIL && block != KeepBlock.BARS;
        }

        boolean canStand(int x, int y, int z)
        {
            return open(x, y, z) && open(x, y + 1, z) && footing(x, y - 1, z);
        }

        boolean inside(int x, int y, int z)
        {
            int half = KeepPlan.KEEP_HALF - 1;
            return Math.abs(x) <= half && Math.abs(z) <= half && y >= BELOW_FEET && y <= KeepPlan.CHAMBER_FEET;
        }

        /** Where a walker goes from one place: each way a step along, a block up or a drop down. */
        void moves(int x, int y, int z, IntArrayList into)
        {
            into.clear();
            for (int direction = 0; direction < 4; direction++)
            {
                int nx = x + DX[direction];
                int nz = z + DZ[direction];
                if (open(x, y + 2, z) && canStand(nx, y + 1, nz) && inside(nx, y + 1, nz))
                {
                    into.add(nx);
                    into.add(y + 1);
                    into.add(nz);
                }
                if (!open(nx, y, nz) || !open(nx, y + 1, nz))
                    continue;
                for (int down = 0; down <= MAX_DROP; down++)
                {
                    int ny = y - down;
                    if (!open(nx, ny, nz))
                        break;
                    if (footing(nx, ny - 1, nz))
                    {
                        if (inside(nx, ny, nz))
                        {
                            into.add(nx);
                            into.add(ny);
                            into.add(nz);
                        }
                        break;
                    }
                }
            }
        }

        LongOpenHashSet from(int[] start)
        {
            var reached = new LongOpenHashSet();
            var open = new ArrayDeque<int[]>();
            reached.add(key(start[0], start[1], start[2]));
            open.add(start);
            var moves = new IntArrayList();
            while (!open.isEmpty())
            {
                int[] at = open.poll();
                moves(at[0], at[1], at[2], moves);
                for (int each = 0; each < moves.size(); each += 3)
                {
                    int nx = moves.getInt(each), ny = moves.getInt(each + 1), nz = moves.getInt(each + 2);
                    if (reached.add(key(nx, ny, nz)))
                        open.add(new int[] { nx, ny, nz });
                }
            }
            return reached;
        }

        /** Every standing place in the halls from which a walker reaches a place, found by walking each forward once and reversing the moves. */
        LongOpenHashSet backTo(int[] goal)
        {
            var into = new Long2ObjectOpenHashMap<LongArrayList>();
            int half = KeepPlan.KEEP_HALF - 1;
            var moves = new IntArrayList();
            for (int x = -half; x <= half; x++)
            {
                for (int z = -half; z <= half; z++)
                {
                    for (int y = BELOW_FEET; y <= KeepPlan.CHAMBER_FEET; y++)
                    {
                        if (!canStand(x, y, z))
                            continue;
                        long from = key(x, y, z);
                        moves(x, y, z, moves);
                        for (int each = 0; each < moves.size(); each += 3)
                            into.computeIfAbsent(key(moves.getInt(each), moves.getInt(each + 1), moves.getInt(each + 2)),
                                    k -> new LongArrayList()).add(from);
                    }
                }
            }
            var reached = new LongOpenHashSet();
            var open = new ArrayDeque<Long>();
            long start = key(goal[0], goal[1], goal[2]);
            reached.add(start);
            open.add(start);
            while (!open.isEmpty())
            {
                var sources = into.get((long) open.poll());
                if (sources == null)
                    continue;
                for (long source : sources)
                {
                    if (reached.add(source))
                        open.add(source);
                }
            }
            return reached;
        }
    }
}
