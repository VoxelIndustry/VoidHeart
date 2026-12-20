package net.voxelindustry.voidheart.common.world.shores;

import net.minecraft.core.Direction;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.function.IntBinaryOperator;

import static net.voxelindustry.voidheart.common.world.shores.ShoresTerrain.NONE;

/**
 * The Tallyman's mark: a stelae field. Nine to fourteen thin pale stelae, each two wide and two to four tall under a flat cap, stand in three or four
 * loose, broken ranks over a patch of trodden ash, their faces looking back down the field cut with tally notches in fives, a different count on each. At
 * the field's head stands a taller ledger stone, three wide and five tall, carved with an open book, the urn at its foot. The ranks break sight lines and the
 * tallest stelae are the cover. Whoever lingers among them is counted ({@link FieldCount}). Laid on a pad levelled round its patch, its shoulders blending
 * back into the land. Pure.
 */
public final class TallyField implements ShoresMark
{
    /** How many stelae stand in it, in how many ranks, and how far apart the ranks stand along it. */
    public static final int STELAE_LEAST = 9;
    public static final int STELAE_MOST  = 14;
    public static final int RANK         = 4;
    /** A stela's width, the gap between two in a rank, and its height over the land. */
    public static final int WIDE         = 2;
    public static final int GAP_LEAST    = 2;
    public static final int GAP_MOST     = 3;
    public static final int TALL_LEAST   = 2;
    public static final int TALL_MOST    = 4;
    /** How many stelae at least stand at the tallest, so the field has its cover. */
    public static final int TALLEST      = 2;
    /** The ledger stone's width and height, and the course its book's lower row is carved on. */
    public static final int LEDGER_WIDE  = 3;
    public static final int LEDGER_TALL  = 5;
    public static final int BOOK_FROM    = 2;
    /** The most notches a stela's course block carries: a five in each of its two rows. */
    public static final int PER_BLOCK    = 10;
    public static final int ROW          = PER_BLOCK / 2;
    /** The fewest notches a stela carries. */
    public static final int NOTCHES_LEAST = 3;
    /** How far the trodden ash runs past the stelae and the ledger. */
    public static final int FLOOR_MARGIN = 2;
    /** How often its head runs up toward the throne; otherwise it runs any way. */
    static final double     INLAND       = 0.5;
    /** The walkable ground kept round its patch, then how far the land blends back from the pad. */
    static final double     APRON        = 1.5;
    static final int        SHOULDER     = 4;
    /** The most the land under the pad may rise and fall before levelling, so it never cuts a pit or a cliff. */
    static final int        RELIEF       = 6;

    /** A stela's course: below its head, or its capped head's left or right block, as seen looking at its face. */
    public static final int SQUARE   = 0;
    public static final int LEFT     = 1;
    public static final int RIGHT    = 2;
    /** The ledger's pieces: its plain courses, its head's shoulders and crown, and the six tiles of its book, the top row first, each left to right. */
    public static final int PLAIN    = 0;
    public static final int CROWN    = 3;
    public static final int BOOK     = 4;
    public static final int BOOK_TILES = 6;

    private static final int LEDGER_BIT = 1 << 10;
    private static final int TALL       = LEDGER_TALL + 2;

    /** One stela: its left column as seen from before its face, its height, and how many notches it carries. */
    public record Stela(int leftX, int leftZ, int height, int notches)
    {
    }

    private final int       x;
    private final int       z;
    private final int       feet;
    private final Direction head;
    private final int       reach;
    // The patch's box in the field's own frame, along its head and across to its right, before its shift to its middle
    private final int       alongLow;
    private final int       alongHigh;
    private final int       acrossLow;
    private final int       acrossHigh;
    private final int       alongShift;
    private final int       acrossShift;
    private final int[]     urn;
    private final int[]     entry;
    private final Map<Long, ShoresBuild[]> columns = new HashMap<>();
    private final Map<Long, int[]>         pieces  = new HashMap<>();
    private final Set<Long>                floor   = new HashSet<>();
    private final List<Stela>              stelae  = new ArrayList<>();

