package net.voxelindustry.voidheart.common.content.voidtemple;

import it.unimi.dsi.fastutil.HashCommon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;

/**
 * What the Void Temple's breathing veins and phasing masonry share: a patch of either keeps one clock, worked out from the four-block cell of the dungeon's
 * lattice it lies in and the game time, so the server and every client agree with nothing saved or synced, and every block of a patch acts together. A
 * dungeon lays each patch inside one cell.
 */
public final class TempleClock
{
    private TempleClock()
    {
    }

    /**
     * The seed shared by every block of the four-by-four cell, at this height, that holds {@code pos}.
     */
    public static long patchSeed(BlockPos pos, long salt)
    {
        long cell = BlockPos.asLong(pos.getX() >> 2, pos.getY(), pos.getZ() >> 2);
        return HashCommon.murmurHash3(cell ^ salt);
    }

    /**
     * How many ticks into a cycle of {@code period} ticks a clock with this seed stands.
     */
    public static int ticksInto(long seed, long gameTime, int period)
    {
        return (int) Long.remainderUnsigned(gameTime + (seed >>> 24), period);
    }

    /**
     * A length between {@code least} and {@code least + spread - 1} ticks, drawn from the seed's low bits.
     */
    public static int spread(long seed, int least, int spread)
    {
        return least + (int) Long.remainderUnsigned(seed, spread);
    }

    /**
     * Whether this block speaks for its patch: none of its kind lies west or north of it in the same cell, so a patch sounds once, from its corner, rather
     * than as a choir or not at all.
     */
    public static boolean voicesPatch(BlockGetter level, BlockPos pos)
    {
        var block = level.getBlockState(pos).getBlock();
        for (var side : new Direction[] { Direction.WEST, Direction.NORTH })
        {
            var neighbour = pos.relative(side);
            if (neighbour.getX() >> 2 == pos.getX() >> 2 && neighbour.getZ() >> 2 == pos.getZ() >> 2 && level.getBlockState(neighbour).is(block))
                return false;
        }
        return true;
    }
}
