package net.voxelindustry.voidheart.common.energy.fold;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.content.crystal.CradleBalance;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;

/**
 * The place a Reverse Field Fold reaches, cut down to a grid of columns for its globe: per cell, the height of the top of the highest block the Oculus
 * would colour within the recorded reach of the center, and that block. Taken by the server from the far level while it is loaded, kept by the fold and
 * synced to its viewers, who colour it.
 *
 * @param tops   per cell, row by row along z, the y over the highest coloured block, or {@link #NONE} where none or outside the disc
 * @param states per cell, that block's {@link Block#getId} state id, or {@link #NONE}
 */
public record FoldRelief(BlockPos center, int surface, int[] tops, int[] states)
{
    /** Cells across the reach. */
    public static final int CELLS = 24;
    public static final int NONE  = Integer.MIN_VALUE;

    public boolean filled(int x, int z)
    {
        return tops[z * CELLS + x] != NONE;
    }

    public int top(int x, int z)
    {
        return tops[z * CELLS + x];
    }

    public int state(int x, int z)
    {
        return states[z * CELLS + x];
    }

    public boolean sameAs(@Nullable FoldRelief other)
    {
        return other != null && center.equals(other.center) && surface == other.surface && Arrays.equals(tops, other.tops)
               && Arrays.equals(states, other.states);
    }

    /**
     * The world X or Z of a cell's middle column.
     */
    public static int column(int center, int cell)
    {
        int radius = CradleBalance.RECORD_RADIUS;
        double cellSize = (radius * 2 + 1) / (double) CELLS;
        return center - radius + (int) Math.floor((cell + 0.5) * cellSize);
    }

    /**
     * Whether a column lies within the recorded disc round the center.
     */
    public static boolean inDisc(BlockPos center, int x, int z)
    {
        long dx = x - center.getX(), dz = z - center.getZ();
        return dx * dx + dz * dz <= (long) CradleBalance.RECORD_RADIUS * CradleBalance.RECORD_RADIUS;
    }

    /**
     * Samples the far place where its chunks are loaded, keeping what the last sample saw elsewhere.
     *
     * @return nothing when no column could be read and none was known
     */
    public static @Nullable FoldRelief sample(ServerLevel level, BlockPos center, @Nullable FoldRelief previous)
    {
        boolean keep = previous != null && previous.center.equals(center);
        var tops = keep ? previous.tops.clone() : filledWith(NONE);
        var states = keep ? previous.states.clone() : filledWith(NONE);
        int radius = CradleBalance.RECORD_RADIUS;
        int high = Math.min(center.getY() + radius, level.getMaxY());
        int low = Math.max(center.getY() - radius, level.getMinY());
        boolean read = keep;

        for (int cellZ = 0; cellZ < CELLS; cellZ++)
        {
            for (int cellX = 0; cellX < CELLS; cellX++)
            {
                int x = column(center.getX(), cellX), z = column(center.getZ(), cellZ);
                int index = cellZ * CELLS + cellX;
                if (!inDisc(center, x, z))
                    continue;
                var chunk = level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z));
                if (chunk == null)
                    continue;
                read = true;
                tops[index] = NONE;
                states[index] = NONE;
                var pos = new BlockPos.MutableBlockPos(x, high, z);
                for (int y = high; y >= low; y--)
                {
                    var state = chunk.getBlockState(pos.setY(y));
                    if (coloured(state))
                    {
                        tops[index] = y + 1;
                        states[index] = Block.getId(state);
                        break;
                    }
                }
            }
        }
        if (!read)
            return null;
        return new FoldRelief(center, surfaceOf(tops, center.getY()), tops, states);
    }

    /**
     * Whether the Oculus colours a block: anything solid, and water and lava.
     */
    @SuppressWarnings("deprecation")
    static boolean coloured(BlockState state)
    {
        if (state.isAir())
            return false;
        if (state.isSolid())
            return true;
        var fluid = state.getFluidState();
        return fluid.is(FluidTags.WATER) || fluid.is(FluidTags.LAVA);
    }

    /**
     * The median height of the land, where the globe rests it. Pure, so it is unit tested.
     */
    static int surfaceOf(int[] tops, int fallback)
    {
        var found = Arrays.stream(tops).filter(top -> top != NONE).sorted().toArray();
        return found.length == 0 ? fallback : found[found.length / 2];
    }

    private static int[] filledWith(int value)
    {
        var cells = new int[CELLS * CELLS];
        Arrays.fill(cells, value);
        return cells;
    }
}
