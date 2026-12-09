package net.voxelindustry.voidheart.common.world.dungeon;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

import static net.voxelindustry.voidheart.common.world.dungeon.DungeonSize.CELL;
import static net.voxelindustry.voidheart.common.world.dungeon.DungeonSize.plane;

/**
 * How far apart a dungeon's rooms are on foot. Rooms and corridor cells are the nodes, each at its middle on the floor it opens on,
 * joined where a corridor opens onto a room or the next cell, and across each flight of stairs; a walk is the length of the
 * shortest chain of straight legs between middles. Pure: it reads the plan's layout and nothing in the world.
 */
public final class DungeonRoomGraph
{
    private record Edge(int to, double length)
    {
    }

    private final List<DungeonRoom> rooms;
    private final List<DungeonPlanner.Flat> flats;
    private final double[][] middles;
    private final List<List<Edge>> edges = new ArrayList<>();
    private final Map<DungeonRoom, double[]> walks = new HashMap<>();
    private final DungeonPlanner layout;
    private final Map<Long, Integer> flatIndex = new HashMap<>();

    private DungeonRoomGraph(DungeonPlanner layout)
    {
        this.layout = layout;
        rooms = List.copyOf(layout.rooms);
        flats = List.copyOf(layout.flats.values());
        middles = new double[rooms.size() + flats.size()][];
        for (int room = 0; room < rooms.size(); room++)
        {
            var r = rooms.get(room);
            middles[room] = new double[] { (r.minX() + r.maxX()) / 2D, r.minY(), (r.minZ() + r.maxZ()) / 2D };
        }
        for (int flat = 0; flat < flats.size(); flat++)
        {
            var f = flats.get(flat);
            middles[rooms.size() + flat] = new double[] { plane(f.i) + CELL / 2D, plane(f.j), plane(f.k) + CELL / 2D };
            flatIndex.put(key(f.i, f.j, f.k), rooms.size() + flat);
        }
        for (int node = 0; node < middles.length; node++)
            edges.add(new ArrayList<>());

        for (int flat = 0; flat < flats.size(); flat++)
        {
            var f = flats.get(flat);
            int node = rooms.size() + flat;
            for (var opening : f.openings)
            {
                int i = f.i + opening.getStepX();
                int k = f.k + opening.getStepZ();
                var next = flatIndex.get(key(i, f.j, k));
                if (next != null)
                {
                    join(node, next);
                    continue;
                }
                int room = roomHolding(i, f.j, k);
                if (room >= 0)
                    join(node, room);
            }
        }
        for (var stair : layout.stairs)
        {
            var step = stair.ascending();
            var lower = flatIndex.get(key(stair.i() - step.getStepX(), stair.j(), stair.k() - step.getStepZ()));
            var upper = flatIndex.get(key(stair.i() + step.getStepX(), stair.j() + 1, stair.k() + step.getStepZ()));
            if (lower != null && upper != null)
                join(lower, upper);
        }
    }

    public static DungeonRoomGraph of(DungeonPlan plan)
    {
        return new DungeonRoomGraph(plan.layout());
    }

    private static long key(int i, int j, int k)
    {
        return ((long) j << 40) | ((long) (k & 0xFFFFF) << 20) | (i & 0xFFFFF);
    }

    private int roomHolding(int i, int j, int k)
    {
        for (int room = 0; room < rooms.size(); room++)
        {
            var r = rooms.get(room);
            if (i >= r.i0 && i < r.i1 && j >= r.j0 && j < r.j1 && k >= r.k0 && k < r.k1)
                return room;
        }
        return -1;
    }

    private void join(int a, int b)
    {
        double dx = middles[a][0] - middles[b][0];
        double dy = middles[a][1] - middles[b][1];
        double dz = middles[a][2] - middles[b][2];
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        edges.get(a).add(new Edge(b, length));
        edges.get(b).add(new Edge(a, length));
    }

