package net.voxelindustry.voidheart.common.world.palatine;

import net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Volume;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static net.voxelindustry.voidheart.common.world.palatine.PalatineMaterial.*;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.DECK;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.STOREY;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.X;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Z;

/**
 * A hall filled with a balance: a beam of living metal along its length, or across it where that finds no room, on a pivot drum hung by a tower of stone from the vault, or from a space
 * crossing over it, a pan hung on four
 * chains from each end. The low pan holds a single socket on a dais and is climbed to by one flight from the floor under the beam; the high pan
 * hangs level with a tier and is reached only by a bridge from it, empty until something is laid in the other ({@link Balance}). Under each pan the floor is laid in rings. Its tiers stay as a bare hall's,
 * climbed up its walls.
 */
final class WeighingHall
{
    /** How far in from the hall's walls the balance keeps, past the tiers' rims. */
    private static final int INSET = VolumePlan.RIM + 4;
    /** The longest beam, and the shortest. */
    private static final int MOST_BEAM = 120;
    private static final int LEAST_BEAM = 48;
    /** A pan's least and greatest radius, a share of the room along the hall. */
    private static final int LEAST_PAN = 10;
    private static final int MOST_PAN = 20;
    /** How far the chains drop from the beam's ends to the pans. */
    private static final int CHAINS = 18;
    /** The steepest and gentlest the beam tilts, as rise over its length. */
    private static final double STEEPEST = 0.36;
    private static final double TILT = 0.3;
    private static final int LEAST_TILT = 8;
    /** The low pan's least height over the floor. */
    private static final int LEAST_LOW = 6;
    /** The pivot drum's radius and the tower's half width. */
    private static final int DRUM = 7;
    private static final int TOWER = 5;
    /** How far from the middle the balance may be moved, along and across the hall, to find room. */
    private static final int MOST_SHIFT = 96;
    /** How much shorter the beam is made each time it finds no room. */
    private static final int SHORTER = 16;
    private static final int SHIFT_STEP = 8;
    private static final long SALT = 0x776569676869676EL;

    private final HallInterior.Site site;
    private final Volume hall;
    private final HallInterior interior;
    private final int floorY;
    /** The axis the beam lies along, and across it. */
    private int axis;
    private int longest;
    private int beam;
    private int pan;
    private final long hash;

    /** Where it stands once placed: the beam's middle along and across, which end hangs low, the pans' heights and the tier the high one meets. */
    private int middle;
    private int across;
    private int lowSide;
    private int lowY;
    private int highY;
    private @Nullable Volume tier;
    private HallWays.@Nullable Walk flight;
    private HallWays.@Nullable Walk bridge;

    private WeighingHall(HallInterior.Site site)
    {
        this.site = site;
        this.hall = site.hall;
        this.interior = new HallInterior(HallInterior.Kind.WEIGHING, hall);
        this.floorY = site.floorY;
        this.hash = PalatineRandom.hash(site.seed, SALT, hall.hash());
    }

    static @Nullable HallInterior plan(HallInterior.Site site)
    {
        return new WeighingHall(site).build();
    }

    private @Nullable HallInterior build()
    {
        // Along the hall's length first, then across it
        int length = hall.x1() - hall.x0() >= hall.z1() - hall.z0() ? X : Z;
        boolean placed = false;
        for (int along : new int[] { length, length == X ? Z : X })
        {
            axis = along;
            int room = hall.along1(axis) - hall.along0(axis) + 1 - 2 * INSET;
            pan = Math.clamp(room / 6, LEAST_PAN, MOST_PAN);
            longest = Math.min(MOST_BEAM, room - 2 * pan - 2);
            if (longest >= LEAST_BEAM && hall.across1(axis) - hall.across0(axis) + 1 >= 2 * (pan + INSET) && place())
            {
                placed = true;
                break;
            }
        }
        if (!placed)
            return null;
        tower();
        beam();
        int lowEnd = middle + lowSide * beam / 2;
        int highEnd = middle - lowSide * beam / 2;
        pan(lowEnd, lowY);
        pan(highEnd, highY);
        floor(lowEnd);
        floor(highEnd);
        dais(lowEnd);
        interior.lay(flight, "climb");
        interior.lay(bridge, "bridge");
        interior.spots.add(at(lowEnd - lowSide * 6, lowY, across, "weighing"));
        interior.spots.add(at(highEnd, highY, across, "pan"));
        var socket = at(lowEnd, lowY, across, "");
        var high = at(highEnd, highY, across, "");
        interior.balance = new Balance(socket.x(), socket.y(), socket.z(), high.x(), high.y(), high.z(), pan);
        return interior;
    }

