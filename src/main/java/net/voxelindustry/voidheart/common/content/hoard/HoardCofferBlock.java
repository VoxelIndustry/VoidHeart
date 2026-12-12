package net.voxelindustry.voidheart.common.content.hoard;

import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.util.Prediction;
import net.minecraft.server.level.ServerPlayer;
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
import org.jetbrains.annotations.Nullable;

import static net.minecraft.world.level.block.BaseEntityBlock.createTickerHelper;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Takes one memoriam bundle, set in with it in hand and taken out with an empty hand while sneaking.
 */
public class HoardCofferBlock extends Block implements EntityBlock
{
    public HoardCofferBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(CovenantLook.COVENANT, false).setValue(CovenantLook.LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(CovenantLook.COVENANT, CovenantLook.LIT);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit)
    {
        if (stack.isEmpty())
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (!(level.getBlockEntity(pos) instanceof HoardCofferTile coffer))
            return InteractionResult.PASS;
        // A bundle the coffer won't take is held back rather than placed against it, as a rubrum bundle from before memoriam would be
        boolean bundle = HoardCofferTile.kindOf(stack) != null;
        InteractionResult refused = bundle ? InteractionResult.CONSUME : InteractionResult.PASS;
        if (!coffer.getBundle().isEmpty())
            return refused;
        if (!HoardCofferTile.fits(stack))
        {
            // Only another bundle is told off, so a block placed against the coffer goes in quietly
            if (bundle && !level.isClientSide())
                player.sendOverlayMessage(Component.translatable(MODID + ".hoard_coffer.memoriam_only"));
            return refused;
        }

        if (!level.isClientSide())
        {
            coffer.setBundle(stack.consumeAndReturn(1, player));
            if (coffer.pocketOwner().isEmpty())
                player.sendOverlayMessage(Component.translatable(MODID + ".hoard_coffer.outside"));
            else if (!coffer.addsRoom() && coffer.getWidenedTo() == null && level.getServer() != null)
                player.sendOverlayMessage(Component.translatable(MODID + ".hoard_coffer.past_limit", HoardCofferTile.limitOf(level.getServer(), coffer.pocketOwner().get())));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (!(level.getBlockEntity(pos) instanceof HoardCofferTile coffer))
            return InteractionResult.PASS;

        // Sneaking widens it to its owner's covenant, or keeps it for them again
        if (player.isShiftKeyDown())
        {
            if (player instanceof ServerPlayer serverPlayer)
                coffer.toggleWidening(serverPlayer);
            return level.isClientSide() ? InteractionResult.CONSUME : InteractionResult.SUCCESS_SERVER;
        }

        if (coffer.getBundle().isEmpty())
            return InteractionResult.PASS;

        // Only the server knows whose pocket this is, so the client leaves the swing to it rather than guess
        if (level.isClientSide())
            return InteractionResult.CONSUME;

        var owner = coffer.pocketOwner();
        if (owner.isPresent() && !owner.get().equals(player.getUUID()))
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".hoard_coffer.not_yours"));
            return InteractionResult.FAIL;
        }

        player.getInventory().placeItemBackInInventory(coffer.getBundle(), Prediction.SERVER_ONLY);
        coffer.setBundle(ItemStack.EMPTY);
        return InteractionResult.SUCCESS_SERVER;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new HoardCofferTile(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        return level.isClientSide() ? null : createTickerHelper(type, HoardContent.HOARD_COFFER_TILE, HoardCofferTile::tick);
    }
}
