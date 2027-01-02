package net.voxelindustry.voidheart.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.conquest.LastDescent;
import net.voxelindustry.voidheart.client.render.conquest.WarLean;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Takes the view of a player leaning over a war's table from over it, while they stay where they are. Applied before the frustum is taken from the view.
 */
@Mixin(Camera.class)
public abstract class MixinCameraWarLean
{
    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Shadow
    public abstract Vec3 position();

    @Shadow
    public abstract float yRot();

    @Shadow
    public abstract float xRot();

    @Inject(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;alignWithEntity(F)V", shift = At.Shift.AFTER))
    private void voidheart$leanOver(DeltaTracker deltaTracker, CallbackInfo info)
    {
        float partial = deltaTracker.getGameTimeDeltaPartialTick(true);
        var sunk = LastDescent.from(position(), yRot(), xRot(), partial);
        var view = sunk != null ? sunk : WarLean.from(position(), yRot(), xRot(), partial);
        if (view == null)
            return;
        setRotation(view.yaw(), view.pitch());
        setPosition(view.at());
    }

    @ModifyExpressionValue(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;calculateFov(F)F"))
    private float voidheart$steadyFov(float fov, DeltaTracker deltaTracker)
    {
        float partial = deltaTracker.getGameTimeDeltaPartialTick(true);
        return LastDescent.fov(WarLean.fov(fov, partial), partial);
    }
}
