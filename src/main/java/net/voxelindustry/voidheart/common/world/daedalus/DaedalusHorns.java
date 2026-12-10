package net.voxelindustry.voidheart.common.world.daedalus;

import java.util.ArrayList;
import java.util.List;

/**
 * The speaking horns set into a warren's walls: about one passage cell in {@link #ODDS}, cell rooms and corridors alike, each in the wall of a side of its
 * passage that has no way through and no window, at head height in the middle of the side, its mouth to the passage. Cells on the district's edge keep
 * their walls bare, as the bridges land and the facade stands there. Which they are only hangs on the plan, so it is worked out the same wherever it is
 * asked. Pure, so it is unit tested.
 */
public final class DaedalusHorns
{
    static final int ODDS = 3;
    private static final long SALT = 0x5EA4_1A60L;
    private static final int LANE_CENTRE = 3;
    /** How high over the floor the horn's mouth is set: at the eyes of whoever passes. */
    static final int HEIGHT = 2;

    /**
     * @param facing the {@link Compass} side its mouth opens to, into the passage
     */
    public record Horn(int x, int y, int z, int facing)
    {
    }

    private DaedalusHorns()
    {
    }

    public static List<Horn> of(DistrictPlan plan)
    {
        if (plan.theme != DaedalusTheme.WARREN)
            return List.of();
        var horns = new ArrayList<Horn>();
        for (int k = 0; k < DistrictPos.TIERS; k++)
        {
            for (int j = 1; j < DistrictPos.CELLS - 1; j++)
            {
                for (int i = 1; i < DistrictPos.CELLS - 1; i++)
                {
                    int width = hubWidth(plan, i, k, j);
                    if (width <= 0)
                        continue;
                    long bits = DaedalusHash.mix(plan.worldSeed, i * 31L + j, k, SALT);
                    if (DaedalusHash.pick(bits, ODDS) != 0)
                        continue;
                    int side = blindSide(plan, i, k, j, bits >>> 16);
                    if (side < 0)
                        continue;
                    int low = DistrictPainter.laneLow(width);
                    int high = DistrictPainter.laneHigh(width);
                    int along = side == Compass.NORTH || side == Compass.WEST ? low - 1 : high + 1;
                    int x = plan.pos.originX() + i * DistrictPos.CELL + (Compass.isAlongX(side) ? along : LANE_CENTRE);
                    int z = plan.pos.originZ() + j * DistrictPos.CELL + (Compass.isAlongX(side) ? LANE_CENTRE : along);
                    horns.add(new Horn(x, DistrictPos.floorY(k) + HEIGHT, z, Compass.opposite(side)));
                }
            }
        }
        return List.copyOf(horns);
    }

    /** How wide the middle of the cell's passage opens, or 0 when it holds no passage: only corridors and cell rooms are drawn as passages. */
    private static int hubWidth(DistrictPlan plan, int i, int k, int j)
    {
        byte kind = plan.kind(i, k, j);
        if (kind == DistrictPlan.CORRIDOR)
            return DistrictPainter.corridorWidth(plan, i, k, j);
        if (kind == DistrictPlan.ROOM && plan.room(i, k, j).shape() == RoomShape.CELL)
            return DistrictPainter.CELL_HUB_WIDTH;
        return 0;
    }

    /** One of the passage's sides with no way through and no window, picked by the bits, or -1 when every side is open. */
    private static int blindSide(DistrictPlan plan, int i, int k, int j, long bits)
    {
        int first = DaedalusHash.pick(bits, Compass.COUNT);
        for (int turn = 0; turn < Compass.COUNT; turn++)
        {
            int side = (first + turn) % Compass.COUNT;
            if (!plan.isOpen(i, k, j, side) && !plan.hasWindow(i, k, j, side))
                return side;
        }
        return -1;
    }

    /** The horns lying in the chunk whose lowest corner this is. */
    public static List<Horn> inChunk(List<Horn> horns, int minX, int minZ)
    {
        var found = new ArrayList<Horn>();
        for (var horn : horns)
        {
            if (horn.x() >= minX && horn.x() < minX + 16 && horn.z() >= minZ && horn.z() < minZ + 16)
                found.add(horn);
        }
        return found;
    }
}
