package net.voxelindustry.voidheart.client.curse;

import net.minecraft.util.Mth;

/**
 * Where a point's shadow lands on the plane at the bearer's feet, followed along the light. Affine, so a flat face's corners carry its whole mapping.
 * {@code along} is the unit horizontal way the shadow falls, {@code run} the blocks it travels per block it drops.
 */
public record TitheGround(double alongX, double alongZ, double run, double floorY)
{
    public static final double MIN_ELEVATION = Math.toRadians(25);
    public static final double MAX_ELEVATION = Math.toRadians(50);

    // A light straight overhead casts along fallbackYaw, the way the bearer faces
    public static TitheGround fromLight(double lightDx, double lightDy, double lightDz, float fallbackYaw, double floorY)
    {
        double horizontal = Math.sqrt(lightDx * lightDx + lightDz * lightDz);
        double alongX;
        double alongZ;
        if (horizontal < 1.0E-3)
        {
            float yaw = fallbackYaw * Mth.DEG_TO_RAD;
            alongX = -Mth.sin(yaw);
            alongZ = Mth.cos(yaw);
        }
        else
        {
            alongX = -lightDx / horizontal;
            alongZ = -lightDz / horizontal;
        }
        double elevation = Mth.clamp(Math.atan2(lightDy, Math.max(horizontal, 1.0E-3)), MIN_ELEVATION, MAX_ELEVATION);
        return new TitheGround(alongX, alongZ, 1 / Math.tan(elevation), floorY);
    }

    public TitheGround withFloor(double floorY)
    {
        return new TitheGround(alongX, alongZ, run, floorY);
    }

    public double groundX(double x, double y)
    {
        return x + alongX * run * (y - floorY);
    }

    public double groundZ(double z, double y)
    {
        return z + alongZ * run * (y - floorY);
    }

    public double past(double x, double z, double casterX, double casterZ)
    {
        return (x - casterX) * alongX + (z - casterZ) * alongZ;
    }

    public TitheGround approach(TitheGround target, double share)
    {
        double x = Mth.lerp(share, alongX, target.alongX);
        double z = Mth.lerp(share, alongZ, target.alongZ);
        double length = Math.sqrt(x * x + z * z);
        if (length < 1.0E-4)
            return target;
        return new TitheGround(x / length, z / length, Mth.lerp(share, run, target.run), target.floorY);
    }
}
