package net.voxelindustry.voidheart.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.content.shadowflesh.ShadowFlesh;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// A cloud of Shadow Flesh kicks up no bits of the ground it runs over, and has no feet to be heard on it
@Mixin(Entity.class)
public abstract class MixinEntityShadowFlesh
{
    @Inject(method = "canSpawnSprintParticle", at = @At("HEAD"), cancellable = true)
    private void voidheart$noDustUnderTheCloud(CallbackInfoReturnable<Boolean> info)
    {
        if ((Object) this instanceof Player player && ShadowFlesh.isCloud(player))
            info.setReturnValue(false);
    }

    // The whole step rather than the player's own part of it, so that amethyst doesn't chime either
    @Inject(method = "walkingStepSound", at = @At("HEAD"), cancellable = true)
    private void voidheart$noFootfall(BlockPos pos, BlockState state, CallbackInfo info)
    {
        if ((Object) this instanceof Player player && ShadowFlesh.isCloud(player))
            info.cancel();
    }
}
