package net.voxelindustry.voidheart.client.render.conquest.last;

/** How much light falls on a face of a half block of the last hall: from the middle window, those on either side of it, and through the opening in its ceiling. */
final class HallLight
{
    /** Points on a window light is taken from: across, up, and its share. */
    private static final double[][] MIDDLE = { { -7, 11, 1 }, { 7, 11, 1 }, { -7, 23, 1 }, { 7, 23, 1 }, { -7, 35, 1 }, { 7, 35, 1 }, { 0, 46, 1 } };
    private static final double[][] SIDE   = { { 17, 12, 1 }, { 17, 30, 1 }, { 24, 10, 0.7 }, { 24, 27, 0.7 } };
    private static final double     MIDDLE_LIGHT = 23, SIDE_LIGHT = 17;
    private static final double     STEP = 0.5, CLEAR = 0.6;
    private static final int        ROUND = 12;
    private static final double     ROUND_REACH = 5;
    /** From the middle window, the left ones, the right ones, the opening, then how open the place is, each from 0 to 1. */
    static final int                KINDS = 5;

    private final HallGrid hall;

    HallLight(HallGrid hall)
    {
        this.hall = hall;
    }

    /** What falls on a face, told for the middle of the empty half block before it. */
    float[] at(double x, double y, double z, int nx, int ny, int nz)
    {
        return new float[] { from(MIDDLE, 1, MIDDLE_LIGHT / MIDDLE.length, x, y, z, nx, ny, nz), from(SIDE, -1, SIDE_LIGHT / SIDE.length, x, y, z, nx, ny, nz),
                from(SIDE, 1, SIDE_LIGHT / SIDE.length, x, y, z, nx, ny, nz), falling(x, y, z, nx, ny, nz), open(x, y, z, nx, ny, nz) };
    }

    private float from(double[][] points, int side, double each, double x, double y, double z, int nx, int ny, int nz)
    {
        double light = 0;
        for (var point : points)
        {
            double dx = point[0] * side - x, dy = point[1] - y, dz = HallPlan.BACK - 0.5 - z, far = Math.sqrt(dx * dx + dy * dy + dz * dz);
            double facing = (dx * nx + dy * ny + dz * nz) / far;
            if (facing > 0 && dz > 0 && clear(x, y, z, dx / far, dy / far, dz / far, far))
                light += point[2] * each * facing * (0.35 + 0.65 * dz / far) / (far + 6);
        }
        return (float) Math.min(1, light);
    }

    private float falling(double x, double y, double z, int nx, int ny, int nz)
    {
        double length = Math.hypot(1, HallPlan.LEANS), uy = 1 / length, uz = -HallPlan.LEANS / length, facing = ny * uy + nz * uz;
        double up = HallPlan.ROOM_TOP - y, atZ = z - up * HallPlan.LEANS - HallPlan.OPENING_Z;
        boolean under = Math.max(Math.abs(x), Math.abs(atZ)) < HallPlan.OPENING_R;
        return facing > 0 && under && clear(x, y, z, 0, uy, uz, up * length) ? (float) facing : 0;
    }

    private float open(double x, double y, double z, int nx, int ny, int nz)
    {
        double open = 0;
        for (int ray = 0; ray < ROUND; ray++)
        {
            double up = 1 - (ray + 0.5) / ROUND * 2, turn = ray * 2.39996, flat = Math.sqrt(1 - up * up);
            double dx = nx + Math.cos(turn) * flat * 0.95, dy = ny + up * 0.95, dz = nz + Math.sin(turn) * flat * 0.95, length = Math.sqrt(dx * dx + dy * dy + dz * dz);
            open += reach(x, y, z, dx / length, dy / length, dz / length) / ROUND_REACH;
        }
        return (float) (open / ROUND);
    }

    private double reach(double x, double y, double z, double dx, double dy, double dz)
    {
        for (double gone = STEP; gone < ROUND_REACH; gone += STEP)
            if (hall.solid(x + dx * gone, y + dy * gone, z + dz * gone))
                return gone;
        return ROUND_REACH;
    }

    private boolean clear(double x, double y, double z, double dx, double dy, double dz, double far)
    {
        for (double gone = CLEAR; gone < far - CLEAR; gone += STEP)
            if (hall.solid(x + dx * gone, y + dy * gone, z + dz * gone))
                return false;
        return true;
    }
}
