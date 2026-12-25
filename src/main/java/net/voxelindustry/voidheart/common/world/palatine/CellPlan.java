package net.voxelindustry.voidheart.common.world.palatine;

import java.util.ArrayList;
import java.util.List;
import java.util.function.LongPredicate;

/**
 * Everything written in one node's cell, as boxes in the order they are written, bucketed by chunk, and the spaces, flights and sealed doors that meet
 * it. Features crossing into a neighbour's cell are worked out by both cells and cut at the edge, so the two agree.
 */
public final class CellPlan
{
    private static final int CHUNKS = Palatine.CHUNKS_PER_CELL;
    private static final int CHUNK = 16;
    private static final int LAYER = CHUNK * CHUNK;
    private static final LongPredicate NONE_MENDED = site -> false;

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
    /** The processionals' colossi whose middle stands in the cell. */
    public final List<Statue> statues;
    /** The Kernacian sites whose hall or whose pylons' fields meet the cell. */
    public final List<WreckSite> sites;
    /** What the machines broke and left, written over the halls until their site is mended. */
    private final List<PlanBox> ruins;
    /** The site each box of the ruins belongs to, by its place in {@link #sites}. */
    private final int[] ruinOf;
    private final int[][] buckets;
    private final int[][] ruinBuckets;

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
            List<Reliquary.Site> reliquaries, List<HighStele> steles, List<Balance> balances, List<Statue> statues, List<WreckSite> sites,
            List<List<PlanBox>> ruinsOfSites)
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
        this.statues = List.copyOf(statues);
        this.sites = List.copyOf(sites);
        var ruins = new ArrayList<PlanBox>();
        var owners = new ArrayList<Integer>();
        for (int site = 0; site < ruinsOfSites.size(); site++)
        {
            for (var box : ruinsOfSites.get(site))
            {
                ruins.add(box);
                owners.add(site);
            }
        }
        this.ruins = List.copyOf(ruins);
        ruinOf = owners.stream().mapToInt(Integer::intValue).toArray();
        buckets = bucket(node, this.boxes);
        ruinBuckets = bucket(node, this.ruins);
    }

    /** A cell holding nothing but these boxes, cut to it, and spots. */
    static CellPlan of(NodePos node, List<PlanBox> boxes, List<Spot> spots)
    {
        var within = boxes.stream().map(box -> box.clip(node.minX(), node.minZ(), node.maxX(), node.maxZ())).filter(java.util.Objects::nonNull).toList();
        return new CellPlan(node, within, spots, List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of());
    }

    static CellPlan bare(NodePos node)
    {
        return of(node, List.of(), List.of());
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

    private int bucketOf(int x, int z)
    {
        int chunkX = (x - node.minX()) >> 4;
        int chunkZ = (z - node.minZ()) >> 4;
        return chunkZ * CHUNKS + chunkX;
    }

    @FunctionalInterface
    public interface Chunks
    {
        void at(int chunkX, int chunkZ);
    }

    /** Every chunk of the cell the machines of a site broke or left something in, or one of its fields reaches. */
    public void chunksOf(long id, Chunks out)
    {
        int owner = -1;
        for (int i = 0; i < sites.size(); i++)
        {
            if (sites.get(i).id() == id)
                owner = i;
        }
        if (owner < 0)
            return;
        var site = sites.get(owner);
        for (int bucket = 0; bucket < ruinBuckets.length; bucket++)
        {
            int chunkX = (node.minX() >> 4) + bucket % CHUNKS, chunkZ = (node.minZ() >> 4) + bucket / CHUNKS;
            boolean touched = site.meets(chunkX << 4, Palatine.MIN_Y, chunkZ << 4, (chunkX << 4) + 15, Palatine.MAX_Y, (chunkZ << 4) + 15);
            for (int index : ruinBuckets[bucket])
                touched |= ruinOf[index] == owner;
            if (touched)
                out.at(chunkX, chunkZ);
        }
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
        paintChunk(blockX, blockZ, column, NONE_MENDED);
    }

    /** The same, with the sites given by their ids as the halls had them before the machines came. */
    public void paintChunk(int blockX, int blockZ, byte[] column, LongPredicate mended)
    {
        java.util.Arrays.fill(column, (byte) PalatineMaterial.AIR.ordinal());
        int bucket = bucketOf(blockX, blockZ);
        for (int index : buckets[bucket])
            paint(boxes.get(index), blockX, blockZ, column);
        for (int index : ruinBuckets[bucket])
        {
            if (!mended.test(sites.get(ruinOf[index]).id()))
                paint(ruins.get(index), blockX, blockZ, column);
        }
        for (var site : sites)
        {
            if (mended.test(site.id()))
                continue;
            for (var pylon : site.pylons())
                darken(pylon, blockX, blockZ, column);
        }
    }

    private static void paint(PlanBox box, int blockX, int blockZ, byte[] column)
    {
        int x0 = Math.max(box.minX(), blockX) - blockX;
        int x1 = Math.min(box.maxX(), blockX + 15) - blockX;
        int z0 = Math.max(box.minZ(), blockZ) - blockZ;
        int z1 = Math.min(box.maxZ(), blockZ + 15) - blockZ;
        if (x0 > x1 || z0 > z1)
            return;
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

    /** Puts out whatever of the halls' light a pylon's field holds in a chunk. */
    private static void darken(WreckSite.Pylon pylon, int blockX, int blockZ, byte[] column)
    {
        int reach = WreckSite.Pylon.REACH;
        int core = pylon.y() + WreckSite.Pylon.CORE;
        int y0 = Math.max(core - reach, Palatine.MIN_Y);
        int y1 = Math.min(core + reach, Palatine.MAX_Y);
        if (!pylon.meets(blockX, y0, blockZ, blockX + 15, y1, blockZ + 15))
            return;
        for (int y = y0; y <= y1; y++)
        {
            for (int z = 0; z < CHUNK; z++)
            {
                int row = index(0, y, z);
                for (int x = 0; x < CHUNK; x++)
                {
                    var material = PalatineMaterial.of(column[row + x]);
                    var dead = material.dead();
                    if (dead != material && pylon.holds(blockX + x, y, blockZ + z))
                        column[row + x] = (byte) dead.ordinal();
                }
            }
        }
    }

    /** What stands at one block of this cell, the same as {@link #paintChunk} writes there. */
    public PalatineMaterial materialAt(int x, int y, int z)
    {
        return materialAt(x, y, z, NONE_MENDED);
    }

    public PalatineMaterial materialAt(int x, int y, int z, LongPredicate mended)
    {
        var material = PalatineMaterial.AIR;
        int bucket = bucketOf(x, z);
        for (int index : buckets[bucket])
        {
            var box = boxes.get(index);
            if (box.contains(x, y, z))
                material = box.over(material);
        }
        for (int index : ruinBuckets[bucket])
        {
            var box = ruins.get(index);
            if (box.contains(x, y, z) && !mended.test(sites.get(ruinOf[index]).id()))
                material = box.over(material);
        }
        if (material.dead() == material)
            return material;
        for (var site : sites)
        {
            if (site.holds(x, y, z) && !mended.test(site.id()))
                return material.dead();
        }
        return material;
    }
}
