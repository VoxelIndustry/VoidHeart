package net.voxelindustry.voidheart.gametest.fast.mixin;

import net.voxelindustry.voidheart.compat.jade.GlebeCellProvider;
import net.voxelindustry.voidheart.compat.jade.GlebeThicketProvider;
import net.voxelindustry.voidheart.compat.jade.GlebeTrunkProvider;
import net.voxelindustry.voidheart.compat.jade.GraftingBenchProvider;
import net.voxelindustry.voidheart.compat.jade.TrellisProvider;
import net.voxelindustry.voidheart.gametest.JadeSeen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/**
 * Notes which block the Glebe's Jade lines were last drawn for, once the bench's server data has come, for {@link JadeSeen}.
 */
@Mixin(value = { GlebeCellProvider.class, GlebeThicketProvider.class, GlebeTrunkProvider.class, GraftingBenchProvider.Client.class, TrellisProvider.class }, remap = false)
public class GlebeJadeSeenMixin
{
    @Inject(method = "appendTooltip", at = @At("TAIL"))
    private void voidheart$seen(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config, CallbackInfo info)
    {
        if ((Object) this instanceof GlebeCellProvider || (Object) this instanceof GlebeTrunkProvider || (Object) this instanceof TrellisProvider)
            JadeSeen.cellData = accessor.getServerData().copy();
        if (!((Object) this instanceof GraftingBenchProvider.Client) || accessor.getServerData().size() > 0)
            JadeSeen.shown = accessor.getPosition().immutable();
    }
}
