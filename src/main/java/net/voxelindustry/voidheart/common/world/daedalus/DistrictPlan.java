package net.voxelindustry.voidheart.common.world.daedalus;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/** What a district is made of, kept compact: a few kilobytes describing the lattice, drawn into blocks only when a chunk asks for it. */
public final class DistrictPlan
{
    static final int CELL_COUNT = DistrictPos.CELLS * DistrictPos.CELLS * DistrictPos.TIERS;
    static final byte EMPTY = 0;
    static final byte CORRIDOR = 1;
    static final byte ROOM = 2;
    static final byte STAIR_LOW = 3;
    static final byte STAIR_HIGH = 4;
    static final byte VOID = 5;
    static final byte CATWALK = 6;
    static final byte FLOODED = 7;

    /** @param direction the side of its cell open onto the bridge */
    public record Landing(int i, int k, int j, int direction)
    {
    }

    public final long worldSeed;
    public final DistrictPos pos;
    public final DaedalusTheme theme;
    private final byte[] kinds;
    private final byte[] faces;
    private final byte[] windows;
    private final short[] rooms;
    private final Room[] roomList;
    private final Room[] voids;
    private final List<Landing> landings;
    private volatile DaedalusMobPlan mobs;
    private volatile DaedalusGarrisons garrisons;
    private volatile DaedalusBulkheads bulkheads;
    private volatile List<DaedalusIntakes.Intake> intakes;
    private volatile List<DaedalusHorns.Horn> horns;
    private volatile List<DaedalusArcs.Pair> arcs;
    private volatile List<DaedalusStacks.Bay> stacks;
    private volatile List<DaedalusFlights.Flight> flights;
    private volatile List<DaedalusDrawers.Drawer> drawers;
    private volatile List<DaedalusAllicium.Bundle> allicium;
    private volatile List<DaedalusWeeds.Patch> weeds;
    private volatile Optional<Room> pendulumAtrium;
    private volatile List<DaedalusInkTrail.Stain> inkTrail;
    private final ShroudGate shroudGate;

    DistrictPlan(long worldSeed, DistrictPos pos, DaedalusTheme theme, byte[] kinds, byte[] faces, byte[] windows, short[] rooms, Room[] roomList, Room[] voids, List<Landing> landings)
    {
        this.worldSeed = worldSeed;
        this.pos = pos;
        this.theme = theme;
        this.kinds = kinds;
        this.faces = faces;
        this.windows = windows;
        this.rooms = rooms;
        this.roomList = roomList;
        this.voids = voids;
        this.landings = landings;
        shroudGate = gateIn(roomList);
    }

    static int index(int i, int k, int j)
    {
        return (k * DistrictPos.CELLS + j) * DistrictPos.CELLS + i;
    }

    static boolean isInside(int i, int k, int j)
    {
        return i >= 0 && j >= 0 && k >= 0 && i < DistrictPos.CELLS && j < DistrictPos.CELLS && k < DistrictPos.TIERS;
    }

    byte kind(int i, int k, int j)
    {
        return isInside(i, k, j) ? kinds[index(i, k, j)] : EMPTY;
    }

    /** @return for corridors, rooms, catwalks and balconies one bit per open {@link Compass} side, for stairs the direction they climb */
    int faces(int i, int k, int j)
    {
        return faces[index(i, k, j)];
    }

    boolean isOpen(int i, int k, int j, int direction)
    {
        return (faces[index(i, k, j)] & (1 << direction)) != 0;
    }

    public boolean hasWindow(int i, int k, int j, int direction)
    {
        return isInside(i, k, j) && (windows[index(i, k, j)] & (1 << direction)) != 0;
    }

    /** @return whether this cell is part of a pit or vault, open from wall to wall, whether crossed by a catwalk or full of water */
    public boolean isOpenVolume(int i, int k, int j)
    {
        byte kind = kind(i, k, j);
        return kind == VOID || kind == CATWALK || kind == FLOODED;
    }

    public boolean isCatwalk(int i, int k, int j)
    {
        return kind(i, k, j) == CATWALK;
    }

    public boolean isCatwalkOpen(int i, int k, int j, int direction)
    {
        return isCatwalk(i, k, j) && isOpen(i, k, j, direction);
    }

    /** @return whether a balcony stands on this side of a void cell */
    public boolean hasBalcony(int i, int k, int j, int direction)
    {
        return kind(i, k, j) == VOID && isOpen(i, k, j, direction);
    }

    public boolean isCorridorOpenTowards(int i, int k, int j, int direction)
    {
        return kind(i, k, j) == CORRIDOR && isOpen(i, k, j, direction);
    }

    Room room(int i, int k, int j)
    {
        if (!isInside(i, k, j))
            return null;
        int id = rooms[index(i, k, j)];
        return id == 0 ? null : roomList[id - 1];
    }

    public Room[] rooms()
    {
        return roomList;
    }

    /** @return every pit and vault, a vault's lowest tier being the room of its floor */
    public Room[] voids()
    {
        return voids;
    }

    public List<Landing> landings()
    {
        return landings;
    }

    /**
     * Planned on first use, since only chunks reaching the spawn step need it.
     */
    public DaedalusMobPlan mobs()
    {
        var plan = mobs;
        if (plan != null)
            return plan;
        synchronized (this)
        {
            if (mobs == null)
                mobs = DaedalusMobPlan.of(this);
            return mobs;
        }
    }

    /**
     * Picked on first use, by the painter for strongboxes and by the mobs' plan for who stands where.
     */
    public DaedalusGarrisons garrisons()
    {
        var picked = garrisons;
        if (picked != null)
            return picked;
        synchronized (this)
        {
            if (garrisons == null)
                garrisons = DaedalusGarrisons.of(this);
            return garrisons;
        }
    }

