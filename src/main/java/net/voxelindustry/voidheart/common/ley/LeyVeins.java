package net.voxelindustry.voidheart.common.ley;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.SplittableRandom;
import java.util.function.IntBinaryOperator;

/**
 * Where ley-veined stone lies around a node: a few small clusters buried in the ground near it, worked out from the world seed and the node alone so
 * every chunk they cross, and every Ley Divining Rod raised near them, agrees on them.
 */
public final class LeyVeins
{
    /**
     * Farthest a cluster's heart lies from its node, across the ground, in blocks.
     */
    public static final int RADIUS = 12;
    /**
     * Nearest a cluster's heart lies, so the veins are dug for beside a node and not under its column.
     */
    public static final int NEAREST = 3;
    /**
     * How far a cluster's blocks may stray from its heart, so whatever looks for veins near a place knows how far past {@link #RADIUS} to look.
     */
    public static final int SPREAD = 5;
    /**
     * Blocks under the ground a cluster's heart lies, from the shallowest to the deepest.
     */
    public static final int SHALLOWEST = 5;
    public static final int DEEPEST = 18;
    public static final int MIN_CLUSTER_SIZE = 3;
    public static final int MAX_CLUSTER_SIZE = SPREAD;

    private static final long SALT = 0x6C65795665696E73L;

    private LeyVeins()
    {
    }

    /**
     * Clusters around a node of this kind: anchors and major anchors, where structures pin the lattice, hold a third; minor anchors hold two like wild
     * nodes.
     */
    public static int clusters(LeyNodeKind kind)
    {
        return kind.isAnchor() && kind != LeyNodeKind.MINOR_ANCHOR ? 3 : 2;
    }

    /**
     * Every vein block around a node, in no particular order and each once.
     *
     * @param ground height of the solid ground at a column, which each cluster's depth counts down from at its own heart, so slopes keep them buried
     */
    public static List<BlockPos> around(long worldSeed, LeyNode node, IntBinaryOperator ground)
    {
        var random = new SplittableRandom(mix(worldSeed ^ SALT, node.id()));
        var veins = new LinkedHashSet<BlockPos>();
        int clusters = clusters(node.kind());
        double turn = random.nextDouble() * 2 * Math.PI;
        for (int cluster = 0; cluster < clusters; cluster++)
        {
            // Spread evenly around the node, give or take, so two clusters never merge into one
            double angle = turn + cluster * 2 * Math.PI / clusters + (random.nextDouble() - 0.5) * Math.PI / clusters;
            double distance = NEAREST + random.nextDouble() * (RADIUS - NEAREST);
            int heartX = node.x() + (int) Math.round(Math.cos(angle) * distance);
            int heartZ = node.z() + (int) Math.round(Math.sin(angle) * distance);
            var heart = new BlockPos(heartX, ground.applyAsInt(heartX, heartZ) - SHALLOWEST - random.nextInt(DEEPEST - SHALLOWEST + 1), heartZ);
            grow(veins, heart, MIN_CLUSTER_SIZE + random.nextInt(MAX_CLUSTER_SIZE - MIN_CLUSTER_SIZE + 1), ground, random);
        }
        return new ArrayList<>(veins);
    }

    /**
     * A cluster grows block by block onto a face of one it already holds, so it stays in one piece, and never nearer its own column's ground than {@link #SHALLOWEST}.
     */
    private static void grow(LinkedHashSet<BlockPos> veins, BlockPos heart, int size, IntBinaryOperator ground, SplittableRandom random)
    {
        var cluster = new ArrayList<BlockPos>();
        cluster.add(heart);
        veins.add(heart);
        var directions = Direction.values();
        int tries = 0;
        while (cluster.size() < size && tries++ < size * 8)
        {
            var from = cluster.get(random.nextInt(cluster.size()));
            var next = from.relative(directions[random.nextInt(directions.length)]);
            if (cluster.contains(next) || next.getY() > ground.applyAsInt(next.getX(), next.getZ()) - SHALLOWEST)
                continue;
            cluster.add(next);
            veins.add(next);
        }
    }

    private static long mix(long seed, long value)
    {
        long z = seed + value * 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
