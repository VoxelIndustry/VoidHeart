package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.util.Mth;

/**
 * An Espalier's three root feet, pure so that it is unit tested: each stays planted where it stands while the trunk goes on over it, until it is left too far
 * behind, then steps, one at a time.
 */
public final class RootFeet
{
    /** What finds the ground's height near a place. */
    public interface Ground
    {
        double under(double x, double y, double z);
    }

    public static final int FEET = 3;
    /** Where each stands from the trunk, along its plane and ahead of it, in blocks: two spread along the plane, one a little behind. */
    private static final double[][] STANCES = { { -1.05, 0.12 }, { 1.05, 0.12 }, { 0.1, -0.55 } };
    /** How far one is left behind before it steps, how far past its stance it is then set, how long a step takes, in ticks, and how high it lifts. */
    static final double STRIDE = 0.45, AHEAD = 0.35;
    static final int    STEP   = 7;
    private static final double LIFT = 0.28;
    /** How far off one is set down at once rather than walked: the tree was put elsewhere. */
    private static final double TORN = 4;

    private final double[][] at = new double[FEET][3], was = new double[FEET][3], from = new double[FEET][3], to = new double[FEET][3];
    private final int[]      steps = new int[FEET];
    private boolean          set;

    /** Whether one came down just now. */
    public boolean tick(double x, double y, double z, float yaw, double vx, double vz, Ground ground)
    {
        double cos = Mth.cos(yaw * Mth.DEG_TO_RAD), sin = Mth.sin(yaw * Mth.DEG_TO_RAD);
        boolean landed = false, walking = false;
        int behind = -1;
        double furthest = STRIDE * STRIDE;
        for (int foot = 0; foot < FEET; foot++)
        {
            double sx = x + cos * STANCES[foot][0] - sin * STANCES[foot][1], sz = z + sin * STANCES[foot][0] + cos * STANCES[foot][1];
            was[foot] = at[foot].clone();
            double off = square(at[foot][0] - sx) + square(at[foot][2] - sz);
            if (!set || off > TORN * TORN)
            {
                at[foot] = new double[] { sx, ground.under(sx, y, sz), sz };
                was[foot] = at[foot].clone();
                steps[foot] = 0;
                continue;
            }
            if (steps[foot] > 0)
            {
                walking = true;
                float far = 1 - (float) --steps[foot] / STEP;
                for (int axis = 0; axis < 3; axis++)
                    at[foot][axis] = Mth.lerp(far, from[foot][axis], to[foot][axis]);
                at[foot][1] += Mth.sin(far * Mth.PI) * LIFT;
                landed |= steps[foot] == 0;
            }
            else if (off > furthest)
            {
                furthest = off;
                behind = foot;
                double speed = Math.sqrt(vx * vx + vz * vz), share = speed < 1.0E-3 ? 0 : AHEAD / speed;
                to[foot][0] = sx + vx * share;
                to[foot][2] = sz + vz * share;
            }
        }
        set = true;
        if (behind >= 0 && !walking)
        {
            from[behind] = at[behind].clone();
            to[behind][1] = ground.under(to[behind][0], y, to[behind][2]);
            steps[behind] = STEP;
        }
        return landed;
    }

    /** Where a foot is between two ticks, on one axis. */
    public double at(int foot, int axis, float partialTicks)
    {
        return Mth.lerp(partialTicks, was[foot][axis], at[foot][axis]);
    }

    private static double square(double value)
    {
        return value * value;
    }
}
