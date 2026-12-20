package net.voxelindustry.voidheart.common.world.shores;

import net.minecraft.core.Direction;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.function.IntBinaryOperator;

import static net.voxelindustry.voidheart.common.world.shores.ShoresTerrain.NONE;

/**
 * The Almoner's mark: an alms table. A raised dais of pale ashlar seven or nine wide, reached by a flight of two or three steps up its front, holds a long
 * stone table across it with three to five stone bowls heaped with coin, set where alms were handed out over it. Behind the table a back wall four tall
 * runs the dais's width, and against it two posts hold a lintel over the pale urn. The wall is the cover; its back is turned to the throne where the land
 * allows. Whoever takes from the urn again too soon is bitten for it ({@link AlmsGreed}). Laid on a pad levelled round its dais, its shoulders blending
 * back into the land. Pure.
 */
public final class AlmsShrine implements ShoresMark
{
    /** How many blocks the dais rises over the land, one step of its flight each. */
    public static final int RISE_LEAST   = 2;
    public static final int RISE_MOST    = 3;
    /** Half the dais's width, past its middle column. */
    public static final int HALF_LEAST   = 3;
    public static final int HALF_MOST    = 4;
    /** How many bowls stand on its table. */
    public static final int BOWLS_LEAST  = 3;
    public static final int BOWLS_MOST   = 5;
    /** Half its flight's width, past its middle. */
    public static final int FLIGHT_HALF  = 1;
    /** The dais's rows from its front, the flight's top: the table's, the urn's under its lintel, and the back wall's. */
    public static final int TABLE_ROW    = 2;
    public static final int URN_ROW      = 4;
    public static final int WALL_ROW     = 5;
    /** How tall the back wall stands over the dais, and how far either side of the urn its posts stand. */
    public static final int WALL         = 4;
    public static final int POST_OFF     = 1;
    /** The walkable ground kept round its dais and flight, then how far the land blends back from the pad. */
    static final double     APRON        = 1.5;
    static final int        SHOULDER     = 4;
    /** The most the land under the pad may rise and fall before levelling, so it never cuts a pit or a cliff. */
    static final int        RELIEF       = 6;

    /** What one of its carved pieces is: a block of its table, or a bowl on it. */
    public static final int TABLE        = 0;
    public static final int BOWL         = 1;

    private static final int TALL = RISE_MOST + WALL + 2;

    private final int       x;
    private final int       z;
    private final int       feet;
    private final int       rise;
    private final int       half;
    private final Direction head;
    private final int       alongShift;
    private final int       reach;
    private final int[]     urn;
    private final int[]     entry;
    // Per column, from the ground's top up, what stands in it, and the carved piece where it is the table's
    private final Map<Long, ShoresBuild[]> columns = new HashMap<>();
    private final Map<Long, int[]>         pieces  = new HashMap<>();
    private final List<int[]>              bowls   = new ArrayList<>();

    private AlmsShrine(int x, int z, int feet, int rise, int half, Direction head)
    {
        this.x = x;
        this.z = z;
        this.feet = feet;
        this.rise = rise;
        this.half = half;
        this.head = head;
        this.alongShift = -Math.floorDiv(-rise + WALL_ROW, 2);
        this.reach = reach(rise, half);
        this.urn = new int[] { columnX(URN_ROW, 0), floor(), columnZ(URN_ROW, 0) };
        this.entry = new int[] { columnX(-rise - 1, 0), feet + 1, columnZ(-rise - 1, 0) };
    }

    /**
     * Lays one at a column, or null where the land won't take it.
     *
     * @param ground the top of a column as what was laid before has levelled it, or {@link ShoresTerrain#NONE}
     */
    public static @Nullable AlmsShrine lay(int x, int z, long seed, IntBinaryOperator ground)
    {
        var random = new SplittableRandom(seed);
        int rise = random.nextInt(RISE_LEAST, RISE_MOST + 1);
        int rolledHalf = random.nextBoolean() ? HALF_MOST : HALF_LEAST;
        int bowls = random.nextInt(BOWLS_LEAST, BOWLS_MOST + 1);
        long bowlSeed = random.nextLong();
        // Its back to the throne inland, or where the land won't take that, to the sea; narrower where it won't take it wide
        for (int half = rolledHalf; half >= HALF_LEAST; half--)
        {
            for (var head : new Direction[] { Direction.NORTH, Direction.SOUTH })
            {
                var shrine = lay(x, z, rise, half, head, ground);
                if (shrine != null)
                {
                    shrine.build(bowls, new SplittableRandom(bowlSeed));
                    return shrine;
                }
            }
        }
        return null;
    }

