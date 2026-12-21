package net.voxelindustry.voidheart.common.world.palatine;

import net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Volume;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;

import static net.voxelindustry.voidheart.common.world.palatine.PalatineMaterial.*;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.DECK;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.STOREY;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.X;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Z;

/**
 * A hall filled with a forest of columns, one to each square cell of it, from the floor to beams under its ceiling. Over the cells hang terraces at
 * every storey from the floor to its highest tier, on a field drawn across the hall and stirred, never more than a storey over a neighbour, so they
 * step up and down across it, open to the floor under them. Flights climb along the lines between the cells from one terrace to the next, onto the
 * tiers, now ledges along the walls, and onto the floors of whatever else hangs in the hall; terraces no flight reaches are left out. Each column
 * stands on a plinth through every terrace and under a capital where it holds one, banded with glyphs; the beams' coffers are lit at their crossings.
 */
final class Hypostyle
{
    static final int CELL = 20;
    /** A column's shaft reaches this far from its middle, its plinth and capital {@link #PLINTH}. */
    static final int COLUMN = 3;
    static final int PLINTH = COLUMN + 2;
    private static final int LATTICE = 4;
    private static final double STIR = 1.2;
    private static final double TILT = 0.55;
    private static final int MAX_SPAN = 24;
    private static final double EXTRA_SHARE = 0.5;
    private static final double EXTRA_CHANCE = 0.5;
    private static final long SALT = 0x6879706F7374796CL;

    private final HallInterior.Site site;
    private final Volume hall;
    private final int floorY;
    private final int top;
    /** Where each cell starts along x and z, the hall's far wall last. */
    private final int[] bx;
    private final int[] bz;
    private final int nx;
    private final int nz;
    /** Each cell's level, 0 on the floor, and whether its terrace can lie there. */
    private int[] level;
    private boolean[] terrace;
    /** The node each cell's terrace belongs to. */
    private int[] nodeOf;
    /** Each column's top, or {@code Integer.MIN_VALUE} where none stands. */
    private int[] columnTop;
    private int[] tierAt;
    private final List<List<int[]>> mouthsAt = new ArrayList<>();
    private final List<Volume> mouthOf = new ArrayList<>();
    private int nodes = 1;
    private final BitSet required = new BitSet();

    private Hypostyle(HallInterior.Site site)
    {
        this.site = site;
        this.hall = site.hall;
        this.floorY = site.floorY;
        this.top = site.topStorey() - hall.floorStorey();
        this.bx = bounds(hall.x0(), hall.x1());
        this.bz = bounds(hall.z0(), hall.z1());
        this.nx = bx.length - 1;
        this.nz = bz.length - 1;
    }

    static @org.jspecify.annotations.Nullable HallInterior plan(HallInterior.Site site)
    {
        return new Hypostyle(site).build();
    }

    private static int[] bounds(int low, int high)
    {
        int extent = high - low + 1;
        int count = Math.max(3, Math.round(extent / (float) CELL));
        int[] bounds = new int[count + 1];
        for (int i = 0; i <= count; i++)
            bounds[i] = low + Math.round(i * extent / (float) count);
        return bounds;
    }

    int y(int level)
    {
        return floorY + level * STOREY;
    }

    private int cell(int a, int b)
    {
        return a * nz + b;
    }

    private int columnX(int a)
    {
        return (bx[a] + bx[a + 1]) / 2;
    }

    private int columnZ(int b)
    {
        return (bz[b] + bz[b + 1]) / 2;
    }

