package net.voxelindustry.voidheart.common.world.palatine;

import it.unimi.dsi.fastutil.ints.IntArrayList;

/**
 * The Seat over the halls, seen far beyond every cell on one bearing and never nearer, so it is the maze's compass: a
 * block throne facing back toward whoever looks, on a stepped dais rising out of the abyss, its tall back holding an
 * empty socket ringed in light. It is built here in {@link #UNIT}-block units, its front toward local -z, in quads laid
 * out as {@link HorizonForm.Form#quads} are.
 */
public final class PalatineSeat
{
    /** Blocks to a unit of the shape. */
    public static final int UNIT = 44;
    /** How far off it stands, in blocks, past the horizon's last cell. */
    public static final int DISTANCE = 24_000;
    private static final long BEARING_SALT = 0x5EA7BEA21L;

    // Light steps, as HorizonForm.GLOW_LEVELS counts them
    private static final int SOCKET = 7;
    private static final int BACK_LINES = 6;
    private static final int EDGES = 5;
    private static final int STEP_BANDS = 5;
    private static final int PLINTH_BANDS = 3;

    /** The seat's boxes in units, {x0, y0, z0, x1, y1, z1, light}, high corners exclusive: x across it, y up, z back from its front, which faces the halls. */
    private static final int[][] SHAPE = {
            // Plinth, falling far into the abyss, then three dais steps
            { -130, -220, -30, 130, -70, 160, 0 },
            { -112, -70, -16, 112, -50, 150, 0 },
            { -96, -50, -4, 96, -34, 140, 0 },
            { -82, -34, 8, 82, -20, 130, 0 },
            { -126, -102, -32, 126, -100, -30, PLINTH_BANDS },
            { -126, -142, -32, 126, -140, -30, PLINTH_BANDS },
            { -126, -182, -32, 126, -180, -30, PLINTH_BANDS },
            { -112, -62, -18, 112, -60, -16, STEP_BANDS },
            { -96, -44, -6, 96, -42, -4, STEP_BANDS },
            { -82, -29, 6, 82, -27, 8, STEP_BANDS },
            // Seat and arms
            { -52, -20, 30, 52, 22, 118, 0 },
            { -80, -20, 24, -52, 52, 118, 0 },
            { 52, -20, 24, 80, 52, 118, 0 },
            { -72, 30, 22, -60, 40, 24, STEP_BANDS },
            { 60, 30, 22, 72, 40, 24, STEP_BANDS },
            // The tall back between its piers, stepping in at the top
            { -58, 22, 96, 58, 250, 122, 0 },
            { -80, -20, 100, -58, 215, 124, 0 },
            { 58, -20, 100, 80, 215, 124, 0 },
            { -46, 250, 98, 46, 284, 120, 0 },
            { -30, 284, 100, 30, 310, 118, 0 },
            { -14, 310, 102, 14, 330, 116, 0 },
            { -56, 24, 94, -53, 246, 96, BACK_LINES },
            { 53, 24, 94, 56, 246, 96, BACK_LINES },
            { -53, 100, 94, 53, 104, 96, PLINTH_BANDS },
            // Its outline drawn in light, so its shape reads against the black above the horizon
            { -80, -20, 98, -77, 211, 100, EDGES },
            { 77, -20, 98, 80, 211, 100, EDGES },
            { -80, 211, 98, -58, 215, 100, EDGES },
            { 58, 211, 98, 80, 215, 100, EDGES },
            { -58, 246, 94, 58, 250, 96, EDGES },
            { -46, 280, 96, 46, 284, 98, EDGES },
            { -30, 306, 98, 30, 310, 100, EDGES },
            { -14, 326, 100, 14, 330, 102, BACK_LINES },
            { -80, 48, 22, -52, 52, 24, STEP_BANDS },
            { 52, 48, 22, 80, 52, 24, STEP_BANDS },
            { -52, 18, 28, 52, 22, 30, STEP_BANDS },
            // The empty socket: a ring of light with the dark back showing through it
            { -22, 186, 92, 22, 191, 96, SOCKET },
            { -22, 148, 92, 22, 153, 96, SOCKET },
            { -22, 153, 92, -17, 186, 96, SOCKET },
            { 17, 153, 92, 22, 186, 96, SOCKET },
    };

    private static final int[] QUADS = build();

    private PalatineSeat()
    {
    }

    /**
     * The bearing it lies on from anywhere in the halls, in radians clockwise from north, drawn from the key: always along one of the plan's axes, so
     * the halls are laid square to it and a processional's mouth frames it.
     */
    public static double bearing(long key)
    {
        return quarter(key) * Math.PI / 2;
    }

    /** Which of the four ways it lies: 0 north, 1 east, 2 south, 3 west. */
    public static int quarter(long key)
    {
        return (int) Math.floor(PalatineRandom.unit(PalatineRandom.hash(key, BEARING_SALT)) * 4) & 3;
    }

    /** The plan's axis it lies along, {@link PalatineVolumes#X} or {@link PalatineVolumes#Z}. */
    public static int axis(long key)
    {
        return quarter(key) % 2 == 1 ? PalatineVolumes.X : PalatineVolumes.Z;
    }

    /** Which way along {@link #axis} it lies, 1 or -1. */
    public static int sense(long key)
    {
        int quarter = quarter(key);
        return quarter == 1 || quarter == 2 ? 1 : -1;
    }

    public static int[] quads()
    {
        return QUADS.clone();
    }

    /** A copy of the seat's boxes, as {@link #SHAPE} holds them. */
    public static int[][] shape()
    {
        var shape = new int[SHAPE.length][];
        for (int index = 0; index < SHAPE.length; index++)
            shape[index] = SHAPE[index].clone();
        return shape;
    }

    private static int[] build()
    {
        var quads = new IntArrayList();
        for (int[] box : SHAPE)
            box(quads, box[0], box[1], box[2], box[3], box[4], box[5], box[6]);
        return quads.toIntArray();
    }

    /** All six faces of a box, high corner exclusive, each lit to one step. */
    private static void box(IntArrayList quads, int x0, int y0, int z0, int x1, int y1, int z1, int light)
    {
        quad(quads, 0, x0, y0, z0, x1, y0, z1, light);
        quad(quads, 1, x0, y1, z0, x1, y1, z1, light);
        quad(quads, 2, x0, y0, z0, x1, y1, z0, light);
        quad(quads, 3, x0, y0, z1, x1, y1, z1, light);
        quad(quads, 4, x0, y0, z0, x0, y1, z1, light);
        quad(quads, 5, x1, y0, z0, x1, y1, z1, light);
    }

    private static void quad(IntArrayList quads, int face, int x0, int y0, int z0, int x1, int y1, int z1, int light)
    {
        quads.add(face);
        quads.add(x0);
        quads.add(y0);
        quads.add(z0);
        quads.add(x1);
        quads.add(y1);
        quads.add(z1);
        quads.add(light);
    }
}
