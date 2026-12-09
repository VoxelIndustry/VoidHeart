package net.voxelindustry.voidheart.common.world.dungeon;

import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.*;

/**
 * The Windward Monastery's hazards, laid once its rooms and mobs are settled: terrace edges of rock that gives way under whoever steps on it, bell yokes
 * that keep a terrace's wind, blowing it toward the nearest drop, and nets slung under some sheer edges.
 * <p>
 * It draws from a random of its own, so the rest of a monastery's layout is the same with or without them.
 */
public final class MonasteryHazards
{
    public static final double ENTRY_CLEARANCE = 10;
    /** Open cells under an edge before it counts as a drop rather than a step. */
    public static final int DROP = 3;
    /** How far a yoke looks for the drop its wind blows toward, matching how far its gust reaches. */
    public static final int WIND_REACH = 8;
    public static final int YOKE_SPACING = 10;
    /** The beam stands this many cells over the floor its yoke keeps the wind of, so the bell hangs at head height. */
    public static final int BEAM_HEIGHT = 2;
    /** A net hangs this far under its edge and sticks out this far from the face of the pillar. */
    public static final int NET_DROP = 4;
    public static final int NET_REACH = 3;
    /** Open cells under a net's edge before it is worth slinging, so nets only catch falls that would otherwise reach the bottom. */
    public static final int NET_MIN_FALL = 10;
    /** How far back under its edge a net looks for the face of the pillar to tie to. */
    public static final int NET_FACE_SEARCH = 4;
    public static final int MIN_RUN = 2;
    public static final int MAX_RUN = 5;

    private static final long SALT = 0x3E7EA5DL;
    private static final int[] RUNS_PER_SIZE = { 4, 9, 20 };
    private static final int[] YOKES_PER_SIZE = { 2, 4, 8 };
    private static final int[] NETS_PER_SIZE = { 2, 4, 9 };

    public record Yoke(int x, int y, int z, Direction wind)
    {
    }

    private final DungeonBlueprint blueprint;
    private final DungeonGrid grid;
    private final List<DungeonRoom> rooms;
    private final DepthsReef.CellTest safe;
    private final int[] entry;
    private final List<DungeonMobTable.Placement> mobs;
    private final RandomSource random;
    private final List<Yoke> yokes = new ArrayList<>();
    private final List<int[]> crumbles = new ArrayList<>();
    private final List<int[]> nets = new ArrayList<>();

    MonasteryHazards(DungeonBlueprint blueprint, DungeonGrid grid, List<DungeonRoom> rooms, DepthsReef.CellTest safe, int[] entry,
                     List<DungeonMobTable.Placement> mobs)
    {
        this.blueprint = blueprint;
        this.grid = grid;
        this.rooms = rooms;
        this.safe = safe;
        this.entry = entry;
        this.mobs = mobs;
        random = RandomSource.create(blueprint.seed() ^ SALT);
    }

    /**
     * @return the yokes laid, each with the way its wind blows
     */
    List<Yoke> lay()
    {
        if (rooms.isEmpty())
            return yokes;
        var edges = findEdges();
        slingNets(edges);
        crumbleEdges(edges);
        keepWinds(edges);
        return yokes;
    }

    List<int[]> crumbles()
    {
        return crumbles;
    }

    List<int[]> nets()
    {
        return nets;
    }

    private int difficulty()
    {
        return Math.max(1, blueprint.difficulty());
    }

    private int wanted(int[] perSize)
    {
        return perSize[blueprint.size().ordinal()] * (2 + difficulty()) / 4;
    }

    // Edges ------------------------------------------------------------------------------------------------------------

    /**
     * Every floor cell of a room standing open over a drop on one side, with the side it drops on: {x, y, z, side}.
     */
    private List<int[]> findEdges()
    {
        var edges = new ArrayList<int[]>();
        for (var room : rooms)
        {
            for (int y = room.minY() - 1; y <= room.maxY(); y++)
            {
                for (int z = room.minZ() - 1; z <= room.maxZ() + 1; z++)
                {
                    for (int x = room.minX() - 1; x <= room.maxX() + 1; x++)
                    {
                        if (!isStandable(x, y, z))
                            continue;
                        for (var side : Direction.Plane.HORIZONTAL)
                        {
                            // A kept cell beside the floor is a flight's headroom, such as an undercroft's stairwell, not a drop to the void
                            if (!safe.test(x + side.getStepX(), y, z + side.getStepZ()) && dropUnder(x + side.getStepX(), y, z + side.getStepZ()) >= DROP)
                            {
                                edges.add(new int[] { x, y, z, side.get2DDataValue() });
                                break;
                            }
                        }
                    }
                }
            }
        }
        Collections.shuffle(edges, new java.util.Random(random.nextLong()));
        return edges;
    }

    /**
     * Whether a cell is floor with room to stand over it.
     */
    private boolean isStandable(int x, int y, int z)
    {
        if (!grid.isInside(x, y, z) || !grid.isInside(x, y + 2, z))
            return false;
        var floor = grid.material(x, y, z);
        return (floor == FLOOR || floor == FLOOR_TRIM || floor == ROCK) && grid.material(x, y + 1, z).isPassable() && grid.material(x, y + 2, z).isPassable();
    }

