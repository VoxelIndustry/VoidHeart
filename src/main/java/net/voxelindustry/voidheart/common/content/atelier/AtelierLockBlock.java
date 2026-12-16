package net.voxelindustry.voidheart.common.content.atelier;

import net.minecraft.server.level.ServerPlayer;
import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import org.jetbrains.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The astrolabe set in the Atelier Door's jamb. A Kernacian Core pressed into its socket stays there for good and opens the door.
 */
public class AtelierLockBlock extends Block implements EntityBlock
{
    /** The way the astrolabe's face looks. */
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;

    public AtelierLockBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit)
    {
        if (!stack.is(VoidHeartItems.KERNACIAN_CORE) && !stack.is(VoidHeartItems.SYNTHETIC_KERNACIAN_CORE))
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (!(level.getBlockEntity(pos) instanceof AtelierLockTile lock) || lock.hasCore())
            return InteractionResult.PASS;
        if (!level.isClientSide())
        {
            if (lock.setCore(level.getGameTime()))
            {
                if (player instanceof ServerPlayer opener)
                    Milestone.ATELIER_DOOR.reach(opener);
                stack.consume(1, player);
            }
            else
                player.sendOverlayMessage(Component.translatable(MODID + ".atelier_lock.no_door"));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (!(level.getBlockEntity(pos) instanceof AtelierLockTile lock) || lock.hasCore())
            return InteractionResult.PASS;
        if (!level.isClientSide())
            player.sendOverlayMessage(Component.translatable(MODID + ".atelier_lock.wants_core"));
        return InteractionResult.SUCCESS;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new AtelierLockTile(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        return level.isClientSide() ? null : BaseEntityBlock.createTickerHelper(type, AtelierContent.ATELIER_LOCK_TILE, AtelierLockTile::tick);
    }
}
