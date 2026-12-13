package net.voxelindustry.voidheart.common.invasion.cannon;

/**
 * How a Contravoid Cannon's barrel turns toward its target: the yaw and pitch a target asks for, and a tick of slewing toward them at the barrel's pace,
 * the yaw the short way round. Angles in degrees: yaw 0 looks south and turns toward the west as Minecraft's does, pitch 0 looks level and 90 straight up.
 * Pure, so it is unit tested.
 */
public final class CannonAim
{
    // The barrel never drops below level nor tips past straight up
    public static final float LOWEST  = 0;
    public static final float HIGHEST = 90;

    private CannonAim()
    {
    }

    /**
     * {yaw, pitch} toward a target, as an offset from the barrel's pivot.
     */
    public static float[] toward(double dx, double dy, double dz)
    {
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        return new float[] { wrap(yaw), Math.clamp(pitch, LOWEST, HIGHEST) };
    }

    /**
     * {yaw, pitch} a tick on from where the barrel points toward where it should, turning at most so far each way.
     */
    public static float[] slew(float yaw, float pitch, float wantYaw, float wantPitch, float step)
    {
        float turn = wrap(wantYaw - yaw);
        float newYaw = wrap(yaw + Math.clamp(turn, -step, step));
        float newPitch = pitch + Math.clamp(wantPitch - pitch, -step, step);
        return new float[] { newYaw, Math.clamp(newPitch, LOWEST, HIGHEST) };
    }

    /**
     * Whether the barrel points within so many degrees of where it should.
     */
    public static boolean onTarget(float yaw, float pitch, float wantYaw, float wantPitch, float within)
    {
        return Math.abs(wrap(wantYaw - yaw)) <= within && Math.abs(wantPitch - pitch) <= within;
    }

    /**
     * An angle brought within -180 to 180.
     */
    public static float wrap(float degrees)
    {
        float wrapped = degrees % 360;
        if (wrapped >= 180)
            wrapped -= 360;
        if (wrapped < -180)
            wrapped += 360;
        return wrapped;
    }
}
