package net.voxelindustry.voidheart.common.content.armillary;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Tells each player inside a dungeon or the Daedalus where the rift back stands, so it glints over the walls between, as awake anchors glint
 * over the land. The share of the connection's time left goes with it, in steps, and the glint flares faster as it runs out.
 */
public final class RiftGlints
{
    private static final int CHECK_INTERVAL = 20;
    /** Steps the time left is sent in, so the glint is only sent again when it would look different. */
    private static final int LEFT_STEPS     = 20;

    private static final Map<UUID, Payload> SENT = new HashMap<>();

    private RiftGlints()
    {
    }

    public static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(Payload.TYPE, Payload.CODEC);
    }

    public static void tickServer(MinecraftServer server)
    {
        if (server.getTickCount() % CHECK_INTERVAL != 0)
            return;

        for (var player : server.getPlayerList().getPlayers())
        {
            var glint = glintFor(server, player);
            var payload = new Payload(Optional.ofNullable(glint));
            if (payload.equals(SENT.getOrDefault(player.getUUID(), Payload.NONE)))
                continue;
            SENT.put(player.getUUID(), payload);
            ServerPlayNetworking.send(player, payload);
        }
    }

    private static @Nullable Glint glintFor(MinecraftServer server, ServerPlayer player)
    {
        var dimension = player.level().dimension();
        long now = ArmillaryConnections.now(server);
        if (dimension.equals(VoidDungeons.WORLD_KEY))
        {
            var address = DungeonAddress.at(player.getBlockX(), player.getBlockZ());
            var connection = address == null ? null : ArmillaryConnections.get(server).get(address);
            if (connection == null)
                return null;
            int[] rift = VoidDungeons.plan(player.level().getSeed(), address).returnRift();
            var pos = address.origin().offset(rift[0], rift[1], rift[2]);
            return Glint.of(pos, connection.duration() <= 0 ? 0 : (connection.decayAt() - now) / (float) connection.duration());
        }
        if (dimension.equals(VoidDaedalus.WORLD_KEY))
        {
            var connections = DaedalusConnections.get(server);
            var id = connections.entryOf(player.getUUID());
            var connection = id == null ? null : connections.get(id);
            if (connection == null)
                return null;
            float left = connection.isSevered() ? (connection.decayAt() - now) / (float) DaedalusConnections.SEVER_TICKS : 1;
            return Glint.of(DaedalusConnections.riftOf(connection, player.level().getSeed()), left);
        }
        return null;
    }

    public static void clear()
    {
        SENT.clear();
    }

    public static void forget(UUID player)
    {
        SENT.remove(player);
    }

    /**
     * @param left the share of the connection's time left, in {@link #LEFT_STEPS} steps
     */
    public record Glint(int x, int y, int z, int left)
    {
        public static final StreamCodec<RegistryFriendlyByteBuf, Glint> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Glint::x,
                ByteBufCodecs.VAR_INT, Glint::y,
                ByteBufCodecs.VAR_INT, Glint::z,
                ByteBufCodecs.VAR_INT, Glint::left,
                Glint::new);

        static Glint of(BlockPos rift, float left)
        {
            return new Glint(rift.getX(), rift.getY(), rift.getZ(), Math.round(Math.clamp(left, 0, 1) * LEFT_STEPS));
        }

        public float leftShare()
        {
            return left / (float) LEFT_STEPS;
        }
    }

    public record Payload(Optional<Glint> glint) implements CustomPacketPayload
    {
        public static final Type<Payload>                                TYPE  = new Type<>(Identifier.fromNamespaceAndPath(MODID, "rift_glint"));
        public static final Payload                                      NONE  = new Payload(Optional.empty());
        public static final StreamCodec<RegistryFriendlyByteBuf, Payload> CODEC = StreamCodec.composite(
                ByteBufCodecs.optional(Glint.CODEC), Payload::glint,
                Payload::new);

        @Override
        public Type<Payload> type()
        {
            return TYPE;
        }
    }
}
