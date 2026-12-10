package net.voxelindustry.voidheart.common.world.daedalus;

import java.util.ArrayList;
import java.util.List;

/**
 * The rolling stacks of an archive: in each single-tier hall of shelves wide enough, one run of its rows between two crosswalks is a bay of
 * double-faced carriages on floor rails, packed tight but for one aisle. On its clock ({@link StackCycle}) the carriages between the open aisle and
 * another roll across, a block at a time, closing the one and opening the other. The carriages at either edge of a bay never move. Where the bays
 * are only hangs on the plan, so it is worked out the same wherever it is asked. Pure, so it is unit tested.
 */
public final class DaedalusStacks
{
    /** How thick a carriage is across its rails: two shelves back to back. */
    public static final int THICK = 2;
    /** How wide the open aisle is, and so how far a carriage rolls in one shift. */
    public static final int AISLE = 3;
    /** How tall a carriage stands: shelves, then a cap that clears the room's chandeliers. */
    public static final int HEIGHT = 5;
    /** Rails run under the bay every this many blocks along it, the first under its lead. */
    public static final int RAIL_SPACING = 3;
    /** How far beyond a bay's ends the floor is kept clear, for what is pushed out of a closing aisle to land on. */
    public static final int END_CLEAR = 2;
    /** The fewest blocks a run of shelves must be to roll. */
    static final int MIN_LENGTH = 8;
    /** How far into a hall's shelving zone its first row stands, from the hall's edge cell's own edge. */
    static final int FIRST_ROW = 5;
    /** The halls' rows stop this far short of their ends, as the painter does. */
    static final int END_LANE = 3;
    /** The rows break every three cells, where a crosswalk runs, as the painter does. */
    static final int CROSSWALK_PERIOD = DistrictPos.CELL * 3;
    private static final long SALT = 0x57AC_C5L;

    /**
     * A bay of rolling stacks.
     *
     * @param x         the lowest x of the bay
     * @param y         the height of its carriages' lowest blocks, one over its floor
     * @param z         the lowest z of the bay
     * @param alongX    whether its carriages run along x, so they roll along z
     * @param length    how long its carriages are
     * @param carriages how many carriages it holds
     * @param aisle     the aisle open when it is generated: between carriages {@code aisle - 1} and {@code aisle}
     */
    public record Bay(int x, int y, int z, boolean alongX, int length, int carriages, int aisle)
    {
        /** How wide it is across its rails. */
        public int width()
        {
            return carriages * THICK + AISLE;
        }

        /** Where the floor block holding its clock lies: under its lowest corner, on its first rail. */
        public int leadX()
        {
            return x;
        }

        public int leadY()
        {
            return y - 1;
        }

        public int leadZ()
        {
            return z;
        }

        public int worldX(int across, int along)
        {
            return alongX ? x + along : x + across;
        }

        public int worldZ(int across, int along)
        {
            return alongX ? z + across : z + along;
        }

        /** How far across the bay a position lies. */
        public int acrossOf(int worldX, int worldZ)
        {
            return alongX ? worldZ - z : worldX - x;
        }

        /** How far along the bay a position lies. */
        public int alongOf(int worldX, int worldZ)
        {
            return alongX ? worldX - x : worldZ - z;
        }

        /** Whether a block lies inside the bay, carriages and aisle. */
        public boolean contains(int worldX, int worldY, int worldZ)
        {
            int across = acrossOf(worldX, worldZ);
            int along = alongOf(worldX, worldZ);
            return worldY >= y && worldY < y + HEIGHT && across >= 0 && across < width() && along >= 0 && along < length;
        }

        /** Whether a floor block under the bay carries a rail. */
        public boolean isRail(int along)
        {
            return along >= 0 && along < length && along % RAIL_SPACING == 0;
        }

        /** Whether this aisle may be open: one between two carriages, never at an edge. */
        public boolean isAisle(int aisle)
        {
            return aisle >= 1 && aisle < carriages;
        }

        /** The lowest offset across of an aisle. */
        public static int aisleAcross(int aisle)
        {
            return aisle * THICK;
        }

        /** The lowest offset across of a carriage, while this aisle is open. */
        public static int carriageAcross(int carriage, int aisle)
        {
            return carriage < aisle ? carriage * THICK : carriage * THICK + AISLE;
        }

