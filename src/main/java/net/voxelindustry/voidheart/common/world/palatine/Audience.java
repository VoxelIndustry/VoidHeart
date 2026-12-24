package net.voxelindustry.voidheart.common.world.palatine;

import net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Volume;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static net.voxelindustry.voidheart.common.world.palatine.PalatineMaterial.*;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.X;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Z;

/**
 * A court filled with the empty seat: the far Seat's shape in small, from its dais up, turned the same way, so it faces whoever stands before it as
 * the far one does, at the court's middle or as near it as the floor lies whole and nothing else passes. Its light runs as lines inlaid in its faces,
 * its socket is ringed, sockets line its back's piers and its dais's steps for the shards that sat in them, and one flight is cut up the dais's
 * front to its top before the seat. The court's floor is laid with lines from the dais to its walls and a lozenge in each quarter round the seat, a
 * lamp hung over each on a chain from the ceiling. Its tiers stay as a bare court's, climbed up its walls.
 */
final class Audience
{
    /** Blocks to a unit of the far Seat's shape. */
    static final double SEAT_SCALE = 0.4;
    /** The local height of the far Seat's dais foot, which the court's floor stands for, and the middle of its depth, which the seat stands about. */
    private static final int DAIS_FOOT = -70;
    private static final int SEAT_MIDDLE = 67;
    /** The local depth of the front of the dais's top step, and its height. */
    private static final int DAIS_TOP_FRONT = 8;
    private static final int DAIS_TOP = -20;
    /** A lit box this thin, in units, is a line inlaid in the face behind it. */
    private static final int LINE = 4;
    /** The dais's steps in units, {front, foot, top, half width}, which sockets line. */
    private static final int[][] STEPS = { { -16, -70, -50, 112 }, { -4, -50, -34, 96 }, { 8, -34, -20, 82 } };
    /** The back's piers, {front, half way across, top} in units, whose faces sockets climb above the arms. */
    private static final int PIER_FRONT = 100;
    private static final int PIER_ACROSS = 69;
    private static final int PIER_TOP = 215;
    private static final int ARM_TOP = 52;
    private static final int SOCKET_STEP = 6;
    /** How far from the middle the seat may be moved, along and across the court, to find room, a step at a time. */
    private static final int MOST_SHIFT = 64;
    private static final int SHIFT_STEP = 8;
    /** Room kept over the seat's head. */
    private static final int OVERHEAD = 4;
    /** How far each quarter's lozenge and lamp lie from the seat along both axes, as a share of the court's narrower half. */
    private static final double QUARTER = 0.6;
    private static final int LOZENGE = 18;
    private static final int LAMP_LOW = 16;
    private static final int LAMP_HIGH = 64;
    private static final long SALT = 0x61756469656E6365L;

    /** The seat's reach from its middle, in blocks along its facing ({@code f}, toward its back) and across it ({@code p}), and its height. */
    private static final int F_MIN;
    private static final int F_MAX;
    private static final int P_MIN;
    private static final int P_MAX;
    private static final int HEIGHT;
    private static final int RISE = scaled(DAIS_TOP - DAIS_FOOT);
    /** The flight's last tread lies before the dais's top step, and its foot this far before the seat's middle. */
    private static final int FOOT = scaled(DAIS_TOP_FRONT - SEAT_MIDDLE) - RISE;

    static
    {
        int fMin = FOOT - 1;
        int fMax = Integer.MIN_VALUE;
        int pMin = Integer.MAX_VALUE;
        int pMax = Integer.MIN_VALUE;
        int height = 0;
        for (int[] box : PalatineSeat.shape())
        {
            if (box[4] <= DAIS_FOOT)
                continue;
            fMin = Math.min(fMin, scaled(box[2] - SEAT_MIDDLE));
            fMax = Math.max(fMax, scaled(box[5] - SEAT_MIDDLE) - 1);
            pMin = Math.min(pMin, scaled(box[0]));
            pMax = Math.max(pMax, scaled(box[3]) - 1);
            height = Math.max(height, scaled(box[4] - DAIS_FOOT));
        }
        F_MIN = fMin;
        F_MAX = fMax;
        P_MIN = pMin;
        P_MAX = pMax;
        HEIGHT = height;
    }

    private final HallInterior.Site site;
    private final Volume court;
    private final HallInterior interior;
    private final int floorY;
    /** The axis the seat faces along, and which way along it its back lies. */
    private final int facing;
    private final int side;
    private int middle;
    private int across;

    private Audience(HallInterior.Site site)
    {
        this.site = site;
        this.court = site.hall;
        this.interior = new HallInterior(HallInterior.Kind.AUDIENCE, court);
        this.floorY = site.floorY;
        // Its back toward the far Seat's bearing, so one standing before it looks the way the far one lies
        double bearing = PalatineSeat.bearing(site.seed);
        double aheadX = Math.sin(bearing);
        double aheadZ = -Math.cos(bearing);
        this.facing = Math.abs(aheadX) >= Math.abs(aheadZ) ? X : Z;
        this.side = (facing == X ? aheadX : aheadZ) < 0 ? -1 : 1;
    }

