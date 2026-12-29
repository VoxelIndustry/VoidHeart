package net.voxelindustry.voidheart.common.invasion.overgrowth;

import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** Where the Verdure can creep from a patch of it: on through the open, round corners and in at whatever stands open, but never through a wall. Pure, so it is unit tested. */
final class VerdureCreep
{
    private static final Direction[] WAYS = Direction.values();

    interface Ground
    {
        /** Whether it passes through a place: air, plants or an open door. */
        boolean open(long at);

        /** Whether it could lie there. */
        boolean takes(long at);
    }

    private VerdureCreep()
    {
    }

    /** Every place within a few blocks of one it can come to and take, nearest first. */
    static LongArrayList around(Ground ground, long from, int reach)
    {
        var taken = new LongArrayList();
        var seen = new LongOpenHashSet();
        var open = new LongArrayFIFOQueue();
        seen.add(from);
        open.enqueue(from);
        // A step more than it reaches, to come round the edge of a roof
        for (int step = 0; step <= reach && !open.isEmpty(); step++)
            for (int left = open.size(); left > 0; left--)
            {
                long at = open.dequeueLong();
                for (var way : WAYS)
                {
                    long next = BlockPos.offset(at, way);
                    if (far(from, next, reach) || !seen.add(next) || !ground.open(next))
                        continue;
                    open.enqueue(next);
                    if (ground.takes(next))
                        taken.add(next);
                }
            }
        return taken;
    }

    private static boolean far(long from, long to, int reach)
    {
        return Math.abs(BlockPos.getX(from) - BlockPos.getX(to)) > reach || Math.abs(BlockPos.getY(from) - BlockPos.getY(to)) > reach
                || Math.abs(BlockPos.getZ(from) - BlockPos.getZ(to)) > reach;
    }
}
