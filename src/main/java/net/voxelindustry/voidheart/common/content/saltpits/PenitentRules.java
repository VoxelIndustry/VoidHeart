package net.voxelindustry.voidheart.common.content.saltpits;

import java.util.List;

/**
 * The Penitent's rules, pure so they can be tested without a world: the reach and timing of its hook and jab, how hard its hook pulls whoever it catches,
 * where in its gas it holds against a foe, and its soaked hood, which shrugs off fire until a firedamp burn dries it.
 */
public final class PenitentRules
{
    /** Its hook catches whoever stands this far off or less, and no nearer than its jab's reach, where it jabs instead. */
    public static final double HOOK_REACH = 4.5;
    public static final double HOOK_MIN = 2.2;
    /** Ticks it draws the pole back before the hook flies, the whole cast, and the wait after. */
    public static final int HOOK_WINDUP = 10;
    public static final int HOOK_TICKS = 22;
    public static final int HOOK_COOLDOWN = 70;
    public static final float HOOK_DAMAGE = 3;
    /** How far from it the hook means to set down whoever it caught, and how high it lifts them so they leave the floor. */
    public static final double HOOK_LAND = 1.3;
    public static final double HOOK_LIFT = 0.35;
    /** How far a speed given to something lifted off the floor carries it, in blocks a unit of speed, air drag and the slide after landing together. */
    public static final double AIR_CARRY = 6.5;
    public static final double HOOK_MOST = 1.1;

    public static final double JAB_REACH = 2.6;
    public static final int JAB_WINDUP = 6;
    public static final int JAB_TICKS = 12;
    public static final int JAB_COOLDOWN = 20;

    /** Ticks it stands in each pocket on its round, and staggers when its dry hood first catches. */
    public static final int WAIT_TICKS = 80;
    public static final int STAGGER_TICKS = 30;
    /** How far from a pocket of gas its lamp's flame stretches and turns blue, as the pits' own lamps do. */
    public static final double LAMP_REACH = FiredampTile.LAMP_REACH;

    public enum Hood
    {
        /** Soaked: fire does not take, and a firedamp burn only dries it. */
        SOAKED,
        /** Dry: the next flame catches it, as it would anything. */
        DRY
    }

    private PenitentRules()
    {
    }

    public static boolean resistsFire(Hood hood)
    {
        return hood == Hood.SOAKED;
    }

    /** The hood once a firedamp burn has passed over it: a soaked one dries, a dry one stays dry. */
    public static Hood scorch(Hood hood)
    {
        return Hood.DRY;
    }

    public static boolean canHook(double distance)
    {
        return distance >= HOOK_MIN && distance <= HOOK_REACH;
    }

    /**
     * The speed that carries whoever the hook caught from where they stand to {@link #HOOK_LAND} before the Penitent.
     *
     * @param dx from them to the Penitent, as dy and dz
     * @return the speed on x, y and z
     */
    public static double[] pull(double dx, double dy, double dz)
    {
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance <= HOOK_LAND)
            return new double[] { 0, HOOK_LIFT, 0 };
        double speed = Math.min(HOOK_MOST, (distance - HOOK_LAND) / AIR_CARRY);
        double lift = HOOK_LIFT + Math.max(0, dy) * 0.1;
        return new double[] { dx / distance * speed, lift, dz / distance * speed };
    }

    /**
     * The cell of its gas's floor it holds against a foe standing at x, z: the one nearest them, so it keeps in the gas and as near them as the gas lets
     * it.
     *
     * @return its index, or -1 when there are none
     */
    public static int holdAt(List<int[]> floor, double x, double z)
    {
        int best = -1;
        double bestDistance = Double.MAX_VALUE;
        for (int i = 0; i < floor.size(); i++)
        {
            int[] cell = floor.get(i);
            double distance = Math.pow(cell[0] + 0.5 - x, 2) + Math.pow(cell[2] + 0.5 - z, 2);
            if (distance < bestDistance)
            {
                bestDistance = distance;
                best = i;
            }
        }
        return best;
    }

    /** Whether a lamp this far outside a pocket's bounds burns blue. */
    public static boolean nearGas(double outside)
    {
        return outside <= LAMP_REACH;
    }
}
