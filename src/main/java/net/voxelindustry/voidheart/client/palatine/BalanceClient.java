package net.voxelindustry.voidheart.client.palatine;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.core.BlockPos;
import net.voxelindustry.voidheart.client.screen.BalanceScreen;
import net.voxelindustry.voidheart.common.content.palatine.balance.BalancePayloads;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** The balances this client's player has laid something in, as only they see them. */
public final class BalanceClient
{
    private static List<BalancePayloads.Laid> laid = List.of();
    private static Set<BlockPos> sockets = Set.of();

    private BalanceClient()
    {
    }

    public static void register()
    {
        ClientPlayNetworking.registerGlobalReceiver(BalancePayloads.Offer.TYPE, (payload, context) -> BalanceScreen.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(BalancePayloads.Sync.TYPE, (payload, context) -> set(payload.laid()));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> set(List.of())));
    }

    private static void set(List<BalancePayloads.Laid> now)
    {
        laid = List.copyOf(now);
        sockets = laid.stream().map(BalancePayloads.Laid::socket).collect(Collectors.toUnmodifiableSet());
    }

    public static List<BalancePayloads.Laid> laid()
    {
        return laid;
    }

    /** The sockets something lies in, which stay lit. */
    static Set<BlockPos> sockets()
    {
        return sockets;
    }
}
