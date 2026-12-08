package net.voxelindustry.voidheart.common.content.monastery;

import net.minecraft.core.Direction;

/**
 * Who a terrace's gust reaches and how hard it pushes them, apart from the world so it can be tested. The gust fills a squat cylinder around its bell
 * yoke and pushes everything in it along the wind, toward the terrace's edge, unless a wall upwind or a roof overhead shelters them.
 */
public final class GustWind
{
    /** How far across the terrace the gust reaches from its yoke. */
    public static final double RADIUS = 8;
    /** How far below and above the yoke's floor it reaches. */
    public static final int BELOW = 2;
    public static final int ABOVE = 5;
    /** How fast it carries someone standing in it at full strength, in blocks a tick: 0.6 blocks a second. */
    public static final double DRIFT = 0.03;
    /** How much speed it adds a tick while someone moves slower than {@link #DRIFT} along it, so it builds over a few ticks. */
    public static final double ACCELERATION = 0.012;
    /** Sneaking halves the push: enough to hold a wide terrace, not a narrow ledge. */
    public static final double SNEAK_FACTOR = 0.5;
    /** Arrows and thrown things drift further across it than walkers, since nothing holds them. */
    public static final double PROJECTILE_DRIFT = 0.15;
    /** How far upwind a wall or pillar shelters what stands in its lee. */
    public static final int SHELTER_REACH = 4;
    /** How far overhead a roof keeps the wind off. */
    public static final int ROOF_REACH = 4;

    @FunctionalInterface
    public interface CellTest
    {
        boolean test(int x, int y, int z);
    }

    private GustWind()
    {
    }

    /**
     * @param dx dy dz from the yoke's floor, the open cell under its frame, to the one pushed
     */
    public static boolean reaches(double dx, double dy, double dz)
    {
        return dy >= -BELOW && dy <= ABOVE && dx * dx + dz * dz <= RADIUS * RADIUS;
    }

    /**
     * The speed to add along the wind this tick, given how fast someone already moves along it.
     */
    public static double push(double alongVelocity, float strength, boolean sneaking)
    {
        double target = DRIFT * strength * (sneaking ? SNEAK_FACTOR : 1);
        if (alongVelocity >= target)
            return 0;
        return Math.min(ACCELERATION * strength * (sneaking ? SNEAK_FACTOR : 1), target - alongVelocity);
    }

    public static double pushProjectile(double alongVelocity, float strength)
    {
        double target = PROJECTILE_DRIFT * strength;
        if (alongVelocity >= target)
            return 0;
        return Math.min(ACCELERATION * 2 * strength, target - alongVelocity);
    }

    /**
     * Whether something standing in the cell at x y z is in the lee of a solid block upwind at its feet or head, or under a roof.
     *
     * @param wind the way the wind blows, so shelter lies the other way
     */
    public static boolean sheltered(CellTest solid, int x, int y, int z, Direction wind)
    {
        for (int up = 2; up <= ROOF_REACH + 1; up++)
        {
            if (solid.test(x, y + up, z))
                return true;
        }
        for (int step = 1; step <= SHELTER_REACH; step++)
        {
            int ux = x - wind.getStepX() * step;
            int uz = z - wind.getStepZ() * step;
            if (solid.test(ux, y, uz) || solid.test(ux, y + 1, uz))
                return true;
        }
        return false;
    }
}
