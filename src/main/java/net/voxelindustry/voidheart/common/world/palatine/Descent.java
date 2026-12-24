package net.voxelindustry.voidheart.common.world.palatine;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.common.world.palatine.PalatineMaterial.*;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.DECK;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.STOREY;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.X;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Z;

/**
 * A flight winding down a well's walls from its lowest tier to a last landing at the abyss's top, the deepest place one can stand: a straight run down
 * each wall in turn, the whole wall long, a square landing in each corner, the first run stepping down out of the tier's ledge through a slot in it and
 * the last ending on a landing with a socket in the wall over it. It winds only where no other space, its walls included, nor any cut stands in its way,
 * starting from whichever corner and turning whichever way first finds room.
 */
final class Descent
{
    /** Of the wells, the share drawn to hold one. */
    static final double ODDS = 1.0 / 6;
    static final int WIDTH = HallWays.WIDTH;
    /** How far along its wall the last landing runs past the last run's foot. */
    static final int LANDING = 9;
    /** The least it must wind down to be worth laying. */
    static final int LEAST_DEPTH = 2 * STOREY;
    /** How high the door off its last landing is, and the socket over it. */
    static final int DOOR = 4;
    static final int SOCKET_UP = DOOR + 2;
    /** What its runs are called among the plan's flights. */
    static final String KIND = "descent";
    private static final long SALT = 0x64657363656E7421L;

    private final HallInterior.Site site;
    private final PalatineVolumes.Volume well;

    private Descent(HallInterior.Site site)
    {
        this.site = site;
        this.well = site.hall;
    }

    /** One run down a wall: the way it climbs, as a flight is laid, and the corner landing at its foot, if it ends in one. */
    private record Run(HallWays.Walk walk, int @Nullable [] landing)
    {
    }

    static @Nullable HallInterior plan(HallInterior.Site site)
    {
        var hall = site.hall;
        if (site.standing.isEmpty())
            return null;
        int top = site.standing.getFirst() * STOREY;
        var tier = site.tiers.get(site.standing.getFirst());
        if (tier == null || top - Palatine.ABYSS_TOP < LEAST_DEPTH || Math.min(hall.x1() - hall.x0(), hall.z1() - hall.z0()) + 1 < 4 * WIDTH)
            return null;
        var descent = new Descent(site);
        long hash = PalatineRandom.hash(site.seed, SALT, hall.hash());
        int first = (int) Math.floorMod(hash, 4L);
        int turn = (hash >>> 8 & 1) == 0 ? 1 : -1;
        for (int t = 0; t < 2; t++)
        {
            for (int c = 0; c < 4; c++)
            {
                var interior = descent.attempt(tier, top, Math.floorMod(first + c, 4), t == 0 ? turn : -turn);
                if (interior != null)
                    return interior;
            }
        }
        return null;
    }

    /** The descent from one corner, turning one way, or null if anything stands in its way or the tier's ledge isn't whole at its head. */
    private @Nullable HallInterior attempt(PalatineVolumes.Volume tier, int top, int start, int turn)
    {
        int[] head = corner(start);
        for (int x = head[0]; x <= head[3]; x++)
        {
            for (int z = head[2]; z <= head[5]; z++)
            {
                if (!site.floorAt(tier, x, z))
                    return null;
            }
        }
        var runs = new ArrayList<Run>();
        int high = top;
        int corner = start;
        while (high > Palatine.ABYSS_TOP)
        {
            int next = Math.floorMod(corner + turn, 4);
            var walk = run(corner, next, high);
            int low = walk.y0();
            // A landing in the corner it comes down into, unless it ends short of it on the abyss's top
            int[] landing = null;
            if (walk.rise() == length(corner, next))
            {
                int[] square = corner(next);
                landing = new int[] { square[0], low - DECK, square[2], square[3], low + HallWays.HEADROOM, square[5] };
                if (clashes(landing))
                    return null;
            }
            for (int[] room : walk.room())
            {
                if (clashes(room))
                    return null;
            }
            runs.add(new Run(walk, landing));
            high = low;
            corner = next;
        }
        var last = runs.getLast().walk();
        int[] end = lastLanding(last);
        if (clashes(new int[] { end[0], Palatine.ABYSS_TOP - DECK, end[2], end[3], Palatine.ABYSS_TOP + HallWays.HEADROOM, end[5] }))
            return null;
        return lay(runs, end);
    }

