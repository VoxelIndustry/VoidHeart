package net.voxelindustry.voidheart.common.content.underway;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.voxelindustry.voidheart.common.world.underway.UnderwayProp;
import org.jspecify.annotations.Nullable;

/** A prop of a fort that holds a little: opened by hand, emptied by a hopper, and spilling what it holds when broken. */
public class UnderwayStashBlock extends UnderwayPropBlock implements EntityBlock
{
    public UnderwayStashBlock(Properties properties, UnderwayProp prop)
    {
        super(properties, prop);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (!(level.getBlockEntity(pos) instanceof UnderwayStashTile stash))
            return InteractionResult.PASS;
        if (!level.isClientSide())
            player.openMenu(stash);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack)
    {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof UnderwayStashTile stash)
            stash.settle();
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player)
    {
        // A fort writes it without its block entity: brought up now, so what it holds spills as it breaks
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof UnderwayStashTile stash)
            stash.unpackLootTable(player);
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston)
    {
        Containers.updateNeighboursAfterDestroy(state, level, pos);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new UnderwayStashTile(pos, state);
    }
}
