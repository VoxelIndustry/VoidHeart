package net.voxelindustry.voidheart.mixin.client;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.voxelindustry.voidheart.client.SingingSway;
import net.voxelindustry.voidheart.client.util.GameClock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Sways the view near a singing crystal without touching where the player looks, so aim stays where it was.
 */
@Mixin(Camera.class)
public abstract class MixinCameraSinging
{
    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Shadow
    public abstract float yRot();

    @Shadow
    public abstract float xRot();

    @Inject(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;alignWithEntity(F)V", shift = At.Shift.AFTER))
    private void swayToTheSong(DeltaTracker deltaTracker, CallbackInfo info)
    {
        var level = Minecraft.getInstance().level;
        if (level == null || !SingingSway.isSwaying())
            return;
        float partialTick = deltaTracker.getGameTimeDeltaPartialTick(true);
        float time = GameClock.looping(level.getGameTime(), partialTick);
        setRotation(yRot() + SingingSway.yawOffset(time, partialTick), xRot() + SingingSway.pitchOffset(time, partialTick));
    }
}
