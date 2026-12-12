package net.voxelindustry.voidheart.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.world.level.MoonPhase;
import net.voxelindustry.voidheart.client.curse.CurseDirector;
import net.voxelindustry.voidheart.client.render.invasion.SkyTearRender;
import net.voxelindustry.voidheart.client.curse.CurseHooks;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Vector4f;
import org.joml.Vector4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Curses reshape the night sky itself, and a calling breach tears it over its region, so they must draw inside the sky pass for the world to stay in
 * front of them. Fabric's events don't reach it.
 */
@Mixin(SkyRenderer.class)
public class MixinSkyRendererCurse
{
    private static final Vector3fc BLACK = new Vector3f();
    private static final Vector4fc NONE  = new Vector4f();

    @Inject(method = "render", at = @At("HEAD"))
    private void prepareCurseSky(GpuBufferSlice skyFog, SkyRenderState state, CallbackInfo ci)
    {
        if (CurseHooks.blackSky())
        {
            // The sun and moon are drawn as bright as the rain lets them
            state.skyColor = BLACK;
            state.sunriseAndSunsetColor = NONE;
            state.rainBrightness = 0;
            state.starBrightness = 0;
            state.shouldRenderDarkDisc = false;
        }
        CurseDirector.prepareSky(state);
        SkyTearRender.prepareSky(state);
    }

    @Inject(method = "renderStars", at = @At("HEAD"), cancellable = true)
    private void hideStarsForCurse(RenderPass renderPass, float starBrightness, PoseStack poseStack, CallbackInfo ci)
    {
        if (CurseDirector.hidesStars())
            ci.cancel();
    }

    @Inject(method = "renderSunMoonAndStars", at = @At("TAIL"))
    private void drawCurseSky(RenderPass renderPass, PoseStack poseStack, float sunAngle, float moonAngle, float starAngle, MoonPhase moonPhase, float rainBrightness, float starBrightness, CallbackInfo ci)
    {
        CurseDirector.drawSky(renderPass);
        SkyTearRender.drawSky(renderPass);
    }
}
