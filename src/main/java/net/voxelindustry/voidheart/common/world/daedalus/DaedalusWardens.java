package net.voxelindustry.voidheart.common.world.daedalus;

import org.jspecify.annotations.Nullable;

/**
 * Each theme's warden: one keeper of the old city to a district, fighting through its theme's hazard, in the garrison room where that hazard is thickest.
 * It joins that room's garrison, is never an elite and never comes with reinforcements, since no roster names it. The Writhing and the Gallery have one yet.
 */
public final class DaedalusWardens
{
    private DaedalusWardens()
    {
    }

    /** The warden a district of the theme holds, if it has one. */
    public static @Nullable DaedalusMob of(DaedalusTheme theme)
    {
        return switch (theme)
        {
            case WRITHING -> DaedalusMob.INGROWN;
            case GALLERY -> DaedalusMob.CONDUCTOR;
            default -> null;
        };
    }

    public static boolean isWarden(DaedalusMob mob)
    {
        return mob == DaedalusMob.INGROWN || mob == DaedalusMob.CONDUCTOR;
    }

    /**
     * How thick the warden's hazard is in the room, the most suited first. The Writhing's living stone lines every wall, so the Ingrown takes the room
     * with the most wall. The Conductor drinks from arc colonnades, so it takes the room with the most collar pairs, then the most wall.
     */
    static int score(DaedalusMob warden, DistrictPlan plan, Room room)
    {
        int levels = room.maxK() - room.minK() + 1;
        int wall = 2 * (room.cellsWide() + room.cellsDeep()) * levels;
        if (warden != DaedalusMob.CONDUCTOR)
            return wall;
        return pairsIn(plan, room) * PAIR_WORTH + wall;
    }

    /** Each collar pair outweighs any room's wall. */
    private static final int PAIR_WORTH = 10_000;

    /** The arc pairs whose columns stand in the room. */
    static int pairsIn(DistrictPlan plan, Room room)
    {
        int minX = plan.pos.originX() + room.minI() * DistrictPos.CELL;
        int minZ = plan.pos.originZ() + room.minJ() * DistrictPos.CELL;
        int maxX = plan.pos.originX() + (room.maxI() + 1) * DistrictPos.CELL;
        int maxZ = plan.pos.originZ() + (room.maxJ() + 1) * DistrictPos.CELL;
        int y = DistrictPos.floorY(room.minK()) + DaedalusArcs.COLLAR_HEIGHT;
        int count = 0;
        for (var pair : plan.arcs())
        {
            if (pair.y() == y && pair.x() >= minX && pair.x() < maxX && pair.z() >= minZ && pair.z() < maxZ)
                count++;
        }
        return count;
    }
}
