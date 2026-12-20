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
 * The Precentor's mark: a bell frame. A flagged platform a block over the land, nine or eleven wide and five deep, a step up onto it in the middle of its
 * front and back, carries a frame across its middle: two pale ashlar piers six tall and a heavy lintel, its middle rune-cut, hanging a great bell whose
 * rope runs down to just over the pale urn standing under it. Low wing walls run on from the piers to the platform's ends, stepping down, and are the
 * cover. Pulling the rope tolls the bell, which draws the dominion's Heralds and its muster to it ({@link BellToll}). The frame runs across the throne's
 * light, inland to the sea, and the pad is levelled round it, its shoulders blending back into the land. Pure.
 */
public final class BellFrame implements ShoresMark
{
    /** Half the platform's width, past its middle column: nine or eleven wide. */
    public static final int    HALF_LEAST  = 4;
    public static final int    HALF_MOST   = 5;
    /** How often it is laid wide. */
    static final double        WIDE        = 0.35;
    /** Half the platform's depth, past the frame's row: five deep. */
    public static final int    DEPTH       = 2;
    /** Half its steps' width, past its middle. */
    public static final int    FLIGHT_HALF = 1;
    /** How far either side of the bell its piers stand, how tall they stand over the platform, and the lintel's height over it. */
    public static final int    PIER        = 2;
    public static final int    PIERS_TALL  = 6;
    public static final int    LINTEL      = PIERS_TALL;
    /** How far over the platform the bell's block hangs, under the lintel; the bell itself reaches down two blocks from the lintel. */
    public static final int    BELL        = LINTEL - 1;
    public static final int    MOUTH       = LINTEL - 2;
    /** The rope's blocks over the platform, from its knot up to just under the bell's mouth. */
    public static final int    ROPE_LOW    = 1;
    public static final int    ROPE_HIGH   = MOUTH - 1;
    /** How tall the wing walls stand beside the piers, stepping down a block each block out to their least. */
    public static final int    WING_TALL   = 3;
    public static final int    WING_LEAST  = 2;
    /** The walkable ground kept round its platform and steps, then how far the land blends back from the pad. */
    static final double        APRON       = 1.5;
    static final int           SHOULDER    = 4;
    /** The most the land under the pad may rise and fall before levelling, so it never cuts a pit or a cliff. */
    static final int           RELIEF      = 6;

    /** What one of its carved pieces is: a step, the bell, the rope or the rope's knot at its foot. */
    public static final int STAIR = 0;
    public static final int RING  = 1;
    public static final int ROPE  = 2;
    public static final int KNOT  = 3;

    private static final int TALL = LINTEL + 4;

    private final int       x;
    private final int       z;
    private final int       feet;
    private final int       half;
    private final Direction head;
    private final int       reach;
    private final int[]     urn;
    private final int[]     entry;
    // Per column, from the platform's own block up, what stands in it, and the carved piece where it is one
    private final Map<Long, ShoresBuild[]> columns = new HashMap<>();
    private final Map<Long, int[]>         pieces  = new HashMap<>();

    private BellFrame(int x, int z, int feet, int half, Direction head)
    {
        this.x = x;
        this.z = z;
        this.feet = feet;
        this.half = half;
        this.head = head;
        this.reach = reach(half);
        this.urn = new int[] { x, floor(), z };
        this.entry = new int[] { columnX(-DEPTH - 2, 0), feet + 1, columnZ(-DEPTH - 2, 0) };
    }

    /**
     * Lays one at a column, or null where the land won't take it.
     *
     * @param ground the top of a column as what was laid before has levelled it, or {@link ShoresTerrain#NONE}
     */
    public static @Nullable BellFrame lay(int x, int z, long seed, IntBinaryOperator ground)
    {
        var random = new SplittableRandom(seed);
        int rolledHalf = random.nextDouble() < WIDE ? HALF_MOST : HALF_LEAST;
        // Its frame always runs across the throne's light; which way its front looks is the roll's
        var first = random.nextBoolean() ? Direction.NORTH : Direction.SOUTH;
        for (int half = rolledHalf; half >= HALF_LEAST; half--)
        {
            for (var head : new Direction[] { first, first.getOpposite() })
            {
                var frame = lay(x, z, half, head, ground);
                if (frame != null)
                {
                    frame.build();
                    return frame;
                }
            }
        }
        return null;
    }

