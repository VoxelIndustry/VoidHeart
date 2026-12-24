package net.voxelindustry.voidheart.common.world.palatine;

import net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Kind;
import net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Volume;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.common.world.palatine.PalatineMaterial.*;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.DECK;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.STOREY;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.WALL;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.X;

/**
 * Where whoever comes into the halls first stands: a hall at the foot of a processional, its floor level with the processional's roof, and in its wall
 * toward the Seat a mouth as wide as the processional, open onto that roof, which runs on from it as a road straight at the Seat. A newcomer stands on
 * a stepped dais against the wall behind, a shut gate at their back, high enough to see the road over the hall's floor and the whole Seat in the mouth.
 * <p>
 * A processional has one where its roof stands high enough that little rises between it and the Seat ({@link #LEAST_ROAD}). What would still stand in
 * the hall, on the road or before the Seat as seen from the dais ({@link #closes}) is never scattered at all, so the sight is open without a space
 * being cut in two; galleries on the hall's own floor stay, as the ways out of it.
 *
 * @param axis         the axis the Seat lies along
 * @param sense        which way along it the Seat lies
 * @param processional the processional whose roof is its road
 * @param hall         its hall
 */
record Threshold(int axis, int sense, Volume processional, Volume hall)
{
    /** The lowest storey its road may run at: lower down, too much of the halls would stand before the Seat. */
    static final int LEAST_ROAD = 4;
    /** What a threshold's hall is ordered by among the volumes, after everything else. */
    static final int ORDER = 10;
    static final int DEPTH = 104;
    static final int HALF_WIDTH = 56;
    static final int STOREYS = 5;
    /** The dais: its top's depth from the wall behind it and half its width, how high it stands and how many steps, each this deep. */
    static final int DAIS_DEPTH = 20;
    static final int DAIS_HALF = 20;
    static final int DAIS_RISE = 24;
    static final int DAIS_STEPS = 3;
    static final int STEP_DEPTH = 8;
    /** How far from the wall behind them a newcomer stands, near enough the dais's edge to look down on the hall's floor and the road. */
    static final int STAND = 17;
    /** How far from that wall the middle of the ring laid in the dais's top lies. */
    private static final int RING = 9;
    /** The mouth's height, over which its head steps in. */
    static final int MOUTH = 100;
    private static final int MOUTH_HEAD = 5;
    /**
     * The Seat as seen from the dais, kept in sight: the slope over which nothing stands before it, about 6 degrees, under which are its dais and the
     * haze, and half its breadth as a share of how far off it is looked at.
     */
    static final double SLOPE = 0.105;
    static final double SPREAD = 0.15;
    /** How far a threshold's own reach runs from its processional's foot, past which its sight passes over the world's top. */
    static final int REACH = 2600;
    private static final int KERB = 2;
    private static final int BAND = 64;
    private static final double EYE = 1.62;

    /** The threshold at a processional's foot, or null if its roof lies too low for one. */
    static @Nullable Threshold of(long key, Volume processional)
    {
        int road = Math.floorDiv(processional.roof() + 1, STOREY);
        if (road < LEAST_ROAD)
            return null;
        int axis = PalatineSeat.axis(key);
        int sense = PalatineSeat.sense(key);
        // Its wall toward the Seat stands against the processional's own end wall
        int near = sense > 0 ? processional.along0(axis) - 2 * WALL - 1 : processional.along1(axis) + 2 * WALL + 1;
        int far = near - sense * (DEPTH - 1);
        int middle = (processional.across0(axis) + processional.across1(axis) + 1) / 2;
        int a0 = Math.min(near, far);
        int a1 = Math.max(near, far);
        int y0 = road * STOREY;
        int y1 = y0 + STOREYS * STOREY - PalatineVolumes.ROOF - 1;
        long order = (long) ORDER << 56 | processional.order() & 0xFFFFFFFFFFFFFFL;
        var hall = axis == X ? new Volume(Kind.HALL, a0, y0, middle - HALF_WIDTH, a1, y1, middle + HALF_WIDTH - 1, true, order)
                : new Volume(Kind.HALL, middle - HALF_WIDTH, y0, a0, middle + HALF_WIDTH - 1, y1, a1, true, order);
        return new Threshold(axis, sense, processional, hall);
    }

