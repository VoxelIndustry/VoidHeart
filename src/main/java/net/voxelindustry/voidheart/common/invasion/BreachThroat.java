package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.util.Mth;

/**
 * The gap in a breach's raft behind its tear where its lampreys come out of the water and go back to burst: a few columns of open water, inside the
 * ribcage but clear of the heart the core stands on and of the ribs' mounds, which never rise straight behind the tear. Fixed by the breach's facing.
 * Pure, so it is unit tested.
 */
public final class BreachThroat
{
    // How far behind the core its middle lies
    public static final float DISTANCE = 3.2F;

    private static final int[][] SPREAD = { { 0, 0 }, { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };

    private BreachThroat()
    {
    }

    /**
     * Its middle column, as an offset from the core: straight behind the tear's face.
     */
    public static int[] middle(float yaw)
    {
        float bearing = (float) Math.toRadians(yaw + 180);
        return new int[] { Math.round(-Mth.sin(bearing) * DISTANCE), Math.round(Mth.cos(bearing) * DISTANCE) };
    }

    /**
     * Whether a column, an offset from the core, lies in the throat, which the raft leaves open.
     */
    public static boolean holds(float yaw, int dx, int dz)
    {
        var middle = middle(yaw);
        for (var spread : SPREAD)
            if (dx == middle[0] + spread[0] && dz == middle[1] + spread[1])
                return true;
        return false;
    }
}
