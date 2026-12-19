package net.voxelindustry.voidheart.common.world.underway;

import net.voxelindustry.voidheart.common.world.daedalus.Compass;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;

import java.util.ArrayList;
import java.util.List;

/**
 * The blast gates a station's levers work, from the seed alone: the nearest gate each way along every line through it, and where each gate stands and how
 * it rises once its levers are thrown.
 */
public final class UnderwayGates
{
    /** Far enough along a line to always meet a gate, which every run of {@link UnderwayNetwork}'s gate spacing holds. */
    static final int FARTHEST = 8;
    /** How long the gate takes to rise one row into its lintel. */
    public static final int TICKS_PER_ROW = 30;
    /** Rows from the ballast to the vault's crown, which the gate fills. */
    public static final int ROWS = UnderwayLevels.TRUNK_TOP - UnderwayLevels.BALLAST;

    private UnderwayGates()
    {
    }

    /**
     * The gate in the trunk tunnel leaving a district east, or south when not along x.
     */
    public record Gate(int x, int z, boolean alongX)
    {
        public static Gate of(long packed)
        {
            return new Gate((int) (packed >> 33), (int) (packed << 31 >> 32), (packed & 1) != 0);
        }

        public long pack()
        {
            return (long) x << 33 | (z & 0xFFFFFFFFL) << 1 | (alongX ? 1 : 0);
        }

        public DistrictPos from()
        {
            return new DistrictPos(x, z);
        }

        private UnderwayFrame frame()
        {
            return UnderwayFrame.ofLine(from(), alongX);
        }

        public int minX()
        {
            return Math.min(frame().x(TrunkPainter.GATE_START, TrunkPainter.LOW), frame().x(TrunkPainter.GATE_END, TrunkPainter.HIGH));
        }

        public int maxX()
        {
            return Math.max(frame().x(TrunkPainter.GATE_START, TrunkPainter.LOW), frame().x(TrunkPainter.GATE_END, TrunkPainter.HIGH));
        }

        public int minZ()
        {
            return Math.min(frame().z(TrunkPainter.GATE_START, TrunkPainter.LOW), frame().z(TrunkPainter.GATE_END, TrunkPainter.HIGH));
        }

        public int maxZ()
        {
            return Math.max(frame().z(TrunkPainter.GATE_START, TrunkPainter.LOW), frame().z(TrunkPainter.GATE_END, TrunkPainter.HIGH));
        }

        /** @return the lowest block of the gate */
        public static int minY()
        {
            return UnderwayLevels.BALLAST + 1;
        }

        public static int maxY()
        {
            return UnderwayLevels.TRUNK_TOP;
        }

        public double centreX()
        {
            return (minX() + maxX() + 1) / 2.0;
        }

        public double centreZ()
        {
            return (minZ() + maxZ() + 1) / 2.0;
        }
    }

    /** @return the gates a fort's levers raise: the nearest each way along its line, or both lines through a crossing, none for a post */
    public static List<Gate> ofLevers(long seed, DistrictPos fort)
    {
        var gates = new ArrayList<Gate>();
        if (UnderwayNetwork.isLineRow(seed, fort.z()))
        {
            addNearest(seed, fort, Compass.EAST, gates);
            addNearest(seed, fort, Compass.WEST, gates);
        }
        if (UnderwayNetwork.isLineColumn(seed, fort.x()))
        {
            addNearest(seed, fort, Compass.SOUTH, gates);
            addNearest(seed, fort, Compass.NORTH, gates);
        }
        return gates;
    }

    /** @return whether a block lies in the room whose levers work the line's gates: a station's signal cabin or a crossing's control room */
    public static boolean isLeverRoom(UnderwayFort fort, int x, int y, int z)
    {
        var frame = fort.frame();
        for (var room : fort.rooms())
        {
            if (room.kind() != UnderwayRoomKind.SIGNAL_CABIN && room.kind() != UnderwayRoomKind.CONTROL_ROOM)
                continue;
            int x0 = frame.x(room.a0(), room.c0()), x1 = frame.x(room.a1(), room.c1());
            int z0 = frame.z(room.a0(), room.c0()), z1 = frame.z(room.a1(), room.c1());
            if (x >= Math.min(x0, x1) && x <= Math.max(x0, x1) && z >= Math.min(z0, z1) && z <= Math.max(z0, z1) && y > room.floorY() && y <= room.floorY() + room.height())
                return true;
        }
        return false;
    }

    private static void addNearest(long seed, DistrictPos start, int direction, List<Gate> gates)
    {
        var at = start;
        for (int step = 0; step < FARTHEST; step++)
        {
            var next = new DistrictPos(at.x() + Compass.dx(direction), at.z() + Compass.dz(direction));
            if (UnderwayNetwork.linkFrom(seed, at, direction) == UnderwayLink.GATED)
            {
                // A tunnel belongs to the district at its west or north end
                var west = direction == Compass.EAST || direction == Compass.SOUTH ? at : next;
                gates.add(new Gate(west.x(), west.z(), direction == Compass.EAST || direction == Compass.WEST));
                return;
            }
            at = next;
        }
    }

    /** @return how many rows from the bottom a gate opened at a tick has drawn up into its lintel by another */
    public static int rowsRaised(long openedAt, long now)
    {
        if (now < openedAt)
            return 0;
        return (int) Math.min(ROWS, (now - openedAt) / TICKS_PER_ROW + 1);
    }

    /** @return whether a gate opened at that tick has risen all the way */
    public static boolean isRisen(long openedAt, long now)
    {
        return rowsRaised(openedAt, now) >= ROWS;
    }
}
