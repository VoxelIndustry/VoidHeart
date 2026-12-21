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
 * The Lamplighter's mark: a processional lamp avenue. Two facing rows of three to five cold lamp-posts, each a pale plinth, a fluted shaft and a sooted
 * stone lantern four over the land, line a flagstone walk three wide and 9 to 15 long, which ends at a small lamp-shrine: four piers holding a stepped
 * roof over a flagstone floor, the pale urn standing under it. The roof is the cover; the posts break sight lines. Whoever stands at a cold lamp kindles
 * it, and the army keeps out of its light while it burns ({@link AvenueLight}). Laid on a long pad levelled round its walk, its shoulders blending back into
 * the land.
 * Pure.
 */
public final class LampAvenue implements ShoresMark
{
    /** How many posts stand in each row, and how far apart along the walk. */
    public static final int POSTS_LEAST = 3;
    public static final int POSTS_MOST  = 5;
    public static final int SPACING     = 3;
    /** How far off the walk's middle the rows stand, either side of its three flagstones. */
    public static final int ROW         = 2;
    public static final int WALK_HALF   = 1;
    /** A post's height over the land: a plinth, two of shaft, then the lamp. */
    public static final int POST        = 4;
    /** Half the shrine's width, and how tall its piers stand under the roof. */
    public static final int SHRINE_HALF = 2;
    public static final int PIERS       = 3;
    /** How often its walk runs up toward the throne, as a processional way does; otherwise it runs any way. */
    static final double     INLAND      = 0.5;
    /** The walkable ground kept round it, past the shrine's sides, then how far the land blends back from the pad. */
    static final double     APRON       = 2.5;
    static final int        SHOULDER    = 4;
    /** How far the pad reaches out from the line along the walk's middle. */
    private static final double PAD     = SHRINE_HALF + APRON;
    /** The most the land under the pad may rise and fall before levelling, so it never cuts a pit or a cliff. */
    static final int        RELIEF      = 6;

    /** What one of a post's carved pieces is. */
    public static final int SHAFT = 0;
    public static final int HEAD  = 1;
    public static final int LAMP  = 2;

    private static final int TALL = POST + 2 + 1;

    private final int       x;
    private final int       z;
    private final int       feet;
    private final int       posts;
    private final Direction head;
    private final int       reach;
    private final int[]     urn;
    private final int[]     entry;
    // Per column, from the ground's top up, what stands in it
    private final Map<Long, ShoresBuild[]> columns = new HashMap<>();
    private final List<int[]>              lamps   = new ArrayList<>();

    private LampAvenue(int x, int z, int feet, int posts, Direction head)
    {
        this.x = x;
        this.z = z;
        this.feet = feet;
        this.posts = posts;
        this.head = head;
        this.reach = reach(posts);
        int last = SPACING * posts + SHRINE_HALF;
        this.urn = new int[] { columnX(foot() + last, 0), feet + 1, columnZ(foot() + last, 0) };
        this.entry = new int[] { columnX(foot(), 0), feet + 1, columnZ(foot(), 0) };
    }

    /**
     * Lays one at a column, or null where the land won't take it.
     *
     * @param ground the top of a column as what was laid before has levelled it, or {@link ShoresTerrain#NONE}
     */
    public static @Nullable LampAvenue lay(int x, int z, long seed, IntBinaryOperator ground)
    {
        var random = new SplittableRandom(seed);
        int rolled = random.nextInt(POSTS_LEAST, POSTS_MOST + 1);
        var rolledHead = random.nextDouble() < INLAND ? Direction.NORTH : Direction.from2DDataValue(random.nextInt(4));
        // Where the land is too rough for the avenue it rolled, it may fit turned another way, or shorter
        for (int posts = rolled; posts >= POSTS_LEAST; posts--)
        {
            var avenue = lay(x, z, posts, rolledHead, ground);
            for (int turn = 0; avenue == null && turn < 4; turn++)
            {
                var head = Direction.from2DDataValue(turn);
                if (head != rolledHead)
                    avenue = lay(x, z, posts, head, ground);
            }
            if (avenue != null)
                return avenue;
        }
        return null;
    }

    private static @Nullable LampAvenue lay(int x, int z, int posts, Direction head, IntBinaryOperator ground)
    {
        int reach = reach(posts);
        // The pad stands at the land's middle height under it, and the land round it may not rise and fall too far
        var heights = new ArrayList<Integer>();
        int low = Integer.MAX_VALUE;
        int high = Integer.MIN_VALUE;
        for (int dz = -reach; dz <= reach; dz++)
        {
            for (int dx = -reach; dx <= reach; dx++)
            {
                double distance = fromWalk(posts, head, dx, dz);
                if (distance > PAD + SHOULDER)
                    continue;
                int top = ground.applyAsInt(x + dx, z + dz);
                if (top == NONE)
                    return null;
                low = Math.min(low, top);
                high = Math.max(high, top);
                if (distance <= PAD)
                    heights.add(top);
            }
        }
        if (high - low > RELIEF)
            return null;
        heights.sort(Integer::compare);
        int feet = heights.get(heights.size() / 2);

        var avenue = new LampAvenue(x, z, feet, posts, head);
        avenue.build();
        return avenue;
    }