        /** Which carriage stands at this offset across while this aisle is open, or -1 in the aisle. */
        public int carriageAt(int across, int aisle)
        {
            int open = aisleAcross(aisle);
            if (across < 0 || across >= width() || across >= open && across < open + AISLE)
                return -1;
            return across < open ? across / THICK : (across - AISLE) / THICK;
        }
    }

    /**
     * One block's roll of the carriages between two aisles, after some of the roll is done.
     *
     * @param low   the lowest offset across of the carriages rolling
     * @param high  the highest offset across of the carriages rolling
     * @param step  which way across they roll, -1 or 1
     * @param gapLow  the lowest offset across of what is left of the closing aisle before this step
     * @param gapHigh the highest offset across of what is left of the closing aisle before this step
     */
    public record Roll(int low, int high, int step, int gapLow, int gapHigh)
    {
        /** How wide the closing aisle is once this step is done. */
        public int gapAfter()
        {
            return gapHigh - gapLow;
        }

        /** The offset across of the slab of the closing aisle the carriages roll into. */
        public int leading()
        {
            return step < 0 ? low - 1 : high + 1;
        }
    }

    /**
     * The step of a roll from one open aisle to another once some of it is done.
     *
     * @param done how many blocks the carriages have already rolled, from 0 to {@link #AISLE} - 1
     */
    public static Roll roll(int from, int to, int done)
    {
        if (from == to || done < 0 || done >= AISLE)
            throw new IllegalArgumentException("No roll from aisle " + from + " to " + to + " after " + done);
        int closing = Bay.aisleAcross(from);
        if (to > from)
        {
            // Carriages from..to-1 stand past the open aisle and roll back across it
            int low = Bay.carriageAcross(from, from) - done;
            int high = Bay.carriageAcross(to - 1, from) + THICK - 1 - done;
            return new Roll(low, high, -1, closing, closing + AISLE - 1 - done);
        }
        // Carriages to..from-1 stand before the open aisle and roll forward across it
        int low = Bay.carriageAcross(to, from) + done;
        int high = Bay.carriageAcross(from - 1, from) + THICK - 1 + done;
        return new Roll(low, high, 1, closing + done, closing + AISLE - 1);
    }

    private DaedalusStacks()
    {
    }

    /** Whether a body this wide no longer fits what is left of the closing aisle once this block of the roll is done. */
    public static boolean crushes(Roll roll, double width)
    {
        return width >= roll.gapAfter() - 0.02;
    }

    /** Where a body crushed at this x and z lands, as {x, z}: in the middle of the closing aisle, past whichever of the bay's ends is nearer. */
    public static double[] pushedOut(Bay bay, Roll roll, double x, double z)
    {
        double along = bay.alongX() ? x - bay.x() : z - bay.z();
        double out = along < bay.length() / 2.0 ? -END_CLEAR + 0.5 : bay.length() + END_CLEAR - 0.5;
        double across = (roll.gapLow() + roll.gapHigh() + 1) / 2.0;
        return bay.alongX() ? new double[] { bay.x() + out, bay.z() + across } : new double[] { bay.x() + across, bay.z() + out };
    }

    /** Whether a row of shelves breaks here for a crosswalk, which is where a bay's run ends. */
    public static boolean isCrosswalk(int along)
    {
        int relative = Math.floorMod(along, CROSSWALK_PERIOD);
        return relative >= 2 && relative <= 4;
    }

    public static List<Bay> of(DistrictPlan plan)
    {
        if (plan.theme != DaedalusTheme.ARCHIVE)
            return List.of();
        var bays = new ArrayList<Bay>();
        for (var room : plan.rooms())
        {
            var bay = bayOf(plan, room);
            if (bay != null)
                bays.add(bay);
        }
        return List.copyOf(bays);
    }

