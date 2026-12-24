package net.voxelindustry.voidheart.common.content.palatine.forge;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** The bed of the forge's fire, its cracks alight while it burns. */
public class CoalsBlock extends Block
{
    public static final BooleanProperty LIT = ForgeFireBlock.LIT;

    public CoalsBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(LIT, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(LIT);
    }
}
