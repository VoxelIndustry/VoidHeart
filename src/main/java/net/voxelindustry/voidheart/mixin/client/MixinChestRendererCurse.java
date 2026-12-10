package net.voxelindustry.voidheart.mixin.client;

import net.minecraft.client.renderer.blockentity.ChestRenderer;
import net.minecraft.client.renderer.blockentity.state.ChestRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.curse.CurseHooks;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lets a curse lift a chest's lid, on the afflicted player's screen only.
 */
@Mixin(ChestRenderer.class)
public class MixinChestRendererCurse
{
    @Inject(method = "extractRenderState(Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/client/renderer/blockentity/state/ChestRenderState;FLnet/minecraft/world/phys/Vec3;Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V",
            at = @At("TAIL"))
    private void curseLid(BlockEntity blockEntity, ChestRenderState state, float partialTicks, Vec3 cameraPosition,
                          ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress, CallbackInfo ci)
    {
        if (blockEntity.getLevel() != null)
            state.open = CurseHooks.chestLid(blockEntity.getBlockPos(), state.open);
    }
}
