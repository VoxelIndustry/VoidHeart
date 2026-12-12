package net.voxelindustry.voidheart.common.invasion;

import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Tells every client in the overworld where each formed breach stands and how far it has come toward the harvest, whether or not its chunks are
 * loaded there: what it draws over a breach's region, its overcast, sky tear and tentacle, is seen from far beyond them. Sent whole on joining,
 * changing level or respawning, and to everyone in the overworld whenever any breach forms, changes stage or goes.
 */
public final class BreachSkies
{
    private static List<Sky> sent = List.of();

    private BreachSkies()
    {
    }

    /**
     * One formed breach as the clients know it.
     */
    public record Sky(long node, int x, int y, int z, HarvestStage stage)
    {
        public static final StreamCodec<RegistryFriendlyByteBuf, Sky> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_LONG, Sky::node,
                ByteBufCodecs.VAR_INT, Sky::x,
                ByteBufCodecs.VAR_INT, Sky::y,
                ByteBufCodecs.VAR_INT, Sky::z,
                ByteBufCodecs.VAR_INT.map(HarvestStage::byOrdinal, HarvestStage::ordinal), Sky::stage,
                Sky::new);
    }

    public record Sync(List<Sky> skies) implements CustomPacketPayload
    {
        public static final Type<Sync> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "breach_skies"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Sync> STREAM_CODEC =
                Sky.STREAM_CODEC.apply(ByteBufCodecs.list()).map(Sync::new, Sync::skies);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    public static void install()
    {
        PayloadTypeRegistry.clientboundPlay().register(Sync.TYPE, Sync.STREAM_CODEC);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> send(handler.getPlayer()));
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> send(player));
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> send(newPlayer));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> sent = List.of());
    }

    /**
     * What the clients in the overworld should know now, in a fixed order so it compares equal while nothing changes.
     */
    public static List<Sky> skies(ServerLevel level)
    {
        var state = BreachState.get(level);
        if (state.isEmpty())
            return List.of();
        var skies = new ArrayList<Sky>();
        for (var breach : state.all())
            if (breach.isFormed())
                skies.add(new Sky(breach.node(), breach.x(), breach.y(), breach.z(), breach.stage()));
        skies.sort(Comparator.comparingLong(Sky::node));
        return List.copyOf(skies);
    }

    /**
     * Sends the overworld's players what changed, if anything did. Cheap enough to run every breach window.
     */
    static void tick(ServerLevel level)
    {
        var now = skies(level);
        if (now.equals(sent))
            return;
        sent = now;
        var payload = new Sync(now);
        for (var player : level.players())
            ServerPlayNetworking.send(player, payload);
    }

    private static void send(ServerPlayer player)
    {
        var level = player.level();
        ServerPlayNetworking.send(player, new Sync(level.dimension() == Level.OVERWORLD ? skies(level) : List.of()));
    }
}
