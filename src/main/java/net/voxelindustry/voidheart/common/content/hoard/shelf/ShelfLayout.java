package net.voxelindustry.voidheart.common.content.hoard.shelf;

import net.minecraft.core.Direction;

/**
 * Where a Hoard Shelf's four places lie: two boards of two, seen from the front, numbered left to right and top to bottom. All in pixels, across from the
 * viewer's left and up from the shelf's foot. Its models, its clicks and its render share these. Pure, so it is unit tested.
 */
public final class ShelfLayout
{
    public static final int PLACES  = 4;
    public static final int COLUMNS = 2;

    /** How deep the shelf stands out from the wall behind it. */
    public static final int DEPTH = 8;
    /** How thick its boards, posts and back are. */
    public static final int WOOD  = 1;
    /** How far up each board's top lies; what stands on the upper one ends level with the block. */
    public static final int LOWER = WOOD;
    public static final int UPPER = 9;
    /** How tall and wide a place is. */
    public static final int CELL  = 7;

    /** What a click lands on that is no place, but the shelf itself. */
    public static final int NONE = -1;

    private ShelfLayout()
    {
    }

    /**
     * @param across how far right of the front's left edge, from 0 to 1
     * @param up     how far up, from 0 to 1
     * @return the place there, or {@link #NONE} on a board or post
     */
    public static int placeAt(double across, double up)
    {
        double x = across * 16;
        double y = up * 16;
        if (x < WOOD || x > 16 - WOOD)
            return NONE;
        int column = x < 8 ? 0 : 1;
        if (y >= UPPER)
            return column;
        return y >= LOWER && y < LOWER + CELL ? COLUMNS + column : NONE;
    }

    /** @return how far right of the front's left edge the middle of a place lies, from 0 to 1 */
    public static double across(int place)
    {
        return (WOOD + CELL * (place % COLUMNS + 0.5)) / 16;
    }

    /** @return how far up the board under a place lies, from 0 to 1 */
    public static double floor(int place)
    {
        return (place < COLUMNS ? UPPER : LOWER) / 16D;
    }

    /** @return how far behind the front side of its block the middle of the boards lies, from 0 to 1 */
    public static double behind()
    {
        return 1 - (WOOD + (DEPTH - WOOD) / 2D) / 16;
    }

    /**
     * @param facing the way the front looks
     * @param x      where the front was hit within the block, eastward from 0 to 1
     * @param z      the same, southward
     * @return how far right of its left edge that is, seen from before it
     */
    public static double acrossOf(Direction facing, double x, double z)
    {
        return switch (facing)
        {
            case NORTH -> 1 - x;
            case SOUTH -> x;
            case WEST -> z;
            default -> 1 - z;
        };
    }
}
