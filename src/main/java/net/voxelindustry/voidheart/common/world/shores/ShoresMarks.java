package net.voxelindustry.voidheart.common.world.shores;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

import static net.voxelindustry.voidheart.common.world.shores.ShoresTerrain.NONE;

/**
 * A pilgrim's marks on its dominion's open land, eight to fifteen of them over the muster and way bands, each where it covers the most open land still
 * lying further than {@link #COVER} from anything standing on it, until none is left; then, short of eight, where the land lies furthest from a site. They keep clear of every other work and of the borders, and level
 * the land after the tombs. Only the families built so far are laid ({@link #built}). Pure.
 */
public final class ShoresMarks implements ShoresStructure
{
    public static final int LEAST  = 8;
    public static final int MOST   = 15;
    /** No open column of the muster and way bands lies further than this from a site, which {@code ShoresMarksTest} holds to. */
    public static final int GUARD  = 80;
    /** How far round its middle a mark is counted as covering the land, short of {@link #GUARD} by the reach of its stones and a margin. */
    static final double     COVER  = 68;
    /** How far a mark keeps from its dominion's borders and from every other work. */
    static final int        EDGE_CLEAR = 24;
    static final int        CLEAR      = 6;
    /** How far over the ground a work must stand to count as a site: cover from the throne's light, not only paving. */
    public static final int STANDS     = 2;
    /** The grid sites are looked for on, in blocks, and how many columns of each of its cells are read. */
    static final int        CELL       = 4;
    static final int        SAMPLE     = 2;
    /** How much a cell's score is shaken, so marks fall unevenly; and how far apart the cells marks are tried at stand, in cells. */
    static final double     JITTER     = 6;
    static final int        STRIDE     = 2;
    private static final long SALT      = 0x3A_9D1_C7L;
    private static final long MARK_SALT = 0x51F0_B2DL;

    private final List<ShoresMark> marks = new ArrayList<>();

    /**
     * @param before what levels the land before the marks, in order
     * @param others what else stands on the dominion and levels nothing, the wrecks
     */
    ShoresMarks(ShoresPlan plan, int dominion, List<ShoresStructure> before, List<ShoresStructure> others)
    {
        var pilgrim = plan.pilgrim(dominion);
        if (!built(pilgrim))
            return;
        var random = new SplittableRandom(plan.seed() ^ SALT ^ dominion * 0x9E37_79B9_7F4A_7C15L);
        var ground = new Ground(plan, before, others);

        int west = VoidShores.dominionWest(dominion);
        int columns = VoidShores.DOMINION_WIDTH / CELL;
        int rows = ShoresTerrain.DEPTH / CELL;
        int size = columns * rows;
        double[] distance = new double[size];
        boolean[] open = new boolean[size];
        boolean[] candidate = new boolean[size];
        double[] jitter = new double[size];
        Arrays.fill(distance, Double.MAX_VALUE / 4);
        for (int row = 0; row < rows; row++)
        {
            for (int column = 0; column < columns; column++)
            {
                int cell = row * columns + column;
                jitter[cell] = random.nextDouble() * JITTER;
                boolean site = false;
                boolean taken = false;
                boolean land = false;
                for (int sz = 0; sz < CELL; sz += SAMPLE)
                {
                    for (int sx = 0; sx < CELL; sx += SAMPLE)
                    {
                        int x = west + column * CELL + sx;
                        int z = -(row * CELL + sz);
                        int stands = ground.stands(x, z);
                        land |= stands != Ground.VOID;
                        site |= stands == Ground.SITE;
                        taken |= stands == Ground.SITE || stands == Ground.TAKEN;
                    }
                }
                if (site)
                    distance[cell] = 0;
                int inland = row * CELL + CELL / 2;
                open[cell] = land && !taken && inland >= ShoresTerrain.STRAND && inland < ShoresTerrain.WAY;
                int x = west + column * CELL + CELL / 2;
                candidate[cell] = open[cell] && x >= west + EDGE_CLEAR && x < west + VoidShores.DOMINION_WIDTH - EDGE_CLEAR;
            }
        }
        chamfer(distance, columns, rows);

        // Each mark goes where it covers the most open land still lying far from any site, the probes every other cell
        boolean[] uncovered = new boolean[size];
        for (int cell = 0; cell < size; cell++)
            uncovered[cell] = open[cell] && probe(cell, columns) && distance[cell] > COVER;
        int span = (int) Math.ceil(COVER / CELL);
        var offsets = new ArrayList<int[]>();
        for (int dr = -span; dr <= span; dr++)
        {
            for (int dc = -span; dc <= span; dc++)
            {
                if (Math.hypot(dr, dc) * CELL <= COVER)
                    offsets.add(new int[] { dc, dr });
            }
        }
        boolean[] tried = new boolean[size];
        while (marks.size() < MOST)
        {
            int best = -1;
            double bestScore = 0;
            boolean covering = false;
            for (int cell = 0; cell < size; cell++)
                covering |= uncovered[cell];
            // A first pass by the open land each would cover, while some lies uncovered; then, while too few stand, by how far each lies from any site
            for (int pass = covering ? 0 : 1; pass < 2 && best < 0; pass++)
            {
                for (int cell = 0; cell < size; cell++)
                {
                    if (!candidate[cell] || tried[cell] || !gridded(cell, columns))
                        continue;
                    double score;
                    if (pass == 0)
                    {
                        int count = 0;
                        int column = cell % columns;
                        int row = cell / columns;
                        for (int[] offset : offsets)
                        {
                            int c = column + offset[0];
                            int r = row + offset[1];
                            if (c >= 0 && c < columns && r >= 0 && r < rows && uncovered[r * columns + c])
                                count++;
                        }
                        if (count == 0)
                            continue;
                        score = count + jitter[cell] / JITTER;
                    }
                    // Once the land is covered, or no site left would cover more, the marks still wanted go where it lies furthest from any site
                    else if (marks.size() < LEAST)
                        score = distance[cell] + jitter[cell];
                    else
                        continue;
                    if (score > bestScore)
                    {
                        bestScore = score;
                        best = cell;
                    }
                }
            }
            if (best < 0)
                break;
            tried[best] = true;
            int x = west + best % columns * CELL + random.nextInt(CELL);
            int z = -(best / columns * CELL + random.nextInt(CELL));
            var mark = lay(pilgrim, x, z, plan.seed() ^ MARK_SALT ^ x * 0x2545_F491L ^ z * 0x9E37_79B9L, ground);
            if (mark == null || !clear(mark, ground))
                continue;
            marks.add(mark);
            for (int cell = 0; cell < size; cell++)
            {
                int cellX = west + cell % columns * CELL + CELL / 2;
                int cellZ = -(cell / columns * CELL + CELL / 2);
                double away = Math.hypot(cellX - mark.x(), cellZ - mark.z());
                distance[cell] = Math.min(distance[cell], away);
                if (away <= COVER)
                    uncovered[cell] = false;
                if (away <= mark.reach() + CLEAR + CELL)
                    open[cell] = candidate[cell] = false;
            }
        }
        marks.sort((one, other) -> one.x() != other.x() ? Integer.compare(one.x(), other.x()) : Integer.compare(one.z(), other.z()));
    }

