package net.voxelindustry.voidheart.common.content.palace;

import net.minecraft.core.Direction;

/**
 * Which way a falling gate sends whoever stands under it. Pure, so it is unit tested.
 */
public final class PortcullisShove
{
    /** How far past the bars a shoved creature's side lands, so it stands clear of them. */
    public static final double MARGIN = 0.05;

    private PortcullisShove()
    {
    }

    /**
     * @param at     where the creature's middle stands along the doorway's axis
     * @param middle the bars' line along that axis
     * @param facing the way through the doorway
     * @return 1 or -1 along the doorway's axis: the side the creature's middle stands on, or the way into the room when it stands right on the bars' line
     */
    public static double side(double at, double middle, Direction facing)
    {
        if (at > middle)
            return 1;
        if (at < middle)
            return -1;
        return facing.getAxisDirection().getStep();
    }

    /**
     * @return where along the doorway's axis the creature's middle lands, clear of the bars by {@link #MARGIN}
     */
    public static double landing(double at, double middle, Direction facing, double width)
    {
        return middle + side(at, middle, facing) * (0.5 + width / 2 + MARGIN);
    }

    /**
     * @return the landing on the other side of the bars, for when the side the creature stands on is blocked
     */
    public static double otherSide(double landing, double middle)
    {
        return 2 * middle - landing;
    }
}
