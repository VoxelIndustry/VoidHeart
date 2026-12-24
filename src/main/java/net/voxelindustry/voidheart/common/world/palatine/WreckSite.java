package net.voxelindustry.voidheart.common.world.palatine;

import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Where the Kernacian machines that broke into the halls were stopped, as the cells near it keep it: the pylons still holding the halls' servants off,
 * the machines felled round them, and in a stand the {@link Titan} slumped against the wall. Until its pylons are all shut down the halls can't mend it.
 * Pure.
 *
 * @param id     tells it from every other of the halls
 * @param stand  whether it is one of the great ones, a court's, rather than a hall's
 * @param walker where a machine still on its feet stands guard, or null where none is
 */
public record WreckSite(long id, boolean stand, List<Pylon> pylons, List<Wreck> wrecks, @Nullable Titan titan, CellPlan.@Nullable Spot walker)
{
    /** A disruption pylon, by the block its legs meet over: its feet stand on the floor under it. */
    public record Pylon(int x, int y, int z)
    {
        /** How far its field reaches from its core, and how high over its foot its core turns. */
        public static final int REACH = 48;
        public static final int CORE = 7;
        public static final int HIGH = 12;
        /** How far its legs stand out from its middle. */
        static final int SPREAD = 4;

        /** Where its feet stand, out from its middle. */
        public static final int[][] FEET = { { 0, SPREAD }, { -3, -2 }, { 3, -2 } };
        /** How high over its foot its legs meet round its mast. */
        public static final double COLLAR = 5.5;

        /** Its body, but its foot, whose block draws it: its mast and the blocks its legs lean through. */
        public List<Wreck.Cell> cells()
        {
            var cells = new java.util.LinkedHashMap<Long, Wreck.Cell>();
            for (int up = 1; up < HIGH; up++)
                cell(cells, 0, up, 0);
            for (int[] foot : FEET)
            {
                double far = Math.hypot(foot[0], foot[1]);
                for (double t = 0; t < 1; t += 0.05)
                {
                    double out = 1 + (far - 1) * (1 - t);
                    cell(cells, (int) Math.round(foot[0] / far * out), (int) Math.floor(t * COLLAR), (int) Math.round(foot[1] / far * out));
                }
            }
            return List.copyOf(cells.values());
        }

        private void cell(java.util.Map<Long, Wreck.Cell> cells, int dx, int up, int dz)
        {
            if (dx != 0 || dz != 0 || up != 0)
                cells.putIfAbsent((dx + 8L) << 16 | (dz + 8L) << 8 | up, new Wreck.Cell(x + dx, y + up, z + dz, Wreck.WHOLE));
        }

        /** Whether its field holds a block. */
        public boolean holds(int blockX, int blockY, int blockZ)
        {
            return distanceSq(blockX, blockY, blockZ) <= (long) REACH * REACH;
        }

        long distanceSq(int blockX, int blockY, int blockZ)
        {
            long dx = blockX - x, dy = blockY - y - CORE, dz = blockZ - z;
            return dx * dx + dy * dy + dz * dz;
        }

        /** Whether its field meets a box. */
        boolean meets(int x0, int y0, int z0, int x1, int y1, int z1)
        {
            return holds(Math.clamp(x, x0, x1), Math.clamp(y + CORE, y0, y1), Math.clamp(z, z0, z1));
        }
    }

    /** Whether a pylon of it stands at a block. */
    public boolean has(int x, int y, int z)
    {
        return pylons.stream().anyMatch(pylon -> pylon.x() == x && pylon.y() == y && pylon.z() == z);
    }

    /** Whether any of its fields holds a block. */
    public boolean holds(int x, int y, int z)
    {
        for (var pylon : pylons)
        {
            if (pylon.holds(x, y, z))
                return true;
        }
        return false;
    }

    boolean meets(int x0, int y0, int z0, int x1, int y1, int z1)
    {
        for (var pylon : pylons)
        {
            if (pylon.meets(x0, y0, z0, x1, y1, z1))
                return true;
        }
        return false;
    }
}
