package net.voxelindustry.voidheart.common.world.palatine;

import java.util.ArrayList;
import java.util.List;

/**
 * Everything written in one node's cell, as boxes in the order they are written, bucketed by chunk, and the spaces, flights and sealed doors that meet
 * it. Features crossing into a neighbour's cell are worked out by both cells and cut at the edge, so the two agree.
 */
public final class CellPlan
{
    private static final int CHUNKS = Palatine.CHUNKS_PER_CELL;
    private static final int CHUNK = 16;
    private static final int LAYER = CHUNK * CHUNK;

    public final NodePos node;
    public final List<PlanBox> boxes;
    /** Where a player can stand, feet position, to arrive at and to test from. */
    public final List<Spot> spots;
    public final List<Flight> flights;
    public final List<SealedDoor> doors;
    /** Every space but the tiers that meets the cell, as left once the floors no way joins are left out. */
    public final List<PalatineVolumes.Volume> spaces;
    /** The figures of living metal whose front stands in the cell. */
    public final List<Sleeper> sleepers;
    /** The reliquaries whose case stands in the cell. */
    public final List<Reliquary.Site> reliquaries;
    /** The steles that hold more to read, whose middle stands in the cell. */
    public final List<HighStele> steles;
    /** The balances of which a pan hangs in the cell. */
    public final List<Balance> balances;
    private final int[][] buckets;

    /**
     * @param kindOf what the spot stands on: a floor, a gallery, a bridge or ring hung in another space, a flight's top, a span over a cut
     */
    public record Spot(int x, int y, int z, String kindOf)
    {
    }

    /**
     * A flight of stairs, for checking its treads: tread {@code t} of {@code rise} lies at ({@code x + t * dx}, {@code y + t}, {@code z + t * dz}) and runs {@code width} blocks along ({@code sideX}, {@code sideZ}).
     */
    public record Flight(int x, int y, int z, int dx, int dz, int width, int sideX, int sideZ, int rise)
    {
        public int treadX(int tread, int across)
        {
            return x + tread * dx + across * sideX;
        }

        public int treadZ(int tread, int across)
        {
            return z + tread * dz + across * sideZ;
        }
    }

    CellPlan(NodePos node, List<PlanBox> boxes, List<Spot> spots, List<Flight> flights, List<SealedDoor> doors, List<PalatineVolumes.Volume> spaces, List<Sleeper> sleepers,
            List<Reliquary.Site> reliquaries, List<HighStele> steles, List<Balance> balances)
    {
        this.node = node;
        this.boxes = List.copyOf(boxes);
        this.spots = List.copyOf(spots);
        this.flights = List.copyOf(flights);
        this.doors = List.copyOf(doors);
        this.spaces = List.copyOf(spaces);
        this.sleepers = List.copyOf(sleepers);
        this.reliquaries = List.copyOf(reliquaries);
        this.steles = List.copyOf(steles);
        this.balances = List.copyOf(balances);
        buckets = bucket(node, this.boxes);
    }

    private static int[][] bucket(NodePos node, List<PlanBox> boxes)
    {
        var lists = new ArrayList<List<Integer>>(CHUNKS * CHUNKS);
        for (int i = 0; i < CHUNKS * CHUNKS; i++)
            lists.add(new ArrayList<>());
        for (int index = 0; index < boxes.size(); index++)
        {
            var box = boxes.get(index);
            int chunkX0 = (box.minX() - node.minX()) >> 4;
            int chunkX1 = (box.maxX() - node.minX()) >> 4;
            int chunkZ0 = (box.minZ() - node.minZ()) >> 4;
            int chunkZ1 = (box.maxZ() - node.minZ()) >> 4;
            for (int chunkZ = chunkZ0; chunkZ <= chunkZ1; chunkZ++)
            {
                for (int chunkX = chunkX0; chunkX <= chunkX1; chunkX++)
                    lists.get(chunkZ * CHUNKS + chunkX).add(index);
            }
        }
        var buckets = new int[CHUNKS * CHUNKS][];
        for (int i = 0; i < buckets.length; i++)
            buckets[i] = lists.get(i).stream().mapToInt(Integer::intValue).toArray();
        return buckets;
    }

    private int[] bucketOf(int x, int z)
    {
        int chunkX = (x - node.minX()) >> 4;
        int chunkZ = (z - node.minZ()) >> 4;
        return buckets[chunkZ * CHUNKS + chunkX];
    }

    /** Index of a block in a chunk's column buffer, as {@link #paintChunk} fills it. */
    public static int index(int localX, int y, int localZ)
    {
        return (y - Palatine.MIN_Y) * LAYER + localZ * CHUNK + localX;
    }

    /**
     * Writes the chunk whose lowest corner is at blockX, blockZ, which must lie in this cell, into a buffer of {@code 16 * 16 * HEIGHT} material ordinals laid out by {@link #index}.
     */
    public void paintChunk(int blockX, int blockZ, byte[] column)
    {
        java.util.Arrays.fill(column, (byte) PalatineMaterial.AIR.ordinal());
        for (int index : bucketOf(blockX, blockZ))
        {
            var box = boxes.get(index);
            int x0 = Math.max(box.minX(), blockX) - blockX;
            int x1 = Math.min(box.maxX(), blockX + 15) - blockX;
            int z0 = Math.max(box.minZ(), blockZ) - blockZ;
            int z1 = Math.min(box.maxZ(), blockZ + 15) - blockZ;
            if (x0 > x1 || z0 > z1)
                continue;
            byte value = (byte) box.material().ordinal();
            int mode = box.mode();
            for (int y = box.minY(); y <= box.maxY(); y++)
            {
                for (int z = z0; z <= z1; z++)
                {
                    int row = index(0, y, z);
                    for (int x = x0; x <= x1; x++)
                    {
                        if (mode == PlanBox.SET)
                            column[row + x] = value;
                        else
                            column[row + x] = (byte) box.over(PalatineMaterial.of(column[row + x])).ordinal();
                    }
                }
            }
        }
    }

    /** What stands at one block of this cell, the same as {@link #paintChunk} writes there. */
    public PalatineMaterial materialAt(int x, int y, int z)
    {
        var material = PalatineMaterial.AIR;
        for (int index : bucketOf(x, z))
        {
            var box = boxes.get(index);
            if (box.contains(x, y, z))
                material = box.over(material);
        }
        return material;
    }
}
