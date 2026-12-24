package net.voxelindustry.voidheart.common.content.palatine.seneschal;

/**
 * The stair the High Seneschal's arm makes as it lies down along its statue's side of the processional, from the floor to the shelf its other arm makes before the
 * chest, a tread for every block of rise. In its statue's own frame. Pure and unit tested.
 */
public final class ArmRamp
{
    /** The lane it lies in, out from the wall, clear of the plinth. */
    public static final int LANE = 19, WIDE = 5;
    /** The shelf's top block, how far it runs to either side and how far out it reaches from the chest. */
    public static final int SHELF = 60, SHELF_HALF = 9, SHELF_FROM = 14;
    /** How many blocks thick arm and shelf are under what is trodden. */
    private static final int THICK = 2;
    /** How many blocks stand clear over what is trodden. */
    private static final int HEADROOM = 3;
    /** The furthest it reaches along the way from its statue's middle, its hand not counted. */
    public static final int FAR = SHELF_HALF + SHELF + 1;

    public enum Piece
    {
        STONE,
        /** A tread, climbing toward the statue's middle. */
        TREAD
    }

    @FunctionalInterface
    public interface Cells
    {
        void at(int u, int c, int y, Piece piece);
    }

    @FunctionalInterface
    public interface Open
    {
        boolean at(int u, int c, int y);
    }

    private ArmRamp()
    {
    }

    /** How far along the way tread {@code n} lies, 0 the uppermost, on a side, 1 or -1. */
    public static int along(int tread, int side)
    {
        return side > 0 ? SHELF_HALF + tread : -SHELF_HALF - 1 - tread;
    }

    /** Every block of it, laid to a side, from the chest outward. */
    public static void cells(int side, Cells out)
    {
        for (int u = -SHELF_HALF; u < SHELF_HALF; u++)
        {
            for (int c = SHELF_FROM; c < LANE + WIDE; c++)
            {
                for (int down = 0; down < THICK; down++)
                    out.at(u, c, SHELF - down, Piece.STONE);
            }
        }
        for (int tread = 0; tread <= SHELF; tread++)
        {
            int y = SHELF - tread;
            for (int c = LANE; c < LANE + WIDE; c++)
            {
                out.at(along(tread, side), c, y, Piece.TREAD);
                for (int down = 1; down <= THICK && y - down >= 0; down++)
                    out.at(along(tread, side), c, y - down, Piece.STONE);
            }
        }
    }

    /** Whether it can be laid to a side: whether every block of it, and the room one needs over each tread, is open. */
    public static boolean isClear(int side, Open open)
    {
        boolean[] clear = { true };
        cells(side, (u, c, y, piece) -> {
            clear[0] = clear[0] && open.at(u, c, y);
            if (piece == Piece.TREAD || y == SHELF)
            {
                for (int up = 1; up <= HEADROOM && clear[0]; up++)
                    clear[0] = open.at(u, c, y + up);
            }
        });
        return clear[0];
    }

    /** How high one stands on it at a place of its statue's frame, NaN off it. */
    public static double top(double u, double c, int side)
    {
        if (c < SHELF_FROM || c > LANE + WIDE)
            return Double.NaN;
        if (Math.abs(u) <= SHELF_HALF)
            return SHELF + 1;
        double past = u * side - SHELF_HALF;
        return c < LANE || past < 0 || past > SHELF + 1 ? Double.NaN : SHELF + 1 - Math.floor(past);
    }
}
