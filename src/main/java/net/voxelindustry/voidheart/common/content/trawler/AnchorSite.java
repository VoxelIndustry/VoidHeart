package net.voxelindustry.voidheart.common.content.trawler;

import net.voxelindustry.voidheart.common.world.dungeon.DungeonGrid;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonPlan;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonRoom;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonRoomGraph;
import net.voxelindustry.voidheart.common.world.dungeon.RoomWalk;
import net.voxelindustry.voidheart.common.world.dungeon.rooms.RoomCanvas;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Where in a bubble a Trawl Anchor must be set: the largest room deep enough into the dungeon, on a clear patch of plain floor
 * near its middle that a mob can walk to from the room's doors. Pure: it reads the plan alone, so every server and every test finds the same spot.
 */
public final class AnchorSite
{
    /** How far into the dungeon the site must lie, as a share of the walk to its farthest room. */
    public static final double MIN_WALK_SHARE = 0.6;
    /** The clear floor the anchor and its ribs need, as a reach each way from the middle block. */
    public static final int REACH = 1;
    /** Open air over the clear floor, for the ribs and those fighting at them. */
    public static final int HEADROOM = 3;
    /** How far from the clear floor a hazard must lie. */
    private static final int HAZARD_MARGIN = 2;
    /** Blocks between the spots a room is searched at for waves, and how many it keeps of them. */
    private static final int WAVE_SPOT_STEP      = 2;
    static final int         WAVE_SPOTS_PER_ROOM = 6;
    /** How near the anchor waves may come in a bubble with no room for them farther off. */
    private static final int NEAR_CLEARANCE      = 4;

    /**
     * The block the anchor stands in, local to the dungeon's corner.
     *
     * @param clear whether the floor around it is clear, which only a dungeon with no clear floor anywhere gives up
     */
    public record Site(int x, int y, int z, DungeonRoom room, boolean clear)
    {
    }

    private static final Map<DungeonPlan, Site> SITES = Collections.synchronizedMap(new WeakHashMap<>());

    private AnchorSite()
    {
    }

    public static Site of(DungeonPlan plan)
    {
        var known = SITES.get(plan);
        if (known != null)
            return known;
        var site = find(plan);
        SITES.put(plan, site);
        return site;
    }

    static Site find(DungeonPlan plan)
    {
        var graph = DungeonRoomGraph.of(plan);
        var entry = plan.entryRoom();
        var walks = graph.walksFrom(entry);
        var rooms = graph.rooms();

        double farthest = 0;
        for (int room = 0; room < rooms.size(); room++)
        {
            if (rooms.get(room) != entry && Double.isFinite(walks[room]))
                farthest = Math.max(farthest, walks[room]);
        }

        var hazards = plan.hazardPoints();
        var deep = new ArrayList<DungeonRoom>();
        var byWalk = new ArrayList<DungeonRoom>();
        for (int room = 0; room < rooms.size(); room++)
        {
            var candidate = rooms.get(room);
            if (candidate == entry || !Double.isFinite(walks[room]) || isGated(plan, candidate))
                continue;
            byWalk.add(candidate);
            if (walks[room] >= farthest * MIN_WALK_SHARE)
                deep.add(candidate);
        }
        deep.sort(Comparator.comparingInt((DungeonRoom room) -> room.width() * room.depth()).reversed());
        byWalk.sort(Comparator.comparingDouble((DungeonRoom room) -> walks[rooms.indexOf(room)]).reversed());

        for (var room : deep)
        {
            var site = clearSpotIn(plan.grid(), room, hazards);
            if (site != null)
                return site;
        }
        for (var room : byWalk)
        {
            var site = clearSpotIn(plan.grid(), room, hazards);
            if (site != null)
                return site;
        }

        // No room holds a clear floor: as near the farthest room's middle as can be walked to
        var last = byWalk.isEmpty() ? entry : byWalk.getFirst();
        return standingIn(plan.grid(), last);
    }

    private static boolean isGated(DungeonPlan plan, DungeonRoom room)
    {
        for (var gated : plan.gatedRooms())
        {
            if (gated.minX() < room.maxX() && gated.maxX() > room.minX() && gated.minZ() < room.maxZ() && gated.maxZ() > room.minZ()
                && gated.minY() < room.maxY() && gated.maxY() > room.minY())
                return true;
        }
        return false;
    }

