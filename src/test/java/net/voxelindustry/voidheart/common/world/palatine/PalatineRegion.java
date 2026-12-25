package net.voxelindustry.voidheart.common.world.palatine;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

/**
 * The halls, or a prototype of them, painted chunk by chunk as they are read, sections of nothing but air left out, for walking and sighting through without a game.
 */
final class PalatineRegion
{
    private static final int SECTIONS = Palatine.HEIGHT / 16;
    private static final byte AIR = (byte) PalatineMaterial.AIR.ordinal();

    /** Writes the chunk whose lowest corner is at blockX, blockZ into a buffer laid out by {@link CellPlan#index}. */
    interface Painter
    {
        void paint(int blockX, int blockZ, byte[] column);
    }

    private final long seed;
    private final Painter painter;
    private final Long2ObjectOpenHashMap<byte[][]> chunks = new Long2ObjectOpenHashMap<>();
    private final byte[] column = new byte[16 * 16 * Palatine.HEIGHT];
    private long lastKey = Long.MIN_VALUE;
    private byte[][] last;

    PalatineRegion(long seed)
    {
        this(seed, (blockX, blockZ, column) -> PalatinePlans.paintChunk(seed, blockX, blockZ, column));
    }

    PalatineRegion(long seed, Painter painter)
    {
        this.seed = seed;
        this.painter = painter;
    }

    long seed()
    {
        return seed;
    }

    PalatineMaterial get(int x, int y, int z)
    {
        if (y < Palatine.MIN_Y || y > Palatine.MAX_Y)
            return PalatineMaterial.AIR;
        var sections = chunk(x >> 4, z >> 4);
        var section = sections[(y - Palatine.MIN_Y) >> 4];
        if (section == null)
            return PalatineMaterial.AIR;
        return PalatineMaterial.of(section[((y & 15) << 8) | ((z & 15) << 4) | (x & 15)]);
    }

    /** Whether the 16-block section holding this block is nothing but air, so a ray can pass it whole. */
    boolean isEmptySection(int x, int y, int z)
    {
        if (y < Palatine.MIN_Y || y > Palatine.MAX_Y)
            return true;
        return chunk(x >> 4, z >> 4)[(y - Palatine.MIN_Y) >> 4] == null;
    }

    boolean isAir(int x, int y, int z)
    {
        return get(x, y, z).isAir();
    }

    boolean canStand(int x, int y, int z)
    {
        return get(x, y - 1, z).isGround() && isAir(x, y, z) && isAir(x, y + 1, z);
    }

    private byte[][] chunk(int chunkX, int chunkZ)
    {
        long key = ((long) chunkX << 32) ^ (chunkZ & 0xFFFFFFFFL);
        if (key == lastKey)
            return last;
        var sections = chunks.get(key);
        if (sections == null)
        {
            sections = paint(chunkX, chunkZ);
            chunks.put(key, sections);
        }
        lastKey = key;
        last = sections;
        return sections;
    }

    private byte[][] paint(int chunkX, int chunkZ)
    {
        painter.paint(chunkX << 4, chunkZ << 4, column);
        var sections = new byte[SECTIONS][];
        for (int section = 0; section < SECTIONS; section++)
        {
            int start = section * 4096;
            boolean empty = true;
            for (int i = start; i < start + 4096 && empty; i++)
                empty = column[i] == AIR;
            if (empty)
                continue;
            var data = new byte[4096];
            System.arraycopy(column, start, data, 0, 4096);
            sections[section] = data;
        }
        return sections;
    }
}
