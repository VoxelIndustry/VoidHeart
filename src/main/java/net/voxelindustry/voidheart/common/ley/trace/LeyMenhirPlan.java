package net.voxelindustry.voidheart.common.ley.trace;

import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.voxelindustry.voidheart.common.ley.LeyEdge;

import java.util.ArrayList;
import java.util.List;

/**
 * Where the standing stones of a ley line stand: one every {@link #MIN_SPACING} to {@link #MAX_SPACING} blocks along it, clear of the
 * nodes at its ends, so a line of them points the way to the next node. Pure, drawn from the edge alone, so every chunk agrees on the
 * stones of a line however it is reached.
 */
public final class LeyMenhirPlan
{
    public static final int MIN_SPACING = 80;
    public static final int MAX_SPACING = 120;
    /** No stone this close to a node, where the Old Anchor and its plaza stand. */
    public static final int NODE_CLEARANCE = 40;
    public static final int PATCH_RADIUS = 2;
    public static final int MAX_HEIGHT = 3;
    public static final int MAX_FALLEN = 3;
    /** Settling a stone into its chunk moves it this far at most on each axis. */
    private static final int SETTLE_MARGIN = Math.max(PATCH_RADIUS, MAX_FALLEN + 1);
    private static final double MAX_SETTLE_SHIFT = Math.sqrt(2) * SETTLE_MARGIN;

    private static final float FALLEN_CHANCE = 0.25F;

    /**
     * @param height blocks of the stone still standing, or of the stump when it fell
     * @param fall   the way its top fell, along the line, or null if it stands whole
     * @param fallen length of the fallen piece, 0 if it stands whole
     * @param seed   for the seared ground at its foot
     */
    public record Menhir(int x, int z, int height, Direction fall, int fallen, long seed)
    {
    }

    private LeyMenhirPlan()
    {
    }

    public static List<Menhir> along(LeyEdge edge)
    {
        var menhirs = new ArrayList<Menhir>();
        double length = edge.length();
        double clearance = NODE_CLEARANCE + MAX_SETTLE_SHIFT;
        if (length < 2 * clearance + MIN_SPACING / 2.0)
            return menhirs;

        var random = RandomSource.create(edge.from() * 0x9E3779B97F4A7C15L ^ edge.to() * 0xC2B2AE3D27D4EB4FL);
        double dx = (edge.toX() - edge.fromX()) / length;
        double dz = (edge.toZ() - edge.fromZ()) / length;
        var along = Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? Direction.EAST : Direction.WEST) : (dz > 0 ? Direction.SOUTH : Direction.NORTH);

        double at = clearance + random.nextInt(MAX_SPACING - MIN_SPACING + 1) / 2.0;
        while (at < length - clearance)
        {
            int x = settle((int) Math.floor(edge.fromX() + dx * at));
            int z = settle((int) Math.floor(edge.fromZ() + dz * at));
            boolean fell = random.nextFloat() < FALLEN_CHANCE;
            int height = fell ? 1 : 1 + random.nextInt(MAX_HEIGHT);
            var fall = fell ? (random.nextBoolean() ? along : along.getOpposite()) : null;
            int fallen = fell ? 2 + random.nextInt(MAX_FALLEN - 1) : 0;
            menhirs.add(new Menhir(x, z, height, fall, fallen, random.nextLong()));
            at += MIN_SPACING + random.nextInt(MAX_SPACING - MIN_SPACING + 1);
        }
        return menhirs;
    }

    /**
     * Keeps a stone, its seared ground and its fallen piece inside its own chunk, so it is laid whole when that chunk is generated.
     */
    static int settle(int coordinate)
    {
        int margin = SETTLE_MARGIN;
        int base = Math.floorDiv(coordinate, 16) * 16;
        return Math.clamp(coordinate, base + margin, base + 15 - margin);
    }

    /**
     * Cells of seared ground round a stone's foot, thinning out toward the edge.
     */
    public static List<int[]> searedPatch(Menhir menhir)
    {
        var random = RandomSource.create(menhir.seed());
        var cells = new ArrayList<int[]>();
        for (int dx = -PATCH_RADIUS; dx <= PATCH_RADIUS; dx++)
        {
            for (int dz = -PATCH_RADIUS; dz <= PATCH_RADIUS; dz++)
            {
                double distance = Math.sqrt(dx * dx + dz * dz);
                if (distance > PATCH_RADIUS + 0.5)
                    continue;
                float keep = distance < 1.5 ? 0.95F : 0.45F;
                if (random.nextFloat() < keep)
                    cells.add(new int[] { menhir.x() + dx, menhir.z() + dz });
            }
        }
        return cells;
    }
}