    private static Site clearSpotIn(DungeonGrid grid, DungeonRoom room, List<int[]> hazards)
    {
        var near = hazards.stream()
                .filter(point -> point[0] >= room.minX() - HAZARD_MARGIN - REACH && point[0] < room.maxX() + HAZARD_MARGIN + REACH
                                 && point[2] >= room.minZ() - HAZARD_MARGIN - REACH && point[2] < room.maxZ() + HAZARD_MARGIN + REACH)
                .toList();

        int middleX = (room.minX() + room.maxX()) / 2;
        int middleZ = (room.minZ() + room.maxZ()) / 2;
        var columns = new ArrayList<int[]>();
        for (int x = room.minX() + REACH; x < room.maxX() - REACH; x++)
        {
            for (int z = room.minZ() + REACH; z < room.maxZ() - REACH; z++)
                columns.add(new int[] { x, z });
        }
        columns.sort(Comparator.comparingInt(column -> square(column[0] - middleX) + square(column[1] - middleZ)));

        int lowest = Math.max(1, room.minY() - RoomCanvas.BELOW);
        for (var column : columns)
        {
            for (int y = lowest; y + HEADROOM <= room.maxY(); y++)
            {
                if (isClear(grid, column[0], y, column[1]) && isFarFromHazards(near, column[0], y, column[1])
                    && RoomWalk.reaches(grid, room, column[0], y, column[1]))
                    return new Site(column[0], y, column[1], room, true);
            }
        }
        return null;
    }

    private static int square(int value)
    {
        return value * value;
    }

    private static boolean isClear(DungeonGrid grid, int x, int y, int z)
    {
        // The middle first, which rules out most spots at once
        if (!isFooting(grid, x, y, z))
            return false;
        for (int dx = -REACH; dx <= REACH; dx++)
        {
            for (int dz = -REACH; dz <= REACH; dz++)
            {
                if (!isFooting(grid, x + dx, y, z + dz))
                    return false;
            }
        }
        return true;
    }

    /**
     * Plain floor, solid under it too so it is no bridge, with open air over it.
     */
    private static boolean isFooting(DungeonGrid grid, int x, int y, int z)
    {
        if (!grid.isInside(x, y - 2, z) || !grid.isInside(x, y + HEADROOM - 1, z))
            return false;
        if (!isPlainFloor(grid.material(x, y - 1, z)) || grid.material(x, y - 2, z).isPassable())
            return false;
        if (!isOpenOrLow(grid.material(x, y, z)))
            return false;
        for (int up = 1; up < HEADROOM; up++)
        {
            if (!grid.material(x, y + up, z).isOpen())
                return false;
        }
        return true;
    }

    /**
     * Air, or a carpet or litter the anchor can stand on as well as on the floor under it.
     */
    private static boolean isOpenOrLow(DungeonMaterial material)
    {
        return material.isOpen() || material == DungeonMaterial.RUNNER || material == DungeonMaterial.LITTER || material == DungeonMaterial.PLANT;
    }

    private static boolean isPlainFloor(DungeonMaterial material)
    {
        return material.isCube() && !material.isOpen() && !material.isPassable()
               && material != DungeonMaterial.TEMPLATE && material != DungeonMaterial.NEST && material != DungeonMaterial.POCKET_WALL
               && material != DungeonMaterial.PHASING_TILE && material != DungeonMaterial.BREATHING_VEIN
               && material != DungeonMaterial.PRESS_DIE && material != DungeonMaterial.CONVEYOR
               && material != DungeonMaterial.VENT_CHIMNEY && material != DungeonMaterial.FIREDAMP_SEEP;
    }

    private static boolean isFarFromHazards(List<int[]> hazards, int x, int y, int z)
    {
        int reach = REACH + HAZARD_MARGIN;
        for (var point : hazards)
        {
            if (Math.abs(point[0] - x) <= reach && Math.abs(point[2] - z) <= reach && point[1] >= y - 3)
                return false;
        }
        return true;
    }

    /**
     * Where an anchor's waves may take shape: open floor in the rooms a short walk from its own, and in its own room well away from it, never in
     * the entry where players come in. Spots are spread out, a few to a room, nearest rooms first.
     *
     * @return standing blocks, local to the dungeon's corner
     */
    public static List<int[]> waveSpots(DungeonPlan plan, Site site)
    {
        var spots = waveSpots(plan, site, TrawlBalance.WAVE_CLEARANCE, false);
        // A bubble too small for that has its waves come nearer, from wherever there is floor
        return spots.isEmpty() ? waveSpots(plan, site, NEAR_CLEARANCE, true) : spots;
    }

