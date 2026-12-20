package net.voxelindustry.voidheart.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import net.voxelindustry.voidheart.client.ClarityFog;
import net.voxelindustry.voidheart.client.armor.ArmorSight;
import net.voxelindustry.voidheart.client.MonasteryFog;
import net.voxelindustry.voidheart.client.render.invasion.OvercastClient;
import net.voxelindustry.voidheart.client.render.shores.CenserSmokeRender;
import net.voxelindustry.voidheart.client.render.shores.FretRender;
import net.voxelindustry.voidheart.client.render.shores.IncenseRender;
import net.voxelindustry.voidheart.client.render.shores.ShoresSkyRender;
import net.voxelindustry.voidheart.client.shores.WeepingWeather;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The Windward Monastery's cloud drifts thick and thin, a gathering breach's overcast closes in warm and bruised, the Shores' Weeping closes in dark and red, the Thurifer's incense and the sea-fret pale, a censer court's smoke warm,
 * a Firmament helmet's sights see through the Shores' four, then Clarity thins the air's fog once every other rule has set it. On the Shores, whose sky is turned so the low sun stands in the south, the fog warms looking south rather than west.
 */
@Mixin(AtmosphericFogEnvironment.class)
public class MixinAtmosphericFogClarity
{
    @Inject(method = "setupFog", at = @At("TAIL"))
    private void voidheart$clarity(FogData fog, Camera camera, ClientLevel level, float renderDistance, DeltaTracker deltaTracker, CallbackInfo callback)
    {
        float partialTicks = deltaTracker.getGameTimeDeltaPartialTick(false);
        MonasteryFog.apply(fog, camera, level, partialTicks);
        float startBefore = fog.environmentalStart, endBefore = fog.environmentalEnd;
        WeepingWeather.fog(fog, level, partialTicks);
        OvercastClient.fog(fog, level, partialTicks);
        IncenseRender.fog(fog, camera, level);
        FretRender.fog(fog, camera, level);
        CenserSmokeRender.fog(fog, camera, level);
        ArmorSight.clearFog(fog, startBefore, endBefore, renderDistance, partialTicks);
        ClarityFog.apply(fog, renderDistance, partialTicks);
    }

    @Inject(method = "getBaseColor", at = @At("RETURN"), cancellable = true)
    private void voidheart$weepingTint(ClientLevel level, Camera camera, int renderDistance, float partialTicks, CallbackInfoReturnable<Vector3fc> callback)
    {
        var overcast = OvercastClient.fogColor(callback.getReturnValue(), level, partialTicks);
        var tinted = CenserSmokeRender.tint(FretRender.tint(IncenseRender.tint(WeepingWeather.tint(overcast, level, partialTicks), camera, level), camera, level),
                camera, level);
        callback.setReturnValue(ArmorSight.clearTint(overcast, tinted, partialTicks));
    }

    @WrapOperation(method = "getBaseColor", at = @At(value = "INVOKE", target = "Lorg/joml/Vector3fc;dot(FFF)F"))
    private float voidheart$shoresSunSouth(Vector3fc forward, float x, float y, float z, Operation<Float> original)
    {
        if (ShoresSkyRender.inShores())
            return original.call(forward, 0F, y, Math.abs(x)) * ShoresSkyRender.FOG_TOWARD_SUN;
        return original.call(forward, x, y, z);
    }
}
