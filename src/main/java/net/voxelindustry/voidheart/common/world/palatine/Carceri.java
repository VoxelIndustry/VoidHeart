package net.voxelindustry.voidheart.common.world.palatine;

import net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Volume;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

import static net.voxelindustry.voidheart.common.world.palatine.PalatineMaterial.*;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.DECK;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.STOREY;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.X;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Z;

/**
 * A hall filled with a lattice of piers, standing where lines through it cross, from the floor to beams arched between them under the ceiling. Ledges
 * ring the piers every half storey, and bridges and flights run along the lines between them and on to the hall's tiers, now ledges along its walls,
 * and to the floors of whatever else hangs in it: bridges at one level, flights climbing a half storey or a storey, some onto a landing running on to
 * the next pier. Only the ledges a way reaches are laid. Arches hang under the bridges, lamps on chains in the bays between the lines, and the floor
 * takes a green line along every line of the lattice and a lozenge in every bay.
 */
final class Carceri
{
    static final int SPACING = 48;
    /** A pier stands from {@code -PIER_HALF} to {@code PIER_HALF - 1} round its line, its ledge reaching {@link #LEDGE} further. */
    static final int PIER_HALF = 6;
    static final int LEDGE = 3;
    static final int REACH = PIER_HALF + LEDGE;
    static final int LIFT = STOREY / 2;
    static final int BEAM = 12;
    static final int ARCH = 8;
    static final int MAX_SPAN = 48;
    private static final double LIT_FACE_ODDS = 0.4;
    private static final double CHAIN_ODDS = 0.6;
    private static final double BRIDGE_WEIGHT = 1.6;
    private static final double EXTRA_SHARE = 0.6;
    private static final double EXTRA_CHANCE = 0.5;
    private static final long SALT = 0x6361726365726956L;

    private record Pier(int x, int z, int top)
    {
    }

    private final HallInterior.Site site;
    private final Volume hall;
    private final int floorY;
    private final int top;
    private final int[] xs;
    private final int[] zs;
    private final List<Pier> piers = new ArrayList<>();
    /** The ledge node of each pier at each level, or -1 where none could stand. */
    private int[][] ledge;
    private int[] tierAt;
    private final List<List<int[]>> mouthsAt = new ArrayList<>();
    private final List<Volume> mouthOf = new ArrayList<>();
    private int nodes = 1;
    private final BitSet required = new BitSet();
    private final List<int[]> ledgeBoxes = new ArrayList<>();

    private Carceri(HallInterior.Site site)
    {
        this.site = site;
        this.hall = site.hall;
        this.floorY = site.floorY;
        this.top = (site.topStorey() - hall.floorStorey()) * 2;
        this.xs = lines(hall.x0(), hall.x1());
        this.zs = lines(hall.z0(), hall.z1());
    }

    static @org.jspecify.annotations.Nullable HallInterior plan(HallInterior.Site site)
    {
        return new Carceri(site).build();
    }

    /** The lines through a hall across one axis, evenly spaced between its walls. */
    static int[] lines(int low, int high)
    {
        int extent = high - low + 1;
        int count = Math.clamp(Math.round(extent / (float) SPACING) - 1, 1, 3);
        int[] lines = new int[count];
        for (int i = 0; i < count; i++)
            lines[i] = low + Math.round((i + 1) * extent / (float) (count + 1));
        return lines;
    }

    int y(int level)
    {
        return floorY + level * LIFT;
    }

