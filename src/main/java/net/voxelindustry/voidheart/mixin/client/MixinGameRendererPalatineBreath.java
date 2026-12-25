package net.voxelindustry.voidheart.mixin.client;

import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import net.minecraft.client.renderer.GameRenderer;
import net.voxelindustry.voidheart.client.render.palatine.BreathPass;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws the palatine halls' breath on the land once the world is drawn and before the hand, while the main target's depth is still the world's: with
 * no post effect of vanilla's running, the hand clears it to draw itself. Fabric has no event there.
 */
@Mixin(GameRenderer.class)
public abstract class MixinGameRendererPalatineBreath
{
    @Shadow
    @Final
    private CrossFrameResourcePool resourcePool;

    @Inject(method = "render3dHud", at = @At("HEAD"))
    private void breatheOverTheLand(CallbackInfo info)
    {
        BreathPass.apply((GameRenderer) (Object) this, resourcePool);
    }
}
