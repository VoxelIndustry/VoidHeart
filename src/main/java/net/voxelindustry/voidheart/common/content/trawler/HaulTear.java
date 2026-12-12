package net.voxelindustry.voidheart.common.content.trawler;

import net.voxelindustry.voidheart.common.world.dungeon.DungeonPlan;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonRoom;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonRoomGraph;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonSize;

import java.util.Arrays;
import java.util.Comparator;
import java.util.PriorityQueue;
import java.util.stream.IntStream;

/**
 * When each part of a hauled bubble tears away, from its anchor outward to its entry. Pure: it reads the plan and nothing in the world.
 * <p>
 * The bubble's cube is cut into cells of {@link #CELL} blocks. A cell of a room or corridor goes when the walk from the anchor's room reaches it,
 * the front crossing each room from the way it comes in by. Rock, walls and open air around go a little behind the nearest walkway, so the way out
 * never tears before the ground beside it. Nothing tears in the haul's first {@link TrawlBalance#HAUL_GRACE_TICKS}; after that the front reaches the
 * entry room's doors at {@link TrawlBalance#HAUL_FRONT_SHARE} of the rest, and whatever lies past the entry goes in the last stretch. The entry room
 * and the return rift stand to the end, when the haul ends the connection and takes whoever is still inside with it.
 * <p>
 * Within its cell each block goes a little apart from the rest, by {@link #jitter}, so the front is ragged rather than a wall of cubes.
 */
public final class HaulTear
{
    public static final int CELL = DungeonSize.CELL;
    /** A cell that never tears in the haul, its time. */
    public static final int STANDS = Integer.MAX_VALUE;

    /** How much slower than the walk the tear eats through what no one walks on, rock and air. */
    private static final double ROCK_LAG = 1.25;
    /** Rooms past the entry go before this share of the last stretch is out, so their last blocks don't fall on the final tick. */
    private static final double PAST_ENTRY_SPREAD = 0.85;
    private static final int MIN_JITTER = 6;
    private static final int MAX_JITTER = 160;

    private final int cells;
    private final int haulTicks;
    private final int jitterTicks;
    private final int[] times;
    private final int[] order;

    private HaulTear(int cells, int haulTicks, int jitterTicks, int[] times)
    {
        this.cells = cells;
        this.haulTicks = haulTicks;
        this.jitterTicks = jitterTicks;
        this.times = times;
        order = IntStream.range(0, times.length)
                .filter(cell -> times[cell] != STANDS)
                .boxed()
                .sorted(Comparator.comparingInt(cell -> times[cell]))
                .mapToInt(Integer::intValue)
                .toArray();
    }

