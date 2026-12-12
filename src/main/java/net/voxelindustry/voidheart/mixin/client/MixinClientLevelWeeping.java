package net.voxelindustry.voidheart.mixin.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.level.biome.Biome;
import net.voxelindustry.voidheart.client.shores.WeepingWeather;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The Shores never rain by their biomes. The Weeping falls only over the dominion weeping, so it is the columns there that rain, and its drops splash
 * dark where they strike.
 */
@Mixin(ClientLevel.class)
public abstract class MixinClientLevelWeeping
{
    @Inject(method = "getPrecipitationAt", at = @At("HEAD"), cancellable = true)
    private void voidheart$weeping(BlockPos pos, CallbackInfoReturnable<Biome.Precipitation> callback)
    {
        var level = (ClientLevel) (Object) this;
        if (WeepingWeather.onShores(level))
            callback.setReturnValue(WeepingWeather.rainsAt(level, pos) ? Biome.Precipitation.RAIN : Biome.Precipitation.NONE);
    }

    @ModifyArg(method = "tickWeatherEffects", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientLevel;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V"), index = 0)
    private ParticleOptions voidheart$weepingSplash(ParticleOptions options)
    {
        return WeepingWeather.splash((ClientLevel) (Object) this, options);
    }
}