    private @org.jspecify.annotations.Nullable HallInterior build()
    {
        required.set(0);
        field();
        columns();
        nodes();
        var interior = new HallInterior(HallInterior.Kind.HYPOSTYLE, hall);
        var lines = new ArrayList<HallWays.Line>();
        for (int b = 1; b < nz; b++)
            lines.add(new HallWays.Line(X, bz[b] - HallWays.WIDTH / 2, hall.x0(), hall.x1()));
        for (int a = 1; a < nx; a++)
            lines.add(new HallWays.Line(Z, bx[a] - HallWays.WIDTH / 2, hall.z0(), hall.z1()));
        var rules = new HallWays.Rules(STOREY, MAX_SPAN, 0, 1, EXTRA_SHARE, EXTRA_CHANCE, false);
        var result = HallWays.plan(new Floors(), lines, nodes, 0, required, vital(), PalatineRandom.hash(site.seed, SALT, hall.hash()), rules);
        var joined = result.joined();
        for (int k = 1; k <= top; k++)
        {
            if (tierAt[k] >= 0 && joined.get(tierAt[k]))
                interior.joined.add(site.tiers.get(hall.floorStorey() + k));
            for (int[] mouth : mouthsAt.get(k))
            {
                if (joined.get(mouth[0]))
                    interior.joined.add(mouthOf.get(mouth[1]));
            }
        }
        for (int c = 0; c < terrace.length; c++)
            terrace[c] &= nodeOf[c] >= 0 && joined.get(nodeOf[c]);
        for (var walk : result.walks())
            interior.lay(walk, "climb");
        terraces(interior);
        layColumns(interior);
        coffers(interior);
        if (!interior.climbWalls(site))
            return null;
        spots(interior);
        return interior;
    }

    // Planning

    /**
     * Each cell's level: a tilted, stirred field across the hall from the floor to the highest tier, then lowered wherever it stands more than a level over
     * a neighbour, so the terraces step a storey at a time.
     */
    private void field()
    {
        var random = new PalatineRandom(site.seed, SALT, hall.hash());
        var grid = new double[LATTICE * LATTICE];
        for (int i = 0; i < grid.length; i++)
            grid[i] = PalatineRandom.unit(random.nextLong());
        double angle = PalatineRandom.unit(random.nextLong()) * Math.PI * 2;
        double tx = Math.cos(angle);
        double tz = Math.sin(angle);
        level = new int[nx * nz];
        for (int a = 0; a < nx; a++)
        {
            for (int b = 0; b < nz; b++)
            {
                double u = a * (LATTICE - 1) / (double) Math.max(1, nx - 1);
                double v = b * (LATTICE - 1) / (double) Math.max(1, nz - 1);
                double tilt = ((a / (double) Math.max(1, nx - 1) - 0.5) * tx + (b / (double) Math.max(1, nz - 1) - 0.5) * tz) * Math.sqrt(2) + 0.5;
                double value = (1 - TILT) * sample(grid, u, v) + TILT * tilt;
                level[cell(a, b)] = (int) Math.clamp(Math.round(value * (top + 0.6) - 0.3 + (sample(grid, v, u) - 0.5) * STIR), 0, top);
            }
        }
        for (boolean changed = true; changed; )
        {
            changed = false;
            for (int a = 0; a < nx; a++)
            {
                for (int b = 0; b < nz; b++)
                {
                    int c = cell(a, b);
                    for (int[] step : new int[][] { { -1, 0 }, { 1, 0 }, { 0, -1 }, { 0, 1 } })
                    {
                        int na = a + step[0];
                        int nb = b + step[1];
                        if (na >= 0 && nb >= 0 && na < nx && nb < nz && level[c] > level[cell(na, nb)] + 1)
                        {
                            level[c] = level[cell(na, nb)] + 1;
                            changed = true;
                        }
                    }
                }
            }
        }
        terrace = new boolean[nx * nz];
        for (int a = 0; a < nx; a++)
        {
            for (int b = 0; b < nz; b++)
            {
                int c = cell(a, b);
                int y = y(level[c]);
                terrace[c] = level[c] > 0 && !site.blocked(bx[a], y - DECK, bz[b], bx[a + 1] - 1, y + HallWays.HEADROOM, bz[b + 1] - 1);
            }
        }
    }

    private static double sample(double[] grid, double u, double v)
    {
        int u0 = Math.min((int) Math.floor(u), LATTICE - 2);
        int v0 = Math.min((int) Math.floor(v), LATTICE - 2);
        double fu = smooth(u - u0);
        double fv = smooth(v - v0);
        double a = grid[u0 * LATTICE + v0] * (1 - fv) + grid[u0 * LATTICE + v0 + 1] * fv;
        double b = grid[(u0 + 1) * LATTICE + v0] * (1 - fv) + grid[(u0 + 1) * LATTICE + v0 + 1] * fv;
        return a * (1 - fu) + b * fu;
    }

