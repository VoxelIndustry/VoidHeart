package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A void-touched weed growing wild near ley nodes and fissures. Cut with a sickle, it gives a scion of a plain strain. One come up in a pylon's field is
 * charged, and its strain feeds on void energy.
 */
public class VoidWeedBlock extends VegetationBlock
{
    public static final BooleanProperty CHARGED = BooleanProperty.create("charged");

    private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 12, 14);

    public VoidWeedBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(CHARGED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(CHARGED);
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos)
    {
        return state.is(BlockTags.SUBSTRATE_OVERWORLD) || state.is(GlebeContent.GLEBE_GROUND) && state.isFaceSturdy(level, pos, net.minecraft.core.Direction.UP);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
    }
}
