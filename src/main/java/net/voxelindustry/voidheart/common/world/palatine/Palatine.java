package net.voxelindustry.voidheart.common.world.palatine;

/**
 * The measures of the palatine dimension. Galleries run as endless lanes along both axes, one band of them per row and per column of nodes, and cross at each node, which is either a nave crossing or a well. Everything is drawn from the seed and positions alone, so any block can be worked out without its neighbours.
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

    /** Lanes keep their walls within this many blocks of their row or column's line. */
    public static final int BAND = 64;

    /** A gallery is a whole number of storeys tall, its floor on a storey line, so stacked and crossing galleries share decks cleanly. */
    public static final int STOREY = 32;
    public static final int MIN_STOREY = -6;
    public static final int MAX_STOREY = 8;
    public static final int DECK = 3;
    public static final int WALL = 4;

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
