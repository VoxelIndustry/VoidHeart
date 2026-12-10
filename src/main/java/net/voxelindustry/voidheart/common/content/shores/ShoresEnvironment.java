package net.voxelindustry.voidheart.common.content.shores;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

/**
 * The Shores' weather and watch: the tide, the Weeping and throne sight, each run from {@link ShoresClocks}.
 */
public final class ShoresEnvironment
{
    private ShoresEnvironment()
    {
    }

    public static void register()
    {
        ShoresClocks.register();
        ServerTickEvents.END_SERVER_TICK.register(ShoresTideEffects::tickServer);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> ShoresClocks.sendTo(handler.getPlayer()));
    }
}