    /** Finds room for the balance, longest first, then nearest the hall's middle, the low pan at the end the key draws first. */
    private boolean place()
    {
        var shifts = new ArrayList<int[]>();
        for (int du = -MOST_SHIFT; du <= MOST_SHIFT; du += SHIFT_STEP)
        {
            for (int dc = -MOST_SHIFT; dc <= MOST_SHIFT; dc += SHIFT_STEP)
                shifts.add(new int[] { du, dc });
        }
        shifts.sort(Comparator.<int[]>comparingInt(shift -> shift[0] * shift[0] + shift[1] * shift[1]).thenComparingInt(shift -> shift[0]).thenComparingInt(shift -> shift[1]));
        int first = (hash & 1) == 0 ? 1 : -1;
        int centreU = axis == X ? hall.centreX() : hall.centreZ();
        int centreC = axis == X ? hall.centreZ() : hall.centreX();
        for (beam = longest; beam >= LEAST_BEAM; beam -= SHORTER)
        {
            for (int[] shift : shifts)
            {
                for (int side : new int[] { first, -first })
                {
                    middle = centreU + shift[0];
                    across = centreC + shift[1];
                    lowSide = side;
                    if (fits())
                        return true;
                }
            }
        }
        return false;
    }

    /** Whether the balance stands here with a tier to hang its high pan level with, a flight up to its low pan and a bridge out to its high one. */
    private boolean fits()
    {
        int reach = beam / 2 + pan;
        if (middle - reach < hall.along0(axis) + INSET || middle + reach > hall.along1(axis) - INSET || across - pan < hall.across0(axis) + INSET
                || across + pan > hall.across1(axis) - INSET)
            return false;
        for (int i = 1; i < site.standing.size(); i++)
        {
            int storey = site.standing.get(i);
            int high = storey * STOREY - floorY;
            int least = Math.max(LEAST_LOW, high - (int) Math.floor(STEEPEST * beam));
            // The flight runs from the floor toward the low pan's inner edge, under the high pan if it must, short of the far tiers
            int land = middle + lowSide * (beam / 2 - pan + 2);
            int far = lowSide > 0 ? hall.along0(axis) + VolumePlan.RIM + 2 : hall.along1(axis) - VolumePlan.RIM - 2;
            int most = Math.min((land - far) * lowSide - 2, high - LEAST_TILT);
            if (least > most)
                continue;
            int low = Math.clamp(high - (int) Math.round(TILT * beam), least, most);
            lowY = floorY + low;
            highY = floorY + high;
            tier = site.tiers.get(storey);
            if (highY + CHAINS + DRUM + 4 >= hall.y1() || tier == null)
                return false;
            return clear() && ways();
        }
        return false;
    }

    /** Whether the tower, beam and pans keep clear of every other space and every cut. */
    private boolean clear()
    {
        int pivot = pivotY();
        var parts = List.of(box(middle - TOWER - 2, middle + TOWER + 2, pivot - DRUM - 1, pivot + DRUM + 1, -DRUM - 1, DRUM + 1),
                box(middle - beam / 2 - 1, middle + beam / 2 + 1, lowY + CHAINS - 3, highY + CHAINS + 3, -3, 3),
                box(middle + lowSide * beam / 2 - pan, middle + lowSide * beam / 2 + pan, lowY - DECK - 1, lowY + CHAINS, -pan, pan),
                box(middle - lowSide * beam / 2 - pan, middle - lowSide * beam / 2 + pan, highY - DECK - 1, highY + CHAINS, -pan, pan));
        for (var part : parts)
        {
            if (site.blocked(part[0], part[1], part[2], part[3], part[4], part[5]))
                return false;
        }
        return true;
    }

    /**
     * The flight from the floor between the pans up onto the low pan's inner edge, and the bridge from the tier's edge out to the high pan's side,
     * each on whole floor at its ends and clear of every other space and every cut.
     */
    private boolean ways()
    {
        int lowEnd = middle + lowSide * beam / 2;
        int rise = lowY - floorY;
        int land = lowEnd - lowSide * (pan - 2);
        int strip = across - HallWays.WIDTH / 2;
        flight = new HallWays.Walk(axis, strip, land - lowSide * rise, lowSide, floorY, rise, 0, -1, -1, 0);
        int before = flight.foot() - lowSide;
        for (int c = strip; c < strip + HallWays.WIDTH; c++)
        {
            if (!site.floorAt(hall, axis == X ? before : c, axis == X ? c : before))
                return false;
        }
        if (walkBlocked(flight))
            return false;
        // From the nearer side wall's tier, or the other
        int highEnd = middle - lowSide * beam / 2;
        int nearer = across - hall.across0(axis) <= hall.across1(axis) - across ? -1 : 1;
        for (int side : new int[] { nearer, -nearer })
        {
            bridge = bridgeFrom(side, highEnd);
            if (bridge != null)
                return true;
        }
        return false;
    }

