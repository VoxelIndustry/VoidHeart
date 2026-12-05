package net.voxelindustry.voidheart.common.content.covenant;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;

/**
 * Who counts as an ally of a player: themselves and their covenant's members. On the server the covenants say; a client only knows its own player's
 * mates, which the server sends it, and that is all it needs, since what it predicts and draws is for its own player.
 */
public final class Allies
{
    private static volatile Set<UUID> clientMates = Set.of();

    private Allies()
    {
    }

    public static boolean allied(Player player, UUID other)
    {
        if (player.getUUID().equals(other))
            return true;
        if (player.level() instanceof ServerLevel level)
            return Covenants.allied(level.getServer(), player.getUUID(), other);
        return clientMates.contains(other);
    }

    /** The local player's mates, as the server last told them. */
    public static Set<UUID> clientMates()
    {
        return clientMates;
    }

    public static void setClientMates(Collection<UUID> mates)
    {
        clientMates = Set.copyOf(mates);
    }
}
