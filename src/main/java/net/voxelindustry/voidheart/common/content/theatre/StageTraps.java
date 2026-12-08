package net.voxelindustry.voidheart.common.content.theatre;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.function.Predicate;

/**
 * Which stage traps open together: the one stepped on and those joined to it side by side on the same level, nearest first.
 */
public final class StageTraps
{
    private StageTraps()
    {
    }

    /**
     * @param isTrap whether a position holds a closed trap
     * @param most   how many traps at most, the stepped one included
     * @return the joined traps, nearest first by steps across the boards, starting with {@code start} if it is one
     */
    public static List<BlockPos> joined(BlockPos start, Predicate<BlockPos> isTrap, int most)
    {
        var found = new ArrayList<BlockPos>();
        if (!isTrap.test(start))
            return found;

        var seen = new HashSet<BlockPos>();
        var queue = new ArrayDeque<BlockPos>();
        queue.add(start.immutable());
        seen.add(start.immutable());
        while (!queue.isEmpty() && found.size() < most)
        {
            var pos = queue.poll();
            found.add(pos);
            for (var side : Direction.Plane.HORIZONTAL)
            {
                var next = pos.relative(side);
                if (seen.add(next) && isTrap.test(next))
                    queue.add(next);
            }
        }
        return found;
    }
}
