package net.voxelindustry.voidheart.common.energy.distil;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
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
import org.jspecify.annotations.Nullable;

import static net.minecraft.world.level.block.BaseEntityBlock.createTickerHelper;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The machine of a Distilling Pit, one block of its curb. A catalyst used on it goes into its slot; an empty hand steps its pace, and sneaking with an
 * empty hand widens it to its placer's covenant.
 */
public class PitHeadBlock extends Block implements EntityBlock
{
    public PitHeadBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(getStateDefinition().any().setValue(CovenantLook.COVENANT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(CovenantLook.COVENANT);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack)
    {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (placer instanceof Player player && level.getBlockEntity(pos) instanceof PitHeadTile head)
        {
            head.setOwner(player.getUUID());
            if (level instanceof ServerLevel serverLevel)
                head.scan(serverLevel);
        }
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit)
    {
        // Only an empty hand steps the pace, so anything else held is used as usual, a block placed against the Head
        if (!stack.isEmpty() && DistilKinds.catalyst(stack) == null)
            return InteractionResult.PASS;
        if (DistilKinds.catalyst(stack) == null || !(level.getBlockEntity(pos) instanceof PitHeadTile head))
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (!level.isClientSide())
        {
            var put = head.insertCatalyst(stack);
            if (put <= 0)
                return InteractionResult.FAIL;
            if (!player.getAbilities().instabuild)
                stack.shrink(put);
            level.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.5F, 1.2F);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (!(level.getBlockEntity(pos) instanceof PitHeadTile head))
            return InteractionResult.PASS;
        if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer))
            return InteractionResult.SUCCESS;

        if (player.isShiftKeyDown())
        {
            head.toggleWidening(serverPlayer);
            return InteractionResult.SUCCESS;
        }

        var pace = head.stepPace(serverPlayer);
        if (pace == null)
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".pit.not_yours"));
            return InteractionResult.SUCCESS;
        }
        level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.5F, 0.6F + 0.2F * pace.ordinal());
        player.sendOverlayMessage(Component.translatable(MODID + ".pit.pace", Component.translatable(MODID + ".pit.pace." + pace.name().toLowerCase(java.util.Locale.ROOT))));
        return InteractionResult.SUCCESS;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new PitHeadTile(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        return level.isClientSide() ? null : createTickerHelper(type, DistilContent.PIT_HEAD_TILE, PitHeadTile::tick);
    }
}
