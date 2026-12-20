package net.voxelindustry.voidheart.gametest.fast.mixin;

import net.minecraft.network.chat.Component;
import net.voxelindustry.voidheart.compat.jade.ShatterForgeProvider;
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
 * Notes which forge Jade last drew a tooltip for from the server's data, and the fault lines it told, for {@link JadeSeen}.
 */
@Mixin(value = ShatterForgeProvider.Client.class, remap = false)
public class ForgeJadeSeenMixin
{
    @Shadow
    @Final
    private ShatterForgeProvider provider;

    @Inject(method = "appendTooltip", at = @At("TAIL"))
    private void voidheart$seen(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config, CallbackInfo info)
    {
        provider.decodeFromData(accessor).ifPresent(data ->
        {
            JadeSeen.forgeErrors = data.errors().stream().map(Component::getString).toList();
            JadeSeen.forge = accessor.getPosition().immutable();
        });
    }
}
