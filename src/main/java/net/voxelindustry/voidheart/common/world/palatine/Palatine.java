package net.voxelindustry.voidheart.common.world.palatine;

/**
 * The measures of the palatine dimension. Its spaces are scattered over an endless plane and cut through one another (see {@link PalatineVolumes});
 * the plane is laid in cells round nodes {@link #PITCH} apart. Everything is drawn from the key and positions alone, so any block can be worked out
 * without its neighbours.
 */
public final class Palatine
{
    public static final int MIN_Y = -384;
    public static final int HEIGHT = 768;
    public static final int MAX_Y = MIN_Y + HEIGHT - 1;

    /** Blocks between nodes. Cells are centred on nodes, and both this and its half are whole chunks, so a chunk lies in one cell. */
    public static final int PITCH = 320;
    public static final int HALF = PITCH / 2;
    public static final int CHUNKS_PER_CELL = PITCH / 16;

    /** Every space is a whole number of storeys tall, its floor on a storey line, so stacked and crossing spaces share decks cleanly. */
    public static final int STOREY = 32;
    public static final int DECK = 3;
    public static final int WALL = 4;

    /** The grid the piers holding up hung floors stand on, whatever cell they are in, each with its middle on a crossing. */
    public static final int DECK_PIER_GRID = 48;

    /** Nothing walkable is laid below this: the abyss holds only piers and conduits. */
    public static final int ABYSS_TOP = -256;

    private static final long KEY_SALT = 0x5EA7_0F_4A11L;

    private Palatine()
    {
    }

    /**
     * What the halls are planned from: drawn from the world seed but never giving it back, so the server can send it to
     * clients for the horizon without handing out the seed.
     */
    public static long key(long worldSeed)
    {
        return PalatineRandom.hash(worldSeed, KEY_SALT);
    }

    public static int floorY(int storey)
    {
        return storey * STOREY;
    }

    /** The node whose cell holds this column. */
    public static int nodeOf(int coordinate)
    {
        return Math.floorDiv(coordinate + HALF, PITCH);
    }

    public static int cellMin(int node)
    {
        return node * PITCH - HALF;
    }

    public static int cellMax(int node)
    {
        return cellMin(node) + PITCH - 1;
    }
}