    /** Whether a volume is a threshold's hall. */
    static boolean isHall(Volume v)
    {
        return v.order() >>> 56 == ORDER;
    }

    /** Every threshold whose hall, road or sight may meet the columns given. */
    static List<Threshold> near(long key, int minX, int minZ, int maxX, int maxZ)
    {
        var found = new ArrayList<Threshold>();
        int reach = REACH + DEPTH + 4 * WALL;
        for (var processional : PalatineVolumes.processionals(key, minX - reach, minZ - reach, maxX + reach, maxZ + reach))
        {
            var threshold = of(key, processional);
            if (threshold != null && !PalatineReserve.past(threshold.hall().x1()))
                found.add(threshold);
        }
        return found;
    }

    /** Whether the regions kept both its hall and the processional its road runs on. */
    boolean stands(long key)
    {
        return PalatineReach.fate(key, hall) == VolumePlan.Fate.KEPT && PalatineReach.fate(key, processional) != VolumePlan.Fate.LEFT_OUT;
    }

    /** The feet height on its floor and on its road. */
    int floor()
    {
        return hall.y0();
    }

    /** The block across the Seat's axis just past its middle line, which its mouth, dais and road are laid about. */
    int middle()
    {
        return (hall.across0(axis) + hall.across1(axis) + 1) / 2;
    }

    /** A place along the Seat's axis, this far toward the Seat from the hall's wall behind the dais. */
    int along(int f)
    {
        return (sense > 0 ? hall.along0(axis) : hall.along1(axis)) + sense * f;
    }

    /** Where a newcomer stands: on the dais, the wall behind them. */
    CellPlan.Spot stand()
    {
        return PalatineVolumes.at(axis, along(STAND), floor() + DAIS_RISE, middle(), "threshold");
    }

    /**
     * Whether a volume may not stand for what it would take of a threshold: any of its hall's room, unless it is a gallery on its floor clear of the dais; anything over
     * its road; or anything high enough and near enough the line to the Seat to hide some of it. Processionals and thresholds' halls close nothing.
     */
    boolean closes(Volume v)
    {
        if (v.kind() == Kind.PROCESSIONAL || isHall(v))
            return false;
        boolean way = v.floored() && v.y0() == floor() && (v.kind() == Kind.GALLERY || v.kind() == Kind.SCALA);
        return closes(v.x0() - WALL, v.shellBottom(), v.z0() - WALL, v.x1() + WALL, v.roof(), v.z1() + WALL, way);
    }

    /** As {@link #closes(Volume)}, for a box, {@code way} saying whether the hall's room may be shared with it. */
    boolean closes(int x0, int y0, int z0, int x1, int y1, int z1, boolean way)
    {
        // Along from the dais's eye toward the Seat, and across from the middle line
        int eye = along(STAND);
        int u0 = axis == X ? x0 : z0;
        int u1 = axis == X ? x1 : z1;
        int from = sense > 0 ? u0 - eye : eye - u1;
        int to = sense > 0 ? u1 - eye : eye - u0;
        int c0 = (axis == X ? z0 : x0) - middle();
        int c1 = (axis == X ? z1 : x1) - middle();
        int aside = c0 > 0 ? c0 : c1 < 0 ? -c1 : 0;
        if (to < -STAND - WALL || y1 < floor() - DECK)
            return false;
        // The hall, walls and all
        int wall = DEPTH - STAND + WALL - 1;
        if (from <= wall && aside <= HALF_WIDTH + WALL && y0 <= hall.roof())
        {
            // A way in may share the room before the dais, not the dais's own
            int dais = DAIS_DEPTH + DAIS_RISE + 4 - STAND;
            if (!way || from <= dais && aside <= DAIS_HALF + DAIS_STEPS * STEP_DEPTH + WALL)
                return true;
        }
        // The road, from the mouth to the processional's end
        int half = PalatineVolumes.PROCESSIONAL_WIDTH / 2 + WALL;
        int end = DEPTH - STAND + 3 * WALL + processional.along1(axis) - processional.along0(axis);
        if (to >= DEPTH - STAND && from <= end && aside <= half && y1 >= floor())
            return true;
        // The Seat: wider and higher the further off it is looked past
        double low = Math.max(Math.max(from, DEPTH - STAND), (aside - half) / SPREAD);
        double high = Math.min(to, (y1 - floor() - DAIS_RISE - EYE) / SLOPE);
        return low <= high;
    }

