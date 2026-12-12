package net.voxelindustry.voidheart.mixin.client;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.world.level.material.FogType;
import net.voxelindustry.voidheart.client.underway.ConvoyClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The Armored Convoy's darkness closes the fog in round whoever stands near it, over whatever fog the air or its Darkness set, but not under water.
 */
@Mixin(FogRenderer.class)
public class MixinFogRendererConvoy
{
    @Inject(method = "setupFog", at = @At("RETURN"))
    private void voidheart$convoyDark(Camera camera, int renderDistance, DeltaTracker deltaTracker, float darkenWorldAmount, ClientLevel level,
                                      CallbackInfoReturnable<FogData> callback)
    {
        if (camera.getFluidInCamera() == FogType.NONE)
            ConvoyClient.fog(callback.getReturnValue(), deltaTracker.getGameTimeDeltaPartialTick(false));
    }
}
