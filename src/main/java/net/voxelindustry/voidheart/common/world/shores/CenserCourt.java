package net.voxelindustry.voidheart.common.world.shores;

import net.minecraft.core.Direction;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.function.IntBinaryOperator;

import static net.voxelindustry.voidheart.common.world.shores.ShoresTerrain.NONE;

/**
 * The Thurifer's mark: a censer gallows. A square court seven or nine wide is sunk two or three blocks into the land, floored with flagstones and lined
 * with pale ashlar, a low kerb ringing it a block over the land; a stair is cut down into it from one side, a step for each block it sinks. Over its
 * middle two posts rising from the kerb hold a beam six over the court's floor, and from the beam a great stone censer hangs on a chain over the pale
 * urn, which stands on a low step. The censer's smoke lies in the court up to its rim ({@link #inSmoke}): the throne's light can't catch whoever stands
 * in it, the army sees them only near, and they see only a few blocks themselves. Laid on a pad levelled round it, its shoulders blending back into
 * the land. Pure.
 */
public final class CenserCourt implements ShoresMark
{
    /** Half the court's floor, past its middle column: seven or nine wide, nine or eleven with its walls. */
    public static final int    HALF_LEAST  = 3;
    public static final int    HALF_MOST   = 4;
    /** How often it is laid wide. */
    static final double        WIDE        = 0.35;
    /** How deep it is sunk, one step of its stair each. */
    public static final int    DEPTH_LEAST = 2;
    public static final int    DEPTH_MOST  = 3;
    /** Half its stair's width, past its middle. */
    public static final int    FLIGHT_HALF = 1;
    /** How far over its floor the gallows' beam lies, and the censer under it. */
    public static final int    BEAM        = 5;
    public static final int    CENSER      = 3;
    /** How far over the land its smoke stands, from the land's top: half its kerb. */
    public static final double SMOKE_OVER  = 0.5;
    /** The walkable ground kept round its kerb, then how far the land blends back from the pad. */
    static final double        APRON       = 1.5;
    static final int           SHOULDER    = 4;
    /** The most the land under the pad may rise and fall before levelling, so it never cuts a pit or a cliff. */
    static final int           RELIEF      = 6;

    /** What one of its carved pieces is: a step of its stair, its censer or the censer's chain. */
    public static final int STAIR = 0;
    public static final int CENSE = 1;
    public static final int CHAIN = 2;

    private static final int BELOW = DEPTH_MOST;
    private static final int TALL  = BELOW + BEAM + 2;

    private final int       x;
    private final int       z;
    private final int       feet;
    private final int       half;
    private final int       depth;
    private final Direction head;
    private final int       reach;
    private final int[]     urn;
    private final int[]     entry;
    // Per column, from the court's floor up, what stands in it, and the carved piece where it is one
    private final Map<Long, ShoresBuild[]> columns = new HashMap<>();
    private final Map<Long, int[]>         pieces  = new HashMap<>();

    private CenserCourt(int x, int z, int feet, int half, int depth, Direction head)
    {
        this.x = x;
        this.z = z;
        this.feet = feet;
        this.half = half;
        this.depth = depth;
        this.head = head;
        this.reach = reach(half);
        this.urn = new int[] { x, floor() + 1, z };
        this.entry = new int[] { columnX(-half - 2, 0), feet + 1, columnZ(-half - 2, 0) };
    }

    /**
     * Lays one at a column, or null where the land won't take it.
     *
     * @param ground the top of a column as what was laid before has levelled it, or {@link ShoresTerrain#NONE}
     */
    public static @Nullable CenserCourt lay(int x, int z, long seed, IntBinaryOperator ground)
    {
        var random = new SplittableRandom(seed);
        int rolledHalf = random.nextDouble() < WIDE ? HALF_MOST : HALF_LEAST;
        int depth = random.nextInt(DEPTH_LEAST, DEPTH_MOST + 1);
        var head = Direction.from2DDataValue(random.nextInt(4));
        // Narrower where the land won't take it wide
        for (int half = rolledHalf; half >= HALF_LEAST; half--)
        {
            var court = lay(x, z, half, depth, head, ground);
            if (court != null)
            {
                court.build();
                return court;
            }
        }
        return null;
    }

