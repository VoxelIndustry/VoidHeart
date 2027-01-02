package net.voxelindustry.voidheart.common.content.conquest.portal;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

/** A brick of a ring a Conquest Core is set in, which no blast breaks. */
public class ConquestFrameBlock extends Block
{
    /** The way to the opening it lies against. */
    public static final EnumProperty<Direction> INWARD = BlockStateProperties.FACING;
    public static final BooleanProperty         LIT    = BlockStateProperties.LIT;

    public ConquestFrameBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(INWARD, Direction.UP).setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(INWARD, LIT);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation)
    {
        return state.setValue(INWARD, rotation.rotate(state.getValue(INWARD)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror)
    {
        return state.rotate(mirror.getRotation(state.getValue(INWARD)));
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData)
    {
        return new ItemStack(VoidHeartBlocks.VOIDSTONE_BRICKS);
    }
}
