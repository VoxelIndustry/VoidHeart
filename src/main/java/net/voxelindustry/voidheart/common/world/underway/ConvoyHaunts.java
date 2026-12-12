package net.voxelindustry.voidheart.common.world.underway;

import net.voxelindustry.voidheart.common.world.atelier.AtelierSite;
import net.voxelindustry.voidheart.common.world.atelier.Ateliers;
import net.voxelindustry.voidheart.common.world.daedalus.Compass;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.common.world.underway.UnderwayLevels.BALLAST;
import static net.voxelindustry.voidheart.common.world.underway.UnderwayLevels.PLATFORM_FLOOR;
import static net.voxelindustry.voidheart.common.world.underway.UnderwayLevels.TRUNK_TOP;

/**
 * Where the Armored Convoy haunts, from the seed alone: every trunk vault between the halls of two forts, cut in two by a blast gate or a cave-in,
 * and every hub's gallery to its atelier. The halls, the forts and the cave-ins' service galleries are no part of any haunt.
 */
public final class ConvoyHaunts
{
    private static final int TRUNK_FEET = BALLAST + 1;
    private static final int TRUNK_HEIGHT = TRUNK_TOP - BALLAST;
    private static final double TRUNK_MIDDLE = (TrunkPainter.LOW + TrunkPainter.HIGH + 1) / 2D;
    private static final double TRUNK_HALF = (TrunkPainter.HIGH - TrunkPainter.LOW + 1) / 2D;
    private static final int GALLERY_FEET = PLATFORM_FLOOR + 1;

    private ConvoyHaunts()
    {
    }

    /** @return the haunt a block lies in, or null when it lies in none */
    public static ConvoyHaunt at(long seed, int x, int y, int z)
    {
        var trunk = trunkAt(seed, x, y, z);
        return trunk != null ? trunk : galleryAt(seed, x, y, z);
    }

    /** @return the haunt that a hub's gallery to its atelier is, or null when the hub has no atelier built */
    public static ConvoyHaunt gallery(long seed, DistrictPos hub)
    {
        var site = Ateliers.ofHub(seed, hub);
        return site == null ? null : gallery(site);
    }

    static ConvoyHaunt gallery(AtelierSite site)
    {
        var points = new ArrayList<double[]>();
        var legs = AtelierGallery.legs(site);
        points.add(new double[] { legs.getFirst().x0() + 0.5, legs.getFirst().z0() + 0.5 });
        for (var leg : legs)
            points.add(new double[] { leg.x1() + 0.5, leg.z1() + 0.5 });
        String id = "gallery_" + site.hub().x() + "_" + site.hub().z();
        return ConvoyHaunt.through(id, points, AtelierGallery.WIDTH / 2D, GALLERY_FEET, AtelierGallery.HEIGHT);
    }

    /**
     * @return the haunts of the trunk between a district on a line and its neighbour east (along x) or south: one from hall to hall, or two when a gate
     * or a cave-in stands between, or none off a line
     */
    public static List<ConvoyHaunt> trunkAfter(long seed, DistrictPos pos, boolean alongX)
    {
        boolean onLine = alongX ? UnderwayNetwork.isLineRow(seed, pos.z()) : UnderwayNetwork.isLineColumn(seed, pos.x());
        if (!onLine)
            return List.of();
        var next = new DistrictPos(pos.x() + (alongX ? 1 : 0), pos.z() + (alongX ? 0 : 1));
        int base = alongX ? pos.originX() : pos.originZ();
        int line = alongX ? pos.z() : pos.x();
        int start = base + hallEnd(seed, pos) + 1;
        int end = base + DistrictPos.PITCH + hallStart(seed, next) - 1;

        var link = UnderwayNetwork.linkFrom(seed, pos, alongX ? Compass.EAST : Compass.SOUTH);
        if (link == UnderwayLink.GATED)
            return List.of(trunk(alongX, line, start, base + TrunkPainter.GATE_START - 1), trunk(alongX, line, base + TrunkPainter.GATE_END + 1, end));
        if (link == UnderwayLink.COLLAPSED)
            return List.of(trunk(alongX, line, start, base + TrunkPainter.RUBBLE_START - 1), trunk(alongX, line, base + TrunkPainter.RUBBLE_END + 1, end));
        return List.of(trunk(alongX, line, start, end));
    }

    private static ConvoyHaunt trunkAt(long seed, int x, int y, int z)
    {
        if (y < TRUNK_FEET || y >= TRUNK_FEET + TRUNK_HEIGHT)
            return null;
        var district = DistrictPos.at(x, z);
        int localX = Math.floorMod(x, DistrictPos.PITCH);
        int localZ = Math.floorMod(z, DistrictPos.PITCH);
        if (inTrunk(localZ) && UnderwayNetwork.isLineRow(seed, district.z()))
            return along(seed, district, true, localX, x, y, z);
        if (inTrunk(localX) && UnderwayNetwork.isLineColumn(seed, district.x()))
            return along(seed, district, false, localZ, x, y, z);
        return null;
    }

    private static ConvoyHaunt along(long seed, DistrictPos district, boolean alongX, int local, int x, int y, int z)
    {
        // A place before the district's hall belongs to the stretch from the district behind
        var from = local < hallStart(seed, district) ? new DistrictPos(district.x() - (alongX ? 1 : 0), district.z() - (alongX ? 0 : 1)) : district;
        for (var haunt : trunkAfter(seed, from, alongX))
        {
            if (haunt.contains(x, y, z))
                return haunt;
        }
        return null;
    }

    private static ConvoyHaunt galleryAt(long seed, int x, int y, int z)
    {
        if (y < GALLERY_FEET || y >= GALLERY_FEET + AtelierGallery.HEIGHT)
            return null;
        var district = DistrictPos.at(x, z);
        // A gallery runs from its hub through the chasm into a district diagonal to it, so a hub is never more than one district away
        for (int dz = -1; dz <= 1; dz++)
        {
            for (int dx = -1; dx <= 1; dx++)
            {
                var haunt = gallery(seed, new DistrictPos(district.x() + dx, district.z() + dz));
                if (haunt != null && haunt.contains(x, y, z))
                    return haunt;
            }
        }
        return null;
    }

    private static ConvoyHaunt trunk(boolean alongX, int line, int start, int end)
    {
        double across = line * DistrictPos.PITCH + TRUNK_MIDDLE;
        var points = List.of(alongX ? new double[] { start, across } : new double[] { across, start },
                             alongX ? new double[] { end + 1, across } : new double[] { across, end + 1 });
        String id = "trunk_" + (alongX ? "x_" : "z_") + line + "_" + start;
        return ConvoyHaunt.through(id, points, TRUNK_HALF, TRUNK_FEET, TRUNK_HEIGHT);
    }

    private static boolean inTrunk(int local)
    {
        return local >= TrunkPainter.LOW && local <= TrunkPainter.HIGH;
    }

    /** @return where along its line a district's hall begins: a hub's atrium or a station's platforms, the same both ways since forts mirror about the middle */
    static int hallStart(long seed, DistrictPos pos)
    {
        return UnderwayNetwork.nodeAt(seed, pos) == UnderwayNode.HUB ? HubPlanner.ATRIUM_START : StationPlanner.HALL_START;
    }

    static int hallEnd(long seed, DistrictPos pos)
    {
        return UnderwayNetwork.nodeAt(seed, pos) == UnderwayNode.HUB ? HubPlanner.ATRIUM_END : StationPlanner.HALL_END;
    }
}