    /** A bridge out from the tier along one side wall, toward the hall's middle, to the high pan's side, or null if it finds no tier or no room. */
    private HallWays.@Nullable Walk bridgeFrom(int side, int highEnd)
    {
        int strip = highEnd - HallWays.WIDTH / 2;
        int wall = side < 0 ? hall.across0(axis) : hall.across1(axis);
        int sense = -side;
        int edge = Integer.MIN_VALUE;
        for (int c = wall; c != across; c += sense)
        {
            boolean whole = true;
            for (int u = strip; u < strip + HallWays.WIDTH && whole; u++)
                whole = site.floorAt(tier, axis == X ? u : c, axis == X ? c : u);
            if (!whole)
            {
                edge = c;
                break;
            }
        }
        if (edge == Integer.MIN_VALUE || edge == wall)
            return null;
        int end = across - sense * (pan - 2);
        int length = (end - edge) * sense + 1;
        if (length < 2)
            return null;
        var walk = new HallWays.Walk(axis == X ? Z : X, strip, edge, sense, highY, 0, length, -1, -1, 0);
        return walkBlocked(walk) ? null : walk;
    }

    private boolean walkBlocked(HallWays.Walk walk)
    {
        for (int[] step : walk.room())
        {
            if (site.blocked(step[0], step[1], step[2], step[3], step[4], step[5]))
                return true;
        }
        return false;
    }

    private int tipY(int u)
    {
        int lowEnd = middle + lowSide * beam / 2;
        double t = (double) (u - lowEnd) * -lowSide / beam;
        return (int) Math.round(lowY + CHAINS + t * (highY - lowY));
    }

    /** The top of the tower: the vault, or the underside of the lowest space crossing over the pivot. */
    private int towerTop()
    {
        int[] b = box(middle - TOWER, middle + TOWER, 0, 0, -TOWER, TOWER);
        int ceiling = site.ceilingOver(b[0], b[2], b[3], b[5], pivotY() + DRUM);
        return ceiling == Integer.MAX_VALUE ? hall.y1() : Math.min(hall.y1(), ceiling - 1);
    }

    private int pivotY()
    {
        return tipY(middle);
    }

    /** The tower down from the vault and the drum the beam turns on, its axle across the hall, a line of light round the drum's face. */
    private void tower()
    {
        int pivot = pivotY();
        add(interior.solid, box(middle - TOWER, middle + TOWER, pivot + DRUM - 2, towerTop(), -TOWER, TOWER), STONE, PlanBox.SET);
        var normal = axis == X ? PalatineForms.Normal.Z : PalatineForms.Normal.X;
        int x = axis == X ? middle : across;
        int z = axis == X ? across : middle;
        int depth = 2 * TOWER + 3;
        var drum = new ArrayList<PlanBox>();
        PalatineForms.ring(drum, normal, x, pivot, z, 0, DRUM + 0.5, depth, METAL, PlanBox.SET);
        PalatineForms.ring(interior.detail, normal, x, pivot, z, DRUM - 1.5, DRUM - 0.5, depth + 2, LIGHT, PlanBox.INLAY);
        for (var box : drum)
        {
            interior.solid.add(box);
            interior.room(box);
        }
    }

    /** The beam, three high and five wide, tilting from the low end up to the high one, a line of light along each side. */
    private void beam()
    {
        int u0 = middle - beam / 2;
        int u1 = middle + beam / 2;
        int start = u0;
        int y = tipY(u0);
        for (int u = u0 + 1; u <= u1 + 1; u++)
        {
            int next = u <= u1 ? tipY(u) : Integer.MIN_VALUE;
            if (next == y)
                continue;
            add(interior.solid, box(start, u - 1, y - 1, y + 1, -2, 2), METAL, PlanBox.SET);
            add(interior.detail, box(start, u - 1, y, y, -2, -2), LIGHT, PlanBox.INLAY);
            add(interior.detail, box(start, u - 1, y, y, 2, 2), LIGHT, PlanBox.INLAY);
            start = u;
            y = next;
        }
    }

