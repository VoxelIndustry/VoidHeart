package net.voxelindustry.voidheart.mixin.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.world.level.MoonPhase;
import net.voxelindustry.voidheart.client.render.shores.ShoresSkyRender;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The Shores' sky: vanilla's sun and stars turned a quarter round, so the sun the dimension holds low over the west stands over the southern sea instead,
 * dimmed and warmed, with no moon.
 */
@Mixin(SkyRenderer.class)
public class MixinSkyRendererShores
{
    @Inject(method = "render", at = @At("HEAD"))
    private void voidheart$turnShoresSky(GpuBufferSlice skyFog, SkyRenderState state, CallbackInfo callback)
    {
        if (ShoresSkyRender.inShores())
            RenderSystem.getModelViewStack().pushMatrix().rotateY(ShoresSkyRender.TURN);
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void voidheart$restoreShoresSky(GpuBufferSlice skyFog, SkyRenderState state, CallbackInfo callback)
    {
        if (ShoresSkyRender.inShores())
            RenderSystem.getModelViewStack().popMatrix();
    }

    @Inject(method = "renderMoon", at = @At("HEAD"), cancellable = true)
    private void voidheart$noShoresMoon(RenderPass renderPass, MoonPhase moonPhase, float rainBrightness, PoseStack poseStack, CallbackInfo callback)
    {
        if (ShoresSkyRender.inShores())
            callback.cancel();
    }

    @ModifyArg(method = "renderSun", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/DynamicGpuData;writeTransform(Lorg/joml/Matrix4f;Lorg/joml/Vector4f;)Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;"),
            index = 1)
    private Vector4f voidheart$dimShoresSun(Vector4f color)
    {
        return ShoresSkyRender.inShores() ? ShoresSkyRender.sunColor(color) : color;
    }
}
