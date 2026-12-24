package net.voxelindustry.voidheart.common.content.palatine.keeper;

import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.common.content.palatine.keeper.GisantBalance.*;

/**
 * Where two Gisants stand to somebody between them, and how one walks there: straight across from one another, or side by side where there is no room for
 * that, each going round its foe rather than through them. Pure and unit tested.
 */
public final class GisantStations
{
    /** How much of its breadth must have ground under it and nothing in it, and how high. */
    private static final int FEET = 1, TALL = 8;
    /** How far the ground may rise or fall under it in a step, and across its breadth. */
    private static final int STEP = 1;
    private static final int BEARINGS = 16;
    /** How far round their foe two side by side stand from one another at the least, in radians. */
    private static final double APART = Math.PI / 4 - 0.01;
    /** How far round its foe it goes at a time, in radians. */
    private static final double ROUND = 0.6;
    private static final double[] TURNS = { 0, 25, -25, 50, -50, 80, -80, 105, -105 };

    private GisantStations()
    {
    }

    /** The height one stands at over a place, near a height, or NaN where it has no room. */
    public static double footing(HallGround ground, double x, double y, double z)
    {
        double floor = ground.groundNear(x, y, z, STEP);
        if (Double.isNaN(floor))
            return Double.NaN;
        int middleX = (int) Math.floor(x), middleZ = (int) Math.floor(z);
        for (int i = -FEET; i <= FEET; i++)
        {
            for (int j = -FEET; j <= FEET; j++)
            {
                double under = ground.groundNear(middleX + i + 0.5, floor, middleZ + j + 0.5, STEP);
                if (Double.isNaN(under))
                    return Double.NaN;
                for (int up = HallGround.CLEAR; up < TALL; up++)
                {
                    if (ground.solid(middleX + i, (int) Math.floor(floor + 0.01) + up, middleZ + j))
                        return Double.NaN;
                }
            }
        }
        return floor;
    }

    /**
     * Two places straight across a foe, the first as near as may be to one's own side of them: {x, y, z, x, y, z}, or null where there is no room for both.
     */
    public static double @Nullable [] across(HallGround ground, double foeX, double foeY, double foeZ, double fromX, double fromZ)
    {
        double near = Math.atan2(fromZ - foeZ, fromX - foeX);
        for (int n = 0; n < BEARINGS; n++)
        {
            double bearing = near + (n % 2 == 0 ? n / 2 : -(n + 1) / 2) * Math.PI * 2 / BEARINGS;
            double[] places = new double[6];
            boolean both = true;
            for (int side = 0; side < 2 && both; side++)
            {
                double x = foeX + Math.cos(bearing) * STATION * (side == 0 ? 1 : -1), z = foeZ + Math.sin(bearing) * STATION * (side == 0 ? 1 : -1);
                double y = footing(ground, x, foeY, z);
                both = !Double.isNaN(y);
                places[side * 3] = x;
                places[side * 3 + 1] = y;
                places[side * 3 + 2] = z;
            }
            if (both)
                return places;
        }
        return null;
    }

    /**
     * Two places side by side before a foe with a wall at their back or a recess round them, for whom there is no room across, the first as near as may be
     * to one's own side of them: {x, y, z, x, y, z}, or null where not even one has room. With room for one alone both are the same.
     */
    public static double @Nullable [] beside(HallGround ground, double foeX, double foeY, double foeZ, double fromX, double fromZ)
    {
        double near = Math.atan2(fromZ - foeZ, fromX - foeX);
        double[] places = null;
        double first = 0;
        for (int n = 0; n < BEARINGS; n++)
        {
            double bearing = near + (n % 2 == 0 ? n / 2 : -(n + 1) / 2) * Math.PI * 2 / BEARINGS;
            if (places != null && Math.abs(Math.IEEEremainder(bearing - first, Math.PI * 2)) < APART)
                continue;
            double x = foeX + Math.cos(bearing) * STATION, z = foeZ + Math.sin(bearing) * STATION;
            double y = footing(ground, x, foeY, z);
            if (Double.isNaN(y))
                continue;
            if (places != null)
                return new double[] { places[0], places[1], places[2], x, y, z };
            places = new double[] { x, y, z, x, y, z };
            first = bearing;
        }
        return places;
    }

    /** Where to head for to come to a place by its foe without going through them: {x, z}. */
    public static double[] round(double x, double z, double foeX, double foeZ, double toX, double toZ)
    {
        double here = Math.atan2(z - foeZ, x - foeX), there = Math.atan2(toZ - foeZ, toX - foeX);
        double turn = Math.IEEEremainder(there - here, Math.PI * 2);
        double far = Math.hypot(x - foeX, z - foeZ), wanted = Math.hypot(toX - foeX, toZ - foeZ);
        if (Math.abs(turn) < ROUND || far > wanted * 2.5)
            return new double[] { toX, toZ };
        double bearing = here + Math.signum(turn) * ROUND;
        double out = Math.max(wanted, Math.min(far, wanted * 1.3));
        return new double[] { foeX + Math.cos(bearing) * out, foeZ + Math.sin(bearing) * out };
    }

    /** One step toward a place, turned aside from what stands in the way: {x, y, z}, or null where there is no way on. */
    public static double @Nullable [] step(HallGround ground, double x, double y, double z, double toX, double toZ, double speed)
    {
        double far = Math.hypot(toX - x, toZ - z);
        if (far < 1e-3)
            return new double[] { x, y, z };
        double stride = Math.min(speed, far);
        double way = Math.atan2(toZ - z, toX - x);
        for (double turn : TURNS)
        {
            double bearing = way + Math.toRadians(turn);
            double stepX = x + Math.cos(bearing) * stride, stepZ = z + Math.sin(bearing) * stride;
            double floor = footing(ground, stepX, y, stepZ);
            if (!Double.isNaN(floor))
                return new double[] { stepX, floor, stepZ };
        }
        return null;
    }
}