    /**
     * How many open cells fall away below the floor level at this cell, counting the floor level itself.
     */
    private int dropUnder(int x, int y, int z)
    {
        int open = 0;
        while (grid.isInside(x, y - open, z) && grid.material(x, y - open, z).isOpen() && grid.material(x, y + 1, z).isPassable())
            open++;
        return grid.isInside(x, y - open, z) ? open : open + DROP;
    }

    // Crumbling rock ---------------------------------------------------------------------------------------------------

    /**
     * Turns runs of edge cells into rock that crumbles once stepped on. A run follows the edge, so a careless step along it brings it all down.
     */
    private void crumbleEdges(List<int[]> edges)
    {
        int wanted = wanted(RUNS_PER_SIZE);
        int runs = 0;
        for (var edge : edges)
        {
            if (runs >= wanted)
                break;
            if (!canCrumble(edge[0], edge[1], edge[2]) || !farFromEntry(edge[0], edge[1], edge[2]))
                continue;
            var drop = Direction.from2DDataValue(edge[3]);
            var along = random.nextBoolean() ? drop.getClockWise() : drop.getCounterClockWise();
            int length = MIN_RUN + random.nextInt(MAX_RUN - MIN_RUN + 1);
            int x = edge[0];
            int z = edge[2];
            for (int step = 0; step < length; step++)
            {
                if (!canCrumble(x, edge[1], z) || dropUnder(x + drop.getStepX(), edge[1], z + drop.getStepZ()) < DROP)
                    break;
                grid.set(x, edge[1], z, CRUMBLE);
                crumbles.add(new int[] { x, edge[1], z });
                x += along.getStepX();
                z += along.getStepZ();
            }
            runs++;
        }
    }

    private boolean canCrumble(int x, int y, int z)
    {
        return isStandable(x, y, z) && !safe.test(x, y, z) && !safe.test(x, y + 1, z) && grid.material(x, y + 1, z).isOpen() && clearOfMobs(x, y + 1, z);
    }

    private boolean clearOfMobs(int x, int y, int z)
    {
        for (var mob : mobs)
        {
            int reach = mob.mob().halfWidth + 1;
            if (Math.abs(mob.x() - x) <= reach && Math.abs(mob.z() - z) <= reach && Math.abs(mob.y() - y) <= 1)
                return false;
        }
        return true;
    }

    private boolean farFromEntry(int x, int y, int z)
    {
        double dx = x - entry[0];
        double dy = y - entry[1];
        double dz = z - entry[2];
        return dx * dx + dy * dy + dz * dz > ENTRY_CLEARANCE * ENTRY_CLEARANCE;
    }

    // Nets -------------------------------------------------------------------------------------------------------------

    /**
     * Slings nets under some sheer edges with a long fall below them, sticking out from the face of the pillar.
     */
    private void slingNets(List<int[]> edges)
    {
        int wanted = wanted(NETS_PER_SIZE);
        for (var edge : edges)
        {
            if (nets.size() >= wanted)
                break;
            var drop = Direction.from2DDataValue(edge[3]);
            int y = edge[1] - NET_DROP;
            int ex = edge[0] + drop.getStepX();
            int ez = edge[2] + drop.getStepZ();
            if (!grid.isInside(edge[0], y, edge[2]) || dropUnder(ex, edge[1], ez) < NET_DROP + NET_MIN_FALL || !clearOfNets(ex, y, ez))
                continue;
            // The pillar narrows under its terrace, so the net is tied to its face some way back under the edge
            int back = 0;
            while (back <= NET_FACE_SEARCH && grid.isInside(ex - drop.getStepX() * (back + 1), y, ez - drop.getStepZ() * (back + 1))
                    && !isRock(ex - drop.getStepX() * (back + 1), y, ez - drop.getStepZ() * (back + 1)))
                back++;
            if (back > NET_FACE_SEARCH)
                continue;

            var across = drop.getClockWise();
            boolean slung = false;
            for (int out = -back; out < NET_REACH; out++)
            {
                for (int side = -1; side <= 1; side++)
                {
                    int x = ex + drop.getStepX() * out + across.getStepX() * side;
                    int z = ez + drop.getStepZ() * out + across.getStepZ() * side;
                    if (grid.isInside(x, y, z) && grid.material(x, y, z).isOpen() && !safe.test(x, y, z))
                    {
                        grid.set(x, y, z, NET);
                        slung = true;
                    }
                }
            }
            if (slung)
                nets.add(new int[] { ex, y, ez });
        }
    }

    private boolean isRock(int x, int y, int z)
    {
        var material = grid.material(x, y, z);
        return material == ROCK || material == ROCK_NATIVE;
    }

    private boolean clearOfNets(int x, int y, int z)
    {
        for (var other : nets)
        {
            if (Math.abs(other[0] - x) + Math.abs(other[1] - y) + Math.abs(other[2] - z) < NET_REACH * 3)
                return false;
        }
        return true;
    }

    // Winds ------------------------------------------------------------------------------------------------------------