    /** A pan at an end of the beam: a disc of deck rimmed in living metal, a line of light inside its rim, hung on four chains from the beam's tip. */
    private void pan(int end, int y)
    {
        int x = axis == X ? end : across;
        int z = axis == X ? across : end;
        var boxes = new ArrayList<PlanBox>();
        PalatineForms.ring(boxes, PalatineForms.Normal.Y, x, y - 2, z, 0, pan - 1.5, DECK, PalatineMaterial.DECK, PlanBox.SET);
        PalatineForms.ring(boxes, PalatineForms.Normal.Y, x, y - 2, z, pan - 1.5, pan + 0.5, DECK, METAL, PlanBox.SET);
        for (var box : boxes)
        {
            interior.decks.add(box);
            interior.room(box);
        }
        PalatineForms.ring(interior.detail, PalatineForms.Normal.Y, x, y - 1, z, pan - 3.5, pan - 2.5, 1, LIGHT, PlanBox.INLAY);
        int tip = tipY(end) - 2;
        double reach = (pan - 2) / Math.sqrt(2);
        for (int sx : new int[] { -1, 1 })
        {
            for (int sz : new int[] { -1, 1 })
            {
                double fx = x + sx * reach;
                double fz = z + sz * reach;
                line(x, tip, z, fx, y, fz);
            }
        }
    }

    /** A chain as a line of living metal a block thick, from the beam's tip down to a point on the pan's rim. */
    private void line(double x0, double y0, double z0, double x1, double y1, double z1)
    {
        int steps = (int) Math.ceil(Math.max(Math.abs(y1 - y0), Math.max(Math.abs(x1 - x0), Math.abs(z1 - z0))));
        int lastX = Integer.MIN_VALUE;
        int lastY = Integer.MIN_VALUE;
        int lastZ = Integer.MIN_VALUE;
        for (int s = 0; s <= steps; s++)
        {
            double t = (double) s / steps;
            int x = (int) Math.floor(x0 + (x1 - x0) * t);
            int y = (int) Math.floor(y0 + (y1 - y0) * t);
            int z = (int) Math.floor(z0 + (z1 - z0) * t);
            if (x == lastX && y == lastY && z == lastZ)
                continue;
            var box = PlanBox.of(x, y, z, x, y, z, METAL);
            interior.solid.add(box);
            interior.room(box);
            lastX = x;
            lastY = y;
            lastZ = z;
        }
    }

    /** The low pan's dais, a step of stone with a socket at its middle. */
    private void dais(int end)
    {
        add(interior.solid, box(end - 2, end + 2, lowY, lowY, -2, 2), STONE, PlanBox.SET);
        add(interior.detail, box(end, end, lowY, lowY, 0, 0), SOCKET, PlanBox.SET);
    }

    /** Rings of mosaic in the floor under a pan, green on slate. */
    private void floor(int end)
    {
        int x = axis == X ? end : across;
        int z = axis == X ? across : end;
        int y = floorY - 1;
        double outer = pan * 1.25;
        PalatineForms.ring(interior.detail, PalatineForms.Normal.Y, x, y, z, 0, outer, 1, MOSAIC_SLATE, PlanBox.DRESS_DECK);
        for (int k = 1; k <= 5; k++)
        {
            double r = outer * k / 5;
            PalatineForms.ring(interior.detail, PalatineForms.Normal.Y, x, y, z, r - 1, r, 1, MOSAIC_GREEN, PlanBox.DRESS_DECK);
        }
    }

    private void add(List<PlanBox> list, int[] b, PalatineMaterial material, int mode)
    {
        var box = PlanBox.of(b[0], b[1], b[2], b[3], b[4], b[5], material, mode);
        list.add(box);
        if (mode == PlanBox.SET)
            interior.room(box);
    }

    /** A box in the hall's own terms: {@code u} along the beam, {@code c} across it from the beam's middle line, as world corners. */
    private int[] box(int u0, int u1, int y0, int y1, int c0, int c1)
    {
        return axis == X ? new int[] { u0, y0, across + c0, u1, y1, across + c1 } : new int[] { across + c0, y0, u0, across + c1, y1, u1 };
    }

    private CellPlan.Spot at(int u, int y, int c, String kind)
    {
        return PalatineVolumes.at(axis, u, y, c, kind);
    }
}