    private static @Nullable AlmsShrine lay(int x, int z, int rise, int half, Direction head, IntBinaryOperator ground)
    {
        var probe = new AlmsShrine(x, z, 0, rise, half, head);
        int reach = probe.reach;
        // The pad stands at the land's middle height under it, and the land round it may not rise and fall too far
        var heights = new ArrayList<Integer>();
        int low = Integer.MAX_VALUE;
        int high = Integer.MIN_VALUE;
        for (int dz = -reach; dz <= reach; dz++)
        {
            for (int dx = -reach; dx <= reach; dx++)
            {
                double distance = probe.fromDais(x + dx, z + dz);
                if (distance > APRON + SHOULDER)
                    continue;
                int top = ground.applyAsInt(x + dx, z + dz);
                if (top == NONE)
                    return null;
                low = Math.min(low, top);
                high = Math.max(high, top);
                if (distance <= APRON)
                    heights.add(top);
            }
        }
        if (high - low > RELIEF)
            return null;
        heights.sort(Integer::compare);
        return new AlmsShrine(x, z, heights.get(heights.size() / 2), rise, half, head);
    }

    private static int reach(int rise, int half)
    {
        double halfAlong = (WALL_ROW + rise) / 2.0 + 1;
        return (int) Math.ceil(Math.hypot(halfAlong, half + 1) + APRON + SHOULDER);
    }

    private int columnX(int along, int across)
    {
        along += alongShift;
        return x + along * head.getStepX() + across * head.getClockWise().getStepX();
    }

    private int columnZ(int along, int across)
    {
        along += alongShift;
        return z + along * head.getStepZ() + across * head.getClockWise().getStepZ();
    }

    /** How far a column lies, flat, outside the box of its dais and flight, 0 inside it. */
    private double fromDais(int columnX, int columnZ)
    {
        int dx = columnX - x;
        int dz = columnZ - z;
        var right = head.getClockWise();
        int along = dx * head.getStepX() + dz * head.getStepZ() - alongShift;
        int across = dx * right.getStepX() + dz * right.getStepZ();
        int outAlong = along < -rise ? -rise - along : Math.max(0, along - WALL_ROW);
        int outAcross = Math.max(0, Math.abs(across) - half);
        return Math.sqrt(outAlong * outAlong + outAcross * outAcross);
    }

    private void set(int along, int across, int y, ShoresBuild build)
    {
        columns.computeIfAbsent(ShoresMarks.key(columnX(along, across), columnZ(along, across)), ignored ->
        {
            var blocks = new ShoresBuild[TALL];
            Arrays.fill(blocks, ShoresBuild.EMPTY);
            return blocks;
        })[y - feet] = build;
    }

    private void carve(int along, int across, int y, int piece)
    {
        set(along, across, y, ShoresBuild.ALMS);
        pieces.computeIfAbsent(ShoresMarks.key(columnX(along, across), columnZ(along, across)), ignored ->
        {
            var codes = new int[TALL];
            Arrays.fill(codes, -1);
            return codes;
        })[y - feet] = piece;
    }

    private void build(int bowlCount, SplittableRandom random)
    {
        int floor = floor();
        int front = head.getOpposite().get2DDataValue();
        // The dais, ashlar under a flagstone top
        for (int along = 0; along <= WALL_ROW; along++)
        {
            for (int across = -half; across <= half; across++)
            {
                for (int y = feet + 1; y < floor - 1; y++)
                    set(along, across, y, ShoresBuild.ASHLAR);
                set(along, across, floor - 1, ShoresBuild.FLAGSTONE);
            }
        }
        // Its flight, a step for each block it rises, the top one level with the dais's top, on ashlar
        var stair = head == Direction.NORTH ? ShoresBuild.STAIR : ShoresBuild.STAIR_SOUTH;
        for (int step = 1; step <= rise; step++)
        {
            int y = floor - step;
            for (int across = -FLIGHT_HALF; across <= FLIGHT_HALF; across++)
            {
                for (int under = feet + 1; under < y; under++)
                    set(-step, across, under, ShoresBuild.ASHLAR);
                set(-step, across, y, stair);
            }
        }
        // The table across the dais, a walk left round each end, and its bowls set out along it
        int tableHalf = half - 1;
        for (int across = -tableHalf; across <= tableHalf; across++)
            carve(TABLE_ROW, across, floor, TABLE << 2 | front);
        var places = new ArrayList<Integer>();
        for (int across = -tableHalf; across <= tableHalf; across++)
            places.add(across);
        for (int bowl = 0; bowl < Math.min(bowlCount, places.size()); bowl++)
        {
            int across = places.remove(random.nextInt(places.size()));
            carve(TABLE_ROW, across, floor + 1, BOWL << 2 | front);
            bowls.add(new int[] { columnX(TABLE_ROW, across), floor + 1, columnZ(TABLE_ROW, across) });
        }
        bowls.sort((a, b) -> Integer.compare(acrossOf(a[0], a[2]), acrossOf(b[0], b[2])));
        // The back wall, and before it the posts holding the lintel over the urn, a rune cut in its middle
        for (int across = -half; across <= half; across++)
            for (int y = floor; y < floor + WALL; y++)
                set(WALL_ROW, across, y, ShoresBuild.ASHLAR);
        for (int side : new int[] { -POST_OFF, POST_OFF })
            for (int y = floor; y < floor + WALL - 1; y++)
                set(URN_ROW, side, y, ShoresBuild.ASHLAR);
        for (int across = -POST_OFF; across <= POST_OFF; across++)
            set(URN_ROW, across, floor + WALL - 1, across == 0 ? ShoresBuild.RUNE : ShoresBuild.ASHLAR);
    }

