package net.voxelindustry.voidheart.mixin.client;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.GameNarrator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.voxelindustry.voidheart.common.content.monastery.Lammergeier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Seized by a Lammergeier, a player isn't told to press sneak to dismount, as sneaking doesn't let them go: only a blow does.
 */
@Mixin(ClientPacketListener.class)
public class MixinClientPacketListenerCarried
{
    @WrapWithCondition(method = "handleSetEntityPassengersPacket",
                       at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Hud;setOverlayMessage(Lnet/minecraft/network/chat/Component;Z)V"))
    private boolean voidheart$noDismountHint(Hud hud, Component message, boolean animate)
    {
        return !carried();
    }

    @WrapWithCondition(method = "handleSetEntityPassengersPacket",
                       at = @At(value = "INVOKE", target = "Lnet/minecraft/client/GameNarrator;saySystemNow(Lnet/minecraft/network/chat/Component;)V"))
    private boolean voidheart$noDismountNarration(GameNarrator narrator, Component message)
    {
        return !carried();
    }

    private static boolean carried()
    {
        var player = Minecraft.getInstance().player;
        return player != null && player.getVehicle() instanceof Lammergeier;
    }
}
