package net.voxelindustry.voidheart.mixin.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.phys.HitResult;
import net.voxelindustry.voidheart.client.render.blight.CinchLook;
import net.voxelindustry.voidheart.common.content.blight.Cinch;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * With the warp crossbow in hand and a link to draw taut, the attack key at the air or a mob draws it taut instead of striking, which vanilla would send
 * nothing for at the air. At a block it still mines, and with no link, fewer than two of its mobs living or while Cinch waits it strikes as ever, as it does
 * a moment after the server refuses one.
 */
@Mixin(Minecraft.class)
public class MixinMinecraftCinch
{
    @Shadow
    public LocalPlayer player;

    @Shadow
    public @Nullable HitResult hitResult;

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void voidheart$cinch(CallbackInfoReturnable<Boolean> cir)
    {
        if (player == null || hitResult == null || hitResult.getType() == HitResult.Type.BLOCK || player.isSpectator() || !Cinch.canCinch(player)
                || !CinchLook.mayCinch(player.level()))
            return;
        ClientPlayNetworking.send(new Cinch.Request());
        player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
        cir.setReturnValue(true);
    }
}
