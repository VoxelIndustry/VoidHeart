package net.voxelindustry.voidheart.common.content.shores.mark;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A length of the fluted shaft of one of the Lamplighter's avenue posts; its head, the length a lamp stands on, flares out into a capital to carry it.
 */
public class LampPostBlock extends Block
{
    public static final BooleanProperty HEAD = BooleanProperty.create("head");

    /** The shaft, and the capital its head flares into, in pixels. */
    public static final double[] SHAFT   = { 5, 0, 5, 11, 16, 11 };
    public static final double[] CAPITAL = { 3.5, 13, 3.5, 12.5, 16, 12.5 };

    private static final VoxelShape SHAFT_SHAPE = Block.box(SHAFT[0], SHAFT[1], SHAFT[2], SHAFT[3], SHAFT[4], SHAFT[5]);
    private static final VoxelShape HEAD_SHAPE  = Shapes.or(SHAFT_SHAPE, Block.box(CAPITAL[0], CAPITAL[1], CAPITAL[2], CAPITAL[3], CAPITAL[4], CAPITAL[5]));

    public LampPostBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(HEAD, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(HEAD);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return state.getValue(HEAD) ? HEAD_SHAPE : SHAFT_SHAPE;
    }
}
