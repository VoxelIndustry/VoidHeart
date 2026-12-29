package net.voxelindustry.voidheart.common.content.atelier.mess;

import static net.voxelindustry.voidheart.common.content.atelier.mess.AtelierBalance.*;

/** When a gun of the hall comes out, shows its line, rakes it and draws back, and where that line lies: pure, so clients and tests share it. */
public final class GunStrafe
{
    /** How old a gun is as its first round lands, how long it rakes, and how old it is once it is back in its wall. */
    public static final int FIRES = GUN_DEPLOY + GUN_WARNING, RAKES = (int) Math.ceil(GUN_LINE / GUN_PACE), FOLDS = FIRES + RAKES, GONE = FOLDS + GUN_FOLD;
    /** How old it is as its line stops following whoever it is laid on. */
    public static final int LOCKS = FIRES - GUN_LOCK;

    private GunStrafe()
    {
    }

    /** @return how far out of its wall a gun is, from 0 to 1, at an age that may be before it starts */
    public static double out(double age)
    {
        if (age < GUN_DEPLOY)
            return Math.clamp(age / GUN_DEPLOY, 0, 1);
        return Math.clamp((GONE - age) / GUN_FOLD, 0, 1);
    }

    /** @return whether its line shows, from the moment it is out until its last round */
    public static boolean shows(double age)
    {
        return age >= GUN_DEPLOY && age < FOLDS;
    }

    /** @return whether a round lands at an age */
    public static boolean shoots(int age)
    {
        return age >= FIRES && age < FOLDS && (age - FIRES) % GUN_ROUND_EVERY == 0;
    }

    /** @return how far down its line its rounds have walked, from 0 to 1 */
    public static double along(double age)
    {
        return Math.clamp((age - FIRES) * GUN_PACE / GUN_LINE, 0, 1);
    }

    /** @return how many guns come out against so many players: one more than they are, so whoever is alone is raked across from two sides */
    public static int guns(int players)
    {
        return players <= 0 ? 0 : Math.min(GUNS_MOST, players + 1);
    }

    public static int interval(boolean coreOpen)
    {
        return coreOpen ? GUNS_EVERY_BARE : GUNS_EVERY;
    }

    /**
     * Lays a line through a target, square to the gun's aim but for {@code turn}, and drawn in at each end so none of it leaves the star chart, unless
     * the target stands off it.
     *
     * @param gunX   where the gun is, from the star chart's middle, as every place here
     * @param turn   how far off square it lies, in degrees
     * @return its two ends, {x, z, x, z}, its rounds walking from the first to the second
     */
    public static double[] line(double gunX, double gunZ, double targetX, double targetZ, double turn, double chartRadius)
    {
        double angle = Math.atan2(targetZ - gunZ, targetX - gunX) + Math.PI / 2 + Math.toRadians(turn);
        double wayX = Math.cos(angle), wayZ = Math.sin(angle);
        double back = -GUN_LINE / 2, on = GUN_LINE / 2;
        if (Math.hypot(targetX, targetZ) < chartRadius)
        {
            // Where the line through the target meets the chart's rim either way
            double middle = -(targetX * wayX + targetZ * wayZ);
            double half = Math.sqrt(middle * middle + chartRadius * chartRadius - targetX * targetX - targetZ * targetZ);
            back = Math.max(back, middle - half);
            on = Math.min(on, middle + half);
        }
        return new double[] { targetX + wayX * back, targetZ + wayZ * back, targetX + wayX * on, targetZ + wayZ * on };
    }

    /** @return whether a round landing at a spot strikes a body of this half width, {@code dx} and {@code dz} off it and its feet {@code up} over it */
    public static boolean strikes(double dx, double dz, double up, double halfWidth, double height)
    {
        return Math.hypot(dx, dz) <= GUN_HIT_RADIUS + halfWidth && up <= 1 && up >= -height;
    }
}
