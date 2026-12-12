package net.voxelindustry.voidheart.client.rune;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.voxelindustry.voidheart.common.content.rune.PendulumSwingLitany;
import net.voxelindustry.voidheart.common.content.rune.SwingChain;

/**
 * Swings the local player on the Pendulum's Swing chain they hold. Each tick, once they have moved, a hand held further from where the chain binds than its
 * length is drawn back onto it, and the part of their speed carrying them away from it is taken off, so gravity swings them under it and up the far side.
 * The server only lets go.
 */
public final class SwingChainClient
{
    private SwingChainClient()
    {
    }

    public static void register()
    {
        ClientTickEvents.END_CLIENT_TICK.register(SwingChainClient::tick);
    }

    private static void tick(Minecraft minecraft)
    {
        var player = minecraft.player;
        if (player == null || minecraft.level == null || minecraft.isPaused())
            return;
        for (var chain : minecraft.level.getEntitiesOfClass(SwingChain.class, player.getBoundingBox().inflate(PendulumSwingLitany.REACH + 4),
                chain -> chain.holderId() == player.getId() && !chain.letGo && !chain.isRemoved()))
        {
            var anchor = chain.position();
            var out = SwingChain.hand(player).subtract(anchor);
            double distance = out.length();
            double length = chain.length(0);
            if (distance <= length || distance < 1.0E-4)
                continue;
            var radial = out.scale(1 / distance);
            var held = anchor.add(radial.scale(length));
            player.setPos(held.x, held.y - SwingChain.HAND, held.z);
            var moving = player.getDeltaMovement();
            double away = moving.dot(radial);
            if (away > 0)
                player.setDeltaMovement(moving.subtract(radial.scale(away)));
            player.fallDistance = 0;
        }
    }
}