    private static List<int[]> waveSpots(DungeonPlan plan, Site site, int clearance, boolean withEntry)
    {
        var graph = DungeonRoomGraph.of(plan);
        var rooms = graph.rooms();
        var walks = graph.walksFrom(site.room());
        var grid = plan.grid();
        var hazards = plan.hazardPoints();

        var order = new ArrayList<Integer>();
        for (int room = 0; room < rooms.size(); room++)
        {
            if ((withEntry || rooms.get(room) != plan.entryRoom()) && walks[room] <= TrawlBalance.WAVE_WALK)
                order.add(room);
        }
        order.sort(Comparator.comparingDouble(room -> walks[room]));

        var spots = new ArrayList<int[]>();
        for (int index : order)
        {
            var room = rooms.get(index);
            var inRoom = new ArrayList<int[]>();
            for (int x = room.minX() + 1; x < room.maxX() - 1; x += WAVE_SPOT_STEP)
            {
                for (int z = room.minZ() + 1; z < room.maxZ() - 1; z += WAVE_SPOT_STEP)
                {
                    if (room == site.room() && square(x - site.x()) + square(z - site.z()) < square(clearance))
                        continue;
                    for (int y = Math.max(2, room.minY() - RoomCanvas.BELOW); y + 2 <= room.maxY(); y++)
                    {
                        if (isPlainFloor(grid.material(x, y - 1, z)) && grid.material(x, y, z).isOpen() && grid.material(x, y + 1, z).isOpen()
                            && isFarFromHazards(hazards, x, y, z) && RoomWalk.reaches(grid, room, x, y, z))
                        {
                            inRoom.add(new int[] { x, y, z });
                            break;
                        }
                    }
                }
            }
            // A few to a room, spread over it
            spots.addAll(spread(inRoom, WAVE_SPOTS_PER_ROOM));
        }
        // And down the corridors leading in, where the rooms near are too few or too small
        for (var corridor : graph.corridorsWithin(site.room(), TrawlBalance.WAVE_WALK))
        {
            int x = corridor[0];
            int y = corridor[1];
            int z = corridor[2];
            if (square(x - site.x()) + square(z - site.z()) >= square(clearance) && !grid.material(x, y - 1, z).isPassable()
                && grid.material(x, y, z).isOpen() && grid.material(x, y + 1, z).isOpen() && isFarFromHazards(hazards, x, y, z))
                spots.add(corridor);
        }
        return spots;
    }

    static <T> List<T> spread(List<T> all, int most)
    {
        int keep = Math.min(all.size(), most);
        var kept = new ArrayList<T>(keep);
        for (int index = 0; index < keep; index++)
            kept.add(all.get(index * all.size() / keep));
        return kept;
    }

    /**
     * For a dungeon without a clear floor: the block a mob can walk to nearest the room's middle, with headroom over it if any has, or failing
     * that the first block over floor at its middle.
     */
    private static Site standingIn(DungeonGrid grid, DungeonRoom room)
    {
        int middleX = (room.minX() + room.maxX()) / 2;
        int middleZ = (room.minZ() + room.maxZ()) / 2;
        long best = Long.MIN_VALUE;
        long bestScore = Long.MAX_VALUE;
        for (long at : RoomWalk.of(grid, room))
        {
            int x = RoomWalk.x(at);
            int y = RoomWalk.y(at);
            int z = RoomWalk.z(at);
            boolean roomy = grid.isInside(x, y + HEADROOM - 1, z) && grid.material(x, y + HEADROOM - 1, z).isOpen();
            long score = (roomy ? 0 : 1L << 40) + (long) (square(x - middleX) + square(z - middleZ)) * 1024 + y;
            if (score < bestScore)
            {
                bestScore = score;
                best = at;
            }
        }
        if (best != Long.MIN_VALUE)
            return new Site(RoomWalk.x(best), RoomWalk.y(best), RoomWalk.z(best), room, false);

        for (int y = Math.max(1, room.minY() - RoomCanvas.BELOW); y < room.maxY(); y++)
        {
            if (grid.isInside(middleX, y, middleZ) && !grid.material(middleX, y - 1, middleZ).isPassable() && grid.material(middleX, y, middleZ).isOpen()
                && grid.material(middleX, y + 1, middleZ).isOpen())
                return new Site(middleX, y, middleZ, room, false);
        }
        return new Site(middleX, room.minY() + 1, middleZ, room, false);
    }
}
