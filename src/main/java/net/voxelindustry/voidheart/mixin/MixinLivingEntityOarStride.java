package net.voxelindustry.voidheart.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.FerrymansOar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A player striding with the Ferryman's Oar stands on still water as a strider does on lava: the water's top bears them, and they walk rather than swim.
 * Worked out on both sides, since the client moves its own player and the server checks the move.
 */
@Mixin(LivingEntity.class)
public abstract class MixinLivingEntityOarStride
{
    @Inject(method = "canStandOnFluid", at = @At("HEAD"), cancellable = true)
    private void voidheart$strideWater(FluidState fluid, CallbackInfoReturnable<Boolean> info)
    {
        if ((Object) this instanceof Player player && FerrymansOar.bears(player, fluid))
            info.setReturnValue(true);
    }

    @Inject(method = "getLiquidCollisionShape", at = @At("HEAD"), cancellable = true)
    private void voidheart$waterFloor(CallbackInfoReturnable<VoxelShape> info)
    {
        if ((Object) this instanceof Player player && FerrymansOar.strides(player))
            info.setReturnValue(FerrymansOar.WATER_FLOOR);
    }
}