    /**
     * Keeps the wind of the terraces with drops near them: the beams of their bell frames first, then yokes of their own standing on open terraces.
     */
    private void keepWinds(List<int[]> edges)
    {
        int wanted = wanted(YOKES_PER_SIZE);
        for (var frame : bellBeams())
        {
            if (yokes.size() >= wanted)
                return;
            int floorY = frame[1] - BEAM_HEIGHT - 1;
            var beam = DungeonCell.facing(grid.cell(frame[0], frame[1], frame[2]));
            // A frame some ruin left without its floor or a beam end keeps no wind
            if (grid.material(frame[0], floorY, frame[2]).isOpen() || !grid.material(frame[0], floorY + 1, frame[2]).isPassable()
                    || grid.material(frame[0] + beam.getStepX(), frame[1], frame[2] + beam.getStepZ()) != FRAME
                    || grid.material(frame[0] - beam.getStepX(), frame[1], frame[2] - beam.getStepZ()) != FRAME)
                continue;
            var wind = windToward(frame[0], floorY, frame[2], beam.getClockWise(), beam.getCounterClockWise());
            if (wind == null || !clearOfYokes(frame[0], frame[1], frame[2]))
                continue;
            grid.set(frame[0], frame[1], frame[2], GUST, wind);
            yokes.add(new Yoke(frame[0], frame[1], frame[2], wind));
        }

        for (var edge : edges)
        {
            if (yokes.size() >= wanted)
                return;
            var drop = Direction.from2DDataValue(edge[3]);
            // Stands back from the edge, so the gust has a terrace to cross before it reaches the drop
            int x = edge[0] - drop.getStepX() * 3;
            int z = edge[2] - drop.getStepZ() * 3;
            tryStandingYoke(x, edge[1], z, drop);
        }
    }

    /**
     * The middle cells of the bell frames' beams, each over a bell.
     */
    private List<int[]> bellBeams()
    {
        var beams = new ArrayList<int[]>();
        for (var room : rooms)
        {
            for (int y = room.minY(); y <= room.maxY(); y++)
            {
                for (int z = room.minZ(); z <= room.maxZ(); z++)
                {
                    for (int x = room.minX(); x <= room.maxX(); x++)
                    {
                        if (grid.material(x, y, z) == FRAME && grid.isInside(x, y - 1, z) && grid.material(x, y - 1, z) == BELL && !safe.test(x, y, z))
                            beams.add(new int[] { x, y, z });
                    }
                }
            }
        }
        Collections.shuffle(beams, new java.util.Random(random.nextLong()));
        return beams;
    }

    /**
     * Which of the given ways a wind over this floor should blow: the one with the nearest drop, within {@link #WIND_REACH}.
     */
    private Direction windToward(int x, int floorY, int z, Direction... ways)
    {
        Direction best = null;
        int nearest = WIND_REACH + 1;
        for (var way : ways)
        {
            for (int step = 1; step < nearest; step++)
            {
                int sx = x + way.getStepX() * step;
                int sz = z + way.getStepZ() * step;
                if (!grid.isInside(sx, floorY + 1, sz) || !grid.material(sx, floorY + 1, sz).isPassable())
                    break;
                if (dropUnder(sx, floorY, sz) >= DROP)
                {
                    nearest = step;
                    best = way;
                    break;
                }
            }
        }
        return best;
    }

    /**
     * Stands two posts and a beam across the wind on an open terrace, keeping that terrace's wind. The space under the beam stays open to walk through.
     */
    private void tryStandingYoke(int x, int floorY, int z, Direction wind)
    {
        var across = wind.getClockWise();
        int beamY = floorY + 1 + BEAM_HEIGHT;
        if (!clearOfYokes(x, beamY, z) || !farFromEntry(x, floorY, z) || windToward(x, floorY, z, wind) != wind)
            return;
        for (int side = -1; side <= 1; side++)
        {
            int px = x + across.getStepX() * side;
            int pz = z + across.getStepZ() * side;
            if (!isStandable(px, floorY, pz) || !clearOfMobs(px, floorY + 1, pz))
                return;
            for (int y = floorY + 1; y <= beamY + 1; y++)
            {
                if (!grid.isInside(px, y, pz) || !grid.material(px, y, pz).isOpen() || safe.test(px, y, pz))
                    return;
            }
        }

        for (int side = -1; side <= 1; side += 2)
        {
            int px = x + across.getStepX() * side;
            int pz = z + across.getStepZ() * side;
            for (int y = floorY + 1; y < beamY; y++)
                grid.set(px, y, pz, WOOD_FENCE);
            grid.set(px, beamY, pz, FRAME, across);
        }
        grid.set(x, beamY, z, GUST, wind);
        if (random.nextBoolean())
            grid.set(x, beamY - 1, z, BELL, wind);
        yokes.add(new Yoke(x, beamY, z, wind));
    }

    private boolean clearOfYokes(int x, int y, int z)
    {
        for (var other : yokes)
        {
            if (Math.abs(other.x() - x) + Math.abs(other.y() - y) + Math.abs(other.z() - z) < YOKE_SPACING)
                return false;
        }
        return true;
    }
}
