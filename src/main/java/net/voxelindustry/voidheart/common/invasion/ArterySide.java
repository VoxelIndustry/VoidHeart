package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * One of the eight sides a length of artery joins the next on: the four of its block's faces and the four of its corners, so a cord running aslant goes
 * corner to corner rather than in steps.
 */
public enum ArterySide implements StringRepresentable
{
    NORTH(0, -1),
    NORTH_EAST(1, -1),
    EAST(1, 0),
    SOUTH_EAST(1, 1),
    SOUTH(0, 1),
    SOUTH_WEST(-1, 1),
    WEST(-1, 0),
    NORTH_WEST(-1, -1);

    private final int dx;
    private final int dz;

    ArterySide(int dx, int dz)
    {
        this.dx = dx;
        this.dz = dz;
    }

    public int dx()
    {
        return dx;
    }

    public int dz()
    {
        return dz;
    }

    /**
     * Whether it joins on a corner.
     */
    public boolean isCorner()
    {
        return dx != 0 && dz != 0;
    }

    /**
     * Quarter turns clockwise, seen from above, from north for a face or from north east for a corner.
     */
    public int quarterTurns()
    {
        return ordinal() / 2;
    }

    /**
     * The side a step lies on, by the signs of its offsets; a step of nothing counts as north.
     */
    public static ArterySide of(int dx, int dz)
    {
        int sx = Integer.signum(dx), sz = Integer.signum(dz);
        for (var side : values())
            if (side.dx == sx && side.dz == sz)
                return side;
        return NORTH;
    }

    @Override
    public String getSerializedName()
    {
        return name().toLowerCase(Locale.ROOT);
    }
}
