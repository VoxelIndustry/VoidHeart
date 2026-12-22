package net.voxelindustry.voidheart.gametest.fast.mixin;

import net.voxelindustry.voidheart.compat.jade.AthanorProvider;
import net.voxelindustry.voidheart.gametest.JadeSeen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/**
 * Notes what the athanor Jade last drew a tooltip for from the server's data is brewing, for {@link JadeSeen}.
 */
@Mixin(value = AthanorProvider.Client.class, remap = false)
public class AthanorJadeSeenMixin
{
    @Shadow
    @Final
    private AthanorProvider provider;

    @Inject(method = "appendTooltip", at = @At("TAIL"))
    private void voidheart$seen(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config, CallbackInfo info)
    {
        provider.decodeFromData(accessor).ifPresent(data -> JadeSeen.brew = data.progress() >= 0 ? data.output() : null);
    }
}
