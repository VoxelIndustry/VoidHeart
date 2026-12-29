package net.voxelindustry.voidheart.gametest.fast.mixin;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.voxelindustry.voidheart.common.invasion.overgrowth.OvergrowthStanding;
import net.voxelindustry.voidheart.compat.jade.OvergrowthProvider;
import net.voxelindustry.voidheart.gametest.JadeSeen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/** Notes what Jade last said of something of an overgrowth, for {@link JadeSeen}. */
@Mixin(value = OvergrowthProvider.Client.class, remap = false)
public class OvergrowthJadeSeenMixin
{
    @Inject(method = "lines", at = @At("RETURN"))
    private static void voidheart$seen(Entity looked, OvergrowthStanding standing, CallbackInfoReturnable<List<Component>> info)
    {
        JadeSeen.overgrowth = info.getReturnValue().stream().map(Component::getString).toList();
    }
}
