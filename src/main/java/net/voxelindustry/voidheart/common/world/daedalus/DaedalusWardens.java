package net.voxelindustry.voidheart.common.world.daedalus;

import org.jspecify.annotations.Nullable;

/**
 * Each theme's warden: one keeper of the old city to a district, fighting through its theme's hazard, in the garrison room where that hazard is thickest.
 * It joins that room's garrison, is never an elite and never comes with reinforcements, since no roster names it. Only the Writhing has one yet.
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
            default -> null;
        };
    }

    public static boolean isWarden(DaedalusMob mob)
    {
        return mob == DaedalusMob.INGROWN;
    }

    /**
     * How thick the theme's hazard is in the room, the most suited first. The Writhing's living stone lines every wall, so its warden takes the room with
     * the most wall.
     */
    static int score(DistrictPlan plan, Room room)
    {
        int levels = room.maxK() - room.minK() + 1;
        return 2 * (room.cellsWide() + room.cellsDeep()) * levels;
    }
}
