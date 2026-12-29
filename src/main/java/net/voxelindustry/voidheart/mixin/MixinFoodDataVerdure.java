package net.voxelindustry.voidheart.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.food.FoodData;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Verdures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Whoever stands in an overgrowth's Verdure doesn't hunger, whatever they do
@Mixin(FoodData.class)
public abstract class MixinFoodDataVerdure
{
    @Shadow
    private float exhaustionLevel;

    @Inject(method = "tick", at = @At("HEAD"))
    private void voidheart$verdureFeeds(ServerPlayer player, CallbackInfo callback)
    {
        if (exhaustionLevel > 0 && Verdures.holds(player))
            exhaustionLevel = 0;
    }
}
