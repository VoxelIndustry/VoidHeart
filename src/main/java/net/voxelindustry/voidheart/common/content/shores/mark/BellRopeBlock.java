package net.voxelindustry.voidheart.common.content.shores.mark;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The tarred rope hanging from a great bell's mouth to just over the urn under it, knotted at its foot. Pulling it tolls the bell over it
 * ({@link BellTolls}); it stops nobody walking. Nothing breaks it.
 */
public class BellRopeBlock extends Block
{
    /** Whether it is the rope's foot, knotted. */
    public static final BooleanProperty KNOT = BooleanProperty.create("knot");

    private static final VoxelShape ROPE    = Block.box(6, 0, 6, 10, 16, 10);
    private static final VoxelShape KNOTTED = Block.box(5, 0, 5, 11, 16, 11);

    public BellRopeBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(getStateDefinition().any().setValue(KNOT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(KNOT);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return state.getValue(KNOT) ? KNOTTED : ROPE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return Shapes.empty();
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (player.isSpectator())
            return InteractionResult.PASS;
        if (level instanceof ServerLevel server)
            BellTolls.pull(server, pos, player);
        return InteractionResult.SUCCESS;
    }
}