    /**
     * @param site where the anchor stands, local to the dungeon's corner
     */
    public static HaulTear of(DungeonPlan plan, AnchorSite.Site site)
    {
        int edge = plan.blueprint().size().edge();
        int cells = edge / CELL;
        var graph = DungeonRoomGraph.of(plan);
        var nodes = graph.reached(site.room());

        // A cell a walkway runs through goes no sooner than the latest walk that needs it, so a corridor over another keeps the floor of the one below
        var walk = new double[cells * cells * cells];
        Arrays.fill(walk, Double.NEGATIVE_INFINITY);

        // Rooms, from the way in nearest each cell
        for (var node : nodes)
        {
            if (node.room() == null || !Double.isFinite(node.walk()))
                continue;
            var room = node.room();
            forCells(cells, room.i0 + 1, room.j0, room.k0 + 1, room.i1 + 1, room.j1 + 1, room.k1 + 1, cell ->
            {
                double best = node.walk() + distance(cells, cell, node);
                for (int joined : node.joined())
                {
                    var other = nodes.get(joined);
                    if (Double.isFinite(other.walk()))
                        best = Math.min(best, other.walk() + distance(cells, cell, other));
                }
                walk[cell] = Math.max(walk[cell], best);
            });
        }
        // Corridor cells, and the cell under each holding up its floor
        for (var node : nodes)
        {
            if (node.cell() == null || !Double.isFinite(node.walk()))
                continue;
            int[] at = node.cell();
            forCells(cells, at[0] + 1, at[1], at[2] + 1, at[0] + 1, at[1] + 1, at[2] + 1, cell -> walk[cell] = Math.max(walk[cell], node.walk()));
        }
        // Stairs, crossed between the corridor cells at their foot and head
        for (var flight : graph.flights())
        {
            double latest = Double.NEGATIVE_INFINITY;
            for (int end = 3; end < 5; end++)
            {
                if (flight[end] >= 0 && Double.isFinite(nodes.get(flight[end]).walk()))
                    latest = Math.max(latest, nodes.get(flight[end]).walk());
            }
            if (latest == Double.NEGATIVE_INFINITY)
                continue;
            double stair = latest;
            forCells(cells, flight[0] + 1, flight[1], flight[2] + 1, flight[0] + 1, flight[1] + 2, flight[2] + 1, cell -> walk[cell] = Math.max(walk[cell], stair));
        }
        spreadThroughRock(cells, walk);

        var entry = plan.entryRoom();
        double entryWalk = nodes.stream().filter(node -> node.room() == entry).mapToDouble(DungeonRoomGraph.Reached::walk).findFirst().orElse(0);
        double farthest = Arrays.stream(walk).filter(Double::isFinite).max().orElse(1);
        if (!Double.isFinite(entryWalk) || entryWalk <= 0)
            entryWalk = Math.max(1, farthest);

        int grace = TrawlBalance.HAUL_GRACE_TICKS;
        int haulTicks = Math.max(TrawlBalance.haulTicks(plan.blueprint().size()),
                grace + (int) Math.ceil(entryWalk / TrawlBalance.FRONT_PACE / TrawlBalance.HAUL_FRONT_SHARE));
        double span = haulTicks - grace;
        var times = new int[walk.length];
        for (int cell = 0; cell < walk.length; cell++)
        {
            double reach = Double.isFinite(walk[cell]) ? walk[cell] : farthest;
            double share = reach <= entryWalk
                           ? TrawlBalance.HAUL_FRONT_SHARE * reach / entryWalk
                           : TrawlBalance.HAUL_FRONT_SHARE + (1 - TrawlBalance.HAUL_FRONT_SHARE) * PAST_ENTRY_SPREAD
                                                             * Math.min(1, (reach - entryWalk) / Math.max(1, farthest - entryWalk));
            times[cell] = grace + (int) Math.round(span * share);
        }
        standing(cells, times, entry, plan);

        int jitter = (int) Math.clamp(TrawlBalance.TEAR_RAGGED_BLOCKS * span * TrawlBalance.HAUL_FRONT_SHARE / entryWalk, MIN_JITTER, MAX_JITTER);
        return new HaulTear(cells, haulTicks, jitter, times);
    }

    /** The entry room, its walls and the return rift stand to the end. */
    private static void standing(int cells, int[] times, DungeonRoom entry, DungeonPlan plan)
    {
        forCells(cells, entry.i0 + 1, entry.j0, entry.k0 + 1, entry.i1 + 1, entry.j1 + 1, entry.k1 + 1, cell -> times[cell] = STANDS);
        for (var point : new int[][] { plan.returnRift(), plan.entry() })
        {
            int cx = point[0] / CELL, cy = point[1] / CELL, cz = point[2] / CELL;
            forCells(cells, cx - 1, cy - 1, cz - 1, cx + 1, cy + 1, cz + 1, cell -> times[cell] = STANDS);
        }
    }

