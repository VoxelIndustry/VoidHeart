package net.voxelindustry.voidheart.common.world.belly;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * A worm's belly: an oval hollow of flesh under arching ribs, a sea of bile three deep over its floor, a ledge at the gullet's end where the swallowed
 * land, a chain of hummocks across the bile and an island in the middle holding the heart, ringed by a shore flush with the bile that what rises out of
 * it, or falls in, walks up out of. Every belly is the same, so the plan is laid out once;
 * behind its flesh a lining nothing breaks keeps the swallowed in.
 */
public final class BellyPlan
{
    public static final int WIDTH  = 51;
    public static final int LENGTH = 83;
    public static final int HEIGHT = 40;

    // The hollow's middle and half widths, across and along, with room round it for its flesh and lining
    public static final int CX = 25, CZ = 41;
    public static final double RX = 19, RZ = 35;
    // How high its dome rises over the ground
    public static final int DOME = 24;

    // The bile's floor, its top block, and the top of the ground standing out of it: ledge, hummocks and island
    public static final int FLOOR_Y  = 5;
    public static final int SEA_Y    = 8;
    public static final int GROUND_Y = 9;

    public static final double ISLAND_RADIUS = 7.5;
    // How far out round the island its shore reaches, a block under the island's top, so the bile laps at the shore's top and a swimmer steps onto it
    public static final double SHORE_WIDTH = 2;
    // The ledge reaches this far along from the gullet's end
    public static final int LEDGE_Z1 = 15;
    // The hummocks across the bile from the ledge to the island, each three across, their middles
    public static final int[][] HUMMOCKS = { { CX - 1, 18 }, { CX + 1, 23 }, { CX - 1, 28 }, { CX + 1, 32 } };

    // How deep flesh lies over the lining, and the lining over the void
    private static final int FLESH_DEPTH  = 2;
    private static final int LINING_DEPTH = 3;
    // Ribs every so many blocks along it
    private static final int RIB_EVERY = 6;

    // Where the swallowed land, where a swallowed boat comes up, and where the heart beats; standing heights
    public static final int   ARRIVAL_X = CX, ARRIVAL_Y = GROUND_Y + 1, ARRIVAL_Z = 10;
    public static final float ARRIVAL_YAW = 0;
    public static final int   BOAT_X = CX + 6, BOAT_Y = SEA_Y + 1, BOAT_Z = 18;
    public static final int   HEART_X = CX, HEART_Y = GROUND_Y + 1, HEART_Z = CZ;

    private static BellyPlan plan;

    private final BellyMaterial[] cells = new BellyMaterial[WIDTH * LENGTH * HEIGHT];

    private BellyPlan()
    {
        lay();
    }

    public static synchronized BellyPlan get()
    {
        if (plan == null)
            plan = new BellyPlan();
        return plan;
    }

    public BellyMaterial material(int x, int y, int z)
    {
        if (x < 0 || x >= WIDTH || y < 0 || y >= HEIGHT || z < 0 || z >= LENGTH)
            return BellyMaterial.AIR;
        return cells[index(x, y, z)];
    }

    /** @return whether a place, in the belly's own blocks, lies within its hollow */
    public static boolean within(double x, double y, double z)
    {
        return y >= FLOOR_Y && y < HEIGHT && oval(x, z) < 1;
    }

    /** @return how far out from the middle a column lies, 0 at the middle and 1 at the hollow's edge */
    public static double oval(double x, double z)
    {
        double dx = (x - CX) / RX, dz = (z - CZ) / RZ;
        return dx * dx + dz * dz;
    }

    /** @return the bile's top cells round the island, where creatures rise to defend the heart, as {x, z} */
    public static List<int[]> risings()
    {
        var spots = new ArrayList<int[]>();
        var plan = get();
        for (int z = 0; z < LENGTH; z++)
            for (int x = 0; x < WIDTH; x++)
            {
                double d = Math.hypot(x - CX, z - CZ);
                if (d > ISLAND_RADIUS + SHORE_WIDTH + 1 && d < ISLAND_RADIUS + SHORE_WIDTH + 6 && plan.material(x, SEA_Y, z) == BellyMaterial.BILE
                    && plan.material(x, SEA_Y + 1, z) == BellyMaterial.AIR)
                    spots.add(new int[] { x, z });
            }
        return spots;
    }

    /** @return whether a column is ground standing out of the bile */
    static boolean ground(int x, int z)
    {
        if (oval(x, z) >= 1)
            return false;
        if (z <= LEDGE_Z1)
            return true;
        if (Math.hypot(x - CX, z - CZ) <= ISLAND_RADIUS)
            return true;
        for (var hummock : HUMMOCKS)
            if (Math.abs(x - hummock[0]) <= 1 && Math.abs(z - hummock[1]) <= 1)
                return true;
        return false;
    }