    private int acrossOf(int columnX, int columnZ)
    {
        var right = head.getClockWise();
        return (columnX - x) * right.getStepX() + (columnZ - z) * right.getStepZ();
    }

    /** The height someone stands at on the dais. */
    private int floor()
    {
        return feet + rise + 1;
    }

    // ---- What it is

    @Override
    public ShoresPilgrim pilgrim()
    {
        return ShoresPilgrim.ALMONER;
    }

    @Override
    public int x()
    {
        return x;
    }

    @Override
    public int z()
    {
        return z;
    }

    @Override
    public int feet()
    {
        return feet;
    }

    @Override
    public int reach()
    {
        return reach;
    }

    @Override
    public int[] urn()
    {
        return urn;
    }

    /** The way its dais runs from its flight to its back wall. */
    public Direction head()
    {
        return head;
    }

    /** How many blocks its dais rises, one step of its flight each. */
    public int rise()
    {
        return rise;
    }

    /** Half its dais's width, past its middle column. */
    public int half()
    {
        return half;
    }

    /** The height someone stands at on its dais. */
    public int dais()
    {
        return floor();
    }

    /** Its bowls, each the block it stands at on the table, from its left to its right as seen from the flight. */
    public List<int[]> bowls()
    {
        return bowls;
    }

    /** Where someone stands on the land before its flight's foot, looking up it. */
    public int[] entry()
    {
        return entry;
    }

    /** Where someone stands before the urn, behind the table. */
    public int[] beforeUrn()
    {
        return new int[] { columnX(URN_ROW - 1, 0), floor(), columnZ(URN_ROW - 1, 0) };
    }

    /** A step of its flight, from the dais's top down, its block. */
    public int[] step(int step)
    {
        return new int[] { columnX(-step, 0), floor() - step, columnZ(-step, 0) };
    }

    /** A carved piece at a block, its face's way in its low two bits and {@link #TABLE} or {@link #BOWL} over them, or -1. */
    public int piece(int columnX, int y, int columnZ)
    {
        var codes = pieces.get(ShoresMarks.key(columnX, columnZ));
        int index = y - feet;
        if (codes == null || index < 0 || index >= codes.length)
            return -1;
        return codes[index];
    }

    /** A piece's kind, {@link #TABLE} or {@link #BOWL}. */
    public static int kind(int code)
    {
        return code >> 2;
    }

    // ---- The land under it

    @Override
    public int groundTop(int columnX, int columnZ, int top)
    {
        if (top == NONE)
            return top;
        double distance = fromDais(columnX, columnZ);
        if (distance <= APRON)
            return feet;
        if (distance > APRON + SHOULDER)
            return top;
        double share = (distance - APRON) / SHOULDER;
        share = share * share * (3 - 2 * share);
        return (int) Math.round(feet + (top - feet) * share);
    }

    @Override
    public ShoresBuild at(int columnX, int y, int columnZ)
    {
        if (columnX == urn[0] && y == urn[1] && columnZ == urn[2])
            return ShoresBuild.URN;
        var blocks = columns.get(ShoresMarks.key(columnX, columnZ));
        int index = y - feet;
        if (blocks == null || index < 0 || index >= blocks.length)
            return ShoresBuild.EMPTY;
        return blocks[index];
    }

    @Override
    public int @Nullable [] builtSpan(int columnX, int columnZ)
    {
        int bottom = Integer.MAX_VALUE;
        int top = Integer.MIN_VALUE;
        var blocks = columns.get(ShoresMarks.key(columnX, columnZ));
        if (blocks != null)
        {
            for (int index = 0; index < blocks.length; index++)
            {
                if (blocks[index] == ShoresBuild.EMPTY)
                    continue;
                bottom = Math.min(bottom, feet + index);
                top = Math.max(top, feet + index);
            }
        }
        if (columnX == urn[0] && columnZ == urn[2])
        {
            bottom = Math.min(bottom, urn[1]);
            top = Math.max(top, urn[1]);
        }
        return top < bottom ? null : new int[] { bottom, top };
    }
}
