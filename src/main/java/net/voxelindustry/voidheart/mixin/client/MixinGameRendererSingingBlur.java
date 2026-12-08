package net.voxelindustry.voidheart.mixin.client;

import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import net.minecraft.client.renderer.GameRenderer;
import net.voxelindustry.voidheart.client.SingingBlur;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Blurs the view near a singing crystal after the world and the hand are drawn and before the interface, where vanilla runs its own post effects.
 */
@Mixin(GameRenderer.class)
public abstract class MixinGameRendererSingingBlur
{
    @Shadow
    @Final
    private CrossFrameResourcePool resourcePool;

    @Inject(method = "applyPostEffects", at = @At("TAIL"))
    private void blurNearSingingCrystal(CallbackInfo info)
    {
        SingingBlur.apply((GameRenderer) (Object) this, resourcePool);
    }
}
