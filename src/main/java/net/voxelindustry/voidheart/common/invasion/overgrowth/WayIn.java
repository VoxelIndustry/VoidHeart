package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.ArrayDeque;
import java.util.HashSet;

/** Whether anything on foot could walk in to a place from open ground: a way two high, climbing a block at a time at most and never dropping far. Pure. */
final class WayIn
{
    /** How far down something on its way in would step off, in blocks. */
    static final int DROPS = 3;

    interface Ground
    {
        /** Whether nothing is in the way in a block. */
        boolean clear(BlockPos at);

        /** Whether what is in a block can be stood on, no higher than itself. */
        boolean holds(BlockPos at);
    }

    private WayIn()
    {
    }

    /** Looks from the place outward, so each step is the reverse of one coming in. */
    static boolean leads(BlockPos to, int out, Ground ground)
    {
        var seen = new HashSet<BlockPos>();
        var next = new ArrayDeque<BlockPos>();
        for (var at : BlockPos.betweenClosed(to.offset(-1, -1, -1), to.offset(1, 1, 1)))
            if (stands(at, ground) && seen.add(at.immutable()))
                next.add(at.immutable());
        while (!next.isEmpty())
        {
            var at = next.poll();
            int dx = at.getX() - to.getX(), dz = at.getZ() - to.getZ();
            if (dx * dx + dz * dz >= out * out)
                return true;
            for (var way : Direction.Plane.HORIZONTAL)
                for (int up = -1; up <= DROPS; up++)
                {
                    var from = at.relative(way).above(up);
                    if (!seen.contains(from) && stands(from, ground) && passes(from, at, up, ground))
                    {
                        seen.add(from);
                        next.add(from);
                    }
                }
        }
        return false;
    }

    private static boolean stands(BlockPos at, Ground ground)
    {
        return ground.holds(at.below()) && ground.clear(at) && ground.clear(at.above());
    }

    /** Coming from {@code up} blocks over a place: down past what is over it, or with room to jump from under it. */
    private static boolean passes(BlockPos from, BlockPos to, int up, Ground ground)
    {
        if (up < 0)
            return ground.clear(from.above(2));
        for (int over = 2; over <= up + 1; over++)
            if (!ground.clear(to.above(over)))
                return false;
        return true;
    }
}
