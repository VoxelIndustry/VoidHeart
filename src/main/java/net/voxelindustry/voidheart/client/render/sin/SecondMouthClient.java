package net.voxelindustry.voidheart.client.render.sin;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.voxelindustry.voidheart.common.content.sin.appetite.AppetiteUpgrade;
import net.voxelindustry.voidheart.common.content.sin.appetite.Appetites;
import net.voxelindustry.voidheart.common.content.sin.appetite.SecondMouth;

/**
 * Tells the server when the attack starts and stops being held with a tool that has a second mouth, which it can't see once the hole runs past reach.
 */
public final class SecondMouthClient
{
    private static boolean sent;

    private SecondMouthClient()
    {
    }

    public static void tick(Minecraft minecraft)
    {
        var player = minecraft.player;
        boolean held = player != null && minecraft.gui.screen() == null && minecraft.options.keyAttack.isDown() && !player.isShiftKeyDown()
                       && Appetites.has(player.getMainHandItem(), AppetiteUpgrade.SECOND_MOUTH);
        if (held == sent || player == null || !ClientPlayNetworking.canSend(SecondMouth.Held.TYPE))
            return;
        ClientPlayNetworking.send(new SecondMouth.Held(held));
        sent = held;
    }

    public static void clear()
    {
        sent = false;
    }
}
