package net.voxelindustry.voidheart.client.render.invasion;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.voxelindustry.voidheart.common.invasion.BreachSkies;

import java.util.List;

/**
 * The breaches the server has told this client of, with their stages, for what is drawn over their regions from afar. Replaced whole at each sync and
 * forgotten on leaving the server.
 */
public final class BreachSkiesClient
{
    private static volatile List<BreachSkies.Sky> skies = List.of();

    private BreachSkiesClient()
    {
    }

    public static void register()
    {
        ClientPlayNetworking.registerGlobalReceiver(BreachSkies.Sync.TYPE, (payload, context) -> skies = List.copyOf(payload.skies()));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> skies = List.of());
    }

    public static List<BreachSkies.Sky> skies()
    {
        return skies;
    }
}
