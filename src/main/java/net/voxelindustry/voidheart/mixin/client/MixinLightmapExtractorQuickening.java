package net.voxelindustry.voidheart.mixin.client;

import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import net.voxelindustry.voidheart.client.palatine.QuickeningDarkClient;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// The dark at the Seat's foot takes every light alike, night vision of any kind with it, so it runs after the Void Armor's
@Mixin(value = LightmapRenderStateExtractor.class, priority = 1100)
public class MixinLightmapExtractorQuickening
{
    @Inject(method = "extract", at = @At("TAIL"))
    private void voidheart$takeLight(LightmapRenderState state, float partialTicks, CallbackInfo callback)
    {
        if (!state.needsUpdate)
            return;
        float left = QuickeningDarkClient.left(partialTicks);
        if (left >= 1)
            return;
        state.blockFactor *= left;
        state.skyFactor *= left;
        state.ambientColor = new Vector3f(state.ambientColor).mul(left);
        state.nightVisionEffectIntensity *= left * left;
    }
}
