package net.voxelindustry.voidheart.common.content.shores.mark;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import org.jspecify.annotations.Nullable;

/**
 * The great bell hung under a Precentor's bell frame's lintel, its block the top of it: its renderer draws the bell reaching two blocks down and swinging
 * when tolled. Pulling its rope, or striking it by hand, tolls it ({@link BellTolls}). Nothing breaks it.
 */
public class GreatBellBlock extends BaseEntityBlock
{
    /** The way its frame's front looks, which it swings toward and away from. */
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;

    /** Its headstock and crown, the part of the bell within its own block. */
    private static final VoxelShape SHAPE = Block.box(4, 0, 4, 12, 16, 12);

    public GreatBellBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(getStateDefinition().any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING);
    }

    public BlockState facing(Direction facing)
    {
        return defaultBlockState().setValue(FACING, facing);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state)
    {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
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

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new GreatBellTile(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        if (level.isClientSide())
            return null;
        return createTickerHelper(type, ShoresContent.GREAT_BELL_TILE, (tickLevel, pos, tickState, tile) -> tile.serverTick((ServerLevel) tickLevel));
    }
}
