package net.voxelindustry.voidheart.common.world.shores;

import net.minecraft.core.Direction;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.function.IntBinaryOperator;

import static net.voxelindustry.voidheart.common.world.shores.ShoresTerrain.NONE;

/**
 * The Ferryman's mark: a funerary barque carved in pale ashlar, half sunk in the ash as if the tide of nothing once came this far. Its hull is five wide
 * amidships, narrowing to a post at each end, its gunwale a block over the land amidships and its sheer climbing toward each end in steps, and its prow
 * and stern posts stand five or six tall and hook in over its hold, roofing the column under each hook. The hold lies a block under the land, floored
 * with flagstones; a gap in one side amidships has a stair down into it. Stone oars lie run out on the ash along both sides, and the pale urn stands in the hold under the
 * stern's curl. When the coast's tide is high the hold floods with a shallow sheet of it ({@link BarqueTide}). Laid on a pad levelled for it, its
 * shoulders blending back into the land. Pure.
 */
public final class StoneBarque implements ShoresMark
{
    /** Half its length, from its middle to the foot of a post: it is 11 to 15 long. */
    public static final int HALF_LEAST = 5;
    public static final int HALF_MOST  = 7;
    /** Half its beam amidships, from its keel line to the outer face of a side: five wide. */
    public static final int BEAM       = 2;
    /** How far over the land its gunwale stands amidships, and a block, two and three from each post, where its sheer climbs, each step a stair over it. */
    public static final int   GUNWALE  = 1;
    static final int[]        SHEER    = { 3, 2, 1 };
    /** How far over the land its prow and stern posts stand. */
    public static final int POST_LEAST = 5;
    public static final int POST_MOST  = 6;
    /** How far its oars lie out from its sides, and how far apart they lie along it. */
    public static final int OAR_LENGTH = 3;
    static final int        OAR_EVERY  = 2;
    /** How often an oar is still there, and how often one left has its blade. */
    static final double     OAR_LEFT   = 0.85;
    static final double     OAR_WHOLE  = 0.85;
    /** How often it lies with its prow inland, as it came in off the sea; otherwise it lies any way. */
    static final double     INLAND     = 0.4;
    /** The walkable ground kept round its oars' blades, then how far the land blends back from the pad. */
    static final double     APRON      = 2.5;
    static final int        SHOULDER   = 4;
    /** The most the land under the pad may rise and fall before levelling, so it never cuts a pit or a cliff. */
    static final int        RELIEF     = 6;

    /** What a carved piece of it is, in the high bits of its code over its facing's 2D data value. */
    public static final int STAIR = 0;
    public static final int LOOM  = 1;
    public static final int BLADE = 2;
    /** An upside-down stair, a post's hook, hanging toward the hold's middle. */
    public static final int HOOK  = 3;

    private final int       x;
    private final int       z;
    private final int       feet;
    private final int       half;
    private final Direction bow;
    private final double    pad;
    private final int       reach;
    private final int[]     urn = new int[3];
    // Per column, from a block under the land up, what stands in it
    private final Map<Long, ShoresBuild[]> columns = new HashMap<>();
    // Per column, the carved piece in it: its height and code
    private final Map<Long, int[]>         pieces  = new HashMap<>();
    private final List<int[]>              hold    = new ArrayList<>();
    private int[]                          entry;

    private StoneBarque(int x, int z, int feet, int half, Direction bow, double pad)
    {
        this.x = x;
        this.z = z;
        this.feet = feet;
        this.half = half;
        this.bow = bow;
        this.pad = pad;
        this.reach = (int) Math.ceil(pad + SHOULDER);
    }

    /**
     * Lays one at a column, or null where the land won't take it.
     *
     * @param ground the top of a column as what was laid before has levelled it, or {@link ShoresTerrain#NONE}
     */
    public static @Nullable StoneBarque lay(int x, int z, long seed, IntBinaryOperator ground)
    {
        var random = new SplittableRandom(seed);
        int half = random.nextInt(HALF_LEAST, HALF_MOST + 1);
        var bow = random.nextDouble() < INLAND ? Direction.NORTH : Direction.from2DDataValue(random.nextInt(4));
        double pad = Math.max(half, BEAM + OAR_LENGTH) + APRON;
        int reach = (int) Math.ceil(pad + SHOULDER);

        // The pad stands at the land's middle height under it, and the land round it may not rise and fall too far
        var heights = new ArrayList<Integer>();
        int low = Integer.MAX_VALUE;
        int high = Integer.MIN_VALUE;
        for (int dz = -reach; dz <= reach; dz++)
        {
            for (int dx = -reach; dx <= reach; dx++)
            {
                double distance = Math.sqrt(dx * dx + dz * dz);
                if (distance > reach)
                    continue;
                int top = ground.applyAsInt(x + dx, z + dz);
                if (top == NONE)
                    return null;
                low = Math.min(low, top);
                high = Math.max(high, top);
                if (distance <= pad)
                    heights.add(top);
            }
        }
        if (high - low > RELIEF)
            return null;
        heights.sort(Integer::compare);
        int feet = heights.get(heights.size() / 2);

        var barque = new StoneBarque(x, z, feet, half, bow, pad);
        int sternPost = random.nextInt(POST_LEAST, POST_MOST + 1);
        int prowPost = random.nextInt(POST_LEAST, POST_MOST + 1);
        int side = random.nextBoolean() ? 1 : -1;
        barque.carve(prowPost, sternPost, side, random);
        return barque;
    }

