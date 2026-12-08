package net.voxelindustry.voidheart.common.content.theatre;

import net.minecraft.world.phys.Vec3;

/**
 * Where a limelight points at a given tick. It looks down past its yoke at {@link #PITCH_DEGREES} and swings its head to either side of the way it faces
 * in a slow arc, each lamp on its own phase from its position, so server and clients agree on the beam without any syncing. Harder dungeons sweep wider.
 */
public final class LimelightSweep
{
    public static final double PITCH_DEGREES = 32;
    public static final int PERIOD_TICKS = 180;
    public static final double BASE_SWING_DEGREES = 22;
    public static final double SWING_PER_DIFFICULTY = 7;
    /** Half the angle of the beam's cone. */
    public static final double HALF_ANGLE_DEGREES = 7;
    public static final double RANGE = 34;
    /** Where the beam leaves the lamp, in blocks from the block's centre along where it points. */
    public static final double LENS_OFFSET = 0.45;
    /** How high the head's pivot stands over the block's floor. */
    public static final double PIVOT_HEIGHT = 0.62;

    private LimelightSweep()
    {
    }

    public static double swingDegrees(int difficulty)
    {
        return BASE_SWING_DEGREES + SWING_PER_DIFFICULTY * Math.max(0, difficulty - 1);
    }

    /** A phase of the lamp's own from its position, so neighbouring lamps don't swing in step. */
    public static double phase(long seed)
    {
        long hash = seed * 0x9E3779B97F4A7C15L;
        hash ^= hash >>> 29;
        return (hash & 0xFFFF) / 65536.0 * Math.PI * 2;
    }

    /**
     * @param facingYaw the yaw of the way the lamp faces at rest, in degrees as Minecraft counts them: 0 south, 90 west
     * @param time      game time plus the partial tick
     * @return the yaw the head points at, in degrees
     */
    public static double yaw(double facingYaw, double time, double phase, int difficulty)
    {
        return facingYaw + swingDegrees(difficulty) * Math.sin(time * Math.PI * 2 / PERIOD_TICKS + phase);
    }

    /** The beam's direction for a yaw, pitched down by {@link #PITCH_DEGREES}. */
    public static Vec3 direction(double yawDegrees)
    {
        double yaw = Math.toRadians(yawDegrees);
        double pitch = Math.toRadians(PITCH_DEGREES);
        double flat = Math.cos(pitch);
        return new Vec3(-Math.sin(yaw) * flat, -Math.sin(pitch), Math.cos(yaw) * flat);
    }

    /**
     * Whether a point stands inside the beam, unblocked walls aside.
     */
    public static boolean inBeam(Vec3 lens, Vec3 direction, Vec3 point)
    {
        var toPoint = point.subtract(lens);
        double distance = toPoint.length();
        if (distance < 1.0E-4 || distance > RANGE)
            return false;
        double cos = toPoint.dot(direction) / distance;
        return cos >= Math.cos(Math.toRadians(HALF_ANGLE_DEGREES));
    }
}
