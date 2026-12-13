package net.voxelindustry.voidheart.common.invasion;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The spire a calling breach closes its ribcage into: from each rib's tip a sinew leans in and up, the ribs fusing in a knot high over the tear, and out
 * of the knot a crown of bone rises, with two horns standing tall either side of it in the tear's plane, their tips leaning back in. It is laid in that
 * order, the ribs' reaches growing in together, and never where a rib already stands or where the tear hangs. Pure, so it is unit tested.
 * <p>
 * Positions are relative to the core block, as {@link RibPlan}'s.
 */
public final class SpirePlan
{
    // How far over the highest tip the ribs fuse, and how high the crown stands over the knot, in blocks
    private static final int   KNOT_OVER    = 3;
    private static final float KNOT_RADIUS  = 1.4F;
    private static final int   CROWN_HEIGHT = 5;
    private static final float CROWN_BASE   = 1.2F;
    private static final float CROWN_TOP    = 0.4F;
    // How a rib's reach bows up as it leans in, and how finely it is traced
    private static final float BOW          = 1.2F;
    private static final float STEP         = 0.08F;
    // The horns: where they start up the crown, how far out they swing at most, how tall they stand, and how finely they are traced
    private static final int   HORN_FROM    = 2;
    private static final float HORN_OUT     = 3.4F;
    private static final float HORN_TALL    = 8F;
    private static final int   HORN_STEPS   = 24;

    private SpirePlan()
    {
    }

    /**
     * @param tips  each grown rib's tip
     * @param ribs  every block of the ribs, which the spire leaves to them
     * @param yaw   the tear's facing, in degrees, as {@link Breach#yaw()}
     * @return the spire's blocks in the order they grow, none for a breach with no ribs
     */
    public static List<RibPlan.Block> plan(List<int[]> tips, Set<Long> ribs, float yaw)
    {
        if (tips.isEmpty())
            return List.of();
        int top = Integer.MIN_VALUE;
        for (var tip : tips)
            top = Math.max(top, tip[1]);
        int knot = top + KNOT_OVER;
        var laid = new LinkedHashSet<Long>();
        var blocks = new ArrayList<RibPlan.Block>();

        // The reaches, all growing at once, a step of each in turn
        for (float t = STEP; t <= 1 + 1e-4F; t += STEP)
            for (var tip : tips)
            {
                double x = tip[0] * (1 - t), z = tip[2] * (1 - t);
                double y = tip[1] + (knot - tip[1]) * t + BOW * Math.sin(Math.PI * t);
                add(blocks, laid, ribs, round(x), round(y), round(z), t < 0.6F ? RibPlan.Part.SINEW : RibPlan.Part.BONE);
            }
        // The knot they fuse in
        int reach = (int) Math.ceil(KNOT_RADIUS);
        for (int dy = -reach; dy <= reach; dy++)
            for (int dx = -reach; dx <= reach; dx++)
                for (int dz = -reach; dz <= reach; dz++)
                    if (dx * dx + dy * dy + dz * dz <= KNOT_RADIUS * KNOT_RADIUS)
                        add(blocks, laid, ribs, dx, knot + dy, dz, RibPlan.Part.SINEW);
        // The crown, narrowing as it rises
        for (int up = 1; up <= CROWN_HEIGHT; up++)
        {
            float radius = CROWN_BASE + (CROWN_TOP - CROWN_BASE) * (up - 1F) / (CROWN_HEIGHT - 1F);
            for (int dx = -2; dx <= 2; dx++)
                for (int dz = -2; dz <= 2; dz++)
                    if (dx == 0 && dz == 0 || dx * dx + dz * dz <= radius * radius)
                        add(blocks, laid, ribs, dx, knot + up, dz, RibPlan.Part.BONE);
        }
        // The horns, out across the tear's plane either side, swinging out then leaning back in toward their tips
        double rad = Math.toRadians(yaw);
        double rightX = Math.cos(rad), rightZ = Math.sin(rad);
        for (int side : new int[] { -1, 1 })
            for (int step = 0; step <= HORN_STEPS; step++)
            {
                double s = step / (double) HORN_STEPS;
                double out = 1 + (HORN_OUT - 1) * Math.sin(Math.PI * 0.75 * s);
                double up = HORN_FROM + HORN_TALL * s;
                add(blocks, laid, ribs, round(rightX * out * side), round(knot + up), round(rightZ * out * side), RibPlan.Part.BONE);
            }
        return blocks;
    }

    /**
     * The top of the spire's crown over its middle, where the tentacle docks, relative to the core; or 0 for no spire.
     */
    public static int crownTop(List<RibPlan.Block> spire)
    {
        int top = Integer.MIN_VALUE;
        for (var block : spire)
            if (block.dx() == 0 && block.dz() == 0)
                top = Math.max(top, block.dy());
        return top == Integer.MIN_VALUE ? 0 : top;
    }

    /**
     * The sinew that grows round the docked tip to clamp it: two rings round the crown's top, where nothing of the spire stands.
     */
    public static List<RibPlan.Block> clamp(List<RibPlan.Block> spire)
    {
        if (spire.isEmpty())
            return List.of();
        int top = crownTop(spire);
        var taken = new HashSet<Long>();
        for (var block : spire)
            taken.add(key(block.dx(), block.dy(), block.dz()));
        var clamp = new ArrayList<RibPlan.Block>();
        for (int dy = top - 1; dy <= top + 1; dy++)
            for (int dx = -2; dx <= 2; dx++)
                for (int dz = -2; dz <= 2; dz++)
                {
                    int ring = dx * dx + dz * dz;
                    if (ring < 2 || ring > 5 || taken.contains(key(dx, dy, dz)))
                        continue;
                    clamp.add(new RibPlan.Block(dx, dy, dz, RibPlan.Part.SINEW));
                }
        return clamp;
    }

    /**
     * The highest of a breach's blocks of the tear, from its foot up, its last height and lift included: the spire stays above it.
     */
    public static int tearTop()
    {
        return (int) Math.ceil(InvasionBalance.TEAR_LIFT + InvasionBalance.TEAR_HEIGHT_LAST);
    }

    private static void add(List<RibPlan.Block> blocks, Set<Long> laid, Set<Long> ribs, int dx, int dy, int dz, RibPlan.Part part)
    {
        int halfWidth = (int) Math.ceil(InvasionBalance.TEAR_WIDTH_LAST / 2);
        if (dy <= tearTop() && Math.abs(dx) <= halfWidth && Math.abs(dz) <= halfWidth)
            return;
        long key = key(dx, dy, dz);
        if (ribs.contains(key) || !laid.add(key))
            return;
        blocks.add(new RibPlan.Block(dx, dy, dz, part));
    }

    public static long key(int dx, int dy, int dz)
    {
        return ((long) (dx & 0xFFFF) << 32) | ((long) (dy & 0xFFFF) << 16) | (dz & 0xFFFF);
    }

    private static int round(double value)
    {
        return (int) Math.floor(value + 0.5);
    }

    /**
     * The blocks of every grown rib, as keys, which the spire never lays over.
     */
    public static Set<Long> ribKeys(List<List<RibPlan.Block>> ribs)
    {
        var keys = new HashSet<Long>();
        for (var rib : ribs)
            for (var block : rib)
                keys.add(key(block.dx(), block.dy(), block.dz()));
        return keys;
    }
}
