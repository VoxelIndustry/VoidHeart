package net.voxelindustry.voidheart.mixin.client;

import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.voxelindustry.voidheart.client.curse.CurseHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The game holds a sleeper's view still along the bed; a curse played out in bed may let them turn their head, or turn it for them.
 */
@Mixin(Camera.class)
public abstract class MixinCameraCurse
{
    @Shadow
    private Entity entity;
    @Shadow
    private boolean detached;
    @Shadow
    private float yRot;
    @Shadow
    private float xRot;

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    private void voidheart$sleepingLook(float partialTicks, CallbackInfo callback)
    {
        if (detached || !(entity instanceof LivingEntity living) || !living.isSleeping())
            return;
        float yaw = CurseHooks.sleepingYaw(yRot, partialTicks);
        float pitch = CurseHooks.sleepingPitch(xRot, partialTicks);
        if (yaw != yRot || pitch != xRot)
            setRotation(yaw, pitch);
    }
}
