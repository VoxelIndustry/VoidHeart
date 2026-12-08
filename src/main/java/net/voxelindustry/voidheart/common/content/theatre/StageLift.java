package net.voxelindustry.voidheart.common.content.theatre;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Where an understage lift goes when its winch is turned. At rest on the understage floor it rises until it is flush with a floor around it again, the
 * stage's; raised, it sinks back until it rests on something. It never travels further than {@link #MOST_STEPS}.
 */
public final class StageLift
{
    public static final int MOST_STEPS = 12;
    /** How far a winch looks for its lift. */
    public static final int WINCH_REACH = 8;
    public static final int MOST_PLATFORM = 25;

    private StageLift()
    {
    }

    /**
     * @param platform the lift's blocks, all on one level
     * @param solid    whether a position is solid, the lift's own blocks counted as open
     * @return how many blocks it moves, up positive, or 0 if it can't move
     */
    public static int travel(List<BlockPos> platform, Predicate<BlockPos> solid)
    {
        if (platform.isEmpty())
            return 0;
        Set<BlockPos> own = new HashSet<>(platform);
        Predicate<BlockPos> other = pos -> !own.contains(pos) && solid.test(pos);

        boolean resting = platform.stream().anyMatch(pos -> other.test(pos.below()));
        if (!resting)
        {
            for (int down = 1; down <= MOST_STEPS; down++)
            {
                final int step = down;
                if (platform.stream().anyMatch(pos -> other.test(pos.below(step))))
                    return 1 - down;
            }
            return -MOST_STEPS;
        }

        for (int up = 1; up <= MOST_STEPS; up++)
        {
            final int step = up;
            if (platform.stream().anyMatch(pos -> other.test(pos.above(step))))
                return up - 1;
            if (flush(platform, own, step, solid))
                return up;
        }
        return MOST_STEPS;
    }

    /** Whether, raised by {@code up}, at least half the lift's edge is bordered by floor level with it: a stray block beside the shaft never stops it. */
    private static boolean flush(List<BlockPos> platform, Set<BlockPos> own, int up, Predicate<BlockPos> solid)
    {
        int bordered = 0;
        int border = 0;
        for (var pos : platform)
        {
            var raised = pos.above(up);
            for (var side : Direction.Plane.HORIZONTAL)
            {
                var beside = pos.relative(side);
                if (own.contains(beside))
                    continue;
                border++;
                if (solid.test(raised.relative(side)))
                    bordered++;
            }
        }
        return bordered * 2 >= border;
    }
}
