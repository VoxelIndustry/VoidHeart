package net.voxelindustry.voidheart.common.content.portalframe;

import net.voxelindustry.voidheart.common.item.PortalCoreItem;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.minecraft.server.level.ServerPlayer;


import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public class VoidStoneBricksBlock extends Block
{
    public VoidStoneBricksBlock(Properties settings)
    {
        super(settings);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack heldStack, BlockState state, Level world, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit)
    {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.getItem() == VoidHeartItems.PORTAL_CORE)
        {
            if (world.isClientSide())
                return InteractionResult.SUCCESS;

            if (!PortalCoreItem.checkPlayerMayLinkAndWarn((ServerPlayer) player, world, pos))
                return InteractionResult.PASS;

            boolean isInPocket = PortalFormer.isInPocket(world, pos, player.getUUID());
            if (!PortalCoreItem.checkPearlUseHereAndWarn(stack, isInPocket, player))
                return InteractionResult.PASS;

            boolean alreadyHasFirstPoint = PortalCoreItem.doesPearlHasFirstPosition(stack);

            if (PortalLinker.voidIronEyeInteract(null, world, pos, hit.getDirection(), player, stack))
            {
                PortalCoreItem.sendSuccessMessage(player, stack, alreadyHasFirstPoint);
                return InteractionResult.SUCCESS;
            }
        }

        return super.useItemOn(heldStack, state, world, pos, player, hand, hit);
    }
}
