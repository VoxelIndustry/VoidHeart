package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.PriorityQueue;
import java.util.List;
import java.util.Random;

/**
 * The ribs a breach raises round its tear: each roots in a mound of flesh several blocks out, rises steeply and arches in over the tear, bare bone toward its
 * tip and wrapped in muscle below, so the grown breach stands in a ribcage. They rise beside the tear's two edges and on the slants between, never straight
 * in front of or behind it, so its face stays in sight. Pure, so it is unit tested.
 * <p>
 * Every position is relative to the core block, which stands in the first air over the ground at the node, so y = -1 is the ground. Over water y = -1 is
 * the water's top, where the raft lies, and each mound rides on a tether down to the sea floor ({@link #root}, {@code BreachTethers}).
 */
public final class RibPlan
{
    public enum Part
    {
        MOUND,
        SINEW,
        BONE
    }

    public record Block(int dx, int dy, int dz, Part part)
    {
    }

    // Each rib's bearing from the tear's facing, in degrees, in the order they rise: first beside its edges, then the slants
    private static final float[] BEARINGS = { 90, -90, 48, -132, -48, 132 };

    // Where a rib roots and how far in its tip reaches, in blocks from the core
    private static final float ROOT_RADIUS   = 7.5F;
    private static final float TIP_RADIUS    = 2F;
    private static final float RADIUS_JITTER = 0.8F;
    // How high its arch rises over the tear's last height, and how far its tip hooks back down
    private static final float RISE_OVER    = 3F;
    private static final float RISE_JITTER  = 0.8F;
    private static final float HOOK         = 0.18F;
    // A rib swells outward a little low down before it turns in
    private static final float BULGE        = 1F;
    // Thickness, as the radius round its line, from root to tip
    private static final float ROOT_THICKNESS = 1.7F;
    private static final float TIP_THICKNESS  = 0.8F;
    // Within this much of its line a rib is bone, so only its thin upper reach shows bare
    private static final float BONE_CORE      = 0.9F;
    // Past this far up its length the muscle gives out and the rib is bare bone to its tip
    private static final float BARE_FROM      = 0.6F;
    private static final float MOUND_RADIUS   = 2.2F;
    private static final float STEP           = 0.2F;

    /**
     * No rib's tip lies farther than this from its core, so what looks for tips may first pass over breaches out of reach. Generous: the tallest arch
     * over the widest root, checked in RibPlanTest.
     */
    public static final int TIP_REACH = (int) Math.ceil(InvasionBalance.TEAR_HEIGHT_LAST + InvasionBalance.TEAR_LIFT + RISE_OVER + RISE_JITTER
                                                        + ROOT_RADIUS + RADIUS_JITTER + BULGE + 2);

    /**
     * No rib's mound lies in the ground farther than this from its core.
     */
    public static final double GROUND_REACH = ROOT_RADIUS + RADIUS_JITTER + MOUND_RADIUS + 1;

    private RibPlan()
    {
    }

    public static float bearing(int rib)
    {
        return BEARINGS[Math.floorMod(rib, BEARINGS.length)];
    }

    /**
     * The column a rib roots in, the middle of its mound, as an offset from the core: where its tether runs down to the sea floor when it stands over
     * water. Drawn from the same numbers as {@link #rib}, which lays its mound round it.
     */
    public static int[] root(int rib, float yaw, long seed)
    {
        var random = new Random(seed ^ (rib + 1) * 0x5DEECE66DL);
        float bearing = (float) Math.toRadians(yaw + bearing(rib) + (random.nextFloat() - 0.5F) * 10);
        float dirX = -Mth.sin(bearing);
        float dirZ = Mth.cos(bearing);
        float root = ROOT_RADIUS + (random.nextFloat() - 0.5F) * 2 * RADIUS_JITTER;
        return new int[] { Math.round(dirX * root), Math.round(dirZ * root) };
    }

