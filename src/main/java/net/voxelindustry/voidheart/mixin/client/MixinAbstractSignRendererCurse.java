package net.voxelindustry.voidheart.mixin.client;

import net.minecraft.client.renderer.blockentity.AbstractSignRenderer;
import net.minecraft.client.renderer.blockentity.state.SignRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.curse.CurseHooks;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lets a curse change what a sign reads, on the afflicted player's screen only.
 */
@Mixin(AbstractSignRenderer.class)
public class MixinAbstractSignRendererCurse
{
    @Inject(method = "extractRenderState(Lnet/minecraft/world/level/block/entity/SignBlockEntity;Lnet/minecraft/client/renderer/blockentity/state/SignRenderState;FLnet/minecraft/world/phys/Vec3;Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V",
            at = @At("TAIL"))
    private void curseSignText(SignBlockEntity blockEntity, SignRenderState state, float partialTicks, Vec3 cameraPosition,
                               ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress, CallbackInfo ci)
    {
        if (state.frontText != null)
            state.frontText = CurseHooks.signText(blockEntity.getBlockPos(), state.frontText);
        if (state.backText != null)
            state.backText = CurseHooks.signText(blockEntity.getBlockPos(), state.backText);
    }
}
