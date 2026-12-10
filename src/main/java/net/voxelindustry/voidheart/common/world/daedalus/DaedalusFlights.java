package net.voxelindustry.voidheart.common.world.daedalus;

import java.util.ArrayList;
import java.util.List;

/**
 * The swinging flights of a stairwell. In each atrium square and wide enough, the flight up from one of its lowest walkways spans the open well
 * instead of keeping to a wall: a deck out from the walkway, a stair for every block of rise, then a deck onto the walkway above on the far side. It
 * sits on a turntable atop a column from the atrium's floor, and on its clock ({@link FlightCycle}) swings a quarter turn about the well's middle,
 * back and forth between its two ways, each joining a different pair of walkways' sides. The walkway rail is open where it lands. Neither way lands on
 * the side where the wall flight from below reaches its lower walkway, or where the wall flight above leaves its upper one, so a landing never opens
 * onto a stairwell. Pure, so it is unit tested.
 */
public final class DaedalusFlights
{
    /** How many blocks a flight climbs, a stair for each, over its middle. */
    public static final int RISE = DistrictPos.CELL;
    /** How wide a flight is; even, as every well is, so a quarter turn about the well's middle sets it on whole blocks. */
    public static final int WIDTH = 2;
    /** How far over its low deck the turntable stands, right under its middle stairs. */
    public static final int TURNTABLE_UP = RISE / 2 - 1;
    /** Headroom kept over every stair but the top one, which needs a block less. */
    public static final int HEADROOM = 3;
    /** The fewest cells across an atrium must be, so its well is longer than the flight's rise. */
    static final int MIN_CELLS = 3;
    /** The lowest and highest walkway, counted in tiers from the atrium's floor, a flight can swing from: high enough to fall from, low enough for its column. */
    static final int LOWEST = 1;
    static final int HIGHEST = 3;
    private static final long SALT = 0xF1_1647L;

    private DaedalusFlights()
    {
    }

    /**
     * A swinging flight. Places along it count from 0 at its low end, and across it from 0 to {@link #WIDTH} - 1. A way is the compass side its low
     * end lands on, so it climbs toward the opposite one.
     *
     * @param wellX   the lowest x of the well it spans
     * @param wellZ   the lowest z of the well
     * @param size    how many blocks the well is across, either way
     * @param groundY the height of the atrium's floor, which its column stands on
     * @param floorY  the height of its low deck, the walkway it climbs from
     * @param first   one of its two ways; the other is a quarter turn clockwise from it
     * @param initial the way it is laid when generated
     */
    public record Flight(int wellX, int wellZ, int size, int groundY, int floorY, int first, int initial)
    {
        public int second()
        {
            return Compass.clockwise(first);
        }

        public boolean isWay(int way)
        {
            return way == first || way == second();
        }

        /** Its other way, the one it swings onto from this one. */
        public int other(int way)
        {
            return way == first ? second() : first;
        }

        /** Whether swinging from this way onto its other turns it clockwise, seen from above. */
        public boolean turnsClockwise(int from)
        {
            return from == first;
        }

        public int highY()
        {
            return floorY + RISE;
        }

        /** How long each deck is, at either end of its stairs. */
        public int deck()
        {
            return (size - RISE) / 2;
        }

        public int turntableY()
        {
            return floorY + TURNTABLE_UP;
        }

        /** The lowest corner of the turntable, which leads the flight. */
        public int leadX()
        {
            return wellX + size / 2 - 1;
        }

        public int leadZ()
        {
            return wellZ + size / 2 - 1;
        }

        public double centreX()
        {
            return wellX + size / 2.0;
        }

        public double centreZ()
        {
            return wellZ + size / 2.0;
        }

        public boolean isStair(int along)
        {
            return along >= deck() && along < deck() + RISE;
        }

        /** The height of its block this far along: the low deck, then a stair a block higher for each, then the high deck level with the last. */
        public int heightAt(int along)
        {
            if (along < deck())
                return floorY;
            return floorY + Math.min(RISE, along - deck() + 1);
        }

        /** The x of its place this far along and across, laid this way. Past either end lies the gap it opens in the walkway's rail. */
        public int x(int way, int along, int across)
        {
            return wellX + undouble(turned(way, along, across)[0]);
        }

