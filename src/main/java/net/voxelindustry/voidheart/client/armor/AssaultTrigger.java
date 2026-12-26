package net.voxelindustry.voidheart.client.armor;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.voxelindustry.voidheart.common.content.armor.ArmorPayloads;
import net.voxelindustry.voidheart.common.content.rune.AssaultStaff;
import net.voxelindustry.voidheart.common.content.rune.SwingChain;

/**
 * Holds the Assault Staff's trigger down for as long as its wearer holds the use key with it raised, the server firing it each time it has rested.
 */
public final class AssaultTrigger
{
    private static boolean held;

    private AssaultTrigger()
    {
    }

    public static void register()
    {
        ClientTickEvents.END_CLIENT_TICK.register(AssaultTrigger::tick);
    }

    private static void tick(Minecraft minecraft)
    {
        var player = minecraft.player;
        boolean down = player != null && minecraft.gui.screen() == null && AssaultStaff.armed(player)
                && minecraft.options.keyUse.isDown();
        // The chain a litany swings its wearer on is let go at once here, as a staff in hand would, and by the server as it hears of it
        if (down && !held)
            SwingChain.letGo(player);
        if (down)
            ClientPlayNetworking.send(new ArmorPayloads.Assault(held ? ArmorPayloads.Assault.HOLD : ArmorPayloads.Assault.FIRE));
        held = down;
    }
}
