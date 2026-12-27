package net.voxelindustry.voidheart.gametest.fast.mixin;

import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.gametest.SideView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Puts the player's own camera where a {@link SideView} asks for it. */
@Mixin(Camera.class)
public abstract class SideViewCameraMixin
{
    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    private void voidheart$standAside(float partialTicks, CallbackInfo ci)
    {
        var eye = SideView.eye;
        if (eye == null)
            return;
        setRotation(eye.yaw(), eye.pitch());
        setPosition(eye.at());
    }
}
