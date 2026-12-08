package net.voxelindustry.voidheart.common.content.essence;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerBlockEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.IntUnaryOperator;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Collectors and stores feed the machines they see within a relay's range straight, with no relay between: an altar, a furnace or a cradle set
 * beside a store drinks from it. Sight follows the relays' rule, so a solid block between them breaks it. Relays still carry essence farther, and a
 * machine reached both ways is fed both ways.
 * <p>
 * Each route the sources give in turn, fullest first, a route's worth each, shared among the machines they see with room; two stores opening onto
 * one pool give once. Clients are told which links carry essence so they draw a beam along each.
 */
public final class DirectFeed
{
    /** How often a source looks again for what it sees, as a relay does. */
    private static final int    SIGHT_INTERVAL_TICKS = 40;
    /** How far from a player the links they are told of may lie. */
    private static final double SYNC_DISTANCE        = 96;

    private static final Map<Level, Map<BlockPos, Sight>>   SOURCES = new HashMap<>();
    private static final Map<Level, List<Flow>>             FLOWS   = new HashMap<>();
    private static final Map<UUID, Sent>                    SENT    = new HashMap<>();

    private DirectFeed()
    {
    }

    /**
     * Essence of one aspect running from a source straight into a machine.
     */
    public record Flow(BlockPos source, BlockPos target, Identifier aspect)
    {
        static final StreamCodec<RegistryFriendlyByteBuf, Flow> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Flow::source,
                BlockPos.STREAM_CODEC, Flow::target,
                Identifier.STREAM_CODEC, Flow::aspect,
                Flow::new);
    }

    /**
     * Every link near the player that carries essence now, replacing those sent before.
     */
    public record FlowsPayload(List<Flow> flows) implements CustomPacketPayload
    {
        public static final Type<FlowsPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "direct_feed"));

        public static final StreamCodec<RegistryFriendlyByteBuf, FlowsPayload> CODEC = StreamCodec.composite(
                Flow.CODEC.apply(ByteBufCodecs.list()), FlowsPayload::flows,
                FlowsPayload::new);

        @Override
        public Type<FlowsPayload> type()
        {
            return TYPE;
        }
    }

    private record Sent(Level level, List<Flow> flows)
    {
    }

    private static final class Sight
    {
        List<BlockPos> receivers = List.of();
        long           scannedAt = Long.MIN_VALUE;
    }

    private record Source(BlockPos pos, EssenceType aspect, float priority, int available, IntUnaryOperator take, Runnable changed)
    {
    }

    public static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(FlowsPayload.TYPE, FlowsPayload.CODEC);

        ServerBlockEntityEvents.BLOCK_ENTITY_LOAD.register((tile, level) ->
        {
            if (isSource(tile))
                SOURCES.computeIfAbsent(level, key -> new HashMap<>()).put(tile.getBlockPos().immutable(), new Sight());
        });
        ServerBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register((tile, level) ->
        {
            // A source standing there now has taken the place of the one going, and keeps its entry
            // Only a chunk already loaded is looked in: asking the level could load again the chunk being unloaded, and hangs the save
            var sources = SOURCES.get(level);
            var pos = tile.getBlockPos();
            var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
            var now = chunk == null ? null : chunk.getBlockEntity(pos);
            if (sources != null && (now == null || now == tile || now.isRemoved() || !isSource(now)))
                sources.remove(pos);
        });
        ServerTickEvents.END_LEVEL_TICK.register(level ->
        {
            if (level.getGameTime() % RelayNetwork.ROUTE_INTERVAL_TICKS == 0)
            {
                route(level);
                sync(level);
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> SENT.remove(handler.getPlayer().getUUID()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server ->
        {
            SOURCES.clear();
            FLOWS.clear();
            SENT.clear();
        });
    }

    private static boolean isSource(BlockEntity tile)
    {
        return tile instanceof RavenousCollectorTile || tile instanceof IEssenceReceiver;
    }

    static void route(ServerLevel level)
    {
        var sights = SOURCES.get(level);
        var flows = new ArrayList<Flow>();
        FLOWS.put(level, flows);
        if (sights == null || sights.isEmpty())
            return;

        var sources = sources(level, sights);
        sources.sort(Comparator.comparingDouble(Source::priority).reversed());

        for (var source : sources)
        {
            var aspect = source.aspect();
            var machines = machinesSeen(level, sights.get(source.pos()), source.pos(), aspect);
            if (machines.isEmpty())
                continue;

            var targets = new ArrayList<>(machines.keySet());
            var spaces = new int[targets.size()];
            for (var i = 0; i < spaces.length; i++)
                spaces[i] = machines.get(targets.get(i)).spaceFor(aspect);
            var shares = RelayShares.split(Math.min(RelayNetwork.TRANSFER_AMOUNT, source.available()), spaces);

            var sent = 0;
            for (var i = 0; i < shares.length; i++)
            {
                if (shares[i] <= 0)
                    continue;
                // Taken out first, so a store that charges for what it gives, or holds less than it said, only passes on what it gave
                var taken = source.take().applyAsInt(shares[i]);
                if (taken <= 0)
                    break;
                var received = machines.get(targets.get(i)).receive(aspect, taken);
                if (received < taken)
                    giveBack(level, source, aspect, taken - received);
                if (received <= 0)
                    continue;
                sent += received;
                flows.add(new Flow(source.pos(), targets.get(i), aspect.identifier()));
            }
            if (sent > 0)
                source.changed().run();
        }
    }

    /**
     * What a machine took less of than was drawn for it goes back into its source.
     */
    private static void giveBack(ServerLevel level, Source source, EssenceType aspect, int amount)
    {
        if (level.getBlockEntity(source.pos()) instanceof IEssenceReceiver store)
            store.receive(aspect, amount);
        else if (level.getBlockEntity(source.pos()) instanceof RavenousCollectorTile collector)
            collector.storage().fill(aspect, amount);
    }

    /**
     * Every collector with essence to give and every store's stock of each aspect, one per pool.
     */
    private static List<Source> sources(ServerLevel level, Map<BlockPos, Sight> sights)
    {
        var sources = new ArrayList<Source>();
        var pools = new HashSet<List<Object>>();
        var iterator = sights.keySet().iterator();
        while (iterator.hasNext())
        {
            var pos = iterator.next();
            if (!level.isLoaded(pos))
                continue;
            var tile = level.getBlockEntity(pos);
            if (tile == null || tile.isRemoved() || !isSource(tile))
            {
                iterator.remove();
                continue;
            }

            if (tile instanceof RavenousCollectorTile collector)
            {
                var storage = collector.storage();
                // A collector a Shatter Forge waits on keeps its essence for the forge
                if (storage.isUnattuned() || storage.amount() <= 0 || collector.isFed())
                    continue;
                var aspect = storage.type();
                sources.add(new Source(pos, aspect, storage.amount() / (float) storage.maximumAmount(), storage.amount(),
                        amount -> storage.drain(aspect, amount), () ->
                        {
                            collector.setChanged();
                            collector.sync();
                        }));
                continue;
            }

            // A store off the relays, such as a pocket vessel pouring into the reserve, gives nothing straight either
            if (!(tile instanceof IEssenceReceiver store) || !store.isStore() || !store.linkable())
                continue;
            for (var aspect : (Iterable<EssenceType>) EssenceRegistry.ESSENCE_REGISTRY.stream()::iterator)
            {
                var amount = store.amountOf(aspect);
                if (aspect == EssenceRegistry.EMPTY || amount <= 0 || !pools.add(List.of(store.essencePool(), aspect)))
                    continue;
                var fill = amount / (float) (amount + Math.max(0, store.spaceFor(aspect)));
                sources.add(new Source(pos, aspect, fill, amount, amount1 -> store.extract(aspect, amount1), tile::setChanged));
            }
        }
        return sources;
    }

    /**
     * Machines a source sees with room for the aspect, nearest first.
     */
    private static Map<BlockPos, IEssenceReceiver> machinesSeen(ServerLevel level, Sight sight, BlockPos sourcePos, EssenceType aspect)
    {
        var machines = new LinkedHashMap<BlockPos, IEssenceReceiver>();
        for (var pos : seen(level, sight, sourcePos))
        {
            if (!level.isLoaded(pos) || !(EssenceReceivers.at(level, pos) instanceof IEssenceReceiver receiver) || receiver.isStore() || !receiver.linkable()
                    || !receiver.directlyFed() || receiver.spaceFor(aspect) <= 0)
                continue;
            machines.put(pos, receiver);
        }
        return machines;
    }

    private static List<BlockPos> seen(Level level, Sight sight, BlockPos sourcePos)
    {
        // Never looked yet, or looked long enough ago; subtracting from the never-looked mark would overflow
        if (sight.scannedAt == Long.MIN_VALUE || level.getGameTime() - sight.scannedAt >= SIGHT_INTERVAL_TICKS)
        {
            var center = Vec3.atCenterOf(sourcePos);
            sight.receivers = RavenousRelayTile.scanLinks(level, sourcePos).receivers().stream()
                    .sorted(Comparator.comparingDouble(pos -> Vec3.atCenterOf(pos).distanceToSqr(center)))
                    .toList();
            sight.scannedAt = level.getGameTime();
        }
        return sight.receivers;
    }

    /**
     * Stores that see a block straight, with no relay between, as they last looked.
     */
    public static Map<BlockPos, IEssenceReceiver> storesSeeing(Level level, BlockPos target)
    {
        var stores = new LinkedHashMap<BlockPos, IEssenceReceiver>();
        var sights = SOURCES.get(level);
        if (sights == null)
            return stores;
        // Only the tiles in range can see it, so the level's other sources are never visited
        RelayNetwork.forEachTileInRange(level, target, RavenousRelayTile.RANGE, tile ->
        {
            var pos = tile.getBlockPos();
            var sight = sights.get(pos);
            if (sight != null && !pos.equals(target) && tile instanceof IEssenceReceiver store && store.isStore() && store.linkable()
                    && seen(level, sight, pos).contains(target))
                stores.put(pos.immutable(), store);
        });
        return stores;
    }

    /**
     * Stores a source sees straight, as it last looked.
     */
    public static Map<BlockPos, IEssenceReceiver> storesSeenBy(Level level, BlockPos source)
    {
        var stores = new LinkedHashMap<BlockPos, IEssenceReceiver>();
        var sight = SOURCES.getOrDefault(level, Map.of()).get(source);
        if (sight == null)
            return stores;
        for (var pos : seen(level, sight, source))
        {
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof IEssenceReceiver store && store.isStore())
                stores.put(pos, store);
        }
        return stores;
    }

    /**
     * Collectors attuned to the aspect that see a block straight, as they last looked.
     */
    public static List<RavenousCollectorTile> collectorsSeeing(Level level, BlockPos target, EssenceType aspect)
    {
        var collectors = new ArrayList<RavenousCollectorTile>();
        var sights = SOURCES.get(level);
        if (sights == null)
            return collectors;
        RelayNetwork.forEachTileInRange(level, target, RavenousRelayTile.RANGE, tile ->
        {
            var sight = sights.get(tile.getBlockPos());
            // A collector a Shatter Forge waits on gives nothing straight, so it is not counted on
            if (sight != null && tile instanceof RavenousCollectorTile collector && collector.storage().type() == aspect && !collector.isFed()
                    && seen(level, sight, tile.getBlockPos()).contains(target))
                collectors.add(collector);
        });
        return collectors;
    }

    /**
     * Tells each player in the level the links near them that carry essence, when they changed since last told.
     */
    private static void sync(ServerLevel level)
    {
        var flows = FLOWS.getOrDefault(level, List.of());
        for (var player : level.players())
        {
            var near = new ArrayList<Flow>();
            for (var flow : flows)
            {
                if (Vec3.atCenterOf(flow.source()).distanceToSqr(player.position()) < SYNC_DISTANCE * SYNC_DISTANCE)
                    near.add(flow);
            }
            // Told again on coming back to a level, since the client forgets what it drew on leaving it
            var sent = new Sent(level, near);
            if (sent.equals(SENT.get(player.getUUID())))
                continue;
            SENT.put(player.getUUID(), sent);
            if (ServerPlayNetworking.canSend(player, FlowsPayload.TYPE))
                ServerPlayNetworking.send(player, new FlowsPayload(near));
        }
    }
}
