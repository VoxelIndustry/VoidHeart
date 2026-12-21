package net.voxelindustry.voidheart.mixin.client;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.world.level.material.FogType;
import net.voxelindustry.voidheart.client.palatine.PalatineAbyssClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The palatine abyss closes the fog in round whoever sinks into it, but not under water.
 */
@Mixin(FogRenderer.class)
public class MixinFogRendererPalatineAbyss
{
    @Inject(method = "setupFog", at = @At("RETURN"))
    private void voidheart$palatineAbyss(Camera camera, int renderDistance, DeltaTracker deltaTracker, float darkenWorldAmount, ClientLevel level,
                                         CallbackInfoReturnable<FogData> callback)
    {
        if (camera.getFluidInCamera() == FogType.NONE)
            PalatineAbyssClient.fog(callback.getReturnValue(), camera, level);
    }
}
