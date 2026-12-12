package net.voxelindustry.voidheart.common.content.portalframe;

import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What a client needs to draw portals that the block entity does not carry: the far side seen through an open one, and a crossing just made.
 */
public final class PortalPayloads
{
    /** How close a player must be to a portal to be shown what lies behind it, in blocks. */
    public static final int SIGHT_RANGE = 64;
    /** How soon a player may ask again for the same portal's far side, in ticks. Clients ask far less often; this only stops a flood. */
    private static final int ASK_AGAIN_TICKS = 20;
    /** When each player last asked for each portal, by its core. */
    private static final Map<UUID, Map<GlobalPos, Long>> ASKED = new HashMap<>();
    /** The largest grid sent, past which a sight is refused rather than sent. */
    private static final int MAX_CELLS = 64 * 64 * PortalSight.DEPTH;

    /**
     * A client asking to see through the portal whose core is here, in its own level.
     */
    public record SightRequest(BlockPos core) implements CustomPacketPayload
    {
        public static final Type<SightRequest> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "portal_sight_request"));

        public static final StreamCodec<RegistryFriendlyByteBuf, SightRequest> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, SightRequest::core,
                SightRequest::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /**
     * The far side of the portal whose core is here, as {@link PortalSightSampler} takes it.
     */
    public record Sight(BlockPos core, int width, int height, int depth, int[] cells) implements CustomPacketPayload
    {
        public static final Type<Sight> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "portal_sight"));

        /** A sight's cells, also sent for doors. */
        public static final StreamCodec<ByteBuf, int[]> CELLS = new StreamCodec<>()
        {
            @Override
            public int[] decode(ByteBuf buffer)
            {
                int count = ByteBufCodecs.VAR_INT.decode(buffer);
                if (count < 0 || count > MAX_CELLS)
                    throw new IllegalArgumentException("Portal sight of " + count + " cells");
                var cells = new int[count];
                for (int index = 0; index < count; index++)
                    cells[index] = buffer.readInt();
                return cells;
            }

            @Override
            public void encode(ByteBuf buffer, int[] cells)
            {
                ByteBufCodecs.VAR_INT.encode(buffer, cells.length);
                for (int cell : cells)
                    buffer.writeInt(cell);
            }
        };

        public static final StreamCodec<RegistryFriendlyByteBuf, Sight> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Sight::core,
                ByteBufCodecs.VAR_INT, Sight::width,
                ByteBufCodecs.VAR_INT, Sight::height,
                ByteBufCodecs.VAR_INT, Sight::depth,
                CELLS, Sight::cells,
                Sight::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /**
     * The player has just come through a portal.
     */
    public record Crossed() implements CustomPacketPayload
    {
        public static final Type<Crossed> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "portal_crossed"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Crossed> STREAM_CODEC = StreamCodec.unit(new Crossed());

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    private PortalPayloads()
    {
    }

    public static void register()
    {
        PayloadTypeRegistry.serverboundPlay().register(SightRequest.TYPE, SightRequest.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Sight.TYPE, Sight.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Crossed.TYPE, Crossed.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(SightRequest.TYPE, PortalPayloads::handle);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> ASKED.remove(handler.getPlayer().getUUID()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server ->
        {
            PortalSightSampler.clear();
            ASKED.clear();
        });
    }

    private static void handle(SightRequest request, ServerPlayNetworking.Context context)
    {
        var player = context.player();
        var level = player.level();
        if (!request.core().closerToCenterThan(player.position(), SIGHT_RANGE) || !level.isLoaded(request.core()))
            return;
        var near = level.getBlockEntity(request.core(), VoidHeartTiles.PORTAL_FRAME_CORE).orElse(null);
        if (near == null || !near.isLinked() || near.isDark())
            return;

        // Only real portals are remembered, and only for as long as they throttle, so a client can't fill this with made up places
        long now = level.getGameTime();
        var asked = ASKED.computeIfAbsent(player.getUUID(), uuid -> new HashMap<>());
        asked.values().removeIf(at -> now < at || now - at >= ASK_AGAIN_TICKS);
        var key = GlobalPos.of(level.dimension(), request.core().immutable());
        if (asked.containsKey(key))
            return;
        asked.put(key, now);
        PortalSightSampler.sightThrough(near).filter(sight -> sight.cells().length <= MAX_CELLS).ifPresent(sight ->
                ServerPlayNetworking.send(player, new Sight(request.core(), sight.width(), sight.height(), sight.depth(), sight.cells())));
    }
}