    /** Whether a lightwell or rift of this rect, cleaving down from {@code top}, would open its hall's floor or its road. */
    boolean cutBy(PalatineVolumes.Rect rect, int top)
    {
        if (top < floor() - DECK)
            return false;
        return hall.meets(rect.x0(), rect.z0(), rect.x1(), rect.z1(), WALL) || processional.meets(rect.x0(), rect.z0(), rect.x1(), rect.z1(), WALL);
    }

    /** What fills its hall: the dais and the gate behind it, the mouth and the line between them. */
    static @Nullable HallInterior plan(HallInterior.Site site)
    {
        Threshold threshold = null;
        var hall = site.hall;
        for (var processional : PalatineVolumes.processionals(site.seed, hall.x0() - 4 * WALL, hall.z0() - 4 * WALL, hall.x1() + 4 * WALL, hall.z1() + 4 * WALL))
        {
            var found = of(site.seed, processional);
            if (found != null && found.hall().equals(hall))
                threshold = found;
        }
        return threshold == null ? null : threshold.fill();
    }

    private HallInterior fill()
    {
        var interior = new HallInterior(HallInterior.Kind.THRESHOLD, hall);
        mouth(interior);
        dais(interior);
        gate(interior);
        // A green line in the floor from the flight's foot to the mouth, where the road's takes it up
        interior.detail.add(box(DAIS_DEPTH + DAIS_RISE + 2, DEPTH - 1, floor() - 1, floor() - 1, -1, 0, GREEN, PlanBox.INLAY));
        for (int p : new int[] { -3, 2 })
            interior.detail.add(box(DAIS_DEPTH + DAIS_RISE + 2, DEPTH - 1, floor() - 1, floor() - 1, p, p, LIGHT, PlanBox.INLAY));
        interior.spots.add(stand());
        interior.spots.add(PalatineVolumes.at(axis, along(DEPTH - 6), floor(), middle() + 6, "floor"));
        return interior;
    }

