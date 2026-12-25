package net.voxelindustry.voidheart.common.content.palatine.keeper;

import static net.voxelindustry.voidheart.common.content.palatine.keeper.PallbearerBalance.*;

/**
 * How a Pallbearer sets its four feet down: each stands where it was planted while the body goes on over it, until it lags too far behind its place, then
 * swings over to where the body will be, never while a leg of the other pair is off the ground, so two feet always bear it. A foot can be taken for a
 * strike and given back. Pure and unit tested; what ground there is to stand on is asked of whoever walks it.
 */
public final class PallbearerGait
{
    public static final int LEGS = 4;
    public static final int FRONT_LEFT  = 0;
    public static final int FRONT_RIGHT = 1;
    public static final int REAR_LEFT   = 2;
    public static final int REAR_RIGHT  = 3;

    /** How far a foot may lag from its place before it steps, and how far off a foot stepping along with its pair must be to bother. */
    private static final double LAG = 3.5;
    private static final double PAIR_LAG = 1;
    /** How far past its place a foot is set down along the way the body goes, and the longest that may be. */
    private static final double LEAD = 3;
    private static final double SWING_LIFT = 3.5;
    private static final int SLOWEST_SWING = 16;
    private static final int QUICKEST_SWING = 8;
    /** The speed at which a swing is as quick as it gets. */
    private static final double QUICK_SPEED = HUNT_SPEED;

    /** Where a foot may stand near a place, or null. */
    @FunctionalInterface
    public interface Footing
    {
        double @org.jspecify.annotations.Nullable [] near(double x, double y, double z);
    }

    private static final class Foot
    {
        private double x, y, z;
        private double fromX, fromY, fromZ;
        private double toX, toY, toZ;
        private int swing;
        private int swingTicks;
        private boolean held;
        /** Set down this tick. */
        private boolean landed;
    }

    private final Foot[] feet = new Foot[LEGS];

    public PallbearerGait()
    {
        for (int leg = 0; leg < LEGS; leg++)
            feet[leg] = new Foot();
    }

    public static boolean isFront(int leg)
    {
        return leg < REAR_LEFT;
    }

    /** +1 for a leg on its right, -1 for one on its left. */
    public static int side(int leg)
    {
        return leg % 2 == 0 ? -1 : 1;
    }

    /** The leg across the body from another, which steps with it. */
    public static int partner(int leg)
    {
        return LEGS - 1 - leg;
    }

    /** A place given along the body and to its right, on x and z, for a yaw in degrees as entities take it. */
    public static double[] place(double x, double z, double yaw, double along, double aside)
    {
        double rad = Math.toRadians(yaw);
        double forwardX = -Math.sin(rad), forwardZ = Math.cos(rad);
        return new double[] { x + forwardX * along - forwardZ * aside, z + forwardZ * along + forwardX * aside };
    }

    public static double[] rest(int leg, double x, double z, double yaw)
    {
        return place(x, z, yaw, isFront(leg) ? FOOT_ALONG : -FOOT_ALONG, side(leg) * FOOT_ASIDE);
    }

    public static double[] hip(int leg, double x, double z, double yaw)
    {
        return place(x, z, yaw, isFront(leg) ? HIP_ALONG : -HIP_ALONG, side(leg) * HIP_ASIDE);
    }

    /** Stands it at once where it is, each foot on what ground there is under its place. */
    public void stand(double x, double y, double z, double yaw, Footing footing)
    {
        for (int leg = 0; leg < LEGS; leg++)
        {
            var place = rest(leg, x, z, yaw);
            var ground = footing.near(place[0], y, place[1]);
            var foot = feet[leg];
            foot.x = ground == null ? place[0] : ground[0];
            foot.y = ground == null ? y : ground[1];
            foot.z = ground == null ? place[1] : ground[2];
            foot.swingTicks = 0;
            foot.held = false;
        }
    }