    /**
     * @return the walk from this room to the other, or infinity if no way joins them
     */
    public double walk(DungeonRoom from, DungeonRoom to)
    {
        int index = rooms.indexOf(to);
        if (index < 0)
            throw new IllegalArgumentException("Room is not in this dungeon");
        return walksFrom(from)[index];
    }

    /**
     * @return the walk from this room to every room, in the plan's order of rooms
     */
    public double[] walksFrom(DungeonRoom from)
    {
        return Arrays.copyOf(walks.computeIfAbsent(from, this::search), rooms.size());
    }

    /**
     * @return the middle of every corridor cell no farther than that walk from the room, as the block standing on its floor
     */
    public List<int[]> corridorsWithin(DungeonRoom from, double walk)
    {
        var distance = walks.computeIfAbsent(from, this::search);
        var near = new ArrayList<int[]>();
        for (int flat = 0; flat < flats.size(); flat++)
        {
            if (distance[rooms.size() + flat] <= walk)
            {
                var f = flats.get(flat);
                near.add(new int[] { plane(f.i) + CELL / 2, plane(f.j) + 1, plane(f.k) + CELL / 2 });
            }
        }
        return near;
    }

    private double[] search(DungeonRoom from)
    {
        int start = rooms.indexOf(from);
        if (start < 0)
            throw new IllegalArgumentException("Room is not in this dungeon");

        var distance = new double[middles.length];
        Arrays.fill(distance, Double.POSITIVE_INFINITY);
        distance[start] = 0;
        var open = new PriorityQueue<double[]>((a, b) -> Double.compare(a[1], b[1]));
        open.add(new double[] { start, 0 });
        while (!open.isEmpty())
        {
            var head = open.poll();
            int node = (int) head[0];
            if (head[1] > distance[node])
                continue;
            for (var edge : edges.get(node))
            {
                double through = distance[node] + edge.length();
                if (through < distance[edge.to()])
                {
                    distance[edge.to()] = through;
                    open.add(new double[] { edge.to(), through });
                }
            }
        }
        return distance;
    }

    public List<DungeonRoom> rooms()
    {
        return rooms;
    }

    /**
     * A room or corridor cell as a walk from one room reaches it.
     *
     * @param walk   how far it is on foot, infinity if no way joins them
     * @param room   the room, or null for a corridor cell
     * @param cell   the corridor cell's lattice cell, i, j and k, or null for a room
     * @param joined the nodes it opens onto, as indices into the same list
     */
    public record Reached(double x, double y, double z, double walk, @Nullable DungeonRoom room, int @Nullable [] cell, int[] joined)
    {
    }

    /**
     * @return every room, then every corridor cell, with the walk to each from that room and the nodes each is joined to
     */
    public List<Reached> reached(DungeonRoom from)
    {
        var distance = walks.computeIfAbsent(from, this::search);
        var reached = new ArrayList<Reached>(middles.length);
        for (int node = 0; node < middles.length; node++)
        {
            var joined = edges.get(node).stream().mapToInt(Edge::to).distinct().toArray();
            var middle = middles[node];
            if (node < rooms.size())
                reached.add(new Reached(middle[0], middle[1], middle[2], distance[node], rooms.get(node), null, joined));
            else
            {
                var flat = flats.get(node - rooms.size());
                reached.add(new Reached(middle[0], middle[1], middle[2], distance[node], null, new int[] { flat.i, flat.j, flat.k }, joined));
            }
        }
        return reached;
    }

    /**
     * @return every flight of stairs as its lattice cell, i, j and k at its foot, with the corridor cells below and above it as indices into
     * {@link #reached}, -1 where none lies
     */
    public List<int[]> flights()
    {
        var flights = new ArrayList<int[]>();
        for (var stair : layout.stairs)
        {
            var step = stair.ascending();
            flights.add(new int[] { stair.i(), stair.j(), stair.k(),
                    flatIndex.getOrDefault(key(stair.i() - step.getStepX(), stair.j(), stair.k() - step.getStepZ()), -1),
                    flatIndex.getOrDefault(key(stair.i() + step.getStepX(), stair.j() + 1, stair.k() + step.getStepZ()), -1) });
        }
        return flights;
    }
}