    /** How far a column lies, flat, from the line along the walk's middle from its foot to the shrine's back. */
    private static double fromWalk(int posts, Direction head, int dx, int dz)
    {
        var across = head.getClockWise();
        int along = dx * head.getStepX() + dz * head.getStepZ();
        int side = dx * across.getStepX() + dz * across.getStepZ();
        int foot = -(span(posts) / 2);
        int past = along < foot ? foot - along : along > foot + span(posts) - 1 ? along - (foot + span(posts) - 1) : 0;
        return Math.sqrt(past * past + side * side);
    }

    /** How far from its middle the land it levels reaches. */
    private static int reach(int posts)
    {
        int span = span(posts);
        return (int) Math.ceil(Math.max(span - 1 - span / 2, span / 2) + PAD + SHOULDER);
    }

    /** How long it runs, its walk and its shrine. */
    private static int span(int posts)
    {
        return SPACING * posts + SHRINE_HALF * 2 + 1;
    }

    /** How far along from its middle its walk's foot lies. */
    private int foot()
    {
        return -(span(posts) / 2);
    }

    private int columnX(int along, int across)
    {
        return x + along * head.getStepX() + across * head.getClockWise().getStepX();
    }

    private int columnZ(int along, int across)
    {
        return z + along * head.getStepZ() + across * head.getClockWise().getStepZ();
    }

    private void set(int along, int across, int y, ShoresBuild build)
    {
        columns.computeIfAbsent(ShoresMarks.key(columnX(along, across), columnZ(along, across)), ignored ->
        {
            var blocks = new ShoresBuild[TALL];
            java.util.Arrays.fill(blocks, ShoresBuild.EMPTY);
            return blocks;
        })[y - feet] = build;
    }

    private void build()
    {
        int walk = SPACING * posts;
        // The walk's flagstones, set flush into the land
        for (int i = 0; i < walk; i++)
            for (int across = -WALK_HALF; across <= WALK_HALF; across++)
                set(foot() + i, across, feet, ShoresBuild.FLAGSTONE);
        // The posts facing each other across it: a plinth, the shaft and its head, and the lamp
        for (int k = 0; k < posts; k++)
        {
            int along = foot() + 1 + SPACING * k;
            for (int side : new int[] { -ROW, ROW })
            {
                set(along, side, feet + 1, ShoresBuild.ASHLAR);
                set(along, side, feet + 2, ShoresBuild.AVENUE);
                set(along, side, feet + 3, ShoresBuild.AVENUE);
                set(along, side, feet + POST, ShoresBuild.AVENUE);
                lamps.add(new int[] { columnX(along, side), feet + POST, columnZ(along, side) });
            }
        }
        // The shrine at its head: a flagstone floor, a pier at each corner and a stepped roof over them, a rune-cut stone at its top
        int middle = foot() + walk + SHRINE_HALF;
        for (int along = -SHRINE_HALF; along <= SHRINE_HALF; along++)
        {
            for (int across = -SHRINE_HALF; across <= SHRINE_HALF; across++)
            {
                set(middle + along, across, feet, ShoresBuild.FLAGSTONE);
                if (Math.abs(along) == SHRINE_HALF && Math.abs(across) == SHRINE_HALF)
                    for (int y = feet + 1; y <= feet + PIERS; y++)
                        set(middle + along, across, y, ShoresBuild.ASHLAR);
                set(middle + along, across, feet + PIERS + 1, ShoresBuild.ASHLAR);
                if (Math.abs(along) < SHRINE_HALF && Math.abs(across) < SHRINE_HALF)
                    set(middle + along, across, feet + PIERS + 2, ShoresBuild.ASHLAR);
            }
        }
        set(middle, 0, feet + PIERS + 3, ShoresBuild.RUNE);
    }

    // ---- What it is

    @Override
    public ShoresPilgrim pilgrim()
    {
        return ShoresPilgrim.LAMPLIGHTER;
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

    /** The way its walk runs, from its foot to its shrine. */
    public Direction head()
    {
        return head;
    }

    /** How many posts stand in each of its rows. */
    public int posts()
    {
        return posts;
    }

    /** Its lamps, each the block it stands at on its post. */
    public List<int[]> lamps()
    {
        return lamps;
    }

    /** Where someone stands on the walk's first flagstone, before going up it. */
    public int[] entry()
    {
        return entry;
    }

    /** The shrine's floor's columns under its roof, each its x and z, the urn's among them. */
    public List<int[]> sheltered()
    {
        var under = new ArrayList<int[]>();
        int middle = foot() + SPACING * posts + SHRINE_HALF;
        for (int along = -SHRINE_HALF; along <= SHRINE_HALF; along++)
            for (int across = -SHRINE_HALF; across <= SHRINE_HALF; across++)
                if (Math.abs(along) < SHRINE_HALF || Math.abs(across) < SHRINE_HALF)
                    under.add(new int[] { columnX(middle + along, across), columnZ(middle + along, across) });
        return under;
    }

    /** A post's carved piece at a block, {@link #SHAFT}, {@link #HEAD} or {@link #LAMP}, or -1. */
    public int piece(int columnX, int y, int columnZ)
    {
        if (at(columnX, y, columnZ) != ShoresBuild.AVENUE)
            return -1;
        int over = y - feet;
        return over == POST ? LAMP : over == POST - 1 ? HEAD : SHAFT;
    }

    // ---- The land under it

    @Override
    public int groundTop(int columnX, int columnZ, int top)
    {
        if (top == NONE)
            return top;
        double distance = fromWalk(posts, head, columnX - x, columnZ - z);
        if (distance <= PAD)
            return feet;
        if (distance > PAD + SHOULDER)
            return top;
        double share = (distance - PAD) / SHOULDER;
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
