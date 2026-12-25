package net.voxelindustry.voidheart.mixin.client;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.voxelindustry.voidheart.client.abomination.WraithVeilClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Carried through a wall by a creature, the fog closes right in, so that nobody sees through the stone with the HUD hidden and its ink with it. */
@Mixin(FogRenderer.class)
public class MixinFogRendererWraithVeil
{
    @Inject(method = "setupFog", at = @At("RETURN"))
    private void voidheart$wraithVeil(Camera camera, int renderDistance, DeltaTracker deltaTracker, float darkenWorldAmount, ClientLevel level,
                                      CallbackInfoReturnable<FogData> callback)
    {
        WraithVeilClient.fog(callback.getReturnValue(), deltaTracker.getGameTimeDeltaPartialTick(false));
    }
}
