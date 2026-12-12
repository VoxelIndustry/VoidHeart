package net.voxelindustry.voidheart.common.content.abomination.labour;

import net.minecraft.core.BlockPos;
import net.voxelindustry.voidheart.common.content.abomination.AbominationBalance;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/**
 * Which logs make one grown tree, so a labourer fells it whole and never a building. A tree is the logs joined to a log standing on soil, edges and corners
 * counted, none lower than it and all within reach of it. It stands on one trunk, at most two by two on the ground; another log resting on something, as a
 * neighbouring tree's trunk or a wall's sill would, makes it a structure, left alone. And it must wear leaves the world grew, which a placed leaf is not.
 */
public final class TreeFelling
{
    /** What the felling needs to know of the world. */
    public interface Ground
    {
        boolean log(BlockPos pos);

        /** Leaves grown with the tree, not placed by anyone. */
        boolean grownLeaves(BlockPos pos);

        /** Soil a tree grows from. */
        boolean soil(BlockPos pos);

        /** Something under a log holds it up: neither air, nor a plant, nor leaves, nor another log. */
        boolean rests(BlockPos pos);
    }

    /** A tree to fell: its logs, lowest first, and where its trunk meets the soil, for saplings. */
    public record Tree(BlockPos base, List<BlockPos> logs, List<BlockPos> stumps)
    {
        public int size()
        {
            return logs.size();
        }
    }

    private TreeFelling()
    {
    }

    /** The tree standing on this log, or none when the log is no tree's foot or the logs around it make something built. */
    public static @Nullable Tree find(Ground ground, BlockPos base)
    {
        if (!ground.log(base) || !ground.soil(base.below()))
            return null;
        var seen = new HashSet<BlockPos>();
        var logs = new ArrayList<BlockPos>();
        var queue = new ArrayDeque<BlockPos>();
        seen.add(base);
        queue.add(base);
        while (!queue.isEmpty())
        {
            var pos = queue.poll();
            logs.add(pos);
            if (logs.size() > AbominationBalance.TREE_MAX_LOGS)
                return null;
            for (int dx = -1; dx <= 1; dx++)
                for (int dy = -1; dy <= 1; dy++)
                    for (int dz = -1; dz <= 1; dz++)
                    {
                        var next = pos.offset(dx, dy, dz);
                        if (seen.contains(next) || !ground.log(next))
                            continue;
                        seen.add(next);
                        if (next.getY() < base.getY())
                            return null;
                        if (next.getY() - base.getY() >= AbominationBalance.TREE_MAX_HEIGHT || Math.abs(next.getX() - base.getX()) > AbominationBalance.TREE_MAX_SPREAD
                            || Math.abs(next.getZ() - base.getZ()) > AbominationBalance.TREE_MAX_SPREAD)
                            return null;
                        queue.add(next);
                    }
        }

        // One trunk, two by two at most, holds the whole tree up
        int minX = base.getX(), maxX = base.getX(), minZ = base.getZ(), maxZ = base.getZ();
        var stumps = new ArrayList<BlockPos>();
        for (var pos : logs)
        {
            if (!ground.rests(pos))
                continue;
            if (pos.getY() != base.getY() || !ground.soil(pos.below()))
                return null;
            minX = Math.min(minX, pos.getX());
            maxX = Math.max(maxX, pos.getX());
            minZ = Math.min(minZ, pos.getZ());
            maxZ = Math.max(maxZ, pos.getZ());
            stumps.add(pos);
        }
        if (maxX - minX > 1 || maxZ - minZ > 1)
            return null;

        var leaves = new HashSet<BlockPos>();
        for (var pos : logs)
            for (var side : net.minecraft.core.Direction.values())
            {
                var next = pos.relative(side);
                if (ground.grownLeaves(next))
                    leaves.add(next);
            }
        if (leaves.size() < AbominationBalance.TREE_MIN_LEAVES)
            return null;

        logs.sort((a, b) -> Integer.compare(a.getY(), b.getY()));
        return new Tree(base, List.copyOf(logs), List.copyOf(stumps));
    }

    /** Ticks of chopping before a tree of so many logs falls. */
    public static int chopTicks(int logs)
    {
        return AbominationBalance.CHOP_TICKS_BASE + logs * AbominationBalance.CHOP_TICKS_PER_LOG;
    }
}
