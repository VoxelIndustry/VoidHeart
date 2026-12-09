package net.voxelindustry.voidheart.common.world.daedalus;

import org.jspecify.annotations.Nullable;

/**
 * Each theme's warden: one keeper of the old city to a district, fighting through its theme's hazard, in the garrison room where that hazard is thickest.
 * It joins that room's garrison, is never an elite and never comes with reinforcements, since no roster names it. Every theme has one. The Stairwell's
 * Pendulum alone keeps no garrison room but an atrium, hung over its well ({@link DaedalusPendulum}), and joins no garrison.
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
            case WARREN -> DaedalusMob.CRIER;
            case CISTERN -> DaedalusMob.DIVER;
            case ARCHIVE -> DaedalusMob.REGISTRAR;
            case STAIRWELL -> DaedalusMob.PENDULUM;
        };
    }

    public static boolean isWarden(DaedalusMob mob)
    {
        return mob == DaedalusMob.INGROWN || mob == DaedalusMob.CONDUCTOR || mob == DaedalusMob.CRIER || mob == DaedalusMob.DIVER
               || mob == DaedalusMob.REGISTRAR || mob == DaedalusMob.PENDULUM;
    }

    /**
     * How thick the warden's hazard is in the room, the most suited first. The Writhing's living stone lines every wall, so the Ingrown takes the room
     * with the most wall. The Conductor drinks from arc colonnades, so it takes the room with the most collar pairs, and the Crier cries through the
     * speaking horns, so it takes the room with the most horns in reach, then the most wall. The Diver walks the pools, so it takes the room nearest the
     * most intakes, since no flooded room is a garrison's.
     * The Registrar files into drawers set in its room's walls, which a hall of rolling stacks lays aisles before, so it takes a hall with a bay, then the
     * most wall.
     */
    static int score(DaedalusMob warden, DistrictPlan plan, Room room)
    {
        int levels = room.maxK() - room.minK() + 1;
        int wall = 2 * (room.cellsWide() + room.cellsDeep()) * levels;
        return hazardIn(warden, plan, room) * HAZARD_WORTH + wall;
    }

    /**
     * How much of the warden's own hazard the room holds, which outweighs its wall: collar pairs for the Conductor, horns in reach for the Crier, intakes
     * near it for the Diver, a bay of rolling stacks for the Registrar.
     */
    public static int hazardIn(DaedalusMob warden, DistrictPlan plan, Room room)
    {
        return switch (warden)
        {
            case CONDUCTOR -> pairsIn(plan, room);
            case CRIER -> hornsNear(plan, room);
            case DIVER -> intakesNear(plan, room);
            case REGISTRAR -> DaedalusStacks.inRoom(plan, room) != null ? 1 : 0;
            default -> 0;
        };
    }

    /** Each piece of a warden's hazard outweighs any room's wall. */
    private static final int HAZARD_WORTH = 10_000;

    /** The speaking horns whose cry reaches the middle of the room's floor. */
    static int hornsNear(DistrictPlan plan, Room room)
    {
        double x = plan.pos.originX() + (room.minI() + room.maxI() + 1) * DistrictPos.CELL / 2.0;
        double z = plan.pos.originZ() + (room.minJ() + room.maxJ() + 1) * DistrictPos.CELL / 2.0;
        double y = DistrictPos.floorY(room.minK()) + 1;
        int count = 0;
        for (var horn : DaedalusHorns.of(plan))
        {
            double dx = horn.x() + 0.5 - x, dy = horn.y() + 0.5 - y, dz = horn.z() + 0.5 - z;
            if (CrierCry.inReach(dx * dx + dy * dy + dz * dz))
                count++;
        }
        return count;
    }

    /** The intakes within {@link DiverDraw#POOL_REACH} of the middle of the room's floor. */
    static int intakesNear(DistrictPlan plan, Room room)
    {
        double x = plan.pos.originX() + (room.minI() + room.maxI() + 1) * DistrictPos.CELL / 2.0;
        double z = plan.pos.originZ() + (room.minJ() + room.maxJ() + 1) * DistrictPos.CELL / 2.0;
        double y = DistrictPos.floorY(room.minK()) + 1;
        int count = 0;
        for (var intake : DaedalusIntakes.of(plan))
        {
            double dx = intake.x() + 0.5 - x, dy = intake.y() + 0.5 - y, dz = intake.z() + 0.5 - z;
            if (dx * dx + dy * dy + dz * dz <= DiverDraw.POOL_REACH * DiverDraw.POOL_REACH)
                count++;
        }
        return count;
    }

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