    static @Nullable HallInterior plan(HallInterior.Site site)
    {
        return new Audience(site).build();
    }

    private static int scaled(double units)
    {
        return (int) Math.round(units * SEAT_SCALE);
    }

    private @Nullable HallInterior build()
    {
        if (!place())
            return null;
        seat();
        sockets();
        flight();
        court();
        return interior;
    }

    /** Finds the seat room, nearest the court's middle first. */
    private boolean place()
    {
        int centreU = facing == X ? court.centreX() : court.centreZ();
        int centreC = facing == X ? court.centreZ() : court.centreX();
        var shifts = new ArrayList<int[]>();
        for (int du = -MOST_SHIFT; du <= MOST_SHIFT; du += SHIFT_STEP)
        {
            for (int dc = -MOST_SHIFT; dc <= MOST_SHIFT; dc += SHIFT_STEP)
                shifts.add(new int[] { du, dc });
        }
        shifts.sort(Comparator.<int[]>comparingInt(shift -> shift[0] * shift[0] + shift[1] * shift[1]).thenComparingInt(shift -> shift[0]).thenComparingInt(shift -> shift[1]));
        for (int[] shift : shifts)
        {
            middle = centreU + shift[0];
            across = centreC + shift[1];
            if (fits())
                return true;
        }
        return false;
    }

    /** Whether the seat stands here on whole floor, clear of the tiers, and each of its parts and the flight clear of every other space and every cut. */
    private boolean fits()
    {
        var box = box(F_MIN - 1, F_MAX + 1, floorY - 1, floorY + HEIGHT + OVERHEAD, P_MIN - 1, P_MAX + 1, STONE, PlanBox.SET);
        int rim = VolumePlan.RIM + 2;
        if (box.minX() < court.x0() + rim || box.maxX() > court.x1() - rim || box.minZ() < court.z0() + rim || box.maxZ() > court.z1() - rim)
            return false;
        for (int[] shape : PalatineSeat.shape())
        {
            if (shape[4] <= DAIS_FOOT)
                continue;
            var part = box(scaled(shape[2] - SEAT_MIDDLE) - 1, scaled(shape[5] - SEAT_MIDDLE), floorY - 1,
                    floorY + scaled(shape[4] - DAIS_FOOT) + OVERHEAD, scaled(shape[0]) - 1, scaled(shape[3]), STONE, PlanBox.SET);
            if (site.blocked(part.minX(), part.minY(), part.minZ(), part.maxX(), part.maxY(), part.maxZ()))
                return false;
        }
        var flight = box(FOOT - 1, FOOT + RISE, floorY - 1, floorY + RISE + HallWays.HEADROOM, -HallWays.WIDTH / 2, HallWays.WIDTH / 2, STONE, PlanBox.SET);
        if (site.blocked(flight.minX(), flight.minY(), flight.minZ(), flight.maxX(), flight.maxY(), flight.maxZ()))
            return false;
        for (int x = box.minX(); x <= box.maxX(); x++)
        {
            for (int z = box.minZ(); z <= box.maxZ(); z++)
            {
                if (!site.floorAt(court, x, z))
                    return false;
            }
        }
        return true;
    }

    /** The far Seat's boxes from its dais up, its lines inlaid in the faces they stand on. */
    private void seat()
    {
        for (int[] shape : PalatineSeat.shape())
        {
            if (shape[4] <= DAIS_FOOT)
                continue;
            int y0 = floorY + scaled(Math.max(shape[1], DAIS_FOOT) - DAIS_FOOT);
            int y1 = Math.max(y0, floorY + scaled(shape[4] - DAIS_FOOT) - 1);
            int p0 = scaled(shape[0]);
            int p1 = Math.max(p0, scaled(shape[3]) - 1);
            if (shape[6] > 0 && shape[5] - shape[2] <= LINE)
            {
                int f = scaled(shape[5] - SEAT_MIDDLE);
                interior.detail.add(box(f, f, y0, y1, p0, p1, LIGHT, PlanBox.INLAY));
                continue;
            }
            int f0 = scaled(shape[2] - SEAT_MIDDLE);
            int f1 = Math.max(f0, scaled(shape[5] - SEAT_MIDDLE) - 1);
            var box = box(f0, f1, y0, y1, p0, p1, shape[6] > 0 ? LIGHT : STONE, PlanBox.SET);
            (shape[6] > 0 ? interior.detail : interior.solid).add(box);
            interior.room(box);
        }
    }

    /** Sockets up the faces of the back's piers over the arms, and along each step of the dais but where the flight climbs it. */
    private void sockets()
    {
        int pier = scaled(PIER_ACROSS);
        int front = scaled(PIER_FRONT - SEAT_MIDDLE);
        for (int y = floorY + scaled(ARM_TOP - DAIS_FOOT) + SOCKET_STEP; y < floorY + scaled(PIER_TOP - DAIS_FOOT) - 4; y += SOCKET_STEP)
        {
            interior.detail.add(box(front, front, y, y, -pier, -pier, SOCKET, PlanBox.DRESS_STONE));
            interior.detail.add(box(front, front, y, y, pier, pier, SOCKET, PlanBox.DRESS_STONE));
        }
        for (int[] step : STEPS)
        {
            int f = scaled(step[0] - SEAT_MIDDLE);
            int y = floorY + scaled((step[1] + step[2]) / 2.0 - DAIS_FOOT);
            int reach = scaled(step[3]) - 2;
            for (int p = -reach; p <= reach; p += SOCKET_STEP)
            {
                if (Math.abs(p) > HallWays.WIDTH / 2 + 1)
                    interior.detail.add(box(f, f, y, y, p, p, SOCKET, PlanBox.DRESS_STONE));
            }
        }
    }

