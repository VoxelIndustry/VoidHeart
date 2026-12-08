package net.voxelindustry.voidheart.common.content.glassed;

import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** Fused street glass with a smear of shadow caught in it, where someone stood when the flash came. */
public class ShadowedGlassBlock extends FusedGlassBlock
{
    public static final IntegerProperty SMEAR = IntegerProperty.create("smear", 0, 2);
    public static final int SMEARS = 3;

    public ShadowedGlassBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(getStateDefinition().any().setValue(SMEAR, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(SMEAR);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return defaultBlockState().setValue(SMEAR, Math.floorMod(context.getClickedPos().hashCode(), SMEARS));
    }
}