    /** @return whether a column is the island's shore, its top level with the bile's top, a step down from the island */
    static boolean shore(int x, int z)
    {
        if (oval(x, z) >= 1 || ground(x, z))
            return false;
        double d = Math.hypot(x - CX, z - CZ);
        return d <= ISLAND_RADIUS + SHORE_WIDTH;
    }

    /** @return the ceiling's height over a column inside the hollow */
    static int ceiling(int x, int z)
    {
        double e = oval(x, z);
        return GROUND_Y + (int) Math.round(DOME * Math.sqrt(Math.max(0, 1 - e)));
    }

    private static boolean hollow(int x, int y, int z)
    {
        if (x < 0 || x >= WIDTH || z < 0 || z >= LENGTH || oval(x, z) >= 1)
            return false;
        return y > FLOOR_Y && y <= ceiling(x, z);
    }

    private void lay()
    {
        // The hollow first, then flesh and the lining by how far each block lies from it
        int[] depth = new int[cells.length];
        java.util.Arrays.fill(depth, Integer.MAX_VALUE);
        var queue = new ArrayDeque<Integer>();
        for (int y = 0; y < HEIGHT; y++)
            for (int z = 0; z < LENGTH; z++)
                for (int x = 0; x < WIDTH; x++)
                {
                    int i = index(x, y, z);
                    if (!hollow(x, y, z))
                        continue;
                    depth[i] = 0;
                    queue.add(i);
                    if (ground(x, z) && y <= GROUND_Y || shore(x, z) && y <= SEA_Y)
                        cells[i] = fleshAt(x, y, z);
                    else if (y <= SEA_Y)
                        cells[i] = BellyMaterial.BILE;
                    else
                        cells[i] = BellyMaterial.AIR;
                }
        while (!queue.isEmpty())
        {
            int i = queue.poll();
            int d = depth[i] + 1;
            if (d > FLESH_DEPTH + LINING_DEPTH)
                continue;
            int x = i % WIDTH, z = (i / WIDTH) % LENGTH, y = i / (WIDTH * LENGTH);
            int[][] steps = { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 1, 0 }, { 0, -1, 0 }, { 0, 0, 1 }, { 0, 0, -1 } };
            for (var step : steps)
            {
                int nx = x + step[0], ny = y + step[1], nz = z + step[2];
                if (nx < 0 || nx >= WIDTH || ny < 0 || ny >= HEIGHT || nz < 0 || nz >= LENGTH)
                    continue;
                int n = index(nx, ny, nz);
                if (depth[n] <= d)
                    continue;
                depth[n] = d;
                queue.add(n);
            }
        }
        for (int i = 0; i < cells.length; i++)
        {
            if (depth[i] == 0)
                continue;
            int x = i % WIDTH, z = (i / WIDTH) % LENGTH, y = i / (WIDTH * LENGTH);
            if (depth[i] <= FLESH_DEPTH)
                cells[i] = depth[i] == 1 && gland(x, y, z) ? BellyMaterial.GLAND : fleshAt(x, y, z);
            else if (depth[i] <= FLESH_DEPTH + LINING_DEPTH)
                cells[i] = BellyMaterial.LINING;
            else
                cells[i] = BellyMaterial.AIR;
        }
        layRibs();
    }

    /** The ribs: arches of bone two blocks deep hanging under the dome, across the hollow every {@link #RIB_EVERY} blocks along it. */
    private void layRibs()
    {
        for (int z = 0; z < LENGTH; z++)
        {
            if (Math.floorMod(z - CZ, RIB_EVERY) != 0 || Math.abs(z - CZ) > RZ - 5)
                continue;
            for (int y = GROUND_Y + 3; y < HEIGHT; y++)
                for (int x = 0; x < WIDTH; x++)
                {
                    if (!hollow(x, y, z))
                        continue;
                    boolean againstHide = !hollow(x, y + 2, z) || !hollow(x + 2, y, z) || !hollow(x - 2, y, z);
                    if (againstHide)
                        cells[index(x, y, z)] = BellyMaterial.BONE;
                }
        }
    }

    private static boolean gland(int x, int y, int z)
    {
        return y > SEA_Y + 3 && Math.floorMod(hash(x, y, z), 61) == 0;
    }

    private static BellyMaterial fleshAt(int x, int y, int z)
    {
        // Blotches of gristle in the flesh, a few blocks across
        return Math.floorMod(hash(x >> 2, y >> 2, z >> 2), 5) == 0 ? BellyMaterial.GRISTLE : BellyMaterial.FLESH;
    }

    private static int hash(int x, int y, int z)
    {
        int h = x * 73856093 ^ y * 19349663 ^ z * 83492791;
        h ^= h >>> 13;
        h *= 0x5bd1e995;
        return h ^ h >>> 15;
    }

    private static int index(int x, int y, int z)
    {
        return x + WIDTH * (z + LENGTH * y);
    }
}
