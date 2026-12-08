package net.voxelindustry.voidheart.common.content.rime;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A thin rime lying on the Rime Bastion's ledges and floors. Unlike snow it never melts under a lamp, and it is too thin to slow anyone.
 */
public class RimeCrustBlock extends CarpetBlock
{
    private static final VoxelShape SHAPE = Block.column(16.0, 0.0, 2.0);

    public RimeCrustBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
    }
}