    /** The mouth, through the wall toward the Seat, its head stepping in, in a frame of living metal and carved stone with a column of glyphs up each jamb. */
    private void mouth(HallInterior interior)
    {
        int half = PalatineVolumes.PROCESSIONAL_WIDTH / 2;
        int y = floor();
        int f = DEPTH - 1;
        interior.room(box(DEPTH, DEPTH + WALL - 1, y - DECK, hall.roof(), -half - 9, half + 8, AIR, PlanBox.SET));
        interior.detail.add(box(DEPTH, DEPTH, y, y + MOUTH + 6, -half - 8, half + 7, STONE, PlanBox.SET));
        for (int side : new int[] { -1, 1 })
        {
            int in = side < 0 ? -half - 1 : half;
            interior.detail.add(band(y, y + MOUTH + 2, in, in + side, METAL));
            interior.detail.add(band(y, y + MOUTH + 4, in + 3 * side, in + 3 * side, GLYPH));
            interior.detail.add(band(y, y + MOUTH + 6, in + 5 * side, in + 7 * side, CARVED));
        }
        interior.detail.add(band(y + MOUTH + 1, y + MOUTH + 2, -half - 2, half + 1, METAL));
        interior.detail.add(band(y + MOUTH + 4, y + MOUTH + 6, -half - 8, half + 7, CARVED));
        interior.detail.add(box(DEPTH, DEPTH + WALL - 1, y, y + MOUTH - 2 * MOUTH_HEAD - 1, -half, half - 1, AIR, PlanBox.SET));
        for (int step = 0; step < MOUTH_HEAD; step++)
        {
            int at = y + MOUTH - 2 * (MOUTH_HEAD - step);
            int narrower = 2 * (step + 1);
            interior.detail.add(box(DEPTH, DEPTH + WALL - 1, at, at + 1, -half + narrower, half - 1 - narrower, AIR, PlanBox.SET));
        }
        // The sill runs on into the road
        interior.detail.add(box(DEPTH, DEPTH + WALL - 1, y - 1, y - 1, -1, 0, GREEN, PlanBox.INLAY));
        for (int p : new int[] { -3, 2, -half, half - 1 })
            interior.detail.add(box(DEPTH, DEPTH + WALL - 1, y - 1, y - 1, p, p, LIGHT, PlanBox.INLAY));
        interior.detail.add(box(f, f, y - 1, y - 1, -half, half - 1, GREEN, PlanBox.INLAY));
    }

    private PlanBox band(int y0, int y1, int p0, int p1, PalatineMaterial material)
    {
        return box(DEPTH, DEPTH, y0, y1, Math.min(p0, p1), Math.max(p0, p1), material, PlanBox.SET);
    }

    /** Three steps of stone, their edges steel over a filament of light, one flight up their front, and a ring laid in the top before the gate. */
    private void dais(HallInterior interior)
    {
        int y = floor();
        int each = DAIS_RISE / DAIS_STEPS;
        for (int step = 0; step < DAIS_STEPS; step++)
        {
            int out = (DAIS_STEPS - 1 - step) * STEP_DEPTH;
            int front = DAIS_DEPTH - 1 + out;
            int half = DAIS_HALF + out;
            int top = y + (step + 1) * each - 1;
            var mass = box(0, front, y + step * each, top, -half, half - 1, STONE, PlanBox.SET);
            interior.solid.add(mass);
            interior.room(mass);
            for (int[] edge : new int[][] { { front, front, -half, half - 1 }, { 0, front, -half, -half }, { 0, front, half - 1, half - 1 } })
            {
                interior.detail.add(box(edge[0], edge[1], top, top, edge[2], edge[3], METAL, PlanBox.SET));
                interior.detail.add(box(edge[0], edge[1], top - 2, top - 2, edge[2], edge[3], LIGHT, PlanBox.INLAY));
            }
            for (int p = -half + 4; p < half - 3; p += 8)
            {
                if (Math.abs(p) > HallWays.WIDTH)
                    interior.detail.add(box(front, front, top - 5, top - 5, p, p, SOCKET, PlanBox.DRESS_STONE));
            }
        }
        int foot = DAIS_DEPTH + DAIS_RISE - 1;
        int strip = middle() - HallWays.WIDTH / 2;
        interior.lay(new HallWays.Walk(axis, strip, along(foot), -sense, y, DAIS_RISE, 0, -1, -1, 0), "climb");
        for (int tread = 1; tread < DAIS_RISE; tread++)
        {
            var under = box(foot - tread, foot - tread, y, y + tread - 1, -(HallWays.WIDTH / 2), HallWays.WIDTH / 2, STONE, PlanBox.SET);
            interior.solid.add(under);
            interior.room(under);
        }
        int top = y + DAIS_RISE - 1;
        int cx = axis == X ? along(RING) : middle();
        int cz = axis == X ? middle() : along(RING);
        PalatineForms.ring(interior.detail, PalatineForms.Normal.Y, cx, top, cz, 6, 7.2, 1, GREEN, PlanBox.INLAY);
        PalatineForms.ring(interior.detail, PalatineForms.Normal.Y, cx, top, cz, 4, 5, 1, LIGHT, PlanBox.INLAY);
    }