    private static @Nullable CenserCourt lay(int x, int z, int half, int depth, Direction head, IntBinaryOperator ground)
    {
        int reach = reach(half);
        // The pad stands at the land's middle height under it, and the land round it may not rise and fall too far
        var heights = new ArrayList<Integer>();
        int low = Integer.MAX_VALUE;
        int high = Integer.MIN_VALUE;
        for (int dz = -reach; dz <= reach; dz++)
        {
            for (int dx = -reach; dx <= reach; dx++)
            {
                double distance = fromKerb(half, dx, dz);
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
        return new CenserCourt(x, z, heights.get(heights.size() / 2), half, depth, head);
    }

    private static int reach(int half)
    {
        return (int) Math.ceil(Math.hypot(half + 1, half + 1) + APRON + SHOULDER);
    }

    /** How far a column lies, flat, outside its kerb's square, 0 on or inside it. */
    private static double fromKerb(int half, int dx, int dz)
    {
        int outX = Math.max(0, Math.abs(dx) - half - 1);
        int outZ = Math.max(0, Math.abs(dz) - half - 1);
        return Math.sqrt(outX * outX + outZ * outZ);
    }

    private int columnX(int along, int across)
    {
        return x + along * head.getStepX() + across * head.getClockWise().getStepX();
    }

    private int columnZ(int along, int across)
    {
        return z + along * head.getStepZ() + across * head.getClockWise().getStepZ();
    }

    private ShoresBuild[] column(int along, int across)
    {
        return columns.computeIfAbsent(ShoresMarks.key(columnX(along, across), columnZ(along, across)), ignored ->
        {
            var blocks = new ShoresBuild[TALL];
            Arrays.fill(blocks, ShoresBuild.EMPTY);
            return blocks;
        });
    }

    private void set(int along, int across, int y, ShoresBuild build)
    {
        column(along, across)[y - (floor() - 1)] = build;
    }

    private void carve(int along, int across, int y, int piece)
    {
        set(along, across, y, ShoresBuild.CENSER);
        pieces.computeIfAbsent(ShoresMarks.key(columnX(along, across), columnZ(along, across)), ignored ->
        {
            var codes = new int[TALL];
            Arrays.fill(codes, -1);
            return codes;
        })[y - (floor() - 1)] = piece;
    }

    private void build()
    {
        int floor = floor();
        int ring = half + 1;
        int out = head.getOpposite().get2DDataValue();
        for (int along = -ring; along <= ring; along++)
        {
            for (int across = -ring; across <= ring; across++)
            {
                if (Math.max(Math.abs(along), Math.abs(across)) <= half)
                {
                    // The court's floor, flagstones a block under where those in it stand
                    set(along, across, floor - 1, ShoresBuild.FLAGSTONE);
                    continue;
                }
                // Its lining up to the land, then the kerb a block over it, left open where the stair comes in
                boolean gap = along == -ring && Math.abs(across) <= FLIGHT_HALF;
                for (int y = floor - 1; y < feet; y++)
                    set(along, across, y, ShoresBuild.ASHLAR);
                if (!gap)
                {
                    set(along, across, feet, ShoresBuild.ASHLAR);
                    set(along, across, feet + 1, ShoresBuild.ASHLAR);
                }
            }
        }
        // The stair cut down into it, a step for each block it sinks, the top one level with the land, each on ashlar, climbing out
        for (int step = 1; step <= depth; step++)
        {
            int along = -ring + step - 1;
            int y = feet - step + 1;
            for (int across = -FLIGHT_HALF; across <= FLIGHT_HALF; across++)
            {
                for (int under = floor; under < y; under++)
                    set(along, across, under, ShoresBuild.ASHLAR);
                carve(along, across, y, STAIR << 2 | out);
            }
        }
        // The urn's low step, the gallows' posts rising from the kerb either side and its beam across, and the censer hung from it on its chain
        set(0, 0, floor, ShoresBuild.ASHLAR);
        for (int side : new int[] { -ring, ring })
            for (int y = feet + 2; y < floor + BEAM; y++)
                set(0, side, y, ShoresBuild.ASHLAR);
        for (int across = -ring; across <= ring; across++)
            set(0, across, floor + BEAM, ShoresBuild.ASHLAR);
        for (int y = floor + CENSER + 1; y < floor + BEAM; y++)
            carve(0, 0, y, CHAIN << 2);
        carve(0, 0, floor + CENSER, CENSE << 2);
    }

    /** The height someone stands at on the court's floor. */
    private int floor()
    {
        return feet - depth + 1;
    }

    // ---- What it is

    @Override
    public ShoresPilgrim pilgrim()
    {
        return ShoresPilgrim.THURIFER;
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

    /** The way its stair goes down into it. */
    public Direction head()
    {
        return head;
    }

    /** Half its floor, past its middle column. */
    public int half()
    {
        return half;
    }

    /** How many blocks it is sunk, one step of its stair each. */
    public int depth()
    {
        return depth;
    }

    /** The height someone stands at on its floor. */
    public int court()
    {
        return floor();
    }

    /** Where someone stands on the land before its stair's top, looking down it. */
    public int[] entry()
    {
        return entry;
    }

    /** A step of its stair, from the top down, its block. */
    public int[] step(int step)
    {
        return new int[] { columnX(-half - 2 + step, 0), feet - step + 1, columnZ(-half - 2 + step, 0) };
    }

    /** Where someone stands on its floor before the urn, at the stair's foot. */
    public int[] beforeUrn()
    {
        return new int[] { columnX(-1, 0), floor(), columnZ(-1, 0) };
    }

    /** Its censer's block. */
    public int[] censer()
    {
        return new int[] { x, floor() + CENSER, z };
    }

    /** A carved piece at a block, its face's way in its low two bits and {@link #STAIR}, {@link #CENSE} or {@link #CHAIN} over them, or -1. */
    public int piece(int columnX, int y, int columnZ)
    {
        var codes = pieces.get(ShoresMarks.key(columnX, columnZ));
        int index = y - (floor() - 1);
        if (codes == null || index < 0 || index >= codes.length)
            return -1;
        return codes[index];
    }

    /** A piece's kind. */
    public static int kind(int code)
    {
        return code >> 2;
    }

    /** The height its smoke stands to, a little over the land round it. */
    public double smokeTop()
    {
        return smokeTop(feet);
    }

    /** Whether a point lies in its smoke, over its floor up to its rim. */
    public boolean inSmoke(double pointX, double pointY, double pointZ)
    {
        return inSmoke(x, z, half, floor(), feet, pointX, pointY, pointZ);
    }

    /** How high a court's smoke stands, given the land's top round it. */
    public static double smokeTop(int feet)
    {
        return feet + 1 + SMOKE_OVER;
    }

    /** Whether a point lies in a court's smoke: over its floor's columns, from its floor up to a little over the land round it. */
    public static boolean inSmoke(int middleX, int middleZ, int half, int floor, int feet, double pointX, double pointY, double pointZ)
    {
        return Math.abs(Math.floor(pointX) - middleX) <= half && Math.abs(Math.floor(pointZ) - middleZ) <= half && pointY >= floor - 0.5
               && pointY < smokeTop(feet);
    }

    // ---- The land under it

    @Override
    public int groundTop(int columnX, int columnZ, int top)
    {
        if (top == NONE)
            return top;
        int dx = columnX - x;
        int dz = columnZ - z;
        if (Math.max(Math.abs(dx), Math.abs(dz)) <= half)
            return floor() - 1;
        double distance = fromKerb(half, dx, dz);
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
        int index = y - (floor() - 1);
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
                bottom = Math.min(bottom, floor() - 1 + index);
                top = Math.max(top, floor() - 1 + index);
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
