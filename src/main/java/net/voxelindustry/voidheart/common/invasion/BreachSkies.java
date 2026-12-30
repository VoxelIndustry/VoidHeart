package net.voxelindustry.voidheart.common.invasion;

import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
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
 * loaded there: what it draws over a breach's region, its overcast, sky tear and tentacle, is seen from far beyond them. With them, the nexus of every
 * infestation whose breach gathers, where the artery the client runs pulses along starts, and the land the swarm lives over. Sent whole on joining, changing level or respawning, and to
 * everyone in the overworld whenever any of it changes.
 */
public final class BreachSkies
{
    private static Sync sent = Sync.NONE;

    private BreachSkies()
    {
    }

    /**
     * One formed breach as the clients know it.
     */
    /**
     * @param descentFrom when its tentacle began to descend, or {@link Long#MIN_VALUE}
     * @param docked      whether its tip is docked in the spire
     * @param dockY       where it docks, the top of the spire's crown, or the core's height before it has a spire
     * @param severedAt   when its tentacle was torn loose, or {@link Long#MIN_VALUE}
     * @param tearBeam    how many ticks of a cannon's beam its sky tear has taken, closed at {@link InvasionBalance#TEAR_CLOSE_TICKS}
     * @param grip        whether the spire holds its docked tip or it swings loose
     */
    public record Sky(long node, int x, int y, int z, HarvestStage stage, long descentFrom, boolean docked, int dockY, long severedAt, int tearBeam,
                      TentacleGrip grip)
    {
        public static final StreamCodec<RegistryFriendlyByteBuf, Sky> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_LONG, Sky::node,
                ByteBufCodecs.VAR_INT, Sky::x,
                ByteBufCodecs.VAR_INT, Sky::y,
                ByteBufCodecs.VAR_INT, Sky::z,
                ByteBufCodecs.VAR_INT.map(HarvestStage::byOrdinal, HarvestStage::ordinal), Sky::stage,
                ByteBufCodecs.LONG, Sky::descentFrom,
                ByteBufCodecs.BOOL, Sky::docked,
                ByteBufCodecs.VAR_INT, Sky::dockY,
                ByteBufCodecs.LONG, Sky::severedAt,
                ByteBufCodecs.VAR_INT, Sky::tearBeam,
                TentacleGrip.STREAM_CODEC, Sky::grip,
                Sky::new);
    }

    public record Sync(List<Sky> skies, List<BlockPos> arteries, List<Swarm.Host> hosts) implements CustomPacketPayload
    {
        static final Sync NONE = new Sync(List.of(), List.of(), List.of());

        public static final Type<Sync> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "breach_skies"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Sync> STREAM_CODEC = StreamCodec.composite(
                Sky.STREAM_CODEC.apply(ByteBufCodecs.list()), Sync::skies,
                BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list()), Sync::arteries,
                Swarm.Host.STREAM_CODEC.apply(ByteBufCodecs.list()), Sync::hosts,
                Sync::new);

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
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> sent = Sync.NONE);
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
                skies.add(new Sky(breach.node(), breach.x(), breach.y(), breach.z(), breach.stage(), breach.descentFrom(), breach.isDocked(),
                        breach.y() + SpirePlan.crownTop(BreachShapes.spire(breach)) + 1, breach.severedAt(), breach.tearBeam(), breach.grip()));
        skies.sort(Comparator.comparingLong(Sky::node));
        return List.copyOf(skies);
    }

    /**
     * The nexus of every infestation whose breach gathers and so runs arteries, in a fixed order.
     */
    public static List<BlockPos> arteries(ServerLevel level)
    {
        var state = BreachState.get(level);
        if (state.isEmpty())
            return List.of();
        var nexuses = new ArrayList<BlockPos>();
        for (var infestation : InfestationState.get(level).all())
        {
            var breach = state.breach(infestation.node());
            if (breach != null && breach.isFormed() && breach.stage().atLeast(HarvestStage.GATHERING))
                nexuses.add(infestation.nexus());
        }
        nexuses.sort(Comparator.comparingLong(BlockPos::asLong));
        return List.copyOf(nexuses);
    }

    private static Sync sync(ServerLevel level)
    {
        return new Sync(skies(level), arteries(level), Swarm.hosts(level));
    }

    /**
     * Sends the overworld's players what changed, if anything did. Cheap enough to run every breach window.
     */
    static void tick(ServerLevel level)
    {
        var now = sync(level);
        if (now.equals(sent))
            return;
        sent = now;
        for (var player : level.players())
            ServerPlayNetworking.send(player, now);
    }

    /**
     * Sends what changed now rather than at the next window.
     */
    public static void syncNow(ServerLevel level)
    {
        // The breaches and their skies are the overworld's, so are the players to tell, whichever level asked
        tick(level.getServer().overworld());
    }

    private static void send(ServerPlayer player)
    {
        var level = player.level();
        ServerPlayNetworking.send(player, level.dimension() == Level.OVERWORLD ? sync(level) : Sync.NONE);
    }
}
