package net.voxelindustry.voidheart.common.content.atelier.mess;

import net.voxelindustry.voidheart.common.content.atelier.mess.MessTactics.Action;

import static net.voxelindustry.voidheart.common.content.atelier.mess.AtelierBalance.CORE_HALF;

/**
 * Where the Kernacian Mess's core sits once its chest is open, and whether a blow finds it: pure, and in step with where its model draws the
 * core, which {@code MessCoreTest} checks against the model itself.
 */
public final class MessCore
{
    /** The core's middle over its feet and ahead of them, standing and wedged after a leap, in blocks. */
    static final double STANDING_HEIGHT = 3.24, STANDING_AHEAD = 0.09;
    static final double WEDGED_HEIGHT = 2.78, WEDGED_AHEAD = 0.24;
    static final double CROUCH_DROP = 0.725;

    private MessCore()
    {
    }

    /** @return the core's middle as {x, y, z} for a Mess standing at its feet facing {@code yawDegrees}, in the pose its action puts it in */
    public static double[] centre(double x, double y, double z, float yawDegrees, Action action)
    {
        return centre(x, y, z, yawDegrees, action, 0);
    }

    public static double[] centre(double x, double y, double z, float yawDegrees, Action action, double crouchDone)
    {
        boolean low = action == Action.WEDGED;
        double ahead = low ? WEDGED_AHEAD : STANDING_AHEAD;
        double height = low ? WEDGED_HEIGHT : STANDING_HEIGHT;
        if (action == Action.CROUCH)
        {
            double bend = Math.clamp(crouchDone, 0, 1);
            bend = bend * bend * (3 - 2 * bend);
            height -= CROUCH_DROP * bend * bend;
        }
        double yaw = Math.toRadians(yawDegrees);
        return new double[] { x - Math.sin(yaw) * ahead, y + height, z + Math.cos(yaw) * ahead };
    }

    /** @return whether a line from a point along a direction, within a reach, passes through the core's box */
    public static boolean onLine(double[] from, double[] direction, double reach, double[] centre)
    {
        double near = 0, far = reach;
        for (int axis = 0; axis < 3; axis++)
        {
            double low = centre[axis] - CORE_HALF - from[axis], high = centre[axis] + CORE_HALF - from[axis];
            if (Math.abs(direction[axis]) < 1e-9)
            {
                if (low > 0 || high < 0)
                    return false;
                continue;
            }
            double a = low / direction[axis], b = high / direction[axis];
            near = Math.max(near, Math.min(a, b));
            far = Math.min(far, Math.max(a, b));
            if (near > far)
                return false;
        }
        return true;
    }

    /** @return whether a point, such as where a projectile struck, lies within the core's box grown by a margin */
    public static boolean contains(double[] at, double[] centre, double margin)
    {
        for (int axis = 0; axis < 3; axis++)
            if (Math.abs(at[axis] - centre[axis]) > CORE_HALF + margin)
                return false;
        return true;
    }
}