    /**
     * One tick of it.
     *
     * @param moveX how far the body went on x this tick, and {@code moveZ} on z
     */
    public void tick(double x, double y, double z, double yaw, double moveX, double moveZ, Footing footing)
    {
        for (var foot : feet)
            swing(foot);

        double speed = Math.hypot(moveX, moveZ);
        int ticks = (int) Math.round(SLOWEST_SWING + (QUICKEST_SWING - SLOWEST_SWING) * Math.min(1, speed / QUICK_SPEED));
        int worst = -1;
        double most = LAG;
        for (int leg = 0; leg < LEGS; leg++)
        {
            if (feet[leg].held || feet[leg].swingTicks > 0 || !othersBear(leg))
                continue;
            double lag = lag(leg, x, z, yaw);
            if (lag > most)
            {
                most = lag;
                worst = leg;
            }
        }
        if (worst < 0)
            return;
        double lead = speed < 1e-4 ? 0 : ticks + LEAD / speed;
        for (int leg : new int[] { worst, partner(worst) })
        {
            var foot = feet[leg];
            if (foot.held || foot.swingTicks > 0 || lag(leg, x, z, yaw) < PAIR_LAG)
                continue;
            var place = rest(leg, x, z, yaw);
            var ground = footing.near(place[0] + moveX * lead, y, place[1] + moveZ * lead);
            if (ground == null)
                ground = footing.near(place[0], y, place[1]);
            if (ground != null)
                send(leg, ground[0], ground[1], ground[2], ticks);
        }
    }

    private static void swing(Foot foot)
    {
        foot.landed = false;
        if (foot.swingTicks <= 0)
            return;
        foot.swing++;
        double t = (double) foot.swing / foot.swingTicks;
        double eased = t * t * (3 - 2 * t);
        foot.x = foot.fromX + (foot.toX - foot.fromX) * eased;
        foot.z = foot.fromZ + (foot.toZ - foot.fromZ) * eased;
        foot.y = foot.fromY + (foot.toY - foot.fromY) * eased + SWING_LIFT * 4 * t * (1 - t);
        if (foot.swing >= foot.swingTicks)
        {
            foot.x = foot.toX;
            foot.y = foot.toY;
            foot.z = foot.toZ;
            foot.swingTicks = 0;
            foot.landed = true;
        }
    }

    private void send(int leg, double x, double y, double z, int ticks)
    {
        var foot = feet[leg];
        foot.fromX = foot.x;
        foot.fromY = foot.y;
        foot.fromZ = foot.z;
        foot.toX = x;
        foot.toY = y;
        foot.toZ = z;
        foot.swing = 0;
        foot.swingTicks = ticks;
    }

    /** Whether both legs of the pair a leg isn't in stand on the ground. */
    public boolean othersBear(int leg)
    {
        for (int other = 0; other < LEGS; other++)
        {
            if (other != leg && other != partner(leg) && !stands(other))
                return false;
        }
        return true;
    }

    public double lag(int leg, double x, double z, double yaw)
    {
        var place = rest(leg, x, z, yaw);
        return Math.hypot(feet[leg].x - place[0], feet[leg].z - place[1]);
    }

    /** Takes a foot off its walk and puts it somewhere, for a strike. */
    public void hold(int leg, double x, double y, double z)
    {
        var foot = feet[leg];
        foot.held = true;
        foot.swingTicks = 0;
        foot.x = x;
        foot.y = y;
        foot.z = z;
    }

    /** Gives every foot taken back to its walk, stepping from wherever it is to its place. */
    public void release(double x, double y, double z, double yaw, Footing footing)
    {
        for (int leg = 0; leg < LEGS; leg++)
        {
            if (!feet[leg].held)
                continue;
            feet[leg].held = false;
            var place = rest(leg, x, z, yaw);
            var ground = footing.near(place[0], y, place[1]);
            if (ground != null)
                send(leg, ground[0], ground[1], ground[2], SLOWEST_SWING);
        }
    }

    /** Whether a foot bears it: on the ground, not swinging nor held for a strike. */
    public boolean stands(int leg)
    {
        return !feet[leg].held && feet[leg].swingTicks <= 0;
    }

    /** Whether a foot came down this tick. */
    public boolean landed(int leg)
    {
        return feet[leg].landed;
    }

    public double x(int leg)
    {
        return feet[leg].x;
    }

    public double y(int leg)
    {
        return feet[leg].y;
    }

    public double z(int leg)
    {
        return feet[leg].z;
    }

    /** How high the ground under it lies, as its feet stand or are about to. */
    public double ground()
    {
        double sum = 0;
        int count = 0;
        for (var foot : feet)
        {
            if (foot.held)
                continue;
            sum += foot.swingTicks > 0 ? foot.toY : foot.y;
            count++;
        }
        return count == 0 ? feet[0].y : sum / count;
    }
}
