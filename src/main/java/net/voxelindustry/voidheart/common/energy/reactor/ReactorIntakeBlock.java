package net.voxelindustry.voidheart.common.energy.reactor;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * One of the two intakes at the ends of a reactor, where relays deliver its fuel. Broken, it keeps its fuel on the dropped item.
 */
public class ReactorIntakeBlock extends Block implements EntityBlock
{
    public ReactorIntakeBlock(Properties properties)
    {
        super(properties);
    }

    /**
     * Allicium shards in hand go straight in; anything else passes, so blocks can still be placed against it.
     */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit)
    {
        if (stack.is(net.voxelindustry.voidheart.common.content.allicium.AlliciumContent.ALLICIUM_SHARD)
            && level.getBlockEntity(pos) instanceof ReactorIntakeTile intake)
        {
            if (!intake.canPlaceItem(0, stack))
                return ReactorShellBlocks.useItemOn(stack);
            if (!level.isClientSide() && intake.insertShards(player.hasInfiniteMaterials() ? stack.copy() : stack) > 0)
                level.playSound(null, pos, net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_PLACE, net.minecraft.sounds.SoundSource.BLOCKS, 0.8F, 0.6F);
            return InteractionResult.SUCCESS;
        }
        return ReactorShellBlocks.useItemOn(stack);
    }

    /**
     * Sneaking opens its screen, where allicium is put in and taken back; otherwise it acts on the core like any block of the shell.
     */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (!player.isSecondaryUseActive())
            return ReactorShellBlocks.useWithoutItem(level, pos, player);
        if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof ReactorIntakeTile)
        {
            serverPlayer.openMenu(new net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider<BlockPos>()
            {
                @Override
                public BlockPos getScreenOpeningData(net.minecraft.server.level.ServerPlayer player)
                {
                    return pos;
                }

                @Override
                public net.minecraft.network.chat.Component getDisplayName()
                {
                    return state.getBlock().getName();
                }

                @Override
                public net.minecraft.world.inventory.AbstractContainerMenu createMenu(int containerId, net.minecraft.world.entity.player.Inventory inventory, Player player)
                {
                    return new ReactorIntakeMenu(containerId, inventory, pos);
                }
            });
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack)
    {
        super.setPlacedBy(level, pos, state, placer, stack);
        var carried = stack.get(VoidHeartDataComponents.ESSENCE_STORAGE);
        if (carried != null && level.getBlockEntity(pos) instanceof ReactorIntakeTile intake)
            intake.restore(carried);
    }

    /**
     * Keeps the fuel on the item. An empty intake drops a plain item so it stacks.
     */
    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder builder)
    {
        var stack = new ItemStack(this);
        if (builder.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof ReactorIntakeTile intake && intake.amount() > 0)
            stack.set(VoidHeartDataComponents.ESSENCE_STORAGE, intake.tank().copy());
        return List.of(stack);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston)
    {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(this))
            ReactorShellBlocks.changed(level, pos);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston)
    {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        ReactorShellBlocks.changed(level, pos);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new ReactorIntakeTile(pos, state);
    }
}
