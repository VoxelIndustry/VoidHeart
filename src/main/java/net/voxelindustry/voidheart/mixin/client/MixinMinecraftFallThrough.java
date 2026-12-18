package net.voxelindustry.voidheart.mixin.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.component.SwingAnimation;
import net.voxelindustry.voidheart.client.render.blight.FallThroughLook;
import net.voxelindustry.voidheart.common.content.blight.FallThrough;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * While the hole a warp spear its player threw is open, the use key with an empty main hand falls through it, which vanilla would send nothing for.
 * The off hand isn't used meanwhile, so a torch held there doesn't go down instead.
 */
@Mixin(Minecraft.class)
public class MixinMinecraftFallThrough
{
    @Shadow
    private int rightClickDelay;

    @Shadow
    public LocalPlayer player;

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void voidheart$fallThroughHole(CallbackInfo ci)
    {
        if (player == null || !player.getMainHandItem().isEmpty() || player.isSpectator() || !FallThroughLook.mayFall(player.level())
            || FallThrough.openHole(player) == null)
            return;
        ClientPlayNetworking.send(new FallThrough.Request());
        FallThroughLook.falling();
        player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
        rightClickDelay = 4;
        ci.cancel();
    }
}