        public int z(int way, int along, int across)
        {
            return wellZ + undouble(turned(way, along, across)[1]);
        }

        /** Its place's doubled offset from the well's middle, laid north first (low end north, climbing south) and then turned clockwise. */
        private int[] turned(int way, int along, int across)
        {
            int du = 2 * across - 1;
            int dv = 2 * along + 1 - size;
            for (int turn = 0; turn < way; turn++)
            {
                int was = du;
                du = -dv;
                dv = was;
            }
            return new int[] { du, dv };
        }

        private int undouble(int doubled)
        {
            return (doubled - 1 + size) / 2;
        }

        /** Whether a column of blocks is one of the four under its turntable, which every way of it crosses. */
        public boolean isHub(int x, int z)
        {
            return x >= leadX() && x <= leadX() + 1 && z >= leadZ() && z <= leadZ() + 1;
        }

        /** Whether a block is the column or the turntable, which stand still while the flight swings. */
        public boolean isPivot(int x, int y, int z)
        {
            return isHub(x, z) && y > groundY && y <= turntableY();
        }

        /** The height of the walkway its low or high end lands on: its rail stands a block over it. */
        public int landingY(boolean high)
        {
            return high ? highY() : floorY;
        }
    }

    public static List<Flight> of(DistrictPlan plan)
    {
        if (plan.theme != DaedalusTheme.STAIRWELL)
            return List.of();
        var flights = new ArrayList<Flight>();
        for (var room : plan.rooms())
        {
            var flight = flightOf(plan, room);
            if (flight != null)
                flights.add(flight);
        }
        return List.copyOf(flights);
    }

    /** The side of an atrium's wall the wall flight from this tier climbs along, as the painter lays it. */
    static int wallFlightSide(Room room, int k)
    {
        return (room.variant() + k) & 3;
    }

    /** The swinging flight of an atrium, or null when it is not square, too narrow or too short. */
    static Flight flightOf(DistrictPlan plan, Room room)
    {
        if (room.shape() != RoomShape.ATRIUM || room.cellsWide() != room.cellsDeep() || room.cellsWide() < MIN_CELLS)
            return null;
        // The walkway it climbs to must have one over it, so the tier above it has a wall flight to keep clear of
        int highest = Math.min(HIGHEST, room.maxK() - room.minK() - 1);
        if (highest < LOWEST)
            return null;
        long bits = DaedalusHash.mix(plan.worldSeed, room.minI() * 31L + room.minJ(), room.minK() * 61L + room.variant(), SALT);
        int k = room.minK() + LOWEST + DaedalusHash.pick(bits, highest - LOWEST + 1);
        // Away from the side the wall flight from below reaches this walkway on; the wall flight above then leaves from the side across from it
        int below = wallFlightSide(room, k - 1);
        int first = (below + 1 + DaedalusHash.pick(DaedalusHash.mix(bits), 2)) & 3;
        int initial = DaedalusHash.pick(DaedalusHash.mix(DaedalusHash.mix(bits)), 2) == 0 ? first : Compass.clockwise(first);

        int ring = DistrictPainter.RING_WIDTH;
        int wellX = plan.pos.originX() + room.minI() * DistrictPos.CELL + 1 + ring;
        int wellZ = plan.pos.originZ() + room.minJ() * DistrictPos.CELL + 1 + ring;
        int size = room.cellsWide() * DistrictPos.CELL - 2 - ring * 2;
        return new Flight(wellX, wellZ, size, DistrictPos.floorY(room.minK()), DistrictPos.floorY(k), first, initial);
    }

    /** The tier of the walkway a flight climbs from. */
    public static int tier(Flight flight)
    {
        return (flight.floorY() - 1) / DistrictPos.CELL;
    }

    /** The flight of this atrium, if it has one. */
    public static Flight inRoom(DistrictPlan plan, Room room)
    {
        for (var flight : plan.flights())
        {
            int i = Math.floorDiv(flight.wellX() - plan.pos.originX(), DistrictPos.CELL);
            int j = Math.floorDiv(flight.wellZ() - plan.pos.originZ(), DistrictPos.CELL);
            int k = tier(flight);
            if (i >= room.minI() && i <= room.maxI() && j >= room.minJ() && j <= room.maxJ() && k >= room.minK() && k <= room.maxK())
                return flight;
        }
        return null;
    }