    private HallInterior lay(List<Run> runs, int[] end)
    {
        var interior = new HallInterior(HallInterior.Kind.DESCENT, site.hall);
        for (var run : runs)
        {
            interior.lay(run.walk(), KIND);
            if (run.landing() != null)
                landing(interior, run.landing()[0], run.landing()[2], run.landing()[3], run.landing()[5], run.walk().y0());
        }
        int y = Palatine.ABYSS_TOP;
        landing(interior, end[0], end[2], end[3], end[5], y);
        // A door in the wall behind the last landing, at its middle, onto the forge, and a socket over it framed dark
        int along = (end[0] + end[3]) / 2;
        int across = (end[2] + end[5]) / 2;
        int[] socket = wallBehind(end, runs.getLast().walk().axis(), along, across);
        int x = socket[0], z = socket[1], sideX = socket[2] / 2, sideZ = socket[3] / 2, inX = Integer.signum(x - along) * sideZ, inZ = Integer.signum(z - across) * sideX;
        interior.detail.add(PlanBox.of(x - 2 * sideX, y, z - 2 * sideZ, x + 2 * sideX, y + DOOR, z + 2 * sideZ, CARVED, PlanBox.DRESS_STONE));
        interior.detail.add(PlanBox.of(x - sideX, y, z - sideZ, x + sideX, y + DOOR - 1, z + sideZ, AIR));
        interior.detail.add(PlanBox.of(x + inX - sideX, y, z + inZ - sideZ, x + inX + sideX, y + DOOR - 1, z + inZ + sideZ, PASSAGE));
        interior.detail.add(PlanBox.of(x, y + SOCKET_UP, z, x, y + SOCKET_UP, z, SOCKET, PlanBox.DRESS_STONE));
        interior.detail.add(PlanBox.of(x - 2 * sideX, y + SOCKET_UP - 1, z - 2 * sideZ, x + 2 * sideX, y + SOCKET_UP + 1, z + 2 * sideZ, CARVED_DARK,
                PlanBox.DRESS_STONE));
        interior.spots.add(new CellPlan.Spot((end[0] + end[3]) / 2, y, (end[2] + end[5]) / 2, "descent"));
        return interior;
    }

    /** A landing deck with headroom over it, lit along its edges as the flights' are. */
    private static void landing(HallInterior interior, int x0, int z0, int x1, int z1, int y)
    {
        var deck = PlanBox.of(x0, y - DECK, z0, x1, y - 1, z1, PalatineMaterial.DECK, PlanBox.SET);
        interior.decks.add(deck);
        interior.room(deck);
        var air = PlanBox.of(x0, y, z0, x1, y + HallWays.HEADROOM, z1, AIR, PlanBox.SET);
        interior.solid.add(air);
        interior.room(air);
        VolumePlan.ring(interior.detail, x0, z0, x1, z1, y - 2, LIGHT, PlanBox.INLAY);
    }

    /**
     * The run down the wall from one corner to the next starting at a height: the whole wall long, or as far as the abyss's top, as a flight climbing
     * from its foot by the lower corner.
     */
    private HallWays.Walk run(int from, int to, int high)
    {
        int length = length(from, to);
        int rise = Math.min(length, high - Palatine.ABYSS_TOP);
        boolean alongX = wallAxis(from, to) == X;
        int strip = alongX ? (to <= 1 ? well.z0() : well.z1() - WIDTH + 1) : (to == 0 || to == 3 ? well.x0() : well.x1() - WIDTH + 1);
        // The top tread stands by the corner it leaves, the treads coming down toward the one it runs into
        int[] head = corner(from);
        int headAlong = alongX ? head[0] : head[2];
        int sense = headAlong == (alongX ? well.x0() : well.z0()) ? -1 : 1;
        int top = sense > 0 ? headAlong - 1 : headAlong + WIDTH;
        return new HallWays.Walk(alongX ? X : Z, strip, top - sense * (rise - 1), sense, high - rise, rise, 0, 0, 0, 0);
    }

    /** The last landing, along the wall past the last run's foot, as far as the well's corner; {x0, _, z0, x1, _, z1}. */
    private int[] lastLanding(HallWays.Walk last)
    {
        int from = last.foot() - last.sense();
        int to = last.foot() - last.sense() * LANDING;
        int min = last.axis() == X ? well.x0() : well.z0();
        int max = last.axis() == X ? well.x1() : well.z1();
        int a0 = Math.clamp(Math.min(from, to), min, max);
        int a1 = Math.clamp(Math.max(from, to), min, max);
        int s0 = last.strip();
        int s1 = last.strip() + WIDTH - 1;
        return last.axis() == X ? new int[] { a0, 0, s0, a1, 0, s1 } : new int[] { s0, 0, a0, s1, 0, a1 };
    }

    /** The wall block behind a landing along a wall running along {@code axis}, at its middle, and how far its frame spreads: {x, z, spreadX, spreadZ}. */
    private int[] wallBehind(int[] landing, int axis, int x, int z)
    {
        if (axis == X)
            return new int[] { x, landing[2] == well.z0() ? well.z0() - 1 : well.z1() + 1, 2, 0 };
        return new int[] { landing[0] == well.x0() ? well.x0() - 1 : well.x1() + 1, z, 0, 2 };
    }

    private boolean clashes(int[] box)
    {
        return site.meetsBeyond(box[0], box[1], box[2], box[3], box[4], box[5]);
    }

    /** A corner's square, {x0, _, z0, x1, _, z1}: 0 the low x and z, then round by high x, both high and high z. */
    private int[] corner(int corner)
    {
        int x0 = corner == 0 || corner == 3 ? well.x0() : well.x1() - WIDTH + 1;
        int z0 = corner <= 1 ? well.z0() : well.z1() - WIDTH + 1;
        return new int[] { x0, 0, z0, x0 + WIDTH - 1, 0, z0 + WIDTH - 1 };
    }

    /** Which way the wall between two neighbouring corners runs. */
    private static int wallAxis(int a, int b)
    {
        return (Math.min(a, b) == 0 && Math.max(a, b) == 1) || (Math.min(a, b) == 2 && Math.max(a, b) == 3) ? X : Z;
    }

    /** How many treads the wall between two corners holds, between their squares. */
    private int length(int a, int b)
    {
        return wallAxis(a, b) == X ? well.x1() - well.x0() + 1 - 2 * WIDTH : well.z1() - well.z0() + 1 - 2 * WIDTH;
    }
}