    /** The cells whose land is counted as covered or not, every other one. */
    private static boolean probe(int cell, int columns)
    {
        return cell % columns % 2 == 0 && cell / columns % 2 == 0;
    }

    /** The cells a mark is tried at. */
    private static boolean gridded(int cell, int columns)
    {
        return cell % columns % STRIDE == 0 && cell / columns % STRIDE == 0;
    }

    /** Whether a pilgrim's family of marks has been built yet. */
    public static boolean built(ShoresPilgrim pilgrim)
    {
        return pilgrim == ShoresPilgrim.WEEPER || pilgrim == ShoresPilgrim.FERRYMAN || pilgrim == ShoresPilgrim.LAMPLIGHTER || pilgrim == ShoresPilgrim.TALLYMAN
               || pilgrim == ShoresPilgrim.ALMONER || pilgrim == ShoresPilgrim.THURIFER || pilgrim == ShoresPilgrim.PRECENTOR;
    }

    private static @Nullable ShoresMark lay(ShoresPilgrim pilgrim, int x, int z, long seed, Ground ground)
    {
        return switch (pilgrim)
        {
            case WEEPER -> WeepingStones.lay(x, z, seed, ground::top);
            case FERRYMAN -> StoneBarque.lay(x, z, seed, ground::top);
            case LAMPLIGHTER -> LampAvenue.lay(x, z, seed, ground::top);
            case TALLYMAN -> TallyField.lay(x, z, seed, ground::top);
            case ALMONER -> AlmsShrine.lay(x, z, seed, ground::top);
            case THURIFER -> CenserCourt.lay(x, z, seed, ground::top);
            case PRECENTOR -> BellFrame.lay(x, z, seed, ground::top);
            default -> null;
        };
    }

    /** Whether a mark keeps its distance from every work, the marks laid already included, and stands on land nothing else levelled. */
    private boolean clear(ShoresMark mark, Ground ground)
    {
        for (var other : marks)
        {
            double dx = other.x() - mark.x();
            double dz = other.z() - mark.z();
            if (Math.sqrt(dx * dx + dz * dz) < other.reach() + mark.reach() + CLEAR)
                return false;
        }
        int reach = mark.reach() + CLEAR;
        for (int dz = -reach; dz <= reach; dz++)
        {
            for (int dx = -reach; dx <= reach; dx++)
            {
                if (dx * dx + dz * dz > reach * reach)
                    continue;
                int stands = ground.stands(mark.x() + dx, mark.z() + dz);
                if (stands != Ground.OPEN)
                    return false;
            }
        }
        return true;
    }