    /** The bay of a hall of shelves, or null when it is too narrow, too short or more than a tier tall. */
    static Bay bayOf(DistrictPlan plan, Room room)
    {
        if (room.shape() != RoomShape.STACKS || room.minK() != room.maxK())
            return null;
        boolean alongX = (room.variant() & 1) != 0;
        int crossCells = alongX ? room.cellsDeep() : room.cellsWide();
        if (crossCells < 3)
            return null;
        int width = (crossCells - 2) * DistrictPos.CELL + FIRST_ROW;
        int carriages = (width - AISLE) / THICK;

        int originAlong = alongX ? plan.pos.originX() + room.minI() * DistrictPos.CELL : plan.pos.originZ() + room.minJ() * DistrictPos.CELL;
        int cellsAlong = alongX ? room.cellsWide() : room.cellsDeep();
        int alongStart = originAlong + 1 + END_LANE;
        int alongEnd = originAlong + cellsAlong * DistrictPos.CELL - 2 - END_LANE;
        var runs = new ArrayList<int[]>();
        int runStart = Integer.MIN_VALUE;
        for (int along = alongStart; along <= alongEnd + 1; along++)
        {
            boolean shelf = along <= alongEnd && !isCrosswalk(along);
            if (shelf && runStart == Integer.MIN_VALUE)
                runStart = along;
            else if (!shelf && runStart != Integer.MIN_VALUE)
            {
                if (along - runStart >= MIN_LENGTH)
                    runs.add(new int[] { runStart, along - runStart });
                runStart = Integer.MIN_VALUE;
            }
        }
        if (runs.isEmpty())
            return null;

        long bits = DaedalusHash.mix(plan.worldSeed, room.minI() * 31L + room.minJ(), room.minK() * 61L + room.variant(), SALT);
        var run = runs.get(DaedalusHash.pick(bits, runs.size()));
        int aisle = 1 + DaedalusHash.pick(DaedalusHash.mix(bits), carriages - 1);
        int originAcross = (alongX ? plan.pos.originZ() + room.minJ() * DistrictPos.CELL : plan.pos.originX() + room.minI() * DistrictPos.CELL) + FIRST_ROW;
        int y = DistrictPos.floorY(room.minK()) + 1;
        return alongX
               ? new Bay(run[0], y, originAcross, true, run[1], carriages, aisle)
               : new Bay(originAcross, y, run[0], false, run[1], carriages, aisle);
    }

    /** The bays with a block, or the floor under one, in the chunk whose lowest corner this is. */
    public static List<Bay> inChunk(List<Bay> bays, int minX, int minZ)
    {
        var found = new ArrayList<Bay>();
        for (var bay : bays)
        {
            int maxX = bay.worldX(bay.width() - 1, bay.length() - 1);
            int maxZ = bay.worldZ(bay.width() - 1, bay.length() - 1);
            if (bay.x() < minX + 16 && maxX >= minX && bay.z() < minZ + 16 && maxZ >= minZ)
                found.add(bay);
        }
        return found;
    }

    /** The bay of this hall, if it has one. */
    public static Bay inRoom(DistrictPlan plan, Room room)
    {
        for (var bay : plan.stacks())
        {
            int i = Math.floorDiv(bay.x() - plan.pos.originX(), DistrictPos.CELL);
            int j = Math.floorDiv(bay.z() - plan.pos.originZ(), DistrictPos.CELL);
            int k = Math.floorDiv(bay.y() - 2, DistrictPos.CELL);
            if (i >= room.minI() && i <= room.maxI() && j >= room.minJ() && j <= room.maxJ() && k == room.minK())
                return bay;
        }
        return null;
    }

    /**
     * The floor a bay rolls over and the floor kept clear past its ends, as {min x, min z, max x, max z}: nothing is to stand there but the
     * carriages.
     */
    public static int[] zone(Bay bay)
    {
        int x0 = bay.worldX(0, -END_CLEAR), z0 = bay.worldZ(0, -END_CLEAR);
        int x1 = bay.worldX(bay.width() - 1, bay.length() - 1 + END_CLEAR), z1 = bay.worldZ(bay.width() - 1, bay.length() - 1 + END_CLEAR);
        return new int[] { Math.min(x0, x1), Math.min(z0, z1), Math.max(x0, x1), Math.max(z0, z1) };
    }

    /** Marks each bay and the floor past its ends on the canvas, so no mob is set to stand where a carriage rolls or a crushed body lands. */
    static void keepBaysClear(DistrictPlan plan, DaedalusCanvas canvas)
    {
        for (var bay : plan.stacks())
        {
            int[] zone = zone(bay);
            canvas.keepClear(zone[0], bay.y(), zone[1], zone[2], bay.y() + HEIGHT - 1, zone[3]);
        }
    }
}
