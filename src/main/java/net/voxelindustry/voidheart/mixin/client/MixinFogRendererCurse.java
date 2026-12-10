package net.voxelindustry.voidheart.mixin.client;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.voxelindustry.voidheart.client.curse.CurseHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A curse that blacks out the sky blacks out the fog with it, which the frame is cleared to and the horizon fades into, and lets the clouds sink into it.
 */
@Mixin(FogRenderer.class)
public class MixinFogRendererCurse
{
    private static final float CLOUDS_GONE = 1;

    @Inject(method = "setupFog", at = @At("RETURN"))
    private void voidheart$blackFog(Camera camera, int renderDistance, DeltaTracker deltaTracker, float darkenWorldAmount, ClientLevel level,
                                    CallbackInfoReturnable<FogData> callback)
    {
        if (!CurseHooks.blackSky())
            return;
        var fog = callback.getReturnValue();
        fog.color.set(0, 0, 0, 1);
        fog.cloudEnd = CLOUDS_GONE;
    }
}
