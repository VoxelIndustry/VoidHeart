package net.voxelindustry.voidheart.common.world.palatine;

import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Tells a player's client what the halls are planned from as they enter them, so it can raise the far cells itself; the
 * key never gives back the world's seed. Anywhere else the client is told to forget it.
 */
public final class HorizonKey
{
    public record Sync(boolean known, long key) implements CustomPacketPayload
    {
        public static final Type<Sync> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "palatine_key"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Sync> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, Sync::known,
                ByteBufCodecs.LONG, Sync::key,
                Sync::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    private HorizonKey()
    {
    }

    public static void install()
    {
        PayloadTypeRegistry.clientboundPlay().register(Sync.TYPE, Sync.STREAM_CODEC);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> send(handler.getPlayer()));
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> send(player));
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> send(newPlayer));
    }

    private static void send(ServerPlayer player)
    {
        var level = player.level();
        boolean inHalls = level.dimension() == VoidPalatine.WORLD_KEY;
        ServerPlayNetworking.send(player, new Sync(inHalls, inHalls ? Palatine.key(level.getSeed()) : 0));
    }
}
