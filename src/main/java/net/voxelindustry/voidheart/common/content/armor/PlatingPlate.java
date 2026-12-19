package net.voxelindustry.voidheart.common.content.armor;

import net.minecraft.util.Mth;

/**
 * The ablative plating's plates, numbered as the frame's model holds them, and which one a blow strikes.
 */
public final class PlatingPlate
{
    public static final int CHEST          = 0;
    public static final int RIGHT_SHOULDER = 1;
    public static final int LEFT_SHOULDER  = 2;

    /** How far off straight ahead, as a share of the way ahead, a blow must come to strike a shoulder plate instead of the chest's. */
    private static final double SIDE_SHARE  = 0.75;
    /** How far over the shoulders, as a share of the frame's height, a blow must come from to strike a shoulder plate whatever its side. */
    private static final double ABOVE_SHARE = 0.35;

    private PlatingPlate()
    {
    }

    /**
     * Which plate a blow coming from this offset strikes: a shoulder's when it comes well off to that side or from over the frame, the chest's otherwise.
     *
     * @param bodyYaw the frame's facing, in degrees as Minecraft keeps it
     * @param height  the frame's height, so "over the frame" scales with it
     */
    public static int facing(float bodyYaw, double dx, double dy, double dz, double height)
    {
        float yaw = bodyYaw * Mth.DEG_TO_RAD;
        double ahead = dx * -Mth.sin(yaw) + dz * Mth.cos(yaw);
        double right = dx * -Mth.cos(yaw) + dz * -Mth.sin(yaw);
        boolean above = dy > height * ABOVE_SHARE;
        if (!above && Math.abs(right) <= Math.abs(ahead) * SIDE_SHARE && ahead >= 0)
            return CHEST;
        if (Math.abs(right) < 1E-6)
            return CHEST;
        return right > 0 ? RIGHT_SHOULDER : LEFT_SHOULDER;
    }
}
