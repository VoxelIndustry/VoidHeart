package net.voxelindustry.voidheart.common.content.shores.hold;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

/**
 * A box of the pilgrims' pale stone set in the foot of a border hold's gate post, a slot in its face. It takes one of the coast's own, pilgrim cloth, a
 * bottle of black blood or tide glass, and lets its giver by the hold a while ({@link BorderHolds}). Nothing breaks it.
 */
public class TollBoxBlock extends HorizontalDirectionalBlock
{
    public TollBoxBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(getStateDefinition().any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    /** Whether a stack is one of the coast's own that the box takes. */
    public static boolean takes(ItemStack stack)
    {
        return stack.is(VoidHeartItems.PILGRIM_CLOTH) || stack.is(VoidHeartItems.BLACK_BLOOD) || stack.is(ShoresContent.TIDE_GLASS.asItem());
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit)
    {
        if (!takes(stack))
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (level instanceof ServerLevel server)
        {
            if (!player.getAbilities().instabuild)
            {
                boolean bottled = stack.is(VoidHeartItems.BLACK_BLOOD);
                stack.shrink(1);
                if (bottled)
                {
                    player.getInventory().placeItemBackInInventory(new ItemStack(Items.GLASS_BOTTLE), Prediction.SERVER_ONLY);
                }
            }
            BorderHolds.pay(server, player, BorderHolds.borderNear(pos.getX() + 0.5));
            var face = state.getValue(FACING);
            server.playSound(null, pos, SoundEvents.DECORATED_POT_INSERT, SoundSource.BLOCKS, 1, 0.6F);
            server.sendParticles(ParticleTypes.ASH, pos.getX() + 0.5 + face.getStepX() * 0.52, pos.getY() + 0.7, pos.getZ() + 0.5 + face.getStepZ() * 0.52,
                    8, 0.15, 0.05, 0.15, 0.01);
            player.sendOverlayMessage(Component.translatable("voidheart.toll_box.paid"));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (!level.isClientSide())
        {
            level.playSound(null, pos, SoundEvents.DECORATED_POT_INSERT_FAIL, SoundSource.BLOCKS, 0.8F, 0.7F);
            player.sendOverlayMessage(Component.translatable("voidheart.toll_box.wants"));
        }
        return InteractionResult.SUCCESS;
    }
}
