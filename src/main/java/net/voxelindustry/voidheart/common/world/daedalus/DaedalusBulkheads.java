package net.voxelindustry.voidheart.common.world.daedalus;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * The doorways of a district that a bulkhead closes on its own clock: about one room doorway in {@link #ODDS}. Doorways are tried in a fixed order, and
 * one only takes a bulkhead if every bridge landing and the hatch room can still reach each other with it and every bulkhead before it shut. Which they
 * are only hangs on the plan, so it is worked out the same wherever it is asked. Pure, so it is unit tested.
 */
public final class DaedalusBulkheads
{
    static final int ODDS = 8;
    private static final long SALT = 0x6B75_6C6B_6865_6164L;
    private static final int LANE_CENTRE = 3;
    private static final int LAST = DistrictPos.CELL - 1;
    /** Rooms whose doors are plain cuts in their walls. Cells and floods are drawn as passages and pools, the hatch and shroud rooms must stay as they are. */
    static final Set<RoomShape> SHAPES = EnumSet.of(RoomShape.PLAIN, RoomShape.STACKS, RoomShape.COLONNADE, RoomShape.ATRIUM, RoomShape.CHAMBER, RoomShape.VAULT);

    /**
     * @param direction the side of its room's cell the doorway is cut in
     */
    public record Bulkhead(int i, int k, int j, int direction, long seed)
    {
    }

    /** The most rows of plate a doorway takes, the tallest doorway of any theme. */
    public static final int MOST_ROWS = 5;

    /** One column of a bulkhead's doorway, its plate hanging from the lintel down to the floor. */
    public interface Column
    {
        void accept(int x, int z, int floorY, boolean middle);
    }

    private final DistrictPlan plan;
    private final List<Bulkhead> bulkheads;

    private DaedalusBulkheads(DistrictPlan plan, List<Bulkhead> bulkheads)
    {
        this.plan = plan;
        this.bulkheads = List.copyOf(bulkheads);
    }

    public List<Bulkhead> all()
    {
        return bulkheads;
    }

    /**
     * How many rows of plate fill a column of a doorway as painted: the air over its floor up to the first solid block, which becomes its lintel, or 0
     * when nothing solid closes it within {@link #MOST_ROWS}. A frame's trim lowers some doorways by a row, and a chamber's rock leaves them whole.
     */
    public static int openRows(DaedalusCanvas canvas, int x, int floorY, int z)
    {
        for (int rows = 0; rows <= MOST_ROWS; rows++)
        {
            var material = canvas.get(x, floorY + 1 + rows, z);
            if (material != DaedalusMaterial.AIR)
                return material.isPassable() ? 0 : rows;
        }
        return 0;
    }

    /** Calls back for every column of the bulkhead's doorway, its middle one flagged. */
    public void forEachColumn(Bulkhead bulkhead, Column column)
    {
        int width = plan.theme.layout().corridorWidth();
        int low = LANE_CENTRE - (width - 1) / 2;
        int high = LANE_CENTRE + width / 2;
        int along = bulkhead.direction() == Compass.NORTH || bulkhead.direction() == Compass.WEST ? 0 : LAST;
        int floorY = DistrictPos.floorY(bulkhead.k());
        int cellX = plan.pos.originX() + bulkhead.i() * DistrictPos.CELL;
        int cellZ = plan.pos.originZ() + bulkhead.j() * DistrictPos.CELL;
        for (int lateral = low; lateral <= high; lateral++)
        {
            int x = Compass.isAlongX(bulkhead.direction()) ? cellX + along : cellX + lateral;
            int z = Compass.isAlongX(bulkhead.direction()) ? cellZ + lateral : cellZ + along;
            column.accept(x, z, floorY, lateral == LANE_CENTRE);
        }
    }

    static DaedalusBulkheads of(DistrictPlan plan)
    {
        var chosen = new ArrayList<Bulkhead>();
        var keep = mustReach(plan);
        for (var candidate : candidates(plan))
        {
            if (DaedalusHash.pick(candidate.seed(), ODDS) != 0)
                continue;
            chosen.add(candidate);
            if (!joined(plan, chosen, keep))
                chosen.removeLast();
        }
        return new DaedalusBulkheads(plan, chosen);
    }

    /**
     * Every doorway out of a room of a fitting shape into a corridor, catwalk or another room, once for each pair of rooms. Doorways onto stairs are left
     * alone, so no flight ever ends at a shut plate.
     */
    static List<Bulkhead> candidates(DistrictPlan plan)
    {
        var found = new ArrayList<Bulkhead>();
        for (int k = 0; k < DistrictPos.TIERS; k++)
        {
            for (int j = 0; j < DistrictPos.CELLS; j++)
            {
                for (int i = 0; i < DistrictPos.CELLS; i++)
                {
                    if (plan.kind(i, k, j) != DistrictPlan.ROOM)
                        continue;
                    var room = plan.room(i, k, j);
                    if (!SHAPES.contains(room.shape()))
                        continue;
                    for (int direction = 0; direction < Compass.COUNT; direction++)
                    {
                        if (!plan.isOpen(i, k, j, direction))
                            continue;
                        int ni = i + Compass.dx(direction);
                        int nj = j + Compass.dz(direction);
                        byte kind = plan.kind(ni, k, nj);
                        if (kind != DistrictPlan.CORRIDOR && kind != DistrictPlan.CATWALK && kind != DistrictPlan.ROOM)
                            continue;
                        if (kind == DistrictPlan.ROOM)
                        {
                            var other = plan.room(ni, k, nj);
                            if (other == room)
                                continue;
                            // Two rooms each cut their own door: the pair takes one bulkhead, in the room that comes first
                            if (SHAPES.contains(other.shape()) && plan.isOpen(ni, k, nj, Compass.opposite(direction))
                                && DistrictPlan.index(ni, k, nj) < DistrictPlan.index(i, k, j))
                                continue;
                        }
                        found.add(new Bulkhead(i, k, j, direction, DaedalusHash.mix(plan.worldSeed, plan.pos.x() * 31L + plan.pos.z(), DistrictPlan.index(i, k, j) * 4L + direction, SALT)));
                    }
                }
            }
        }
        return found;
    }

    /** The cells that must reach each other whatever stands shut: the bridge landings, and the hatch room down to the Underway. */
    private static List<Integer> mustReach(DistrictPlan plan)
    {
        var cells = new ArrayList<Integer>();
        for (var landing : plan.landings())
            cells.add(DistrictPlan.index(landing.i(), landing.k(), landing.j()));
        for (var room : plan.rooms())
        {
            if (room.shape() == RoomShape.HATCH)
                cells.add(DistrictPlan.index(room.minI(), room.minK(), room.minJ()));
        }
        return cells;
    }

    /**
     * Whether the cells all still reach each other with these doorways shut, by the same joins the planner makes: a room's cells together, a flight with
     * the cells at its foot and head, and anything else through an open side.
     */
    static boolean joined(DistrictPlan plan, List<Bulkhead> shut, List<Integer> cells)
    {
        int[] parent = new int[DistrictPlan.CELL_COUNT];
        for (int cell = 0; cell < parent.length; cell++)
            parent[cell] = cell;
        var blocked = new java.util.HashSet<Long>();
        for (var bulkhead : shut)
        {
            int cell = DistrictPlan.index(bulkhead.i(), bulkhead.k(), bulkhead.j());
            int other = DistrictPlan.index(bulkhead.i() + Compass.dx(bulkhead.direction()), bulkhead.k(), bulkhead.j() + Compass.dz(bulkhead.direction()));
            blocked.add(edge(cell, other));
        }

        int[] firstOfRoom = new int[plan.rooms().length + 1];
        java.util.Arrays.fill(firstOfRoom, -1);
        var roomIndex = new java.util.IdentityHashMap<Room, Integer>();
        for (int r = 0; r < plan.rooms().length; r++)
            roomIndex.put(plan.rooms()[r], r);

        for (int k = 0; k < DistrictPos.TIERS; k++)
        {
            for (int j = 0; j < DistrictPos.CELLS; j++)
            {
                for (int i = 0; i < DistrictPos.CELLS; i++)
                {
                    byte kind = plan.kind(i, k, j);
                    if (!isStructure(kind))
                        continue;
                    int cell = DistrictPlan.index(i, k, j);
                    if (kind == DistrictPlan.ROOM)
                    {
                        int id = roomIndex.get(plan.room(i, k, j));
                        if (firstOfRoom[id] < 0)
                            firstOfRoom[id] = cell;
                        union(parent, cell, firstOfRoom[id]);
                    }
                    if (kind == DistrictPlan.STAIR_LOW)
                    {
                        int climb = plan.faces(i, k, j);
                        union(parent, cell, DistrictPlan.index(i, k + 1, j));
                        joinIfPresent(plan, parent, cell, i - Compass.dx(climb), k, j - Compass.dz(climb));
                        joinIfPresent(plan, parent, DistrictPlan.index(i, k + 1, j), i + Compass.dx(climb), k + 1, j + Compass.dz(climb));
                        continue;
                    }
                    if (kind == DistrictPlan.STAIR_HIGH)
                        continue;
                    for (int direction = 0; direction < Compass.COUNT; direction++)
                    {
                        if (!plan.isOpen(i, k, j, direction))
                            continue;
                        int ni = i + Compass.dx(direction);
                        int nj = j + Compass.dz(direction);
                        byte outside = plan.kind(ni, k, nj);
                        if (!isStructure(outside) || outside == DistrictPlan.STAIR_LOW || outside == DistrictPlan.STAIR_HIGH)
                            continue;
                        int other = DistrictPlan.index(ni, k, nj);
                        if (!blocked.contains(edge(cell, other)))
                            union(parent, cell, other);
                    }
                }
            }
        }

        int root = -1;
        for (int cell : cells)
        {
            int found = find(parent, cell);
            if (root < 0)
                root = found;
            else if (found != root)
                return false;
        }
        return true;
    }

    private static long edge(int a, int b)
    {
        return Math.min(a, b) * (long) DistrictPlan.CELL_COUNT + Math.max(a, b);
    }

    private static boolean isStructure(byte kind)
    {
        return kind == DistrictPlan.CORRIDOR || kind == DistrictPlan.ROOM || kind == DistrictPlan.STAIR_LOW || kind == DistrictPlan.STAIR_HIGH || kind == DistrictPlan.CATWALK;
    }

    private static void joinIfPresent(DistrictPlan plan, int[] parent, int cell, int i, int k, int j)
    {
        if (DistrictPlan.isInside(i, k, j) && isStructure(plan.kind(i, k, j)))
            union(parent, cell, DistrictPlan.index(i, k, j));
    }

    private static int find(int[] parent, int cell)
    {
        while (parent[cell] != cell)
        {
            parent[cell] = parent[parent[cell]];
            cell = parent[cell];
        }
        return cell;
    }

    private static void union(int[] parent, int a, int b)
    {
        parent[find(parent, a)] = find(parent, b);
    }
}