    /** One flight cut up the dais's front onto its top step, its treads standing on stone down to the court, and a spot there before the seat. */
    private void flight()
    {
        int strip = across - HallWays.WIDTH / 2;
        var walk = new HallWays.Walk(facing, strip, middle + side * FOOT, side, floorY, RISE, 0, -1, -1, 0);
        interior.lay(walk, "climb");
        for (int tread = 1; tread < RISE; tread++)
        {
            int f = FOOT + tread;
            var under = box(f, f, floorY, floorY + tread - 1, -HallWays.WIDTH / 2, HallWays.WIDTH / 2, STONE, PlanBox.SET);
            interior.solid.add(under);
            interior.room(under);
        }
        int before = FOOT + RISE + 3;
        interior.spots.add(PalatineVolumes.at(facing, middle + side * before, floorY + RISE, across, "seat"));
    }

    /** Lines from the dais to the court's walls along both axes, a lozenge in each quarter round the seat with a spot beside it and a lamp over it. */
    private void court()
    {
        int y = floorY - 1;
        var detail = interior.detail;
        int inset = VolumePlan.RIM + 4;
        int x0 = court.x0() + inset;
        int x1 = court.x1() - inset;
        int z0 = court.z0() + inset;
        int z1 = court.z1() - inset;
        int cx = facing == X ? middle : across;
        int cz = facing == X ? across : middle;
        detail.add(PlanBox.of(x0, y, cz, x1, y, cz, MOSAIC_GREEN, PlanBox.DRESS_DECK));
        detail.add(PlanBox.of(cx, y, z0, cx, y, z1, MOSAIC_GREEN, PlanBox.DRESS_DECK));
        int quarter = (int) Math.round(Math.min(court.x1() - court.x0(), court.z1() - court.z0()) / 2.0 * QUARTER);
        for (int sx : new int[] { -1, 1 })
        {
            for (int sz : new int[] { -1, 1 })
            {
                int x = cx + sx * quarter;
                int z = cz + sz * quarter;
                if (x - LOZENGE < x0 || x + LOZENGE > x1 || z - LOZENGE < z0 || z + LOZENGE > z1)
                    continue;
                PalatineForms.lozenge(detail, X, x, z, y, LOZENGE, LOZENGE, MOSAIC_SLATE, PlanBox.DRESS_DECK);
                PalatineForms.lozenge(detail, X, x, z, y, LOZENGE / 3, LOZENGE / 3, MOSAIC_GREEN, PlanBox.DRESS_DECK);
                int spotX = x + sx * 8;
                if (site.floorAt(court, spotX, z) && !site.blocked(spotX, floorY, z, spotX, floorY + 3, z))
                    interior.spots.add(new CellPlan.Spot(spotX, floorY, z, "floor"));
                lamp(x, z);
            }
        }
    }

    /** A lamp over a quarter, hung from the ceiling over the seat's head: a cap of living metal over a cube of light, where nothing passes. */
    private void lamp(int x, int z)
    {
        var random = new PalatineRandom(site.seed, SALT, x, z);
        int top = floorY + HEIGHT;
        int lamp = random.between(top + LAMP_LOW, top + LAMP_HIGH);
        if (lamp + 8 > court.y1() || site.blocked(x - 2, lamp - 6, z - 2, x + 2, court.y1(), z + 2))
            return;
        var boxes = List.of(PlanBox.of(x, lamp + 1, z, x, court.y1(), z, METAL), PlanBox.of(x - 2, lamp, z - 2, x + 2, lamp, z + 2, METAL),
                PlanBox.of(x - 2, lamp - 5, z - 2, x + 2, lamp - 1, z + 2, LIGHT), PlanBox.of(x - 1, lamp - 6, z - 1, x + 1, lamp - 6, z + 1, METAL));
        for (var box : boxes)
        {
            interior.detail.add(box);
            interior.room(box);
        }
    }

    /** A box of the seat in its own terms: {@code f} along its facing toward its back, {@code p} across it. */
    private PlanBox box(int f0, int f1, int y0, int y1, int p0, int p1, PalatineMaterial material, int mode)
    {
        int a = middle + side * f0;
        int b = middle + side * f1;
        int u0 = Math.min(a, b);
        int u1 = Math.max(a, b);
        return facing == X ? PlanBox.of(u0, y0, across + p0, u1, y1, across + p1, material, mode)
                : PlanBox.of(across + p0, y0, u0, across + p1, y1, u1, material, mode);
    }
}