    private TallyField(int x, int z, int feet, Direction head, Layout layout)
    {
        this.x = x;
        this.z = z;
        this.feet = feet;
        this.head = head;
        this.alongLow = layout.alongLow;
        this.alongHigh = layout.alongHigh;
        this.acrossLow = layout.acrossLow;
        this.acrossHigh = layout.acrossHigh;
        this.alongShift = -Math.floorDiv(alongLow + alongHigh, 2);
        this.acrossShift = -Math.floorDiv(acrossLow + acrossHigh, 2);
        this.reach = reach(layout);
        this.urn = new int[] { columnX(layout.ledger - 1, 0), feet + 1, columnZ(layout.ledger - 1, 0) };
        // A row in from the patch's ragged edge, before its first rank
        this.entry = new int[] { columnX(alongLow + 1, 0), feet + 1, columnZ(alongLow + 1, 0) };
    }

    /** Where its stelae and ledger stand in its own frame, as rolled, before it is laid on the land. */
    private record Layout(List<int[]> stelae, int ledger, int alongLow, int alongHigh, int acrossLow, int acrossHigh)
    {
    }

    /**
     * Lays one at a column, or null where the land won't take it.
     *
     * @param ground the top of a column as what was laid before has levelled it, or {@link ShoresTerrain#NONE}
     */
    public static @Nullable TallyField lay(int x, int z, long seed, IntBinaryOperator ground)
    {
        var random = new SplittableRandom(seed);
        int rolled = random.nextInt(STELAE_LEAST, STELAE_MOST + 1);
        var rolledHead = random.nextDouble() < INLAND ? Direction.NORTH : Direction.from2DDataValue(random.nextInt(4));
        long layoutSeed = random.nextLong();
        // Where the land is too rough for the field it rolled, it may fit turned another way, or with fewer stelae in fewer ranks
        for (int count = rolled; count >= STELAE_LEAST; count--)
        {
            var layout = layout(count, new SplittableRandom(layoutSeed));
            var field = lay(x, z, rolledHead, layout, ground);
            for (int turn = 0; field == null && turn < 4; turn++)
            {
                var head = Direction.from2DDataValue(turn);
                if (head != rolledHead)
                    field = lay(x, z, head, layout, ground);
            }
            if (field != null)
                return field;
        }
        return null;
    }

    /** Rolls where each stela stands, its height and its notches, and where the ledger stands, in the field's own frame. */
    private static Layout layout(int count, SplittableRandom random)
    {
        int ranks = count > 12 ? 4 : 3;
        int[] perRank = new int[ranks];
        Arrays.fill(perRank, count / ranks);
        for (int extra = count % ranks; extra > 0; )
        {
            int rank = random.nextInt(ranks);
            if (perRank[rank] == count / ranks)
            {
                perRank[rank]++;
                extra--;
            }
        }
        var stelae = new ArrayList<int[]>();
        int acrossLow = -1;
        int acrossHigh = 1;
        for (int rank = 0; rank < ranks; rank++)
        {
            int n = perRank[rank];
            int[] gaps = new int[n];
            int width = n * WIDE;
            for (int i = 1; i < n; i++)
            {
                gaps[i] = random.nextInt(GAP_LEAST, GAP_MOST + 1);
                width += gaps[i];
            }
            // Each rank sits a little aside of the others, and each stela a step out of its rank now and then
            int across = -width / 2 + random.nextInt(-1, 2);
            for (int i = 0; i < n; i++)
            {
                across += gaps[i];
                int along = rank * RANK + (random.nextDouble() < 0.35 ? (random.nextBoolean() ? 1 : -1) : 0);
                if (rank == 0)
                    along = Math.max(along, 0);
                int roll = random.nextInt(10);
                int height = roll < 3 ? 2 : roll < 7 ? 3 : 4;
                stelae.add(new int[] { along, across, height, 0 });
                acrossLow = Math.min(acrossLow, across);
                acrossHigh = Math.max(acrossHigh, across + WIDE - 1);
                across += WIDE;
            }
        }
        // The tallest few, for cover, then a different count of notches on each
        int tallest = (int) stelae.stream().filter(stela -> stela[2] == TALL_MOST).count();
        for (int pick = 0; tallest < TALLEST && pick < 50; pick++)
        {
            var stela = stelae.get(random.nextInt(stelae.size()));
            if (stela[2] != TALL_MOST)
            {
                stela[2] = TALL_MOST;
                tallest++;
            }
        }
        var used = new HashSet<Integer>();
        for (var stela : stelae)
        {
            int most = (stela[2] - 1) * WIDE * PER_BLOCK;
            int notches = random.nextInt(NOTCHES_LEAST, most + 1);
            for (int tries = 0; !used.add(notches) && tries < 20; tries++)
                notches = random.nextInt(NOTCHES_LEAST, most + 1);
            stela[3] = notches;
        }
        int ledger = (ranks - 1) * RANK + RANK + 1;
        return new Layout(stelae, ledger, -FLOOR_MARGIN, ledger + 1, acrossLow - FLOOR_MARGIN, acrossHigh + FLOOR_MARGIN);
    }