    /** How far from its keel line its outer faces stand a distance along it from its middle: a post at each end, narrowing toward them. */
    private int beamAt(int along)
    {
        int from = Math.abs(along);
        if (from > half)
            return -1;
        if (from == half)
            return 0;
        return from >= half - 2 ? 1 : BEAM;
    }

    private boolean inside(int along, int across)
    {
        int beam = beamAt(along);
        return beam >= 0 && Math.abs(across) <= beam;
    }

    private boolean side(int along, int across)
    {
        if (!inside(along, across))
            return false;
        return !inside(along + 1, across) || !inside(along - 1, across) || !inside(along, across + 1) || !inside(along, across - 1);
    }

    /** The column a place along and across it stands in. */
    private int columnX(int along, int across)
    {
        var abeam = bow.getClockWise();
        return x + along * bow.getStepX() + across * abeam.getStepX();
    }

    private int columnZ(int along, int across)
    {
        var abeam = bow.getClockWise();
        return z + along * bow.getStepZ() + across * abeam.getStepZ();
    }

    private ShoresBuild[] column(int along, int across)
    {
        return columns.computeIfAbsent(ShoresMarks.key(columnX(along, across), columnZ(along, across)), ignored ->
        {
            var blocks = new ShoresBuild[POST_MOST + 3];
            java.util.Arrays.fill(blocks, ShoresBuild.EMPTY);
            return blocks;
        });
    }

    private void set(int along, int across, int y, ShoresBuild build)
    {
        column(along, across)[y - (feet - 1)] = build;
    }

    /** Sets the carved piece of a column, a kind turned a way, at a height. */
    private void piece(int along, int across, int y, int kind, Direction facing)
    {
        pieces.put(ShoresMarks.key(columnX(along, across), columnZ(along, across)), new int[] { y, kind << 2 | facing.get2DDataValue() });
    }

    private void carve(int prowPost, int sternPost, int entrySide, SplittableRandom random)
    {
        for (int along = -half; along <= half; along++)
        {
            int beam = beamAt(along);
            for (int across = -beam; across <= beam; across++)
            {
                int fromPost = half - Math.abs(along);
                var toPost = along > 0 ? bow : bow.getOpposite();
                if (fromPost == 0)
                {
                    // A post: up to its height, hooking in over the hold at its top, the hook's tip hanging toward the middle
                    int post = along > 0 ? prowPost : sternPost;
                    for (int y = feet - 1; y <= feet + post; y++)
                        set(along, across, y, ShoresBuild.ASHLAR);
                    int in = along - Integer.signum(along);
                    set(in, across, feet + post, ShoresBuild.ASHLAR);
                    piece(in - Integer.signum(along), across, feet + post, HOOK, toPost.getOpposite());
                }
                else if (side(along, across))
                {
                    // The sheer: low amidships, climbing toward the posts a step at a time, each step a stair climbing toward its post
                    int top = fromPost <= SHEER.length ? SHEER[fromPost - 1] : GUNWALE;
                    for (int y = feet - 1; y <= feet + top; y++)
                        set(along, across, y, ShoresBuild.ASHLAR);
                    if (fromPost <= SHEER.length)
                        piece(along, across, feet + top + 1, STAIR, toPost);
                }
                else
                {
                    set(along, across, feet - 1, ShoresBuild.FLAGSTONE);
                    hold.add(new int[] { columnX(along, across), columnZ(along, across) });
                }
            }
        }

        // A gap in one side amidships with a stair down into the hold, its top step level with the land
        var outward = entrySide > 0 ? bow.getClockWise() : bow.getCounterClockWise();
        var gap = column(0, entrySide * BEAM);
        for (int y = feet + 1; y <= feet + GUNWALE; y++)
            gap[y - (feet - 1)] = ShoresBuild.EMPTY;
        piece(0, entrySide * (BEAM - 1), feet, STAIR, outward);
        entry = new int[] { columnX(0, entrySide * BEAM), feet + 1, columnZ(0, entrySide * BEAM) };

        // The urn in the hold's last column under the stern's curl
        urn[0] = columnX(-(half - 1), 0);
        urn[1] = feet;
        urn[2] = columnZ(-(half - 1), 0);

        // Oars run out on the ash along both sides, a few gone or broken short, none before the gap
        for (int sideOf : new int[] { -1, 1 })
        {
            var out = sideOf > 0 ? bow.getClockWise() : bow.getCounterClockWise();
            for (int along = -(half - 3); along <= half - 3; along += OAR_EVERY)
            {
                boolean left = random.nextDouble() < OAR_LEFT;
                boolean whole = random.nextDouble() < OAR_WHOLE;
                if (!left || sideOf == entrySide && Math.abs(along) <= 1)
                    continue;
                for (int out1 = 1; out1 <= OAR_LENGTH; out1++)
                {
                    boolean blade = out1 == OAR_LENGTH;
                    if (blade && !whole)
                        break;
                    piece(along, sideOf * (BEAM + out1), feet + 1, blade ? BLADE : LOOM, out);
                }
            }
        }
    }

