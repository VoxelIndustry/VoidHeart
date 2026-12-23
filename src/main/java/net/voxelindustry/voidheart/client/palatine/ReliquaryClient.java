package net.voxelindustry.voidheart.client.palatine;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.core.BlockPos;
import net.voxelindustry.voidheart.client.screen.ReliquaryScreen;
import net.voxelindustry.voidheart.common.content.palatine.reliquary.ReliquaryPayloads;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The reliquaries this client's player has set a shard in, each lit for them alone.
 */
public final class ReliquaryClient
{
    private static List<ReliquaryPayloads.Lit> lit = List.of();
    private static Set<BlockPos> sockets = Set.of();

    private ReliquaryClient()
    {
    }

    public static void register()
    {
        ClientPlayNetworking.registerGlobalReceiver(ReliquaryPayloads.Offer.TYPE, (payload, context) -> ReliquaryScreen.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(ReliquaryPayloads.Sync.TYPE, (payload, context) -> set(payload.lit()));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> set(List.of())));
    }

    private static void set(List<ReliquaryPayloads.Lit> now)
    {
        lit = List.copyOf(now);
        var set = new HashSet<BlockPos>();
        now.forEach(one -> set.add(one.socket()));
        sockets = set;
    }

    public static List<ReliquaryPayloads.Lit> lit()
    {
        return lit;
    }

    static Set<BlockPos> sockets()
    {
        return sockets;
    }
}
