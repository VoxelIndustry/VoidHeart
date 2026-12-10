package net.voxelindustry.voidheart.common.content.daedalus;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A garrison's strongbox in the Daedalus, standing in a corner of the room it holds. Sealed while any of the garrison stands, then it opens like a
 * barrel onto its loot. Nothing can break it while sealed, and once open it breaks to nothing but what it still holds.
 */
public class DaedalusStrongboxBlock extends Block implements EntityBlock
{
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty SEALED = BooleanProperty.create("sealed");

    /** How hard it is to break once open, as a barrel's planks are. */
    private static final float OPEN_HARDNESS = 2.5F;

    public DaedalusStrongboxBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(getStateDefinition().any().setValue(FACING, Direction.NORTH).setValue(SEALED, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING, SEALED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        // Set down by hand it holds no garrison, so it stands open
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()).setValue(SEALED, false);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation)
    {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror)
    {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (!(level.getBlockEntity(pos) instanceof DaedalusStrongboxTile strongbox))
            return InteractionResult.PASS;
        if (!(level instanceof ServerLevel server))
            return InteractionResult.SUCCESS;

        if (state.getValue(SEALED) && !strongbox.tryUnseal(server))
        {
            level.playSound(null, pos, SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, 1, 0.7F);
            player.sendOverlayMessage(Component.translatable(MODID + ".daedalus_strongbox.sealed"));
            return InteractionResult.SUCCESS;
        }
        player.openMenu(strongbox);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos)
    {
        if (state.getValue(SEALED))
            return 0;
        return player.getDestroySpeed(state) / OPEN_HARDNESS / (player.hasCorrectToolForDrops(state) ? 30 : 100);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston)
    {
        Containers.updateNeighboursAfterDestroy(state, level, pos);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new DaedalusStrongboxTile(pos, state);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        if (level.isClientSide() || !state.getValue(SEALED) || type != VoidHeartTiles.DAEDALUS_STRONGBOX)
            return null;
        return (BlockEntityTicker<T>) (BlockEntityTicker<DaedalusStrongboxTile>) (tickLevel, tickPos, tickState, strongbox) -> strongbox.tickSealed((ServerLevel) tickLevel);
    }
}
