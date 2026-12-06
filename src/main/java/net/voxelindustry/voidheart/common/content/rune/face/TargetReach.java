package net.voxelindustry.voidheart.common.content.rune.face;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

/**
 * Which blocks a rune on a face reaches by its form, apart from the game. A Touch reaches the block in front of the face, a Bolt the first it meets going
 * out and a Beam several along that line, until a wall it can't act on; a Chain the like blocks joined to the first, a Burst or Ward those around it.
 */
public final class TargetReach
{
    private TargetReach()
    {
    }

    /**
     * @param alike whether a block is of a kind with the one before it, for a Chain
     * @param own   the blocks the rune lies on, which it never acts on
     */
    public static List<BlockPos> blocks(Glyph form, BlockPos front, Direction out, Predicate<BlockPos> acts, Predicate<BlockPos> walls,
                                        BiPredicate<BlockPos, BlockPos> alike, Set<BlockPos> own)
    {
        Predicate<BlockPos> reachable = pos -> !own.contains(pos) && acts.test(pos);
        return switch (form)
        {
            case TOUCH -> reachable.test(front) ? List.of(front) : List.of();
            case BOLT -> line(front, out, reachable, walls, 1);
            case BEAM -> line(front, out, reachable, walls, RuneBalance.TARGET_BEAM_BLOCKS);
            case CHAIN -> reachable.test(front) ? chain(front, reachable, alike) : List.of();
            default -> around(front, reachable);
        };
    }

    private static List<BlockPos> line(BlockPos front, Direction out, Predicate<BlockPos> reachable, Predicate<BlockPos> walls, int most)
    {
        var found = new ArrayList<BlockPos>();
        for (int step = 0; step < RuneBalance.TARGET_LINE_BLOCKS && found.size() < most; step++)
        {
            var pos = front.relative(out, step);
            if (reachable.test(pos))
                found.add(pos);
            else if (walls.test(pos))
                break;
        }
        return found;
    }

    private static List<BlockPos> chain(BlockPos first, Predicate<BlockPos> reachable, BiPredicate<BlockPos, BlockPos> alike)
    {
        var found = new ArrayList<BlockPos>();
        var seen = new HashSet<BlockPos>();
        var queue = new ArrayDeque<BlockPos>();
        queue.add(first);
        seen.add(first);
        while (!queue.isEmpty() && found.size() < RuneBalance.TARGET_CHAIN_BLOCKS)
        {
            var pos = queue.poll();
            found.add(pos);
            for (var side : Direction.values())
            {
                var next = pos.relative(side);
                if (seen.add(next) && reachable.test(next) && alike.test(pos, next))
                    queue.add(next);
            }
        }
        return found;
    }

    private static List<BlockPos> around(BlockPos front, Predicate<BlockPos> reachable)
    {
        int radius = RuneBalance.TARGET_BURST_RADIUS;
        var found = new ArrayList<BlockPos>();
        for (var pos : BlockPos.betweenClosed(front.offset(-radius, -radius, -radius), front.offset(radius, radius, radius)))
            if (pos.distSqr(front) <= 2 * radius * radius && reachable.test(pos))
                found.add(pos.immutable());
        found.sort(Comparator.<BlockPos>comparingDouble(pos -> pos.distSqr(front)).thenComparing(Comparator.<BlockPos>naturalOrder()));
        return found;
    }
}