    /** A two-pass chamfer distance over the grid, in blocks, from the cells already at 0. */
    private static void chamfer(double[] distance, int columns, int rows)
    {
        double straight = CELL;
        double diagonal = CELL * Math.sqrt(2);
        for (int row = 0; row < rows; row++)
        {
            for (int column = 0; column < columns; column++)
            {
                int cell = row * columns + column;
                double best = distance[cell];
                if (column > 0)
                    best = Math.min(best, distance[cell - 1] + straight);
                if (row > 0)
                {
                    best = Math.min(best, distance[cell - columns] + straight);
                    if (column > 0)
                        best = Math.min(best, distance[cell - columns - 1] + diagonal);
                    if (column < columns - 1)
                        best = Math.min(best, distance[cell - columns + 1] + diagonal);
                }
                distance[cell] = best;
            }
        }
        for (int row = rows - 1; row >= 0; row--)
        {
            for (int column = columns - 1; column >= 0; column--)
            {
                int cell = row * columns + column;
                double best = distance[cell];
                if (column < columns - 1)
                    best = Math.min(best, distance[cell + 1] + straight);
                if (row < rows - 1)
                {
                    best = Math.min(best, distance[cell + columns] + straight);
                    if (column < columns - 1)
                        best = Math.min(best, distance[cell + columns + 1] + diagonal);
                    if (column > 0)
                        best = Math.min(best, distance[cell + columns - 1] + diagonal);
                }
                distance[cell] = best;
            }
        }
    }

    public List<ShoresMark> marks()
    {
        return marks;
    }

    /** The mark whose reach holds a column, or null. */
    public @Nullable ShoresMark at(int x, int z)
    {
        for (var mark : marks)
        {
            if (mark.covers(x, z))
                return mark;
        }
        return null;
    }

    /** The mark nearest a column within a distance of its middle, or null. */
    public @Nullable ShoresMark near(double x, double z, double within)
    {
        ShoresMark nearest = null;
        double best = within * within;
        for (var mark : marks)
        {
            double dx = mark.x() + 0.5 - x;
            double dz = mark.z() + 0.5 - z;
            double away = dx * dx + dz * dz;
            if (away <= best)
            {
                best = away;
                nearest = mark;
            }
        }
        return nearest;
    }

    @Override
    public int groundTop(int x, int z, int top)
    {
        var mark = at(x, z);
        return mark == null ? top : mark.groundTop(x, z, top);
    }

    @Override
    public ShoresBuild at(int x, int y, int z, int land)
    {
        var mark = at(x, z);
        return mark == null ? ShoresBuild.EMPTY : mark.at(x, y, z);
    }

    @Override
    public int @Nullable [] builtSpan(int x, int z)
    {
        var mark = at(x, z);
        return mark == null ? null : mark.builtSpan(x, z);
    }

    @Override
    public boolean sealed(int x, int z)
    {
        return false;
    }

    static long key(int x, int z)
    {
        return (long) x << 32 | z & 0xFFFF_FFFFL;
    }

    static int keyX(long key)
    {
        return (int) (key >> 32);
    }

    static int keyZ(long key)
    {
        return (int) key;
    }

    /** The land as the works laid before the marks left it, each column read once. */
    static final class Ground
    {
        static final int VOID  = 0;
        static final int OPEN  = 1;
        /** Something is built on it or levelled it, but stands no higher than paving. */
        static final int TAKEN = 2;
        /** Something stands on it at least {@link #STANDS} over the ground. */
        static final int SITE  = 3;

        private final ShoresPlan              plan;
        private final List<ShoresStructure>   before;
        private final List<ShoresStructure>   others;
        private final Map<Long, Integer>      tops   = new HashMap<>();
        private final Map<Long, Integer>      stands = new HashMap<>();

        Ground(ShoresPlan plan, List<ShoresStructure> before, List<ShoresStructure> others)
        {
            this.plan = plan;
            this.before = before;
            this.others = others;
        }

        int top(int x, int z)
        {
            return tops.computeIfAbsent(key(x, z), ignored ->
            {
                int top = ShoresTerrain.top(plan, x, z);
                for (var structure : before)
                    top = structure.groundTop(x, z, top);
                return top;
            });
        }

        int stands(int x, int z)
        {
            return stands.computeIfAbsent(key(x, z), ignored ->
            {
                int land = ShoresTerrain.top(plan, x, z);
                if (land == NONE)
                    return VOID;
                int top = top(x, z);
                int kind = top != land ? TAKEN : OPEN;
                for (var structure : before)
                    kind = Math.max(kind, standing(structure, x, z, top));
                for (var structure : others)
                    kind = Math.max(kind, standing(structure, x, z, top));
                return kind;
            });
        }

        private static int standing(ShoresStructure structure, int x, int z, int top)
        {
            var span = structure.builtSpan(x, z);
            if (span == null)
                return OPEN;
            return span[1] >= top + STANDS ? SITE : TAKEN;
        }
    }
}