    // ---- What it is

    @Override
    public ShoresPilgrim pilgrim()
    {
        return ShoresPilgrim.FERRYMAN;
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

    /** Which way its prow points. */
    public Direction bow()
    {
        return bow;
    }

    /** The way its hold's tide draws whoever stands in it: toward the stern. */
    public Direction stern()
    {
        return bow.getOpposite();
    }

    /** How long it is from the foot of its stern post to its prow's. */
    public int length()
    {
        return half * 2 + 1;
    }

    /** Its hold's columns, each its x and z; the floor of each lies at {@link #feet} - 1, so those standing in it stand at {@link #feet}. */
    public List<int[]> holdCells()
    {
        return hold;
    }

    /** Where someone stands at the gap in its side before stepping down into the hold. */
    public int[] entry()
    {
        return entry;
    }

    /** A carved piece at a block, its kind in the high bits and its facing's 2D data value in the low two, or -1. */
    public int piece(int columnX, int y, int columnZ)
    {
        var piece = pieces.get(ShoresMarks.key(columnX, columnZ));
        return piece == null || piece[0] != y ? -1 : piece[1];
    }

    // ---- The land under it

    @Override
    public int groundTop(int columnX, int columnZ, int top)
    {
        if (top == NONE)
            return top;
        var blocks = columns.get(ShoresMarks.key(columnX, columnZ));
        if (blocks != null && blocks[0] == ShoresBuild.FLAGSTONE)
            return feet - 1;
        double dx = columnX - x;
        double dz = columnZ - z;
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance <= pad)
            return feet;
        if (distance > pad + SHOULDER)
            return top;
        double share = (distance - pad) / SHOULDER;
        share = share * share * (3 - 2 * share);
        return (int) Math.round(feet + (top - feet) * share);
    }

    @Override
    public ShoresBuild at(int columnX, int y, int columnZ)
    {
        if (columnX == urn[0] && y == urn[1] && columnZ == urn[2])
            return ShoresBuild.URN;
        if (piece(columnX, y, columnZ) >= 0)
            return ShoresBuild.BARQUE;
        var blocks = columns.get(ShoresMarks.key(columnX, columnZ));
        int index = y - (feet - 1);
        if (blocks == null || index < 0 || index >= blocks.length)
            return ShoresBuild.EMPTY;
        return blocks[index];
    }

    @Override
    public int @Nullable [] builtSpan(int columnX, int columnZ)
    {
        long key = ShoresMarks.key(columnX, columnZ);
        int bottom = Integer.MAX_VALUE;
        int top = Integer.MIN_VALUE;
        var blocks = columns.get(key);
        if (blocks != null)
        {
            for (int index = 0; index < blocks.length; index++)
            {
                if (blocks[index] == ShoresBuild.EMPTY)
                    continue;
                bottom = Math.min(bottom, feet - 1 + index);
                top = Math.max(top, feet - 1 + index);
            }
        }
        var piece = pieces.get(key);
        if (piece != null)
        {
            bottom = Math.min(bottom, piece[0]);
            top = Math.max(top, piece[0]);
        }
        if (columnX == urn[0] && columnZ == urn[2])
        {
            bottom = Math.min(bottom, urn[1]);
            top = Math.max(top, urn[1]);
        }
        return top < bottom ? null : new int[] { bottom, top };
    }
}