    private static @Nullable BellFrame lay(int x, int z, int half, Direction head, IntBinaryOperator ground)
    {
        var probe = new BellFrame(x, z, 0, half, head);
        int reach = probe.reach;
        // The pad stands at the land's middle height under it, and the land round it may not rise and fall too far
        var heights = new ArrayList<Integer>();
        int low = Integer.MAX_VALUE;
        int high = Integer.MIN_VALUE;
        for (int dz = -reach; dz <= reach; dz++)
        {
            for (int dx = -reach; dx <= reach; dx++)
            {
                double distance = probe.fromPad(x + dx, z + dz);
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
        return new BellFrame(x, z, heights.get(heights.size() / 2), half, head);
    }

    private static int reach(int half)
    {
        return (int) Math.ceil(Math.hypot(DEPTH + 1, half) + APRON + SHOULDER);
    }

    /** How far a column lies, flat, outside the platform and its steps' rows, 0 on or inside them. */
    private double fromPad(int columnX, int columnZ)
    {
        int dx = columnX - x;
        int dz = columnZ - z;
        int along = dx * head.getStepX() + dz * head.getStepZ();
        var right = head.getClockWise();
        int across = dx * right.getStepX() + dz * right.getStepZ();
        int outAlong = Math.max(0, Math.abs(along) - DEPTH - 1);
        int outAcross = Math.max(0, Math.abs(across) - half);
        return Math.sqrt(outAlong * outAlong + outAcross * outAcross);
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
        column(along, across)[y - (feet + 1)] = build;
    }

    private void carve(int along, int across, int y, int piece)
    {
        set(along, across, y, ShoresBuild.BELL);
        pieces.computeIfAbsent(ShoresMarks.key(columnX(along, across), columnZ(along, across)), ignored ->
        {
            var codes = new int[TALL];
            Arrays.fill(codes, -1);
            return codes;
        })[y - (feet + 1)] = piece;
    }

    private void build()
    {
        int floor = floor();
        // The flagged platform a block over the land
        for (int along = -DEPTH; along <= DEPTH; along++)
            for (int across = -half; across <= half; across++)
                set(along, across, floor - 1, ShoresBuild.FLAGSTONE);
        // A step up onto it in the middle of its front and back, level with it at its top
        for (int across = -FLIGHT_HALF; across <= FLIGHT_HALF; across++)
        {
            carve(-DEPTH - 1, across, floor - 1, STAIR << 2 | head.get2DDataValue());
            carve(DEPTH + 1, across, floor - 1, STAIR << 2 | head.getOpposite().get2DDataValue());
        }
        // The piers, the lintel across them with a rune cut in its middle, and a narrower course capping it
        for (int side : new int[] { -PIER, PIER })
            for (int y = floor; y < floor + PIERS_TALL; y++)
                set(0, side, y, ShoresBuild.ASHLAR);
        for (int across = -PIER; across <= PIER; across++)
            set(0, across, floor + LINTEL, across == 0 ? ShoresBuild.RUNE : ShoresBuild.ASHLAR);
        for (int across = -PIER + 1; across <= PIER - 1; across++)
            set(0, across, floor + LINTEL + 1, ShoresBuild.ASHLAR);
        // The wing walls running on to the platform's ends, stepping down
        for (int out = PIER + 1; out <= half; out++)
        {
            int tall = Math.max(WING_LEAST, WING_TALL - (out - PIER - 1));
            for (int side : new int[] { -out, out })
                for (int y = floor; y < floor + tall; y++)
                    set(0, side, y, ShoresBuild.ASHLAR);
        }
        // The bell under the lintel, its rope hanging from its mouth to its knot over the urn
        carve(0, 0, floor + BELL, RING << 2 | head.get2DDataValue());
        for (int y = floor + ROPE_LOW; y <= floor + ROPE_HIGH; y++)
            carve(0, 0, y, (y == floor + ROPE_LOW ? KNOT : ROPE) << 2);
    }

    /** The height someone stands at on the platform. */
    private int floor()
    {
        return feet + 2;
    }

    // ---- What it is

    @Override
    public ShoresPilgrim pilgrim()
    {
        return ShoresPilgrim.PRECENTOR;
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

    /** The way its front looks, the way its bell swings. */
    public Direction head()
    {
        return head;
    }

    /** Half its platform's width, past its middle column. */
    public int half()
    {
        return half;
    }

    /** The height someone stands at on its platform. */
    public int platform()
    {
        return floor();
    }

    /** Where someone stands on the land before its front step, looking up at the frame. */
    public int[] entry()
    {
        return entry;
    }

    /** Its front step's middle block, or its back step's. */
    public int[] step(boolean front)
    {
        int along = front ? -DEPTH - 1 : DEPTH + 1;
        return new int[] { columnX(along, 0), feet + 1, columnZ(along, 0) };
    }

    /** Where someone stands on its platform before the urn and the rope over it. */
    public int[] beforeUrn()
    {
        return new int[] { columnX(-1, 0), floor(), columnZ(-1, 0) };
    }

    /** The bell's block, under the lintel. */
    public int[] bell()
    {
        return new int[] { x, floor() + BELL, z };
    }

    /** The rope's lowest block, its knot, a block over the urn. */
    public int[] rope()
    {
        return new int[] { x, floor() + ROPE_LOW, z };
    }

    /** A carved piece at a block, its face's way in its low two bits and {@link #STAIR}, {@link #RING}, {@link #ROPE} or {@link #KNOT} over them, or -1. */
    public int piece(int columnX, int y, int columnZ)
    {
        var codes = pieces.get(ShoresMarks.key(columnX, columnZ));
        int index = y - (feet + 1);
        if (codes == null || index < 0 || index >= codes.length)
            return -1;
        return codes[index];
    }

    /** A piece's kind. */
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
        double distance = fromPad(columnX, columnZ);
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
        int index = y - (feet + 1);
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
                bottom = Math.min(bottom, feet + 1 + index);
                top = Math.max(top, feet + 1 + index);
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
