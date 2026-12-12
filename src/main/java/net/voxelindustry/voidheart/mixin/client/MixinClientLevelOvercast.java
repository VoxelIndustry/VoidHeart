package net.voxelindustry.voidheart.mixin.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.voxelindustry.voidheart.client.render.invasion.OvercastClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Layers a gathering breach's overcast over the sky's and the clouds' colours, after vanilla's own layers, so it darkens whatever the time and weather
 * made of them.
 */
@Mixin(ClientLevel.class)
public abstract class MixinClientLevelOvercast
{
    @Inject(method = "addEnvironmentAttributeLayers", at = @At("RETURN"))
    private void voidheart$overcast(EnvironmentAttributeSystem.Builder builder, CallbackInfoReturnable<EnvironmentAttributeSystem.Builder> callback)
    {
        var level = (ClientLevel) (Object) this;
        builder.addTimeBasedLayer(EnvironmentAttributes.SKY_COLOR, (color, cacheTickId) -> OvercastClient.sky(level, color));
        builder.addTimeBasedLayer(EnvironmentAttributes.CLOUD_COLOR, (color, cacheTickId) -> OvercastClient.clouds(level, color));
    }
}
