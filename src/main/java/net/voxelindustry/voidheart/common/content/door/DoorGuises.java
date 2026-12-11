package net.voxelindustry.voidheart.common.content.door;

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
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.VoidHeart;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Which doors a Void Key linked, told to every player in their level, so each client draws them as void doors from any distance. Only the client's look
 * changes: the door stays the block it was, and drops as it. A door just linked is sent with where the key touched it, from which the void door seeps
 * through it.
 */
public final class DoorGuises
{
    /**
     * Every linked door of the player's level, by its lower half, and where a key touched those linked just now.
     */
    public record Guises(List<BlockPos> doors, List<Touch> touches) implements CustomPacketPayload
    {
        public static final Type<Guises> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "door_guises"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Guises> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list()), Guises::doors,
                Touch.STREAM_CODEC.apply(ByteBufCodecs.list()), Guises::touches,
                Guises::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    public record Touch(BlockPos door, Vec3 at)
    {
        public static final StreamCodec<RegistryFriendlyByteBuf, Touch> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Touch::door,
                Vec3.STREAM_CODEC, Touch::at,
                Touch::new);
    }

    /**
     * What a player was last sent. A respawned player is a new one, whose client starts its level afresh.
     */
    private record Seen(ServerPlayer player, ResourceKey<Level> level, int version)
    {
        boolean same(@Nullable Seen other)
        {
            return other != null && other.player == player && other.level.equals(level) && other.version == version;
        }
    }

    /** Bumped each time a level's links change, so its players are sent them again. */
    private static final Map<ResourceKey<Level>, Integer> VERSIONS = new HashMap<>();
    private static final Map<UUID, Seen> SEEN = new HashMap<>();
    private static final Map<GlobalPos, Vec3> TOUCHES = new HashMap<>();

    private DoorGuises()
    {
    }

    public static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(Guises.TYPE, Guises.STREAM_CODEC);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> SEEN.remove(handler.getPlayer().getUUID()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server ->
        {
            VERSIONS.clear();
            SEEN.clear();
            TOUCHES.clear();
        });
    }

    /**
     * The links of doors in this level changed.
     */
    public static void changed(ResourceKey<Level> level)
    {
        VERSIONS.merge(level, 1, Integer::sum);
    }

    /**
     * A key linked the door whose lower half is here, touching it there.
     */
    public static void linked(ServerLevel level, BlockPos door, Vec3 touch)
    {
        TOUCHES.put(GlobalPos.of(level.dimension(), door.immutable()), touch);
        changed(level.dimension());
    }

    public static void tickServer(MinecraftServer server)
    {
        List<GlobalPos> doors = null;
        for (var player : server.getPlayerList().getPlayers())
        {
            var level = player.level().dimension();
            var seen = new Seen(player, level, VERSIONS.getOrDefault(level, 0));
            if (seen.same(SEEN.get(player.getUUID())))
                continue;
            SEEN.put(player.getUUID(), seen);

            if (doors == null)
                doors = List.copyOf(VoidDoorLinks.get(server).bySource().keySet());
            // A door linked inside the pocket dimension leads nowhere, as only void doors are crossed there, so it keeps its own look
            boolean leads = !level.equals(VoidHeart.VOID_WORLD_KEY);
            var here = new ArrayList<BlockPos>();
            for (var door : doors)
                if (leads && door.dimension().equals(level))
                    here.add(door.pos());
            var touches = new ArrayList<Touch>();
            TOUCHES.forEach((door, at) ->
            {
                if (leads && door.dimension().equals(level))
                    touches.add(new Touch(door.pos(), at));
            });
            ServerPlayNetworking.send(player, new Guises(here, touches));
        }
        // Whoever is in the level was just sent them; the next to come is shown the doors as they stand
        TOUCHES.clear();
    }
}
