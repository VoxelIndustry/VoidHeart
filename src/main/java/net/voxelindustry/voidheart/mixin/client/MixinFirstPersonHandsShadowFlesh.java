package net.voxelindustry.voidheart.mixin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.voxelindustry.voidheart.common.content.shadowflesh.ShadowFlesh;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// A player who is a cloud of Shadow Flesh sees no hands before them
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public class MixinFirstPersonHandsShadowFlesh
{
    @Inject(method = "submitHandsWithItems", at = @At("HEAD"), cancellable = true)
    private void voidheart$noHands(CallbackInfo info)
    {
        var player = Minecraft.getInstance().player;
        if (player != null && ShadowFlesh.isCloud(player))
            info.cancel();
    }
}
