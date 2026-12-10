package net.voxelindustry.voidheart.common.world.daedalus;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * The rooms of a district held by a garrison: most of its mobs stand in a few rooms, four to six together, and the rest of the maze stays empty
 * and quiet between them. Each garrison keeps a strongbox in a corner of its room that opens once all of it has fallen.
 * <p>
 * They are picked from the plan alone, without painting a chunk, since the painter itself asks which rooms hold one to stash their strongboxes,
 * and the mobs' own plan paints chunks to find the Dragoon a spot.
 */
public final class DaedalusGarrisons
{
    /** Rooms with a floor and corners of their own, where a strongbox can be kept. */
    static final Set<RoomShape> SHAPES = EnumSet.of(RoomShape.PLAIN, RoomShape.CELL, RoomShape.CHAMBER, RoomShape.STACKS, RoomShape.COLONNADE, RoomShape.VAULT);
    private static final long SALT = 0x67617272697373L;

    private final List<Room> rooms;
    private final Map<Room, Integer> indices = new HashMap<>();

    private DaedalusGarrisons(List<Room> rooms)
    {
        this.rooms = List.copyOf(rooms);
        for (int index = 0; index < this.rooms.size(); index++)
            indices.put(this.rooms.get(index), index);
    }

    static DaedalusGarrisons of(DistrictPlan plan)
    {
        var candidates = new ArrayList<Room>();
        for (var room : plan.rooms())
        {
            if (SHAPES.contains(room.shape()) && hasFloorAwayFromLandings(plan, room))
                candidates.add(room);
        }
        Collections.shuffle(candidates, new Random(DaedalusHash.mix(plan.worldSeed, plan.pos.x(), plan.pos.z(), SALT)));
        int wanted = DaedalusBalance.garrisons(DaedalusRoster.of(plan.theme).hasFlyers());
        return new DaedalusGarrisons(candidates.subList(0, Math.min(wanted, candidates.size())));
    }

    public List<Room> rooms()
    {
        return rooms;
    }

    /**
     * @return the garrison holding this room, or -1 when none does
     */
    public int indexOf(Room room)
    {
        return indices.getOrDefault(room, -1);
    }

    /**
     * @return the garrison holding the room a block stands in, or -1 when none does
     */
    public static int at(DistrictPlan plan, int x, int y, int z)
    {
        int i = Math.floorDiv(x - plan.pos.originX(), DistrictPos.CELL);
        int j = Math.floorDiv(z - plan.pos.originZ(), DistrictPos.CELL);
        int k = Math.floorDiv(y - 1, DistrictPos.CELL);
        var room = plan.room(i, k, j);
        return room == null ? -1 : plan.garrisons().indexOf(room);
    }

    private static boolean hasFloorAwayFromLandings(DistrictPlan plan, Room room)
    {
        for (int j = room.minJ(); j <= room.maxJ(); j++)
        {
            for (int i = room.minI(); i <= room.maxI(); i++)
            {
                if (DaedalusMobPlan.distanceToLanding(plan, i, room.minK(), j) >= DaedalusMobPlan.LANDING_CLEARANCE)
                    return true;
            }
        }
        return false;
    }
}
