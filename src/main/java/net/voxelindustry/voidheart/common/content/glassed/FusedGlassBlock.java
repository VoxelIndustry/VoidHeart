package net.voxelindustry.voidheart.common.content.glassed;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The streets the flash turned to glass. Fused, brittle and shadowed glass read as one sheet, so no face shows between them.
 */
public class FusedGlassBlock extends TransparentBlock
{
    public FusedGlassBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    protected boolean skipRendering(BlockState state, BlockState neighborState, Direction direction)
    {
        // Decided here for the whole family, as the vanilla rule would also hide a face beside a broken or mending cell of the same block
        if (neighborState.getBlock() instanceof FusedGlassBlock)
            return isWhole(neighborState);
        return super.skipRendering(state, neighborState, direction);
    }

    /** Whether the cell fills its block, which only broken and mending brittle glass don't. */
    protected static boolean isWhole(BlockState state)
    {
        return !(state.getBlock() instanceof BrittleGlassBlock) || BrittleGlassBlock.stage(state).bearsWeight();
    }
}