    /** The gate behind the dais, shut: two leaves of steel in the wall, dark at the seam, in a carved frame between columns of glyphs. */
    private void gate(HallInterior interior)
    {
        int y = floor() + DAIS_RISE;
        int high = 32;
        interior.room(box(-WALL, -1, y - DAIS_RISE, y + high + 8, -20, 19, STONE, PlanBox.SET));
        interior.detail.add(box(-1, -1, y, y + high + 6, -14, 13, STONE, PlanBox.SET));
        interior.detail.add(box(-1, -1, y, y + high - 1, -8, 7, METAL, PlanBox.SET));
        interior.detail.add(box(-1, -1, y, y + high - 1, -1, 0, STONE, PlanBox.SET));
        interior.detail.add(box(-1, -1, y + high / 2, y + high / 2 + 1, -1, 0, SOCKET, PlanBox.SET));
        for (int side : new int[] { -1, 1 })
        {
            int in = side < 0 ? -9 : 8;
            interior.detail.add(box(-1, -1, y, y + high, in, in, CARVED_DARK, PlanBox.SET));
            interior.detail.add(box(-1, -1, y, y + high + 2, in + 2 * side, in + 2 * side, GLYPH, PlanBox.SET));
            int lit = in + 4 * side;
            interior.detail.add(box(-1, -1, y, y + high + 4, lit, lit, CARVED, PlanBox.SET));
        }
        interior.detail.add(box(-1, -1, y + high, y + high, -9, 8, CARVED_DARK, PlanBox.SET));
        interior.detail.add(box(-1, -1, y + high + 4, y + high + 4, -13, 12, CARVED, PlanBox.SET));
    }

    /**
     * The road over its processional's roof: kerbs lit along their feet, the green line running on between two filaments, and a dark carved band across it
     * every {@link #BAND} blocks. The kerbs go to {@code solid}, laid over the shells, the rest to {@code detail}.
     */
    void road(List<PlanBox> solid, List<PlanBox> detail)
    {
        int half = PalatineVolumes.PROCESSIONAL_WIDTH / 2;
        int y = floor() - 1;
        int f0 = DEPTH + WALL;
        int f1 = f0 + 2 * WALL + processional.along1(axis) - processional.along0(axis);
        for (int side : new int[] { -1, 1 })
        {
            int out = side < 0 ? -half - WALL : half + WALL - 1;
            int in = out - side * (KERB - 1);
            solid.add(box(f0, f1, y + 1, y + KERB, Math.min(out, in), Math.max(out, in), STONE, PlanBox.SET));
            int lit = in - side;
            detail.add(box(f0, f1, y, y, lit, lit, LIGHT, PlanBox.INLAY));
        }
        // On the world's own grid, over the colossi's sites
        int a0 = Math.min(along(f0), along(f1));
        int a1 = Math.max(along(f0), along(f1));
        for (int u = Math.ceilDiv(a0, BAND) * BAND; u <= a1; u += BAND)
            detail.add(VolumePlan.slab(axis, u, y, middle() - half, Math.min(a1, u + 1), y, middle() + half - 1, CARVED_DARK, PlanBox.INLAY));
        detail.add(box(f0, f1, y, y, -1, 0, GREEN, PlanBox.INLAY));
        for (int p : new int[] { -3, 2 })
            detail.add(box(f0, f1, y, y, p, p, LIGHT, PlanBox.INLAY));
    }

    /** A box in the threshold's own terms: {@code f} toward the Seat from the wall behind the dais, {@code p} across from the middle line. */
    private PlanBox box(int f0, int f1, int y0, int y1, int p0, int p1, PalatineMaterial material, int mode)
    {
        int a = along(f0);
        int b = along(f1);
        return VolumePlan.slab(axis, Math.min(a, b), y0, middle() + p0, Math.max(a, b), y1, middle() + p1, material, mode);
    }
}