    private static @Nullable TallyField lay(int x, int z, Direction head, Layout layout, IntBinaryOperator ground)
    {
        var probe = new TallyField(x, z, 0, head, layout);
        int reach = probe.reach;
        // The pad stands at the land's middle height under it, and the land round it may not rise and fall too far
        var heights = new ArrayList<Integer>();
        int low = Integer.MAX_VALUE;
        int high = Integer.MIN_VALUE;
        for (int dz = -reach; dz <= reach; dz++)
        {
            for (int dx = -reach; dx <= reach; dx++)
            {
                double distance = probe.fromPatch(x + dx, z + dz);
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
        int feet = heights.get(heights.size() / 2);

        var field = new TallyField(x, z, feet, head, layout);
        field.build(layout);
        return field;
    }

    private static int reach(Layout layout)
    {
        double halfAlong = (layout.alongHigh - layout.alongLow) / 2.0 + 1;
        double halfAcross = (layout.acrossHigh - layout.acrossLow) / 2.0 + 1;
        return (int) Math.ceil(Math.hypot(halfAlong, halfAcross) + APRON + SHOULDER);
    }

    private int columnX(int along, int across)
    {
        along += alongShift;
        across += acrossShift;
        return x + along * head.getStepX() + across * head.getClockWise().getStepX();
    }

    private int columnZ(int along, int across)
    {
        along += alongShift;
        across += acrossShift;
        return z + along * head.getStepZ() + across * head.getClockWise().getStepZ();
    }

    /** How far a column lies, flat, outside the patch's box, 0 inside it. */
    private double fromPatch(int columnX, int columnZ)
    {
        int dx = columnX - x;
        int dz = columnZ - z;
        var right = head.getClockWise();
        int along = dx * head.getStepX() + dz * head.getStepZ() - alongShift;
        int across = dx * right.getStepX() + dz * right.getStepZ() - acrossShift;
        int outAlong = along < alongLow ? alongLow - along : Math.max(0, along - alongHigh);
        int outAcross = across < acrossLow ? acrossLow - across : Math.max(0, across - acrossHigh);
        return Math.sqrt(outAlong * outAlong + outAcross * outAcross);
    }

    private void set(int along, int across, int y, ShoresBuild build, int piece)
    {
        long key = ShoresMarks.key(columnX(along, across), columnZ(along, across));
        columns.computeIfAbsent(key, ignored ->
        {
            var blocks = new ShoresBuild[TALL];
            Arrays.fill(blocks, ShoresBuild.EMPTY);
            return blocks;
        })[y - feet] = build;
        pieces.computeIfAbsent(key, ignored ->
        {
            var codes = new int[TALL];
            Arrays.fill(codes, -1);
            return codes;
        })[y - feet] = piece;
    }

    private void build(Layout layout)
    {
        int facing = head.getOpposite().get2DDataValue();
        // The trodden ash, its edge ragged and its corners worn off
        for (int along = alongLow; along <= alongHigh; along++)
        {
            for (int across = acrossLow; across <= acrossHigh; across++)
            {
                boolean alongEdge = along == alongLow || along == alongHigh;
                boolean acrossEdge = across == acrossLow || across == acrossHigh;
                int cx = columnX(along, across), cz = columnZ(along, across);
                if (alongEdge && acrossEdge || (alongEdge || acrossEdge) && worn(cx, cz))
                    continue;
                set(along, across, feet, ShoresBuild.TRACK, -1);
                floor.add(ShoresMarks.key(cx, cz));
            }
        }
        // The stelae, their notches read along each row of the face from the top, a block's two rows of two fives at a time
        for (int[] stela : layout.stelae)
        {
            int along = stela[0], left = stela[1], height = stela[2];
            int notches = stela[3];
            stelae.add(new Stela(columnX(along, left), columnZ(along, left), height, notches));
            set(along, left, feet + height, ShoresBuild.STELA, facing | LEFT << 2);
            set(along, left + 1, feet + height, ShoresBuild.STELA, facing | RIGHT << 2);
            for (int course = height - 1; course >= 1; course--)
            {
                // A course's upper row of notches runs across both its blocks before its lower row starts
                int upper = Math.min(notches, ROW * WIDE);
                int leftUpper = Math.min(upper, ROW);
                int rightUpper = upper - leftUpper;
                notches -= upper;
                int lower = Math.min(notches, ROW * WIDE);
                int leftLower = Math.min(lower, ROW);
                int rightLower = lower - leftLower;
                notches -= lower;
                set(along, left, feet + course, ShoresBuild.STELA, facing | SQUARE << 2 | (leftUpper + leftLower) << 4);
                set(along, left + 1, feet + course, ShoresBuild.STELA, facing | SQUARE << 2 | (rightUpper + rightLower) << 4);
            }
        }
        // The ledger stone at the head: plain courses, its book across two, its head rounded on its shoulders over a crown
        for (int across = -1; across <= 1; across++)
        {
            for (int course = 1; course <= LEDGER_TALL; course++)
            {
                int part;
                if (course == LEDGER_TALL)
                    part = across < 0 ? LEFT : across > 0 ? RIGHT : CROWN;
                else if (course == BOOK_FROM || course == BOOK_FROM + 1)
                    part = BOOK + (course == BOOK_FROM + 1 ? 0 : LEDGER_WIDE) + across + 1;
                else
                    part = PLAIN;
                set(layout.ledger, across, feet + course, ShoresBuild.STELA, LEDGER_BIT | facing | part << 2);
            }
        }
    }

    /** Whether the patch's edge is worn off at a column. */
    private static boolean worn(int columnX, int columnZ)
    {
        long n = columnX * 0x9E3779B97F4A7C15L ^ columnZ * 0xC2B2AE3D27D4EB4FL;
        n ^= n >>> 31;
        n *= 0xBF58476D1CE4E5B9L;
        n ^= n >>> 29;
        return (n & 0xFF) < 0x70;
    }

    // ---- What it is

    @Override
    public ShoresPilgrim pilgrim()
    {
        return ShoresPilgrim.TALLYMAN;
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

    /** The way it runs, from its foot up to its ledger. */
    public Direction head()
    {
        return head;
    }

    /** The way its stelae's and its ledger's carved faces look, back down the field. */
    public Direction faces()
    {
        return head.getOpposite();
    }

    public List<Stela> stelae()
    {
        return stelae;
    }

    /** The ledger stone's middle column, its x and z. */
    public int[] ledger()
    {
        return new int[] { urn[0] + head.getStepX(), urn[2] + head.getStepZ() };
    }

    /** Where someone stands on its patch at its foot, before its first rank, looking up it. */
    public int[] entry()
    {
        return entry;
    }

    /** Whether a column lies on its trodden ash, among the stelae. */
    public boolean among(int columnX, int columnZ)
    {
        return floor.contains(ShoresMarks.key(columnX, columnZ));
    }

    /** How many columns of trodden ash it has. */
    public int floorSize()
    {
        return floor.size();
    }

    /** A stela's carved piece at a block, its face's way in its low two bits, its shoulder over them and its notches over that, or -1. */
    public int stela(int columnX, int y, int columnZ)
    {
        int code = piece(columnX, y, columnZ);
        return code < 0 || (code & LEDGER_BIT) != 0 ? -1 : code;
    }

    /** The ledger stone's piece at a block, its face's way in its low two bits and its part over them, or -1. */
    public int ledger(int columnX, int y, int columnZ)
    {
        int code = piece(columnX, y, columnZ);
        return code < 0 || (code & LEDGER_BIT) == 0 ? -1 : code & ~LEDGER_BIT;
    }

    private int piece(int columnX, int y, int columnZ)
    {
        var codes = pieces.get(ShoresMarks.key(columnX, columnZ));
        int index = y - feet;
        if (codes == null || index < 0 || index >= codes.length)
            return -1;
        return codes[index];
    }

    /** A stela piece's shoulder, {@link #SQUARE}, {@link #LEFT} or {@link #RIGHT}, and its notches. */
    public static int shoulder(int code)
    {
        return code >> 2 & 3;
    }

    public static int notches(int code)
    {
        return code >> 4;
    }

    /** A ledger piece's part. */
    public static int part(int code)
    {
        return code >> 2;
    }

    // ---- The land under it

    @Override
    public int groundTop(int columnX, int columnZ, int top)
    {
        if (top == NONE)
            return top;
        double distance = fromPatch(columnX, columnZ);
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
