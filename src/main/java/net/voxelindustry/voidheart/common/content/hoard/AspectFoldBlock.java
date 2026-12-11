package net.voxelindustry.voidheart.common.content.hoard;

import static net.minecraft.world.level.block.BaseEntityBlock.createTickerHelper;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * Opens onto its placer's essence reserve; relays within reach link to it as to a store.
 */
public class AspectFoldBlock extends Block implements EntityBlock
{
    public AspectFoldBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(CovenantLook.COVENANT, false).setValue(CovenantLook.LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(CovenantLook.COVENANT, CovenantLook.LIT);
    }

    /**
     * A player with no pocket has nothing for it to open onto, so it is not placed.
     */
    @Nullable
    @Override
    public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext context)
    {
        if (!HoardPlacing.mayPlace(context))
            return null;
        return super.getStateForPlacement(context);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack)
    {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && placer instanceof Player player && level.getBlockEntity(pos) instanceof AspectFoldTile fold)
            fold.setOwner(player.getUUID());
    }

    /** Sneaking widens it to its placer's covenant, or keeps it for them again. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (!player.isShiftKeyDown() || !(level.getBlockEntity(pos) instanceof AspectFoldTile fold))
            return InteractionResult.PASS;
        if (player instanceof ServerPlayer serverPlayer)
            fold.toggleWidening(serverPlayer);
        return InteractionResult.SUCCESS;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new AspectFoldTile(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        return level.isClientSide() ? null : createTickerHelper(type, HoardContent.ASPECT_FOLD_TILE, AspectFoldTile::tick);
    }
}
