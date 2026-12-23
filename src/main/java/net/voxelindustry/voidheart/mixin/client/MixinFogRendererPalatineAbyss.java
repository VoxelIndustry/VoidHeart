package net.voxelindustry.voidheart.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.world.level.material.FogType;
import net.voxelindustry.voidheart.client.palatine.PalatineAbyssClient;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The palatine abyss closes the fog in round whoever sinks into it, but not under water. Night vision lights the halls' stone but leaves their haze
 * dark: vanilla scales the fog's colour up until its strongest part is full, which turns their near black into a flat bright green over the land and
 * the horizon alike.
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

    @ModifyExpressionValue(method = "computeFogColor",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;nightVisionScale(Lnet/minecraft/world/entity/LivingEntity;F)F"))
    private float voidheart$palatineHazeStaysDark(float scale, @Local(argsOnly = true) ClientLevel level)
    {
        return level.dimension() == VoidPalatine.WORLD_KEY ? 0 : scale;
    }
}
