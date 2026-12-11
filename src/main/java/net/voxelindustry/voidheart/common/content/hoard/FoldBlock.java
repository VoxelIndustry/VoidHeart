package net.voxelindustry.voidheart.common.content.hoard;

import static net.minecraft.world.level.block.BaseEntityBlock.createTickerHelper;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.state.StateDefinition;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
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

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Shown an item, the Fold gives that item back as well as taking anything. Sneaking with an empty hand makes it only take again, and an empty hand
 * opens the hoard it reaches.
 */
public class FoldBlock extends Block implements EntityBlock
{
    public FoldBlock(Properties properties)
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
        if (!level.isClientSide() && placer instanceof Player player && level.getBlockEntity(pos) instanceof FoldTile fold)
            fold.setOwner(player.getUUID());
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit)
    {
        if (stack.isEmpty() || player.isShiftKeyDown())
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (!(level.getBlockEntity(pos) instanceof FoldTile fold))
            return InteractionResult.PASS;
        if (refuses(fold, player))
            return InteractionResult.FAIL;

        if (!level.isClientSide())
        {
            // The item it already gives back sets it to only take again
            var variant = ItemVariant.of(stack);
            if (variant.equals(fold.getAttuned()))
            {
                fold.attune(null);
                player.sendOverlayMessage(Component.translatable(MODID + ".fold.only_takes"));
            }
            else
            {
                fold.attune(variant);
                player.sendOverlayMessage(Component.translatable(MODID + ".fold.attuned", stack.getHoverName()));
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (!(level.getBlockEntity(pos) instanceof FoldTile fold))
            return InteractionResult.PASS;

        // Sneaking widens it to its placer's covenant, or keeps it for them again
        if (player.isShiftKeyDown())
        {
            if (player instanceof ServerPlayer serverPlayer)
                fold.toggleWidening(serverPlayer);
            return InteractionResult.SUCCESS;
        }

        if (player instanceof ServerPlayer serverPlayer)
        {
            if (fold.getOwner() != null && !Widening.reaches(serverPlayer.level().getServer(), player.getUUID(), fold.getOwner(), fold.getWidenedTo()))
            {
                serverPlayer.sendOverlayMessage(Component.translatable(MODID + ".fold.not_yours"));
                return InteractionResult.FAIL;
            }
            var key = fold.hoardKey();
            if (key.isEmpty() && fold.getWidenedTo() != null)
                serverPlayer.sendOverlayMessage(Component.translatable(MODID + ".widening.lapsed"));
            // The field around it pays the way in, so a Fold is no free door onto the hoard
            else if (key.isPresent() && !HoardReach.forbidden(serverPlayer.level()) && !HoardMenu.payOpening(serverPlayer.level(), pos, serverPlayer))
            {
                serverPlayer.sendOverlayMessage(Component.translatable(MODID + ".fold.unpowered"));
                return InteractionResult.FAIL;
            }
            else
                HoardMenu.open(serverPlayer, key.orElse(null), pos);
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * Only its placer attunes a fold. It opens onto their hoard, or once widened onto their covenant's for every member; anyone else is turned away,
     * though hoppers still feed it.
     */
    private static boolean refuses(FoldTile fold, Player player)
    {
        if (fold.getOwner() == null || fold.getOwner().equals(player.getUUID()))
            return false;
        if (player instanceof ServerPlayer serverPlayer)
            serverPlayer.sendOverlayMessage(Component.translatable(MODID + ".fold.not_yours"));
        return true;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new FoldTile(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        return level.isClientSide() ? null : createTickerHelper(type, HoardContent.FOLD_TILE, FoldTile::tick);
    }
}