    /**
     * Carries the walk out from walkways through everything else, a little slower than on foot, as the shortest way through the cells around.
     * Walkways keep their own.
     */
    private static void spreadThroughRock(int cells, double[] walk)
    {
        var open = new PriorityQueue<double[]>(Comparator.comparingDouble(entry -> entry[1]));
        var walkway = new boolean[walk.length];
        for (int cell = 0; cell < walk.length; cell++)
        {
            walkway[cell] = Double.isFinite(walk[cell]);
            if (walkway[cell])
                open.add(new double[] { cell, walk[cell] });
            else
                walk[cell] = Double.POSITIVE_INFINITY;
        }
        while (!open.isEmpty())
        {
            var head = open.poll();
            int cell = (int) head[0];
            if (head[1] > walk[cell])
                continue;
            int cx = cell % cells, cy = cell / cells % cells, cz = cell / (cells * cells);
            for (int dx = -1; dx <= 1; dx++)
            {
                for (int dy = -1; dy <= 1; dy++)
                {
                    for (int dz = -1; dz <= 1; dz++)
                    {
                        int nx = cx + dx, ny = cy + dy, nz = cz + dz;
                        if ((dx | dy | dz) == 0 || nx < 0 || ny < 0 || nz < 0 || nx >= cells || ny >= cells || nz >= cells)
                            continue;
                        int next = index(cells, nx, ny, nz);
                        if (walkway[next])
                            continue;
                        double through = walk[cell] + ROCK_LAG * CELL * Math.sqrt(dx * dx + dy * dy + dz * dz);
                        if (through < walk[next])
                        {
                            walk[next] = through;
                            open.add(new double[] { next, through });
                        }
                    }
                }
            }
        }
    }

    private static double distance(int cells, int cell, DungeonRoomGraph.Reached node)
    {
        double x = (cell % cells) * CELL + CELL / 2D - node.x();
        double y = (cell / cells % cells) * CELL + CELL / 2D - node.y();
        double z = (cell / (cells * cells)) * CELL + CELL / 2D - node.z();
        return Math.sqrt(x * x + y * y + z * z);
    }

    private static void forCells(int cells, int x0, int y0, int z0, int x1, int y1, int z1, java.util.function.IntConsumer action)
    {
        for (int x = Math.max(0, x0); x <= Math.min(cells - 1, x1); x++)
        {
            for (int y = Math.max(0, y0); y <= Math.min(cells - 1, y1); y++)
            {
                for (int z = Math.max(0, z0); z <= Math.min(cells - 1, z1); z++)
                    action.accept(index(cells, x, y, z));
            }
        }
    }

    public static int index(int cells, int cx, int cy, int cz)
    {
        return cx + cy * cells + cz * cells * cells;
    }

    /** @return cells along each side of the bubble's cube */
    public int cells()
    {
        return cells;
    }

    public int haulTicks()
    {
        return haulTicks;
    }

    /** @return how many ticks apart the blocks of one cell may go */
    public int jitterTicks()
    {
        return jitterTicks;
    }

    /** @return the haul tick a cell starts to go at, or {@link #STANDS} */
    public int timeOf(int cx, int cy, int cz)
    {
        if (cx < 0 || cy < 0 || cz < 0 || cx >= cells || cy >= cells || cz >= cells)
            return STANDS;
        return times[index(cells, cx, cy, cz)];
    }

    public int timeOf(int cell)
    {
        return times[cell];
    }

    /** @return every cell that tears, earliest first */
    public int[] order()
    {
        return order.clone();
    }

    public int orderedCount()
    {
        return order.length;
    }

    public int ordered(int position)
    {
        return order[position];
    }

    /**
     * @return the haul tick this block goes at, local to the dungeon's corner, or {@link #STANDS}
     */
    public int removalAt(int x, int y, int z)
    {
        int time = timeOf(Math.floorDiv(x, CELL), Math.floorDiv(y, CELL), Math.floorDiv(z, CELL));
        return time == STANDS ? STANDS : time + jitter(x, y, z, jitterTicks);
    }

    /**
     * How long after its cell a block goes, the same on server and client for the same block.
     */
    public static int jitter(int x, int y, int z, int jitterTicks)
    {
        long hash = x * 0x9E3779B97F4A7C15L ^ y * 0xC2B2AE3D27D4EB4FL ^ z * 0x165667B19E3779F9L;
        hash ^= hash >>> 29;
        hash *= 0xBF58476D1CE4E5B9L;
        hash ^= hash >>> 32;
        return (int) Math.floorMod(hash, (long) Math.max(1, jitterTicks));
    }
}
