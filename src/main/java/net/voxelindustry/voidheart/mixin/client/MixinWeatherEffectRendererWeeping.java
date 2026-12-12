package net.voxelindustry.voidheart.mixin.client;

import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.shores.WeepingWeather;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

// The rain that falls on the Shores is the Weeping's, black with a red cast
@Mixin(WeatherEffectRenderer.class)
public abstract class MixinWeatherEffectRendererWeeping
{
    @ModifyArg(method = "prepare", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/texture/TextureManager;getTexture(Lnet/minecraft/resources/Identifier;)Lnet/minecraft/client/renderer/texture/AbstractTexture;",
            ordinal = 0))
    private Identifier voidheart$weepingRain(Identifier texture)
    {
        return WeepingWeather.rainTexture(texture);
    }
}
