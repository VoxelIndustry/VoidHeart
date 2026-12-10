package net.voxelindustry.voidheart.common.world.daedalus;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The atrium a stairwell's Pendulum keeps, hung from a winch under its ceiling over the middle of its well, which takes the place of the atrium's
 * chandelier. It takes the atrium whose well is open the farthest: a wide one first, then one no swinging flight crosses, then the one with the most
 * walkways. Over an atrium with a swinging flight it only swings over the walkways whose swing stays clear of the flight's headroom. Pure, so it is unit
 * tested.
 */
public final class DaedalusPendulum
{
    /** The fewest walkways it must have to swing over. */
    static final int MIN_FLOORS = 2;
    /** The fewest cells across a well must be for its swing to be worth the name. */
    static final int WIDE_CELLS = 3;
    /** Kept between the lowest its swing dips and the headroom over a swinging flight's high deck. */
    static final int FLIGHT_CLEARANCE = 1;

    private DaedalusPendulum()
    {
    }

    /**
     * The well a Pendulum keeps.
     *
     * @param minX     the well's lowest x, the first block past the walkways' rail
     * @param minZ     the well's lowest z
     * @param maxX     the well's highest x, inclusive
     * @param maxZ     the well's highest z, inclusive
     * @param topAir   the highest air block under the atrium's ceiling, where its winch hangs
     * @param groundY  the height of the atrium's floor block
     * @param floors   the heights of the floor blocks of the walkways it swings over, lowest first
     * @param ring     how wide the walkways round the well are, rail included
     */
    public record Well(int minX, int minZ, int maxX, int maxZ, int topAir, int groundY, List<Integer> floors, int ring)
    {
        public Well
        {
            floors = List.copyOf(floors);
        }

        public double centreX()
        {
            return (minX + maxX + 1) / 2.0;
        }

        public double centreZ()
        {
            return (minZ + maxZ + 1) / 2.0;
        }

        public double halfX()
        {
            return (maxX - minX + 1) / 2.0;
        }

        public double halfZ()
        {
            return (maxZ - minZ + 1) / 2.0;
        }

        /** Half the well across this axis: 0 along x, 1 along z. */
        public double half(int axis)
        {
            return axis == PendulumSwing.ALONG_X ? halfX() : halfZ();
        }

        public double centre(int axis)
        {
            return axis == PendulumSwing.ALONG_X ? centreX() : centreZ();
        }

        /** Whether a point lies in its atrium, walkways and well, between its floor and its ceiling. */
        public boolean holds(double x, double y, double z)
        {
            return x >= minX - ring && x < maxX + 1 + ring && z >= minZ - ring && z < maxZ + 1 + ring && y >= groundY + 1 && y < topAir + 1;
        }
    }

    /**
     * The walkway it hangs over when written: the one nearest the middle whose cell over the well lies as far from the bridge landings as any mob must, so
     * a player stepping off a bridge never finds it waiting at their level.
     *
     * @return -1 when no walkway does, which keeps a Pendulum out of that atrium
     */
    public static int startFloor(DistrictPlan plan, Well well)
    {
        int middle = well.floors().size() / 2;
        int i = Math.floorDiv((int) Math.floor(well.centreX()) - plan.pos.originX(), DistrictPos.CELL);
        int j = Math.floorDiv((int) Math.floor(well.centreZ()) - plan.pos.originZ(), DistrictPos.CELL);
        for (int step = 0; step < well.floors().size(); step++)
        {
            for (int floor : new int[] { middle - step, middle + step })
            {
                if (floor < 0 || floor >= well.floors().size())
                    continue;
                int k = (well.floors().get(floor) - 1) / DistrictPos.CELL;
                if (DaedalusMobPlan.distanceToLanding(plan, i, k, j) >= DaedalusMobPlan.LANDING_CLEARANCE)
                    return floor;
            }
        }
        return -1;
    }

    /** The atrium a stairwell district's Pendulum keeps, or null if the district is no stairwell or has no atrium it can swing in. */
    public static @Nullable Room atrium(DistrictPlan plan)
    {
        if (DaedalusWardens.of(plan.theme) != DaedalusMob.PENDULUM)
            return null;
        Room best = null;
        long bestScore = Long.MIN_VALUE;
        for (var room : plan.rooms())
        {
            if (room.shape() != RoomShape.ATRIUM)
                continue;
            var well = wellOf(plan, room);
            // A well with no walkway clear of every bridge's landing would set it at a level a player steps off a bridge onto
            if (well == null || startFloor(plan, well) < 0)
                continue;
            boolean wide = Math.min(room.cellsWide(), room.cellsDeep()) >= WIDE_CELLS;
            boolean open = DaedalusFlights.inRoom(plan, room) == null;
            long score = (wide ? 1L << 40 : 0) + (open ? 1L << 30 : 0) + (long) well.floors().size() * (1 << 20)
                         + room.cellsWide() * room.cellsDeep();
            if (score > bestScore)
            {
                bestScore = score;
                best = room;
            }
        }
        return best;
    }

    /** The well of the atrium the district's Pendulum keeps, or null. */
    public static @Nullable Well of(DistrictPlan plan)
    {
        var room = atrium(plan);
        return room == null ? null : wellOf(plan, room);
    }

    /** An atrium's well, with the walkways a Pendulum could swing over, or null if it leaves fewer than {@link #MIN_FLOORS}. */
    static @Nullable Well wellOf(DistrictPlan plan, Room room)
    {
        int ring = DistrictPainter.RING_WIDTH;
        int minX = plan.pos.originX() + room.minI() * DistrictPos.CELL + 1 + ring;
        int minZ = plan.pos.originZ() + room.minJ() * DistrictPos.CELL + 1 + ring;
        int maxX = plan.pos.originX() + (room.maxI() + 1) * DistrictPos.CELL - 2 - ring;
        int maxZ = plan.pos.originZ() + (room.maxJ() + 1) * DistrictPos.CELL - 2 - ring;
        int topAir = RoomFurnisher.topAir(room.maxK());
        var floors = new ArrayList<Integer>();
        for (int k = room.minK() + 1; k <= room.maxK(); k++)
            floors.add(DistrictPos.floorY(k));
        var well = new Well(minX, minZ, maxX, maxZ, topAir, DistrictPos.floorY(room.minK()), floors, ring);

        var flight = DaedalusFlights.inRoom(plan, room);
        if (flight != null)
        {
            // Only the walkways whose swing dips no lower than the headroom over the flight's high deck
            int clear = flight.highY() + 1 + DaedalusFlights.HEADROOM + FLIGHT_CLEARANCE;
            var above = new ArrayList<Integer>();
            for (int floor = 0; floor < floors.size(); floor++)
            {
                if (PendulumSwing.lowestFeet(well, floor) >= clear)
                    above.add(floors.get(floor));
            }
            well = new Well(minX, minZ, maxX, maxZ, topAir, well.groundY(), above, ring);
        }
        return well.floors().size() >= MIN_FLOORS ? well : null;
    }
}
