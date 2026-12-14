package net.voxelindustry.voidheart.common.content.creation;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.voxelindustry.voidheart.common.content.hoard.CovenantLook;
import net.voxelindustry.voidheart.common.content.hoard.Widening;
import org.jspecify.annotations.Nullable;

import static net.minecraft.world.level.block.BaseEntityBlock.createTickerHelper;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A strand or thread in hand goes into the field; an empty hand takes the last one out; sneaking with an empty hand widens it to its placer's
 * covenant, or keeps it for them again. Only its placer, or their covenant's members once widened, reach into it.
 */
public class StasisFieldBlock extends Block implements EntityBlock
{
    public StasisFieldBlock(Properties properties)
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
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack)
    {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && placer instanceof Player player && level.getBlockEntity(pos) instanceof StasisFieldTile field)
            field.setOwner(player.getUUID());
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit)
    {
        if (!(stack.getItem() instanceof CreationStrandItem))
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (!(level.getBlockEntity(pos) instanceof StasisFieldTile field))
            return InteractionResult.PASS;
        if (!(player instanceof ServerPlayer serverPlayer))
            return InteractionResult.SUCCESS;
        if (refuses(field, serverPlayer))
            return InteractionResult.FAIL;
        var left = field.insert(stack);
        if (left.getCount() == stack.getCount() && left.is(stack.getItem()))
        {
            serverPlayer.sendOverlayMessage(Component.translatable(MODID + ".stasis_field.full"));
            return InteractionResult.FAIL;
        }
        player.setItemInHand(hand, left);
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.8F, 0.6F);
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (!(level.getBlockEntity(pos) instanceof StasisFieldTile field))
            return InteractionResult.PASS;
        if (!(player instanceof ServerPlayer serverPlayer))
            return InteractionResult.SUCCESS;
        if (player.isShiftKeyDown())
        {
            field.toggleWidening(serverPlayer);
            return InteractionResult.SUCCESS_SERVER;
        }
        if (refuses(field, serverPlayer))
            return InteractionResult.FAIL;
        var taken = field.takeLast();
        if (taken.isEmpty())
            return InteractionResult.PASS;
        if (!player.getInventory().add(taken))
            player.drop(taken, false, net.minecraft.util.Prediction.SERVER_ONLY);
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.8F, 1.2F);
        return InteractionResult.SUCCESS_SERVER;
    }

    private static boolean refuses(StasisFieldTile field, ServerPlayer player)
    {
        if (field.getOwner() == null || Widening.reaches(player.level().getServer(), player.getUUID(), field.getOwner(), field.getWidenedTo()))
            return false;
        player.sendOverlayMessage(Component.translatable(MODID + ".stasis_field.not_yours"));
        return true;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state)
    {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, net.minecraft.core.Direction direction)
    {
        if (!(level.getBlockEntity(pos) instanceof StasisFieldTile field) || field.count() == 0)
            return 0;
        return 1 + field.count() * 14 / StasisBalance.CAPACITY;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new StasisFieldTile(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        return level.isClientSide() ? null : createTickerHelper(type, CreationContent.STASIS_FIELD_TILE, StasisFieldTile::tick);
    }
}