    private @org.jspecify.annotations.Nullable HallInterior build()
    {
        required.set(0);
        piers();
        nodes();
        var interior = new HallInterior(HallInterior.Kind.CARCERI, hall);
        var lines = new ArrayList<HallWays.Line>();
        for (int z : zs)
            lines.add(new HallWays.Line(X, z - HallWays.WIDTH / 2, hall.x0(), hall.x1()));
        for (int x : xs)
            lines.add(new HallWays.Line(Z, x - HallWays.WIDTH / 2, hall.z0(), hall.z1()));
        var rules = new HallWays.Rules(2 * LIFT, MAX_SPAN, ARCH, BRIDGE_WEIGHT, EXTRA_SHARE, EXTRA_CHANCE, true);
        var result = HallWays.plan(new Floors(), lines, nodes, 0, required, vital(), PalatineRandom.hash(site.seed, SALT, hall.hash()), rules);
        var joined = result.joined();
        for (int k = 0; k <= top; k++)
        {
            if (tierAt[k] >= 0 && joined.get(tierAt[k]))
                interior.joined.add(site.tiers.get(hall.floorStorey() + k / 2));
            for (int[] mouth : mouthsAt.get(k))
            {
                if (joined.get(mouth[0]))
                    interior.joined.add(mouthOf.get(mouth[1]));
            }
        }
        for (var walk : result.walks())
        {
            interior.lay(walk, "climb");
            if (walk.bridge())
                arch(interior, walk);
        }
        layPiers(interior, joined);
        beams(interior);
        if (!interior.climbWalls(site))
            return null;
        floor(interior);
        chains(interior);
        return interior;
    }

    // Planning

    /** A pier at each crossing whose column is clear from the floor up two storeys at least, up to the spring or whatever hangs over it. */
    private void piers()
    {
        for (int x : xs)
        {
            for (int z : zs)
            {
                int x0 = x - PIER_HALF;
                int z0 = z - PIER_HALF;
                int x1 = x + PIER_HALF - 1;
                int z1 = z + PIER_HALF - 1;
                if (!site.floorAt(hall, x, z))
                    continue;
                int ceiling = Math.min(site.spring - 1, site.ceilingOver(x0 - 1, z0 - 1, x1 + 1, z1 + 1, floorY) - 2);
                if (ceiling - floorY < 2 * STOREY)
                    continue;
                piers.add(new Pier(x, z, ceiling));
            }
        }
    }