    /** The flights whose well, with the rail round it, reaches into the chunk whose lowest corner this is. */
    public static List<Flight> inChunk(List<Flight> flights, int minX, int minZ)
    {
        var found = new ArrayList<Flight>();
        for (var flight : flights)
        {
            if (flight.wellX() - 1 < minX + 16 && flight.wellX() + flight.size() >= minX && flight.wellZ() - 1 < minZ + 16 && flight.wellZ() + flight.size() >= minZ)
                found.add(flight);
        }
        return found;
    }

    /**
     * Lays a flight on a canvas this way: its decks and stairs, the gaps it opens in the two walkways' rails with a post either side, and its column and
     * turntable, which the chunk writer sets as the turntable's own blocks.
     */
    static void paint(DaedalusCanvas canvas, Flight flight, int way)
    {
        var climb = DaedalusMaterial.stairs(Compass.opposite(way));
        for (int along = 0; along < flight.size(); along++)
        {
            for (int across = 0; across < WIDTH; across++)
            {
                var material = flight.isStair(along) ? climb : DaedalusMaterial.FLOOR;
                canvas.set(flight.x(way, along, across), flight.heightAt(along), flight.z(way, along, across), material);
            }
        }
        for (int end = 0; end < 2; end++)
        {
            boolean high = end == 1;
            int along = high ? flight.size() : -1;
            int y = flight.landingY(high) + 1;
            for (int across = -1; across <= WIDTH; across++)
            {
                boolean post = across < 0 || across >= WIDTH;
                canvas.set(flight.x(way, along, across), y, flight.z(way, along, across), post ? DaedalusMaterial.RAIL_POST : DaedalusMaterial.AIR);
            }
        }
        canvas.fill(flight.leadX(), flight.groundY() + 1, flight.leadZ(), flight.leadX() + 1, flight.turntableY(), flight.leadZ() + 1, DaedalusMaterial.COLUMN);
    }

    /** Takes a flight laid this way back off a canvas, and mends the walkways' rails where it landed, as the turntable does as it swings away. */
    static void unpaint(DaedalusCanvas canvas, Flight flight, int way)
    {
        for (int along = 0; along < flight.size(); along++)
        {
            for (int across = 0; across < WIDTH; across++)
            {
                int x = flight.x(way, along, across);
                int z = flight.z(way, along, across);
                int y = flight.heightAt(along);
                if (!flight.isPivot(x, y, z))
                    canvas.set(x, y, z, DaedalusMaterial.AIR);
            }
        }
        var rail = Compass.isAlongX(way) ? DaedalusMaterial.RAIL_Z : DaedalusMaterial.RAIL_X;
        for (int end = 0; end < 2; end++)
        {
            boolean high = end == 1;
            int along = high ? flight.size() : -1;
            for (int across = -1; across <= WIDTH; across++)
                canvas.set(flight.x(way, along, across), flight.landingY(high) + 1, flight.z(way, along, across), rail);
        }
    }

    /**
     * Marks the well over a flight's walkway, up to the headroom over its high deck, and its column on canvas, so no mob is set to stand or hover where
     * it swings or drops away.
     */
    static void keepFlightsClear(DistrictPlan plan, DaedalusCanvas canvas)
    {
        for (var flight : plan.flights())
        {
            int x0 = Math.max(flight.wellX(), canvas.minX());
            int z0 = Math.max(flight.wellZ(), canvas.minZ());
            int x1 = Math.min(flight.wellX() + flight.size() - 1, canvas.maxX());
            int z1 = Math.min(flight.wellZ() + flight.size() - 1, canvas.maxZ());
            if (x0 > x1 || z0 > z1)
                continue;
            canvas.keepClear(x0, flight.floorY(), z0, x1, flight.highY() + HEADROOM, z1);
            canvas.keepClear(Math.max(flight.leadX(), x0), flight.groundY() + 1, Math.max(flight.leadZ(), z0), Math.min(flight.leadX() + 1, x1), flight.floorY(),
                    Math.min(flight.leadZ() + 1, z1));
        }
    }
}
