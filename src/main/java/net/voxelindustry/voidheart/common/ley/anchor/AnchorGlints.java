package net.voxelindustry.voidheart.common.ley.anchor;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Tells each player in the overworld which awake Old Anchors stand around them, far past the chunks they have loaded, so their glint
 * shows over the land. Sent again only when that set changes.
 */
public final class AnchorGlints
{
    public static final int RANGE = 384;
    private static final int CHECK_INTERVAL = 40;

    private static final Map<UUID, Payload> SENT = new HashMap<>();

    private AnchorGlints()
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
            var level = player.level();
            if (level.dimension() != Level.OVERWORLD)
            {
                if (SENT.remove(player.getUUID()) != null)
                    ServerPlayNetworking.send(player, Payload.NONE);
                continue;
            }

            var anchors = OldAnchors.get(level);
            if (anchors.isEmpty())
                continue;

            int x = player.getBlockX();
            int z = player.getBlockZ();
            var glints = anchors.get().network().anchorsWithin(x - RANGE, z - RANGE, x + RANGE, z + RANGE).stream()
                    .filter(anchor -> anchors.get().isActive(anchor))
                    .filter(anchor -> (long) (anchor.x() - x) * (anchor.x() - x) + (long) (anchor.z() - z) * (anchor.z() - z) <= (long) RANGE * RANGE)
                    .map(anchor -> new Glint(anchor.x(), anchors.get().lowerY(anchor), anchor.z()))
                    .toList();
            var payload = new Payload(glints);
            if (payload.equals(SENT.get(player.getUUID())))
                continue;
            SENT.put(player.getUUID(), payload);
            ServerPlayNetworking.send(player, payload);
        }
    }

    public static void clear()
    {
        SENT.clear();
    }

    /**
     * A player gone from the server lost their glints with their connection, so the next set is sent whole.
     */
    public static void forget(UUID player)
    {
        SENT.remove(player);
    }

    /**
     * @param y the lower block of the anchor, as built or as the ground suggests until then
     */
    public record Glint(int x, int y, int z)
    {
        public static final StreamCodec<RegistryFriendlyByteBuf, Glint> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Glint::x,
                ByteBufCodecs.VAR_INT, Glint::y,
                ByteBufCodecs.VAR_INT, Glint::z,
                Glint::new);
    }

    public record Payload(List<Glint> glints) implements CustomPacketPayload
    {
        public static final Type<Payload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "anchor_glints"));
        public static final Payload NONE = new Payload(List.of());
        public static final StreamCodec<RegistryFriendlyByteBuf, Payload> CODEC = StreamCodec.composite(
                Glint.CODEC.apply(ByteBufCodecs.list()), Payload::glints,
                Payload::new);

        @Override
        public Type<Payload> type()
        {
            return TYPE;
        }
    }
}
