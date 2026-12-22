package net.voxelindustry.voidheart.client.render.oculus;

import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.energy.fold.FoldRelief;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * A Reverse Field Fold's far land, as the server synced it, coloured as the Oculus colours land: per cell, the height of the top of the highest coloured
 * block and that block's colour. Worked out again only when the fold is sent a new relief.
 */
public final class FoldMiniature
{
    /** Cells across the reach. */
    public static final int CELLS = FoldRelief.CELLS;

    /**
     * @param tops   per cell, row by row along z, the y of the top of the highest coloured block, or {@link Integer#MIN_VALUE} where none or outside the disc
     * @param colors per cell, that block's colour, opaque
     */
    public record Relief(BlockPos center, int surface, int[] tops, int[] colors)
    {
        public boolean filled(int x, int z)
        {
            return tops[z * CELLS + x] != Integer.MIN_VALUE;
        }

        public int top(int x, int z)
        {
            return tops[z * CELLS + x];
        }

        public int color(int x, int z)
        {
            return colors[z * CELLS + x];
        }
    }

    // Keyed by the synced relief itself, which a fold replaces whole when the far land changes
    private static final Map<FoldRelief, Relief> CACHE = new WeakHashMap<>();

    private FoldMiniature()
    {
    }

    /**
     * The coloured relief of what a fold last saw of its far place. Main thread only.
     */
    public static @Nullable Relief of(@Nullable FoldRelief relief)
    {
        if (relief == null)
            return null;
        return CACHE.computeIfAbsent(relief, FoldMiniature::colour);
    }

    private static Relief colour(FoldRelief relief)
    {
        var tops = relief.tops().clone();
        var colors = new int[tops.length];
        for (int index = 0; index < tops.length; index++)
        {
            if (tops[index] == FoldRelief.NONE)
                continue;
            colors[index] = colorOf(Block.stateById(relief.states()[index]));
        }
        return new Relief(relief.center(), relief.surface(), tops, colors);
    }

    /** The one opaque colour a block takes in a miniature. Main thread only. */
    public static int colorOf(BlockState state)
    {
        var entry = OculusPalette.of(state);
        if (!entry.filled())
            return ARGB.opaque(state.getMapColor(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).col);
        return ARGB.opaque(entry.tint() == null ? entry.color() : ARGB.multiply(entry.color(), entry.tint().color(state)));
    }

    public static void clear()
    {
        CACHE.clear();
    }
}
