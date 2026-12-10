package net.voxelindustry.voidheart.common.world.daedalus;

import java.util.ArrayList;
import java.util.List;

/**
 * The intakes grated into the floors of a district's flooded rooms: about one cell in {@link #ODDS}, and at least one in every flooded room, each in the
 * middle of its cell's pool floor and never under the causeway, so their draw falls in open water. Which they are only hangs on the plan, so it is worked
 * out the same wherever it is asked. Pure, so it is unit tested.
 */
public final class DaedalusIntakes
{
    static final int ODDS = 4;
    private static final long SALT = 0x1A7A_CE00L;
    /** The middle of a cell's lanes, where its chain hangs, its intake lies and nothing else stands. */
    private static final int LANE_CENTRE = 3;

    /**
     * @param y the height of the grate, which takes the place of the pool's floor
     */
    public record Intake(int x, int y, int z)
    {
    }

    private DaedalusIntakes()
    {
    }

    public static List<Intake> of(DistrictPlan plan)
    {
        var intakes = new ArrayList<Intake>();
        for (var room : plan.rooms())
        {
            if (room.shape() != RoomShape.FLOOD)
                continue;
            int before = intakes.size();
            Intake fallback = null;
            for (int j = room.minJ(); j <= room.maxJ(); j++)
            {
                for (int i = room.minI(); i <= room.maxI(); i++)
                {
                    if (underCauseway(room, i, j))
                        continue;
                    var intake = new Intake(plan.pos.originX() + i * DistrictPos.CELL + LANE_CENTRE, DistrictPos.floorY(room.minK()),
                            plan.pos.originZ() + j * DistrictPos.CELL + LANE_CENTRE);
                    long bits = DaedalusHash.mix(plan.worldSeed, i * 31L + j, room.variant(), SALT);
                    if (DaedalusHash.pick(bits, ODDS) == 0)
                        intakes.add(intake);
                    else if (fallback == null || DaedalusHash.pick(bits, ODDS * 2) == 1)
                        fallback = intake;
                }
            }
            if (intakes.size() == before && fallback != null)
                intakes.add(fallback);
        }
        return List.copyOf(intakes);
    }

    /**
     * Whether the cell lies on the causeway's row, which crosses the pool along its longer side through its middle row of cells, as it is painted.
     */
    static boolean underCauseway(Room room, int i, int j)
    {
        boolean alongX = room.cellsWide() >= room.cellsDeep();
        return alongX ? j == room.minJ() + room.cellsDeep() / 2 : i == room.minI() + room.cellsWide() / 2;
    }

    /** The intakes lying in the chunk whose lowest corner this is. */
    public static List<Intake> inChunk(List<Intake> intakes, int minX, int minZ)
    {
        var found = new ArrayList<Intake>();
        for (var intake : intakes)
        {
            if (intake.x() >= minX && intake.x() < minX + 16 && intake.z() >= minZ && intake.z() < minZ + 16)
                found.add(intake);
        }
        return found;
    }
}