    /**
     * The blocks of one rib, in the order they are laid: the mound first, then up the rib from its root to its tip.
     *
     * @param yaw  the breach's facing, in degrees, as {@link Breach#yaw()}
     * @param seed the breach's seed
     */
    public static List<Block> rib(int rib, float yaw, long seed)
    {
        var random = new Random(seed ^ (rib + 1) * 0x5DEECE66DL);
        float bearing = (float) Math.toRadians(yaw + bearing(rib) + (random.nextFloat() - 0.5F) * 10);
        // Facing is +z turned by yaw, as the tear's normal
        float dirX = -Mth.sin(bearing);
        float dirZ = Mth.cos(bearing);

        float root = ROOT_RADIUS + (random.nextFloat() - 0.5F) * 2 * RADIUS_JITTER;
        float tip = TIP_RADIUS + (random.nextFloat() - 0.5F) * RADIUS_JITTER;
        float height = InvasionBalance.TEAR_HEIGHT_LAST + InvasionBalance.TEAR_LIFT + RISE_OVER + (random.nextFloat() - 0.5F) * 2 * RISE_JITTER;
        // A slight lean sideways, so the ribs aren't all in planes through the tear's middle
        float lean = (random.nextFloat() - 0.5F) * 0.5F;

        var order = new HashMap<Long, Float>();
        var parts = new HashMap<Long, Part>();

        // The mound, its blocks ordered by distance from the rib's root
        float rootX = dirX * root, rootZ = dirZ * root;
        int reach = (int) Math.ceil(MOUND_RADIUS);
        for (int dx = -reach; dx <= reach; dx++)
        {
            for (int dz = -reach; dz <= reach; dz++)
            {
                int x = Math.round(rootX) + dx, z = Math.round(rootZ) + dz;
                float distance = Mth.sqrt(sq(x - rootX) + sq(z - rootZ));
                if (distance > MOUND_RADIUS + random.nextFloat() * 0.6F)
                    continue;
                put(order, parts, x, -1, z, -1 + distance / 10, Part.MOUND);
                if (distance < MOUND_RADIUS * 0.55F)
                    put(order, parts, x, 0, z, -0.5F + distance / 10, Part.MOUND);
            }
        }

        float end = 1 + HOOK;
        for (float t = 0; t <= end; t += STEP / Math.max(height, root))
        {
            float angle = t * Mth.HALF_PI;
            float radius = tip + (root - tip) * Mth.cos(Math.min(angle, Mth.HALF_PI)) + BULGE * Mth.sin(Math.min(t, 1) * Mth.PI) * (1 - t * 0.5F);
            if (t > 1)
                radius = tip - (t - 1) * (root - tip) * 0.4F;
            float y = height * Mth.sin(angle) - 1;
            float side = lean * Mth.sin(Math.min(t, 1) * Mth.PI) * 2;
            float px = dirX * radius + dirZ * side;
            float pz = dirZ * radius - dirX * side;
            float thickness = Mth.lerp(Math.min(t, 1), ROOT_THICKNESS, TIP_THICKNESS);
            if (t > 1)
                thickness = TIP_THICKNESS * 0.9F;
            fill(order, parts, px, y, pz, thickness, t);
        }

        return laid(order, parts);
    }

    /**
     * Lays the blocks in the order they were reached, except that each must rest against one already laid, so the rib climbs as one body and never
     * floats a block it only touches at a corner. Blocks touching the rest only at corners are left out.
     */
    private static List<Block> laid(HashMap<Long, Float> order, HashMap<Long, Part> parts)
    {
        var blocks = new ArrayList<Block>(order.size());
        if (order.isEmpty())
            return blocks;
        Comparator<Long> byOrder = Comparator.<Long>comparingDouble(order::get).thenComparingLong(key -> key);
        var frontier = new PriorityQueue<Long>(byOrder);
        var queued = new HashSet<Long>();
        long first = order.keySet().stream().min(byOrder).orElseThrow();
        frontier.add(first);
        queued.add(first);
        while (!frontier.isEmpty())
        {
            long key = frontier.poll();
            int x = unpackX(key), y = unpackY(key), z = unpackZ(key);
            blocks.add(new Block(x, y, z, parts.get(key)));
            for (var side : SIDES)
            {
                long neighbour = pack(x + side[0], y + side[1], z + side[2]);
                if (order.containsKey(neighbour) && queued.add(neighbour))
                    frontier.add(neighbour);
            }
        }
        return blocks;
    }

    private static final int[][] SIDES = { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 1, 0 }, { 0, -1, 0 }, { 0, 0, 1 }, { 0, 0, -1 } };

    private static void fill(HashMap<Long, Float> order, HashMap<Long, Part> parts, float px, float py, float pz, float thickness, float t)
    {
        int reach = (int) Math.ceil(thickness);
        int bx = Mth.floor(px), by = Mth.floor(py), bz = Mth.floor(pz);
        for (int dx = -reach; dx <= reach; dx++)
        {
            for (int dy = -reach; dy <= reach; dy++)
            {
                for (int dz = -reach; dz <= reach; dz++)
                {
                    int x = bx + dx, y = by + dy, z = bz + dz;
                    float distance = Mth.sqrt(sq(x + 0.5F - px) + sq(y + 0.5F - py) + sq(z + 0.5F - pz));
                    // Always the block the line runs through, so even the tip never breaks apart
                    if (distance > thickness && !(dx == 0 && dy == 0 && dz == 0))
                        continue;
                    // Nearer the line first among those reached at once, so each block is laid against one already there
                    put(order, parts, x, y, z, t + distance * 1e-4F, t >= BARE_FROM || distance <= BONE_CORE ? Part.BONE : Part.SINEW);
                }
            }
        }
    }

    /**
     * Keeps the earliest moment each block is reached, and bone over sinew where both reach it, the mound giving way to the rib above ground.
     */
    private static void put(HashMap<Long, Float> order, HashMap<Long, Part> parts, int x, int y, int z, float t, Part part)
    {
        long key = pack(x, y, z);
        order.merge(key, t, Math::min);
        var old = parts.get(key);
        if (old == null || part.ordinal() > old.ordinal())
            parts.put(key, part);
    }

    private static float sq(float value)
    {
        return value * value;
    }

    private static long pack(int x, int y, int z)
    {
        return ((long) (x & 0xFFFFF) << 40) | ((long) (y & 0xFFFFF) << 20) | (z & 0xFFFFF);
    }

    private static int unpackX(long key)
    {
        return (int) (key >> 40) << 12 >> 12;
    }

    private static int unpackY(long key)
    {
        return (int) (key >> 20 & 0xFFFFF) << 12 >> 12;
    }

    private static int unpackZ(long key)
    {
        return (int) (key & 0xFFFFF) << 12 >> 12;
    }
}
