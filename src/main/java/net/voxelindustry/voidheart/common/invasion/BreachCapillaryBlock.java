package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A length of a capillary tower, the thin flesh spires a harvesting breach raises over its infestations and along its arteries, drawing the land's mass
 * up toward its tentacle: a cord of flesh a little over a third of a block thick, swelling into a bulb at its top ({@link #BULB}). Each tower standing
 * hastens the harvest's front, so cutting them down slows it. Left without a harvesting breach, a length dries away.
 */
public class BreachCapillaryBlock extends Block
{
    public static final BooleanProperty BULB = BooleanProperty.create("bulb");

    private static final VoxelShape STALK = Block.box(5, 0, 5, 11, 16, 11);
    private static final VoxelShape BULB_SHAPE = Block.box(3, 0, 3, 13, 12, 13);

    public BreachCapillaryBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(BULB, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(BULB);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return state.getValue(BULB) ? BULB_SHAPE : STALK;
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state)
    {
        return true;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        if (!CapillaryTowers.carried(level, pos))
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
    }
}
