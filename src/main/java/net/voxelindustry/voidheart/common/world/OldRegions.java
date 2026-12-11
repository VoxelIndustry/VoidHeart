package net.voxelindustry.voidheart.common.world;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The region files the Daedalus had when a world first started with some change to what it generates, so that what was already there keeps
 * its old layout. The list is made once and kept beside the world under a name of the change's own, so the answer never changes.
 */
public final class OldRegions
{
    public static final int REGION_BLOCKS = 512;

    private static final Pattern REGION = Pattern.compile("r\\.(-?\\d+)\\.(-?\\d+)\\.mca");

    private OldRegions()
    {
    }

    /**
     * Reads the list kept under that name, or lists the Daedalus' regions now and keeps them when the world has none yet.
     *
     * @throws IOException when the list can't be read or written, in which case nothing is known of what was there before
     */
    public static Set<Long> load(MinecraftServer server, String fileName) throws IOException
    {
        var file = server.getWorldPath(LevelResource.ROOT).resolve(fileName);
        if (Files.exists(file))
            return read(file);
        var regions = list(DimensionType.getStorageFolder(VoidDaedalus.WORLD_KEY, server.getWorldPath(LevelResource.ROOT)).resolve("region"));
        write(file, regions);
        return regions;
    }

    /** @return whether a box of blocks reaches into any of the regions */
    public static boolean touches(Set<Long> regions, int minX, int minZ, int maxX, int maxZ)
    {
        if (regions.isEmpty())
            return false;
        for (int rz = Math.floorDiv(minZ, REGION_BLOCKS); rz <= Math.floorDiv(maxZ, REGION_BLOCKS); rz++)
            for (int rx = Math.floorDiv(minX, REGION_BLOCKS); rx <= Math.floorDiv(maxX, REGION_BLOCKS); rx++)
                if (regions.contains(key(rx, rz)))
                    return true;
        return false;
    }

    public static Set<Long> list(Path folder) throws IOException
    {
        var regions = new HashSet<Long>();
        if (!Files.isDirectory(folder))
            return regions;
        try (var files = Files.list(folder))
        {
            for (var path : (Iterable<Path>) files::iterator)
            {
                var match = REGION.matcher(path.getFileName().toString());
                if (match.matches() && Files.size(path) > 0)
                    regions.add(key(Integer.parseInt(match.group(1)), Integer.parseInt(match.group(2))));
            }
        }
        return regions;
    }

    private static Set<Long> read(Path file) throws IOException
    {
        var tag = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
        var regions = new HashSet<Long>();
        for (long key : tag.getLongArray("old_regions").orElseThrow(() -> new IOException(file + " holds no list of old regions")))
            regions.add(key);
        return regions;
    }

    private static void write(Path file, Set<Long> regions) throws IOException
    {
        var tag = new CompoundTag();
        tag.putLongArray("old_regions", regions.stream().mapToLong(Long::longValue).toArray());
        NbtIo.writeCompressed(tag, file);
    }

    public static long key(int x, int z)
    {
        return (long) x << 32 | z & 0xFFFFFFFFL;
    }
}
