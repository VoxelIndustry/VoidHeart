package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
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
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import static net.minecraft.world.level.block.BaseEntityBlock.createTickerHelper;

/**
 * A low pedestal that holds one staff, weapon or armor piece floating over it and charges its rune. A tool that carries a rune is laid on it by hand, swapping
 * with the one already there, and an empty hand takes it back.
 */
public class RunePedestalBlock extends Block implements EntityBlock
{
    /** Where the held tool floats, in blocks above the pedestal's foot. */
    public static final double FLOAT_HEIGHT = 0.95;

    private static final VoxelShape SHAPE = Shapes.or(box(2, 0, 2, 14, 2, 14), box(4, 2, 4, 12, 7, 12), box(3, 7, 3, 13, 9, 13));

    public RunePedestalBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit)
    {
        if (stack.isEmpty())
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (RuneHolders.rune(stack) == null || !RuneHolders.keepsCharge(stack) || !(level.getBlockEntity(pos) instanceof RunePedestalTile pedestal))
            return InteractionResult.PASS;
        if (!level.isClientSide())
        {
            var previous = pedestal.getHeld().isEmpty() ? ItemStack.EMPTY : pedestal.take();
            pedestal.hold(stack.split(1));
            if (!previous.isEmpty() && !player.getInventory().add(previous))
                Block.popResource(level, pos.above(), previous);
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 0.8F, 1.2F);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (!(level.getBlockEntity(pos) instanceof RunePedestalTile pedestal) || pedestal.getHeld().isEmpty())
            return InteractionResult.PASS;
        if (level.isClientSide())
            return InteractionResult.SUCCESS;
        var taken = pedestal.take();
        if (!player.getInventory().add(taken))
            Block.popResource(level, pos.above(), taken);
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.BLOCKS, 0.8F, 0.8F);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new RunePedestalTile(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        return createTickerHelper(type, RuneContent.RUNE_PEDESTAL_TILE, level.isClientSide() ? RunePedestalTile::clientTick : RunePedestalTile::tick);
    }
}
