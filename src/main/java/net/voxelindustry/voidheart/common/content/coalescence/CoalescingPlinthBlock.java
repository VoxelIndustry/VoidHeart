package net.voxelindustry.voidheart.common.content.coalescence;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * A plinth of polished voidstone to stand under a ringed pearl, two to four blocks down: it raises empty Boundless Vessels onto its top one at a time and
 * takes each down once the pearl has bound an essence onto it. Empty vessels in hand go into it; with an empty hand it gives up the coalesced essence it
 * holds.
 */
public class CoalescingPlinthBlock extends Block implements EntityBlock
{
    public CoalescingPlinthBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit)
    {
        if (!stack.is(CoalescenceContent.BOUNDLESS_VESSEL.asItem()) || !(level.getBlockEntity(pos) instanceof CoalescingPlinthTile plinth))
            return stack.isEmpty() ? InteractionResult.TRY_WITH_EMPTY_HAND : InteractionResult.PASS;
        // The client's count is only refreshed as a vessel rises, so only the server decides: it places the vessel itself when the plinth is full
        if (level.isClientSide())
            return InteractionResult.SUCCESS;
        // A full plinth lets the vessel be placed as a block instead, on top or beside it
        if (plinth.getItem(0).getCount() >= CoalescingPlinthTile.HELD)
            return InteractionResult.PASS;
        if (plinth.insertVessels(player.hasInfiniteMaterials() ? stack.copy() : stack) > 0)
            level.playSound(null, pos, SoundEvents.LANTERN_PLACE, SoundSource.BLOCKS, 0.8F, 0.9F);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (!(level.getBlockEntity(pos) instanceof CoalescingPlinthTile plinth))
            return InteractionResult.PASS;
        if (!level.isClientSide())
        {
            var taken = plinth.takeCoalesced();
            if (taken.isEmpty())
                return InteractionResult.PASS;
            for (var stack : taken)
                player.getInventory().placeItemBackInInventory(stack, net.minecraft.util.Prediction.SERVER_ONLY);
            level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.4F, 1F);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new CoalescingPlinthTile(pos, state);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        if (level.isClientSide() || type != CoalescenceContent.COALESCING_PLINTH_TILE)
            return null;
        return (BlockEntityTicker<T>) (BlockEntityTicker<CoalescingPlinthTile>) CoalescingPlinthTile::serverTick;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state)
    {
        return true;
    }

    /** Full of coalesced essence, as a container is. */
    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, net.minecraft.core.Direction direction)
    {
        return level.getBlockEntity(pos) instanceof CoalescingPlinthTile plinth
                ? net.minecraft.world.inventory.AbstractContainerMenu.getRedstoneSignalFromContainer(plinth) : 0;
    }
}
