package net.voxelindustry.voidheart.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.block.PathBlocking;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * VoidHeart's blocks that keep the default pathfinding bar mobs from walking through their solid parts, see {@link PathBlocking}.
 */
@Mixin(BlockBehaviour.class)
public class MixinBlockBehaviourPathfinding
{
    @Unique
    private byte voidheart$ownBlock;

    @Inject(method = "isPathfindable", at = @At("HEAD"), cancellable = true)
    private void barPartialBlocks(BlockState state, PathComputationType type, CallbackInfoReturnable<Boolean> callbackInfoReturnable)
    {
        if (type == PathComputationType.WATER || !voidheart$isOwnBlock())
            return;
        if (PathBlocking.blocksWalking(state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)))
            callbackInfoReturnable.setReturnValue(false);
    }

    @Unique
    private boolean voidheart$isOwnBlock()
    {
        if (voidheart$ownBlock == 0)
        {
            var own = (Object) this instanceof Block block && VoidHeart.MODID.equals(BuiltInRegistries.BLOCK.getKey(block).getNamespace());
            voidheart$ownBlock = (byte) (own ? 1 : -1);
        }
        return voidheart$ownBlock == 1;
    }
}