    private static double smooth(double t)
    {
        t = Math.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** A column in each cell from the floor up to the spring, or to whatever hangs over it; none where something takes the floor. */
    private void columns()
    {
        columnTop = new int[nx * nz];
        for (int a = 0; a < nx; a++)
        {
            for (int b = 0; b < nz; b++)
            {
                int x = columnX(a);
                int z = columnZ(b);
                int ceiling = Math.min(site.spring - 1, site.ceilingOver(x - PLINTH, z - PLINTH, x + PLINTH, z + PLINTH, floorY) - 2);
                columnTop[cell(a, b)] = site.floorAt(hall, x, z) && ceiling - floorY >= STOREY ? ceiling : Integer.MIN_VALUE;
                if (columnTop[cell(a, b)] == Integer.MIN_VALUE)
                    continue;
                // A terrace higher than the column holds is left out
                int c = cell(a, b);
                if (terrace[c] && y(level[c]) + 4 > ceiling)
                    terrace[c] = false;
            }
        }
    }

    /** The floor first, then each tier, each floor hung in the hall at a storey, and each body of terraces joined at one level. */
    private void nodes()
    {
        tierAt = new int[top + 1];
        Arrays.fill(tierAt, -1);
        for (int k = 0; k <= top; k++)
            mouthsAt.add(new ArrayList<>());
        for (int k = 1; k <= top; k++)
        {
            if (site.tiers.containsKey(hall.floorStorey() + k))
            {
                tierAt[k] = nodes++;
                required.set(tierAt[k]);
            }
        }
        for (var mouth : site.mouths)
        {
            int rise = mouth.y0() - floorY;
            if (rise % STOREY != 0 || rise / STOREY > top)
                continue;
            int node = nodes++;
            mouthsAt.get(rise / STOREY).add(new int[] { node, mouthOf.size() });
            mouthOf.add(mouth);
            required.set(node);
        }
        nodeOf = new int[nx * nz];
        Arrays.fill(nodeOf, -1);
        var queue = new int[nx * nz];
        for (int start = 0; start < nodeOf.length; start++)
        {
            if (!terrace[start] || nodeOf[start] >= 0)
                continue;
            int at = level[start];
            int node = -1;
            int head = 0;
            int tail = 0;
            queue[tail++] = start;
            var body = new ArrayList<Integer>();
            nodeOf[start] = Integer.MAX_VALUE;
            while (head < tail)
            {
                int c = queue[head++];
                body.add(c);
                int a = c / nz;
                int b = c % nz;
                // A body against a wall at a tier's storey stands on that tier's ledge
                if ((a == 0 || b == 0 || a == nx - 1 || b == nz - 1) && tierAt[at] >= 0)
                    node = tierAt[at];
                for (int[] step : new int[][] { { -1, 0 }, { 1, 0 }, { 0, -1 }, { 0, 1 } })
                {
                    int na = a + step[0];
                    int nb = b + step[1];
                    if (na < 0 || nb < 0 || na >= nx || nb >= nz)
                        continue;
                    int next = cell(na, nb);
                    if (terrace[next] && nodeOf[next] < 0 && level[next] == at)
                    {
                        nodeOf[next] = Integer.MAX_VALUE;
                        queue[tail++] = next;
                    }
                }
            }
            if (node < 0)
            {
                node = nodes++;
                required.set(node);
            }
            for (int c : body)
                nodeOf[c] = node;
        }
    }

    private int cellAt(int x, int z)
    {
        int a = Arrays.binarySearch(bx, x);
        a = a >= 0 ? a : -a - 2;
        int b = Arrays.binarySearch(bz, z);
        b = b >= 0 ? b : -b - 2;
        if (a < 0 || b < 0 || a >= nx || b >= nz)
            return -1;
        return cell(a, b);
    }

    private boolean inColumn(int x, int z)
    {
        int c = cellAt(x, z);
        if (c < 0 || columnTop[c] == Integer.MIN_VALUE)
            return false;
        return Math.abs(x - columnX(c / nz)) <= PLINTH && Math.abs(z - columnZ(c % nz)) <= PLINTH;
    }

    /** The tiers' floors, which the ways must reach or the hall is left bare. */
    private BitSet vital()
    {
        var vital = new BitSet();
        for (int node : tierAt)
        {
            if (node >= 0)
                vital.set(node);
        }
        return vital;
    }

    private int idAt(int level, int x, int z)
    {
        if (inColumn(x, z))
            return -1;
        if (level == 0)
            return site.floorAt(hall, x, z) ? 0 : -1;
        int c = cellAt(x, z);
        if (c >= 0 && terrace[c] && this.level[c] == level)
            return nodeOf[c];
        if (tierAt[level] >= 0 && site.floorAt(site.tiers.get(hall.floorStorey() + level), x, z))
            return tierAt[level];
        for (int[] mouth : mouthsAt.get(level))
        {
            var v = mouthOf.get(mouth[1]);
            if (v.holds(x, z) && site.floorAt(v, x, z))
                return mouth[0];
        }
        return -1;
    }

    private final class Floors implements HallWays.Floors
    {
        @Override
        public int levels()
        {
            return top + 1;
        }

        @Override
        public int y(int level)
        {
            return Hypostyle.this.y(level);
        }

        @Override
        public int node(int level, int axis, int u, int strip)
        {
            int found = -2;
            for (int c = 0; c < HallWays.WIDTH; c++)
            {
                int id = axis == X ? idAt(level, u, strip + c) : idAt(level, strip + c, u);
                if (id < 0 || found != -2 && id != found)
                    return -1;
                found = id;
            }
            return found;
        }

        @Override
        public boolean clear(int x0, int y0, int z0, int x1, int y1, int z1, int ignored)
        {
            if (site.blocked(x0, y0, z0, x1, y1, z1))
                return false;
            int[] box = { x0, y0, z0, x1, y1, z1 };
            for (int a = 0; a < nx; a++)
            {
                if (bx[a + 1] - 1 < x0 || bx[a] > x1)
                    continue;
                for (int b = 0; b < nz; b++)
                {
                    if (bz[b + 1] - 1 < z0 || bz[b] > z1)
                        continue;
                    int c = cell(a, b);
                    int x = columnX(a);
                    int z = columnZ(b);
                    if (columnTop[c] != Integer.MIN_VALUE
                            && HallWays.meets(box, new int[] { x - PLINTH, floorY, z - PLINTH, x + PLINTH, columnTop[c], z + PLINTH }))
                        return false;
                    int y = Hypostyle.this.y(level[c]);
                    if (terrace[c] && level[c] != ignored && HallWays.meets(box, new int[] { bx[a], y - DECK, bz[b], bx[a + 1] - 1, y - 1, bz[b + 1] - 1 }))
                        return false;
                }
            }
            for (int k = 1; k <= top; k++)
            {
                if (k == ignored || tierAt[k] < 0)
                    continue;
                for (int[] l : site.ledges(hall.floorStorey() + k))
                {
                    if (HallWays.meets(box, l))
                        return false;
                }
            }
            return ignored == 0 || !HallWays.meets(box, new int[] { hall.x0(), floorY - DECK, hall.z0(), hall.x1(), floorY - 1, hall.z1() });
        }
    }

    // Laying

    /** Every terrace left, merged along rows, its open edges lit and a green line inlaid along each side it shares with another. */
    private void terraces(HallInterior interior)
    {
        for (int k = 1; k <= top; k++)
        {
            int y = y(k);
            for (int b = 0; b < nz; b++)
            {
                for (int a = 0; a < nx; )
                {
                    if (!holds(a, b, k))
                    {
                        a++;
                        continue;
                    }
                    int end = a;
                    while (end + 1 < nx && holds(end + 1, b, k))
                        end++;
                    var deck = PlanBox.of(bx[a], y - DECK, bz[b], bx[end + 1] - 1, y - 1, bz[b + 1] - 1, PalatineMaterial.DECK);
                    interior.decks.add(deck);
                    interior.room(deck);
                    a = end + 1;
                }
            }
            for (int a = 0; a < nx; a++)
            {
                for (int b = 0; b < nz; b++)
                {
                    if (!holds(a, b, k))
                        continue;
                    int x0 = bx[a];
                    int x1 = bx[a + 1] - 1;
                    int z0 = bz[b];
                    int z1 = bz[b + 1] - 1;
                    if (a > 0 && !holds(a - 1, b, k))
                        interior.detail.add(PlanBox.of(x0, y - 2, z0, x0, y - 2, z1, LIGHT, PlanBox.INLAY));
                    if (a < nx - 1 && !holds(a + 1, b, k))
                        interior.detail.add(PlanBox.of(x1, y - 2, z0, x1, y - 2, z1, LIGHT, PlanBox.INLAY));
                    if (b > 0 && !holds(a, b - 1, k))
                        interior.detail.add(PlanBox.of(x0, y - 2, z0, x1, y - 2, z0, LIGHT, PlanBox.INLAY));
                    if (b < nz - 1 && !holds(a, b + 1, k))
                        interior.detail.add(PlanBox.of(x0, y - 2, z1, x1, y - 2, z1, LIGHT, PlanBox.INLAY));
                    if (a > 0 && holds(a - 1, b, k))
                        interior.detail.add(PlanBox.of(x0, y - 1, z0, x0, y - 1, z1, MOSAIC_GREEN, PlanBox.DRESS_DECK));
                    if (b > 0 && holds(a, b - 1, k))
                        interior.detail.add(PlanBox.of(x0, y - 1, z0, x1, y - 1, z0, MOSAIC_GREEN, PlanBox.DRESS_DECK));
                }
            }
        }
        int y = floorY - 1;
        for (int a = 1; a < nx; a++)
            interior.detail.add(PlanBox.of(bx[a], y, hall.z0() + 2, bx[a], y, hall.z1() - 2, MOSAIC_GREEN, PlanBox.DRESS_DECK));
        for (int b = 1; b < nz; b++)
            interior.detail.add(PlanBox.of(hall.x0() + 2, y, bz[b], hall.x1() - 2, y, bz[b], MOSAIC_GREEN, PlanBox.DRESS_DECK));
    }

    private boolean holds(int a, int b, int k)
    {
        int c = cell(a, b);
        return terrace[c] && level[c] == k;
    }

    /**
     * Each column from the floor to its top: a plinth on every terrace it stands through, a band of glyphs over it at every storey, a flared capital
     * under the terrace it holds and under the beams, a ring of light round the neck under each.
     */
    private void layColumns(HallInterior interior)
    {
        for (int a = 0; a < nx; a++)
        {
            for (int b = 0; b < nz; b++)
            {
                int c = cell(a, b);
                if (columnTop[c] == Integer.MIN_VALUE)
                    continue;
                int x = columnX(a);
                int z = columnZ(b);
                int top = columnTop[c];
                octagon(interior.solid, x, z, COLUMN, floorY, top);
                interior.rooms.add(new int[] { x - PLINTH, floorY, z - PLINTH, x + PLINTH, top, z + PLINTH });
                for (int k = 0; k <= this.top; k++)
                {
                    int y = y(k);
                    if (y + 6 > top)
                        break;
                    if (k == 0 || holds(a, b, k))
                    {
                        octagon(interior.solid, x, z, PLINTH, y, y);
                        octagon(interior.solid, x, z, PLINTH - 1, y + 1, y + 1);
                    }
                    shaftFaces(interior.detail, x, z, y + 5, y + 5, GLYPH, PlanBox.DRESS_STONE);
                    if (k > 0 && holds(a, b, k))
                        capital(interior, x, z, y - DECK - 1);
                }
                if (top >= site.spring - 1)
                    capital(interior, x, z, top);
            }
        }
    }

    /** A capital flaring to its widest at {@code y}, with a ring of light round the neck under it. */
    private static void capital(HallInterior interior, int x, int z, int y)
    {
        octagon(interior.solid, x, z, PLINTH, y, y);
        octagon(interior.solid, x, z, PLINTH - 1, y - 2, y - 1);
        shaftFaces(interior.detail, x, z, y - 4, y - 4, LIGHT, PlanBox.INLAY);
    }

    /** A square shaft with its corners cut, reaching {@code half} from its middle. */
    private static void octagon(List<PlanBox> out, int x, int z, int half, int y0, int y1)
    {
        out.add(PlanBox.of(x - half, y0, z - half + 1, x + half, y1, z + half - 1, STONE));
        out.add(PlanBox.of(x - half + 1, y0, z - half, x + half - 1, y1, z + half, STONE));
    }

    /** The four straight faces of a column's shaft, between two heights. */
    private static void shaftFaces(List<PlanBox> out, int x, int z, int y0, int y1, PalatineMaterial material, int mode)
    {
        int s = COLUMN;
        out.add(PlanBox.of(x - s, y0, z - s + 1, x - s, y1, z + s - 1, material, mode));
        out.add(PlanBox.of(x + s, y0, z - s + 1, x + s, y1, z + s - 1, material, mode));
        out.add(PlanBox.of(x - s + 1, y0, z - s, x + s - 1, y1, z - s, material, mode));
        out.add(PlanBox.of(x - s + 1, y0, z + s, x + s - 1, y1, z + s, material, mode));
    }

    /** Beams along every row of columns under the ceiling, so its coffers lie over the lines between, each lit along its underside and at the crossings. */
    private void coffers(HallInterior interior)
    {
        int spring = site.spring;
        for (int a = 0; a < nx; a++)
        {
            int x = columnX(a);
            beam(interior, x - 3, hall.z0(), x + 2, hall.z1(), spring);
        }
        for (int b = 0; b < nz; b++)
        {
            int z = columnZ(b);
            beam(interior, hall.x0(), z - 3, hall.x1(), z + 2, spring);
        }
    }

    private void beam(HallInterior interior, int x0, int z0, int x1, int z1, int spring)
    {
        if (site.blocked(x0, spring - 2, z0, x1, hall.y1(), z1))
            return;
        var box = PlanBox.of(x0, spring - 2, z0, x1, hall.y1(), z1, STONE);
        interior.solid.add(box);
        interior.room(box);
        boolean alongZ = x1 - x0 < z1 - z0;
        int mid = alongZ ? (x0 + x1) / 2 : (z0 + z1) / 2;
        interior.detail.add(alongZ ? PlanBox.of(mid, spring - 2, z0, mid + 1, spring - 2, z1, LIGHT, PlanBox.INLAY)
                : PlanBox.of(x0, spring - 2, mid, x1, spring - 2, mid + 1, LIGHT, PlanBox.INLAY));
    }

    /** A spot on every body of terraces, in the corner of its cell nearest the hall's middle, and one on the floor in each cell no terrace covers. */
    private void spots(HallInterior interior)
    {
        var placed = new BitSet();
        int middleA = nx - 1;
        int middleB = nz - 1;
        Integer[] order = new Integer[nx * nz];
        for (int c = 0; c < order.length; c++)
            order[c] = c;
        Arrays.sort(order, (p, q) -> Integer.compare(offCentre(p, middleA, middleB), offCentre(q, middleA, middleB)));
        for (int c : order)
        {
            int a = c / nz;
            int b = c % nz;
            int x = 2 * a < middleA ? bx[a + 1] - 4 : bx[a] + 3;
            int z = 2 * b < middleB ? bz[b + 1] - 4 : bz[b] + 3;
            if (terrace[c])
            {
                if (placed.get(nodeOf[c]))
                    continue;
                placed.set(nodeOf[c]);
                interior.spots.add(new CellPlan.Spot(x, y(level[c]), z, "terrace"));
            }
            else if (!coveredOver(a, b) && site.floorAt(hall, x, z) && !site.blocked(x, floorY, z, x, floorY + 2, z)
                    && !interior.takes(x, floorY, z, x, floorY + 2, z))
                interior.spots.add(new CellPlan.Spot(x, floorY, z, "floor"));
        }
    }

    private boolean coveredOver(int a, int b)
    {
        return level[cell(a, b)] > 0 && terrace[cell(a, b)];
    }

    private int offCentre(int c, int middleA, int middleB)
    {
        return Math.abs(2 * (c / nz) - middleA) + Math.abs(2 * (c % nz) - middleB);
    }
}
