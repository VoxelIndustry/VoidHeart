package net.voxelindustry.voidheart.common.content.shores.mark;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * A lidded urn of the pilgrims' pale stone, set at each of their marks with a little of its pilgrim's in it. Its lid stays on until it is first opened,
 * then lies against its side. Nothing breaks it.
 */
public class PaleUrnBlock extends BaseEntityBlock
{
    public static final BooleanProperty OPEN = BooleanProperty.create("open");

    private static final VoxelShape OPENED = Shapes.or(
            Block.box(5, 0, 5, 11, 2, 11), Block.box(4, 2, 4, 12, 4, 12), Block.box(3, 4, 3, 13, 9, 13), Block.box(4, 9, 4, 12, 14, 12));
    private static final VoxelShape CLOSED = Shapes.or(OPENED, Block.box(5, 14, 5, 11, 15, 11), Block.box(7, 15, 7, 9, 16, 9));

    public PaleUrnBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(getStateDefinition().any().setValue(OPEN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(OPEN);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state)
    {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return state.getValue(OPEN) ? OPENED : CLOSED;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (!(level.getBlockEntity(pos) instanceof PaleUrnTile tile))
            return InteractionResult.PASS;
        if (!level.isClientSide())
            player.openMenu(tile);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston)
    {
        Containers.updateNeighboursAfterDestroy(state, level, pos);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new PaleUrnTile(pos, state);
    }
}