    /**
     * Picked on first use, by the chunk writer to set their lintels.
     */
    public DaedalusBulkheads bulkheads()
    {
        var picked = bulkheads;
        if (picked != null)
            return picked;
        synchronized (this)
        {
            if (bulkheads == null)
                bulkheads = DaedalusBulkheads.of(this);
            return bulkheads;
        }
    }

    /**
     * The intakes grated into the floors of its flooded rooms, picked on first use.
     */
    public List<DaedalusIntakes.Intake> intakes()
    {
        var picked = intakes;
        if (picked != null)
            return picked;
        synchronized (this)
        {
            if (intakes == null)
                intakes = DaedalusIntakes.of(this);
            return intakes;
        }
    }

    /**
     * The pairs of columns whose collars arc across a colonnade's aisles, picked on first use.
     */
    public List<DaedalusArcs.Pair> arcs()
    {
        var picked = arcs;
        if (picked != null)
            return picked;
        synchronized (this)
        {
            if (arcs == null)
                arcs = DaedalusArcs.of(this);
            return arcs;
        }
    }

    /**
     * The bays of rolling stacks in its halls of shelves, picked on first use.
     */
    public List<DaedalusStacks.Bay> stacks()
    {
        var picked = stacks;
        if (picked != null)
            return picked;
        synchronized (this)
        {
            if (stacks == null)
                stacks = DaedalusStacks.of(this);
            return stacks;
        }
    }

    /**
     * The swinging flights across its atriums, picked on first use.
     */
    public List<DaedalusFlights.Flight> flights()
    {
        var picked = flights;
        if (picked != null)
            return picked;
        synchronized (this)
        {
            if (flights == null)
                flights = DaedalusFlights.of(this);
            return flights;
        }
    }

    /**
     * The atrium its Pendulum keeps, if it is a stairwell with one that suits it, picked on first use.
     */
    public @Nullable Room pendulumAtrium()
    {
        var picked = pendulumAtrium;
        if (picked != null)
            return picked.orElse(null);
        synchronized (this)
        {
            if (pendulumAtrium == null)
                pendulumAtrium = Optional.ofNullable(DaedalusPendulum.atrium(this));
            return pendulumAtrium.orElse(null);
        }
    }

    /** The well its Pendulum keeps, or null. */
    public DaedalusPendulum.@Nullable Well pendulum()
    {
        var atrium = pendulumAtrium();
        return atrium == null ? null : DaedalusPendulum.wellOf(this, atrium);
    }

    /**
     * The catalogue drawers set into the walls of its Registrar's room, picked on first use, once the mobs' plan has placed the Registrar.
     */
    public List<DaedalusDrawers.Drawer> drawers()
    {
        var picked = drawers;
        if (picked != null)
            return picked;
        synchronized (this)
        {
            if (drawers == null)
                drawers = DaedalusDrawers.of(this);
            return drawers;
        }
    }

    /**
     * The allicium grown in its rooms, picked on first use, once every hazard and fixed mob it keeps clear of is known.
     */
    public List<DaedalusAllicium.Bundle> allicium()
    {
        var picked = allicium;
        if (picked != null)
            return picked;
        synchronized (this)
        {
            if (allicium == null)
                allicium = DaedalusAllicium.of(this);
            return allicium;
        }
    }

    /**
     * The wild growth sprouted round its theme's fixtures, picked on first use.
     */
    public List<DaedalusWeeds.Patch> weeds()
    {
        var picked = weeds;
        if (picked != null)
            return picked;
        synchronized (this)
        {
            if (weeds == null)
                weeds = DaedalusWeeds.of(this);
            return weeds;
        }
    }

    /**
     * The speaking horns set into its walls, picked on first use.
     */
    public List<DaedalusHorns.Horn> horns()
    {
        var picked = horns;
        if (picked != null)
            return picked;
        synchronized (this)
        {
            if (horns == null)
                horns = DaedalusHorns.of(this);
            return horns;
        }
    }

    /**
     * The ink trails leading to its shroud gate, walked out on first use.
     */
    public List<DaedalusInkTrail.Stain> inkTrail()
    {
        var picked = inkTrail;
        if (picked != null)
            return picked;
        synchronized (this)
        {
            if (inkTrail == null)
                inkTrail = DaedalusInkTrail.of(this);
            return inkTrail;
        }
    }

    /** @return the district's shroud gate, or null for the districts without one */
    public ShroudGate shroudGate()
    {
        return shroudGate;
    }

    /**
     * The gate stands in the middle of the shroud room's far wall, facing its door.
     */
    private ShroudGate gateIn(Room[] rooms)
    {
        for (var room : rooms)
        {
            if (room.shape() != RoomShape.SHROUD)
                continue;
            int facing = RoomShape.shroudDoor(room);
            int back = Compass.opposite(facing);
            int minX = pos.originX() + room.minI() * DistrictPos.CELL;
            int minZ = pos.originZ() + room.minJ() * DistrictPos.CELL;
            int maxX = pos.originX() + (room.maxI() + 1) * DistrictPos.CELL - 1;
            int maxZ = pos.originZ() + (room.maxJ() + 1) * DistrictPos.CELL - 1;
            int middleX = (minX + maxX + 1) / 2;
            int middleZ = (minZ + maxZ + 1) / 2;
            int x = back == Compass.EAST ? maxX : back == Compass.WEST ? minX : middleX;
            int z = back == Compass.SOUTH ? maxZ : back == Compass.NORTH ? minZ : middleZ;
            return new ShroudGate(x, DistrictPos.floorY(room.minK()) + 1, z, facing);
        }
        return null;
    }

    long cellHash(int i, int k, int j)
    {
        return DaedalusHash.mix(worldSeed, pos.x(), pos.z(), index(i, k, j));
    }
}
