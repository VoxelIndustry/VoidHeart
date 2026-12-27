package net.voxelindustry.voidheart.common.content.star.nursery;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * A nursery's lance, hung nozzle down over its mouth where the four ribs meet. It kindles a seed, and the rest of the nursery is built and works by it.
 * Used while the nursery is unfinished, it shows what is still to build.
 */
public class KindlingLanceBlock extends Block implements EntityBlock
{
    public KindlingLanceBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return NurseryGeometry.lanceShape();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack)
    {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (placer instanceof Player player && !level.isClientSide() && level.getBlockEntity(pos) instanceof KindlingLanceTile lance)
            lance.setStarOwner(player.getUUID());
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit)
    {
        return level.getBlockEntity(pos) instanceof KindlingLanceTile lance && lance.isFormed() ? lance.useWith(player, stack)
                : super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    /** With a block in hand it is built against, so the ribs can go up to it. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (!(level.getBlockEntity(pos) instanceof KindlingLanceTile lance) || !lance.isFormed() && player.getMainHandItem().getItem() instanceof BlockItem)
            return InteractionResult.PASS;
        return lance.use(player, false);
    }

    @Override
    protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int param)
    {
        super.triggerEvent(state, level, pos, id, param);
        return level.getBlockEntity(pos) instanceof KindlingLanceTile lance && lance.triggerEvent(id, param);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new KindlingLanceTile(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        return type != NurseryContent.KINDLING_LANCE_TILE || level.isClientSide() ? null : (world, pos, blockState, tile) -> ((KindlingLanceTile) tile).tickServer();
    }
}