    /** The floor first, then a node for each tier, each floor hung in the hall at a level, and each pier's ledge at each level where it could stand. */
    private void nodes()
    {
        tierAt = new int[top + 1];
        java.util.Arrays.fill(tierAt, -1);
        for (int k = 0; k <= top; k++)
            mouthsAt.add(new ArrayList<>());
        for (int k = 2; k <= top; k += 2)
        {
            if (site.tiers.containsKey(hall.floorStorey() + k / 2))
            {
                tierAt[k] = nodes++;
                required.set(tierAt[k]);
            }
        }
        for (var mouth : site.mouths)
        {
            int rise = mouth.y0() - floorY;
            if (rise % LIFT != 0 || rise / LIFT > top)
                continue;
            int node = nodes++;
            mouthsAt.get(rise / LIFT).add(new int[] { node, mouthOf.size() });
            mouthOf.add(mouth);
            required.set(node);
        }
        ledge = new int[piers.size()][top + 1];
        for (int p = 0; p < piers.size(); p++)
        {
            var pier = piers.get(p);
            java.util.Arrays.fill(ledge[p], -1);
            for (int k = 1; k <= top; k++)
            {
                int y = y(k);
                int[] box = { pier.x() - REACH, y - DECK, pier.z() - REACH, pier.x() + REACH - 1, y + HallWays.HEADROOM, pier.z() + REACH - 1 };
                if (y + 4 > pier.top() || site.blocked(box[0], box[1], box[2], box[3], box[4], box[5]))
                    continue;
                ledge[p][k] = nodes++;
                ledgeBoxes.add(new int[] { box[0], y - DECK, box[2], box[3], y - 1, box[5], k });
            }
        }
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
        for (int p = 0; p < piers.size(); p++)
        {
            var pier = piers.get(p);
            int dx = x - pier.x();
            int dz = z - pier.z();
            if (dx >= -PIER_HALF && dx < PIER_HALF && dz >= -PIER_HALF && dz < PIER_HALF)
                return -1;
            if (level > 0 && dx >= -REACH && dx < REACH && dz >= -REACH && dz < REACH && ledge[p][level] >= 0)
                return ledge[p][level];
        }
        if (level == 0)
            return site.floorAt(hall, x, z) ? 0 : -1;
        if (tierAt[level] >= 0 && site.floorAt(site.tiers.get(hall.floorStorey() + level / 2), x, z))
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
            return Carceri.this.y(level);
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
            for (var pier : piers)
            {
                if (HallWays.meets(box, new int[] { pier.x() - PIER_HALF, floorY, pier.z() - PIER_HALF, pier.x() + PIER_HALF - 1, pier.top(), pier.z() + PIER_HALF - 1 }))
                    return false;
            }
            for (int[] l : ledgeBoxes)
            {
                if (l[6] != ignored && HallWays.meets(box, l))
                    return false;
            }
            for (int k = 2; k <= top; k += 2)
            {
                if (k == ignored || tierAt[k] < 0)
                    continue;
                for (int[] l : site.ledges(hall.floorStorey() + k / 2))
                {
                    if (HallWays.meets(box, l))
                        return false;
                }
            }
            return ignored == 0 || !HallWays.meets(box, new int[] { hall.x0(), floorY - DECK, hall.z0(), hall.x1(), floorY - 1, hall.z1() });
        }
    }

    // Laying

    /** Each pier with its reeded corners, now and then a line of light up a face, and at every ledge a way reaches, the ledge and a band of glyphs over it. */
    private void layPiers(HallInterior interior, BitSet joined)
    {
        int h = PIER_HALF;
        for (int p = 0; p < piers.size(); p++)
        {
            var pier = piers.get(p);
            int x = pier.x();
            int z = pier.z();
            boolean used = false;
            for (int k = 1; k <= top; k++)
                used |= ledge[p][k] >= 0 && joined.get(ledge[p][k]);
            var shaft = PlanBox.of(x - h, floorY, z - h, x + h - 1, pier.top(), z + h - 1, STONE);
            interior.solid.add(shaft);
            interior.room(shaft);
            for (int sx : new int[] { -h, h - 2 })
            {
                for (int sz : new int[] { -h, h - 2 })
                    interior.detail.add(PlanBox.of(x + sx, floorY, z + sz, x + sx + 1, pier.top() - 4, z + sz + 1, REEDED, PlanBox.DRESS_STONE));
            }
            long hash = PalatineRandom.hash(site.seed, SALT, x, z);
            for (int face = 0; face < 4; face++)
            {
                if (PalatineRandom.unit(PalatineRandom.hash(hash, face)) >= LIT_FACE_ODDS)
                    continue;
                int fx = face == 2 ? x - h : face == 3 ? x + h - 1 : x;
                int fz = face == 0 ? z - h : face == 1 ? z + h - 1 : z;
                interior.detail.add(PlanBox.of(fx, floorY, fz, fx, pier.top() - 1, fz, LIGHT, PlanBox.INLAY));
            }
            if (!used)
                continue;
            for (int k = 1; k <= top; k++)
            {
                if (ledge[p][k] < 0 || !joined.get(ledge[p][k]))
                    continue;
                int y = y(k);
                int r = REACH;
                var deck = PlanBox.of(x - r, y - DECK, z - r, x + r - 1, y - 1, z + r - 1, PalatineMaterial.DECK);
                interior.decks.add(deck);
                interior.rooms.add(new int[] { x - r, y - DECK, z - r, x + r - 1, y + HallWays.HEADROOM, z + r - 1 });
                VolumePlan.ring(interior.detail, x - r, z - r, x + r - 1, z + r - 1, y - 2, LIGHT, PlanBox.INLAY);
                VolumePlan.ring(interior.detail, x - h, z - h, x + h - 1, z + h - 1, y + 3, GLYPH, PlanBox.DRESS_STONE);
                interior.spots.add(new CellPlan.Spot(x - r, y, z - r, "pier"));
            }
        }
    }

    /** Stone under a bridge, arched from the floors at its ends to nothing at its middle. */
    private static void arch(HallInterior interior, HallWays.Walk walk)
    {
        int from = walk.deck0();
        int to = walk.deck1();
        double middle = (from + to) / 2.0;
        double span = (to - from + 1) / 2.0;
        int under = walk.highY() - DECK - 1;
        int runStart = from;
        int runDepth = -1;
        for (int u = from; u <= to + 1; u++)
        {
            int depth = -1;
            if (u <= to)
            {
                double d = Math.min(1, Math.abs(u - middle) / span);
                depth = (int) Math.round(ARCH * (1 - Math.sqrt(1 - d * d)));
            }
            if (u == from)
            {
                runDepth = depth;
                continue;
            }
            if (depth == runDepth)
                continue;
            if (runDepth > 0)
                interior.solid.add(VolumePlan.slab(walk.axis(), runStart, under - runDepth + 1, walk.strip(), u - 1, under, walk.strip() + HallWays.WIDTH - 1, STONE, PlanBox.SET));
            runStart = u;
            runDepth = depth;
        }
    }

    /** Beams along every line under the ceiling, from wall to pier and pier to pier, arched from where they spring, so the ceiling is a grid of coffers. */
    private void beams(HallInterior interior)
    {
        for (int axis = X; axis <= Z; axis++)
        {
            int[] across = axis == X ? zs : xs;
            for (int line : across)
            {
                var stops = new ArrayList<int[]>();
                stops.add(new int[] { hall.along0(axis) - 1, hall.along0(axis) - 1 });
                for (var pier : piers)
                {
                    int at = axis == X ? pier.x() : pier.z();
                    int on = axis == X ? pier.z() : pier.x();
                    if (on == line && pier.top() >= site.spring - 1)
                        stops.add(new int[] { at - PIER_HALF, at + PIER_HALF - 1 });
                }
                stops.add(new int[] { hall.along1(axis) + 1, hall.along1(axis) + 1 });
                stops.sort(java.util.Comparator.comparingInt(stop -> stop[0]));
                for (int k = 1; k < stops.size(); k++)
                    beam(interior, axis, stops.get(k - 1)[1] + 1, stops.get(k)[0] - 1, line);
            }
        }
    }

    private void beam(HallInterior interior, int axis, int u0, int u1, int line)
    {
        int c0 = line - PIER_HALF;
        int c1 = line + PIER_HALF - 1;
        int spring = site.spring;
        if (u0 > u1 || blockedAlong(axis, u0, u1, spring - BEAM, hall.y1(), c0, c1))
            return;
        double middle = (u0 + u1) / 2.0;
        double span = (u1 - u0 + 1) / 2.0;
        int runStart = u0;
        int runBottom = Integer.MIN_VALUE;
        for (int u = u0; u <= u1 + 1; u++)
        {
            int bottom = Integer.MAX_VALUE;
            if (u <= u1)
            {
                double d = Math.min(1, Math.abs(u - middle) / span);
                bottom = spring - BEAM + (int) Math.round((BEAM - 2) * Math.sqrt(1 - d * d));
            }
            if (u == u0)
            {
                runBottom = bottom;
                continue;
            }
            if (bottom == runBottom)
                continue;
            var box = VolumePlan.slab(axis, runStart, runBottom, c0, u - 1, hall.y1(), c1, STONE, PlanBox.SET);
            interior.solid.add(box);
            interior.room(box);
            runStart = u;
            runBottom = bottom;
        }
        interior.detail.add(VolumePlan.slab(axis, u0, spring - BEAM, line - 1, u1, hall.y1(), line - 1, LIGHT, PlanBox.INLAY));
    }

    private boolean blockedAlong(int axis, int u0, int u1, int y0, int y1, int c0, int c1)
    {
        return axis == X ? site.blocked(u0, y0, c0, u1, y1, c1) : site.blocked(c0, y0, u0, c1, y1, u1);
    }

    /** The bays between the lines and the walls, from low to high along each axis. */
    private static List<int[]> bays(int low, int high, int[] lines)
    {
        var bays = new ArrayList<int[]>();
        int from = low;
        for (int line : lines)
        {
            bays.add(new int[] { from, line - PIER_HALF - 1 });
            from = line + PIER_HALF;
        }
        bays.add(new int[] { from, high });
        return bays;
    }

    /** A green line along every line of the lattice on the floor, a lozenge and a spot in every bay. */
    private void floor(HallInterior interior)
    {
        int y = floorY - 1;
        for (int x : xs)
            interior.detail.add(PlanBox.of(x, y, hall.z0() + 2, x, y, hall.z1() - 2, MOSAIC_GREEN, PlanBox.DRESS_DECK));
        for (int z : zs)
            interior.detail.add(PlanBox.of(hall.x0() + 2, y, z, hall.x1() - 2, y, z, MOSAIC_GREEN, PlanBox.DRESS_DECK));
        for (int[] bx : bays(hall.x0(), hall.x1(), xs))
        {
            for (int[] bz : bays(hall.z0(), hall.z1(), zs))
            {
                int x = Math.floorDiv(bx[0] + bx[1], 2);
                int z = Math.floorDiv(bz[0] + bz[1], 2);
                int alongReach = (bx[1] - bx[0]) / 2 - 6;
                int acrossReach = (bz[1] - bz[0]) / 2 - 6;
                if (alongReach > 4 && acrossReach > 4)
                {
                    PalatineForms.lozenge(interior.detail, X, x, z, y, alongReach, acrossReach, MOSAIC_SLATE, PlanBox.DRESS_DECK);
                    PalatineForms.lozenge(interior.detail, X, x, z, y, Math.max(2, alongReach / 3), Math.max(2, acrossReach / 3), MOSAIC_GREEN, PlanBox.DRESS_DECK);
                }
                if (site.floorAt(hall, x, z) && !site.blocked(x, floorY, z, x, floorY + 2, z) && !interior.takes(x, floorY, z, x, floorY + 2, z))
                    interior.spots.add(new CellPlan.Spot(x, floorY, z, "floor"));
            }
        }
    }

    /** In some bays, a lamp hung on a chain from the ceiling where nothing passes under it: a cap of living metal over a cube of light. */
    private void chains(HallInterior interior)
    {
        for (int[] bx : bays(hall.x0(), hall.x1(), xs))
        {
            for (int[] bz : bays(hall.z0(), hall.z1(), zs))
            {
                int x = Math.floorDiv(bx[0] + bx[1], 2);
                int z = Math.floorDiv(bz[0] + bz[1], 2);
                var random = new PalatineRandom(site.seed, SALT, x, z);
                if (!random.chance(CHAIN_ODDS))
                    continue;
                int lamp = random.between(floorY + 40, Math.max(floorY + 40, site.spring - 24));
                if (site.blocked(x - 1, lamp - 4, z - 1, x + 1, hall.y1(), z + 1) || interior.takes(x - 1, lamp - 6, z - 1, x + 1, hall.y1(), z + 1))
                    continue;
                interior.detail.add(PlanBox.of(x, lamp + 1, z, x, hall.y1(), z, METAL));
                interior.detail.add(PlanBox.of(x - 1, lamp, z - 1, x + 1, lamp, z + 1, METAL));
                interior.detail.add(PlanBox.of(x - 1, lamp - 3, z - 1, x + 1, lamp - 1, z + 1, LIGHT));
                interior.detail.add(PlanBox.of(x, lamp - 4, z, x, lamp - 4, z, METAL));
                interior.rooms.add(new int[] { x - 1, lamp - 4, z - 1, x + 1, hall.y1(), z + 1 });
            }
        }
    }
}
