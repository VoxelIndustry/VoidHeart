package net.voxelindustry.voidheart.mixin.client;

import com.geckolib.util.ClientUtil;
import net.minecraft.client.Minecraft;
import net.voxelindustry.voidheart.client.util.GameClock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * GeckoLib answers its clock as a double but adds the partial tick to the game time as a float, so in an old world the block entities it animates move in
 * whole ticks. This gives it the same time, kept exact.
 */
@Mixin(ClientUtil.class)
public class MixinClientUtilGeckoClock
{
    @Inject(method = "getCurrentTick(Ljava/lang/Float;)D", at = @At("HEAD"), cancellable = true)
    private static void keepPartsOfTick(Float partialTick, CallbackInfoReturnable<Double> info)
    {
        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null)
            return;

        float partialTicks = partialTick != null ? partialTick : minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        info.setReturnValue(GameClock.exact(minecraft.level.getGameTime(), partialTicks));
    }
}
