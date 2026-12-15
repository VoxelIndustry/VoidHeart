package net.voxelindustry.voidheart.common.invasion.keep.army;

import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBalance;

/**
 * How a keep's engines bear on a foe: whether one stands within reach and within how steeply the engine can lay, how a ballista's line follows them and then
 * holds, and how it turns on its pivot. Pure, so the timings and arcs are unit tested.
 */
public final class EngineAim
{
    private EngineAim()
    {
    }

    /**
     * Whether an engine at one place can lay on another: near enough, and no steeper down or up than it tilts.
     *
     * @param down how far below level it can lay, in degrees
     * @param up   how far above level it can lay, in degrees
     */
    public static boolean bears(Vec3 from, Vec3 to, double range, double down, double up)
    {
        var toward = to.subtract(from);
        double length = toward.length();
        if (length < 1e-3 || length > range)
            return false;
        double pitch = Math.toDegrees(Math.atan2(toward.y, toward.horizontalDistance()));
        return pitch >= -down && pitch <= up;
    }

    /** Whether a ballista still moves its line after whom it lays on at this tick of laying, counted from 1, rather than holding it still. */
    public static boolean follows(int laying)
    {
        return laying <= KeepBalance.BALLISTA_LAY - KeepBalance.BALLISTA_LOCK;
    }

    /** Whether a ballista's line is held still at this tick of laying. */
    public static boolean locked(int laying)
    {
        return laying > KeepBalance.BALLISTA_LAY - KeepBalance.BALLISTA_LOCK && laying <= KeepBalance.BALLISTA_LAY;
    }

    /** Whether a ballista looses at this tick of laying. */
    public static boolean looses(int laying)
    {
        return laying == KeepBalance.BALLISTA_LAY + 1;
    }

    /** Turns an angle toward another, in degrees, by no more than a step, the short way round. */
    public static float turn(float current, float wanted, float step)
    {
        float delta = wrap(wanted - current);
        if (Math.abs(delta) <= step)
            return wanted;
        return current + Math.copySign(step, delta);
    }

    /** The yaw, in Minecraft's degrees, that faces along a heading. */
    public static float yaw(Vec3 heading)
    {
        return (float) Math.toDegrees(Math.atan2(heading.z, heading.x)) - 90;
    }

    /** The pitch, in Minecraft's degrees, upward negative, that faces along a heading. */
    public static float pitch(Vec3 heading)
    {
        return (float) -Math.toDegrees(Math.atan2(heading.y, heading.horizontalDistance()));
    }

    private static float wrap(float degrees)
    {
        float wrapped = degrees % 360;
        if (wrapped >= 180)
            wrapped -= 360;
        if (wrapped < -180)
            wrapped += 360;
        return wrapped;
    }
}
