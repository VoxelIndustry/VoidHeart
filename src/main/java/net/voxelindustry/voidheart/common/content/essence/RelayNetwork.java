package net.voxelindustry.voidheart.common.content.essence;

import net.minecraft.server.level.ServerLevel;
import net.voxelindustry.voidheart.common.energy.reactor.ReactorScars;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.altar.ring.RingBalance;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.IntUnaryOperator;
import java.util.function.Predicate;

/**
 * Routes essence across the relays linked together, a route's worth from each source every route. The sources move in turn, fullest first, a
 * store's stock counting as much as a collector's. Each shares its route among every machine it reaches with room; a collector then sends what it
 * has left down the shortest path of relays to a store with room. So a full store feeds machines before a collector that has less, and a nearly full
 * collector is drained before it stops collecting.
 * <p>
 * A relay carries a single aspect at a time, claimed by the first essence that flows through it each route, so a fuller source of another aspect
 * takes the shared relays it uses and the others wait for a free path. Nothing claims a relay without moving essence through it.
 * <p>
 * Collectors a Shatter Forge needs more essence from than they hold route nothing themselves: the forge draws the shortfall from the storages and
 * other collectors behind them as its item shatters, and meanwhile their relays show it flowing back toward the collector. That is drawn after
 * routing, over relays left free or already carrying the same aspect, so it never holds a relay a moving aspect needs; on a relay of the same
 * aspect it shows beside the essence really moving there, since the forge's draw takes that way too.
 * <p>
 * The stores a receiver or collector draws on also count those that see it straight, which {@link DirectFeed} feeds from with no relay.
 */
public final class RelayNetwork
{
    public static final int ROUTE_INTERVAL_TICKS = 10;
    public static final int TRANSFER_AMOUNT      = 250;

    /**
     * Fill bonus of collectors already flowing, so two collectors of different aspects near the same fill do not
     * take turns every route.
     */
    private static final float FLOWING_BONUS = 0.1F;

    private RelayNetwork()
    {
    }

    /**
     * @param receiver null where the path ends on a collector rather than a receiver
     */
    private record Path(List<RavenousRelayTile> relays, BlockPos receiverPos, @Nullable IEssenceReceiver receiver)
    {
    }

    /**
     * Essence of one aspect a collector or a store can send this route.
     *
     * @param linked whether a relay links the source
     */
    private record Source(BlockPos pos, EssenceType aspect, float priority, @Nullable RavenousCollectorTile collector, @Nullable IEssenceReceiver store,
                          @Nullable IEssenceReceiver yielder, Predicate<RavenousRelayTile> linked)
    {
    }

    private static class Flow
    {
        EssenceType aspect = EssenceRegistry.EMPTY;
        final List<BlockPos> sources = new ArrayList<>();
        final List<BlockPos> targets = new ArrayList<>();
    }

    /**
     * Only the relay with the lowest position routes, once for its whole network.
     */
    static void route(RavenousRelayTile caller)
    {
        var level = caller.getLevel();
        // A relay standing in a failed reactor's dead zone carries nothing, and the others route around it
        if (level instanceof ServerLevel server && ReactorScars.inDeadZone(server, caller.getBlockPos()))
            return;
        var relays = gather(level, caller);
        var leader = relays.keySet().stream().min(Comparator.naturalOrder()).orElseThrow();
        if (!leader.equals(caller.getBlockPos()))
            return;

        var flowing = new HashSet<BlockPos>();
        var collectors = new LinkedHashMap<BlockPos, RavenousCollectorTile>();
        var fed = new LinkedHashMap<BlockPos, RavenousCollectorTile>();
        for (var relay : relays.values())
        {
            flowing.addAll(relay.flowSources());
            for (var pos : relay.linkedCollectors())
            {
                if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof RavenousCollectorTile collector) || collector.storage().isUnattuned())
                    continue;
                if (collector.isFed())
                    fed.put(pos, collector);
                else if (collector.storage().amount() > 0)
                    collectors.put(pos, collector);
            }
        }

        var flows = new HashMap<BlockPos, Flow>();
        relays.keySet().forEach(pos -> flows.put(pos, new Flow()));
        BiPredicate<BlockPos, EssenceType> flowCarries = (pos, aspect) -> canCarry(flows.get(pos), aspect);

        // Fullest first, a store's stock as much as a collector's, and a relay is claimed only by essence that flows through it
        for (var source : sources(level, relays, collectors.values(), flowing))
        {
            var aspect = source.aspect();
            if (source.store() instanceof IEssenceReceiver store)
            {
                var budget = Math.min(TRANSFER_AMOUNT, store.amountOf(aspect));
                var sent = feedMachines(level, relays, flows, flowCarries, source, budget, store.amountOf(aspect), amount -> store.extract(aspect, amount));
                if (store.empties())
                    emptyInto(level, relays, flows, flowCarries, source, store, budget - sent);
                continue;
            }
            if (source.yielder() instanceof IEssenceReceiver yielder)
            {
                sendYield(level, relays, flows, flowCarries, source, yielder);
                continue;
            }
            if (!(source.collector() instanceof RavenousCollectorTile collector))
                continue;

            // A collector feeds machines, and fills a store with whatever of its route it has left
            var collectorPos = source.pos();
            var budget = Math.min(TRANSFER_AMOUNT, collector.storage().amount());
            var sent = feedMachines(level, relays, flows, flowCarries, source, budget, collector.storage().amount(),
                    amount -> collector.storage().drain(aspect, amount));

            var left = budget - sent;
            var path = left > 0 ? findPath(level, relays, flowCarries, source.linked(), aspect, receiver -> receiver.isStore() && receiver.spaceFor(aspect) > 0) : null;
            if (path != null)
            {
                var amount = path.receiver().receive(aspect, Math.min(left, path.receiver().spaceFor(aspect)));
                if (amount > 0)
                {
                    collector.storage().drain(aspect, amount);
                    sent += amount;
                    showFlow(flows, path, collectorPos, aspect);
                }
            }

            if (sent > 0)
            {
                collector.setChanged();
                collector.sync();
            }
        }

        // Only shown, the forge draws the essence itself as its item shatters, so it comes last and never holds a relay another aspect needs;
        // it may share a relay already carrying its own aspect, as the forge's draw does, and comes from a store, or another collector when none has it
        for (var collector : fed.values())
        {
            var aspect = collector.storage().type();
            var collectorPos = collector.getBlockPos();
            var path = findPath(level, relays, flowCarries, relay -> relay.linkedCollectors().contains(collectorPos), aspect,
                    receiver -> receiver.isStore() && receiver.amountOf(aspect) > 0);
            if (path == null)
                path = findCollectorPath(level, relays, flowCarries, collector.getBlockPos(), aspect);
            if (path == null)
                continue;

            for (var i = 0; i < path.relays().size(); i++)
            {
                var flow = flows.get(path.relays().get(i).getBlockPos());
                flow.aspect = aspect;
                addOnce(flow.targets, i == 0 ? collector.getBlockPos() : path.relays().get(i - 1).getBlockPos());
                if (i == path.relays().size() - 1)
                    addOnce(flow.sources, path.receiverPos());
            }
        }

        relays.forEach((pos, relay) ->
        {
            var flow = flows.get(pos);
            relay.updateFlow(flow.aspect, flow.sources, flow.targets);
        });
    }

    /**
     * Sends a route's worth of what a machine made on, as a collector sends what it gathered: to the machines it reaches first, then into a store,
     * never back into itself.
     */
    private static void sendYield(Level level, Map<BlockPos, RavenousRelayTile> relays, Map<BlockPos, Flow> flows, BiPredicate<BlockPos, EssenceType> carries,
                                  Source source, IEssenceReceiver yielder)
    {
        var aspect = source.aspect();
        var budget = Math.min(TRANSFER_AMOUNT, yielder.yields(aspect));
        var sent = feedMachines(level, relays, flows, carries, source, budget, yielder.yields(aspect), amount -> yielder.drainYield(aspect, amount));
        var left = budget - sent;
        if (left <= 0)
            return;
        var path = findPath(level, relays, carries, source.linked(), aspect,
                receiver -> receiver != yielder && receiver.isStore() && receiver.spaceFor(aspect) > 0);
        if (path == null)
            return;
        var taken = yielder.drainYield(aspect, Math.min(left, path.receiver().spaceFor(aspect)));
        if (taken <= 0)
            return;
        var put = path.receiver().receive(aspect, taken);
        if (put < taken)
            yielder.restore(aspect, taken - put);
        if (put > 0)
            showFlow(flows, path, source.pos(), aspect);
    }

    /**
     * Sends what an emptying store has left of its route's worth into the nearest other store with room, never one opening onto its own pool or
     * emptying too, and puts back whatever that store would not take.
     */
    private static void emptyInto(Level level, Map<BlockPos, RavenousRelayTile> relays, Map<BlockPos, Flow> flows, BiPredicate<BlockPos, EssenceType> carries,
                                  Source source, IEssenceReceiver store, int left)
    {
        if (left <= 0)
            return;
        var aspect = source.aspect();
        var path = findPath(level, relays, carries, source.linked(), aspect,
                receiver -> receiver.isStore() && !receiver.empties() && receiver.essencePool() != store.essencePool() && receiver.spaceFor(aspect) > 0);
        if (path == null)
            return;
        var taken = store.extract(aspect, Math.min(left, path.receiver().spaceFor(aspect)));
        if (taken <= 0)
            return;
        var put = path.receiver().receive(aspect, taken);
        if (put < taken)
            store.restore(aspect, taken - put);
        if (put > 0)
            showFlow(flows, path, source.pos(), aspect);
    }

    /**
     * Shares up to a route's worth of one aspect from a source among every machine it reaches with room for it, through relays free or already
     * carrying that aspect, and shows it flowing to each.
     *
     * @param stock all the source holds, which a machine drawing harder than others takes from past the budget
     * @param take  draws an amount out of the source
     * @return amount sent, past the budget where such a machine drew on it
     */
    private static int feedMachines(Level level, Map<BlockPos, RavenousRelayTile> relays, Map<BlockPos, Flow> flows,
                                    BiPredicate<BlockPos, EssenceType> carries, Source source, int budget, int stock, IntUnaryOperator take)
    {
        if (budget <= 0)
            return 0;
        var aspect = source.aspect();
        var sourcePos = source.pos();
        var paths = machinePaths(level, relays, carries, sourcePos, source.linked(), aspect);
        if (paths.isEmpty())
            return 0;

        var spaces = new int[paths.size()];
        for (var i = 0; i < spaces.length; i++)
            spaces[i] = paths.get(i).receiver().spaceFor(aspect);
        var shares = RelayShares.split(budget, spaces);

        var sent = 0;
        var spare = stock - budget;
        for (var i = 0; i < shares.length; i++)
        {
            if (shares[i] <= 0)
                continue;
            var path = paths.get(i);
            var extra = RingBalance.extraPull(shares[i], path.receiver().pull(), spaces[i], spare);
            var received = path.receiver().receive(aspect, shares[i] + extra);
            if (received <= 0)
                continue;
            spare -= Math.max(0, received - shares[i]);
            take.applyAsInt(received);
            sent += received;
            showFlow(flows, path, sourcePos, aspect);
        }
        return sent;
    }

    /**
     * Paths to every machine a source reaches with room for the aspect, nearest first, each machine once.
     */
    private static List<Path> machinePaths(Level level, Map<BlockPos, RavenousRelayTile> relays, BiPredicate<BlockPos, EssenceType> carries,
                                           BlockPos sourcePos, Predicate<RavenousRelayTile> linkedToSource, EssenceType aspect)
    {
        var paths = new ArrayList<Path>();
        var found = new HashSet<BlockPos>();
        var parents = new HashMap<BlockPos, BlockPos>();
        var queue = new ArrayDeque<RavenousRelayTile>();
        relays.entrySet().stream()
                .filter(entry -> linkedToSource.test(entry.getValue()) && carries.test(entry.getKey(), aspect))
                .sorted(Map.Entry.comparingByKey())
                .forEach(entry ->
                {
                    parents.put(entry.getKey(), entry.getKey());
                    queue.add(entry.getValue());
                });

        while (!queue.isEmpty())
        {
            var relay = queue.poll();
            for (var receiverPos : relay.linkedReceivers())
            {
                if (receiverPos.equals(sourcePos) || found.contains(receiverPos) || !level.isLoaded(receiverPos)
                        || !(EssenceReceivers.at(level, receiverPos) instanceof IEssenceReceiver receiver) || receiver.isStore() || !receiver.linkable()
                        || receiver.spaceFor(aspect) <= 0)
                    continue;
                found.add(receiverPos);
                paths.add(new Path(unwind(relays, parents, relay.getBlockPos()), receiverPos, receiver));
            }

            for (var next : relay.linkedRelays())
            {
                if (parents.containsKey(next) || !relays.containsKey(next) || !carries.test(next, aspect))
                    continue;
                parents.put(next, relay.getBlockPos());
                queue.add(relays.get(next));
            }
        }
        return paths;
    }

    /**
     * Every collector with essence to send and every store's stock of each aspect, fullest first. A source already flowing keeps a bonus, so two of
     * different aspects near the same fill don't take turns every route.
     */
    private static List<Source> sources(Level level, Map<BlockPos, RavenousRelayTile> relays, Iterable<RavenousCollectorTile> collectors,
                                        Set<BlockPos> flowing)
    {
        var sources = new ArrayList<Source>();
        for (var collector : collectors)
        {
            var pos = collector.getBlockPos();
            sources.add(new Source(pos, collector.storage().type(), priority(collector, flowing.contains(pos)), collector, null, null,
                    relay -> relay.linkedCollectors().contains(pos)));
        }
        // Two stores opening onto one pool, such as two Aspect Folds of one pocket, are one source of each aspect: the first that can give it, an emptying
        // pocket storage apart, since it gives only what the reserve has no room for
        var pools = new java.util.HashSet<java.util.List<Object>>();
        for (var entry : stores(level, relays).entrySet())
        {
            var pos = entry.getKey();
            var store = entry.getValue();
            for (var aspect : (Iterable<EssenceType>) EssenceRegistry.ESSENCE_REGISTRY.stream()::iterator)
            {
                var amount = store.amountOf(aspect);
                if (aspect == EssenceRegistry.EMPTY || amount <= 0 || !pools.add(java.util.List.of(store.essencePool(), aspect, store.empties())))
                    continue;
                var fill = amount / (float) (amount + Math.max(0, store.storingSpaceFor(aspect)));
                sources.add(new Source(pos, aspect, fill + (flowing.contains(pos) ? FLOWING_BONUS : 0), null, store, null,
                        relay -> relay.linkedReceivers().contains(pos)));
            }
        }
        // A machine giving out what it made, such as a Distilling Pit's tap, sends it on as a collector does
        for (var entry : yielders(level, relays).entrySet())
        {
            var pos = entry.getKey();
            var yielder = entry.getValue();
            for (var aspect : (Iterable<EssenceType>) EssenceRegistry.ESSENCE_REGISTRY.stream()::iterator)
            {
                if (aspect == EssenceRegistry.EMPTY || yielder.yields(aspect) <= 0)
                    continue;
                sources.add(new Source(pos, aspect, yielder.yieldFill(aspect) + (flowing.contains(pos) ? FLOWING_BONUS : 0), null, null, yielder,
                        relay -> relay.linkedReceivers().contains(pos)));
            }
        }
        sources.sort(Comparator.comparingDouble(Source::priority).reversed());
        return sources;
    }

    /**
     * Machines linked to any relay of the network that give out what they made, in a stable order.
     */
    private static Map<BlockPos, IEssenceReceiver> yielders(Level level, Map<BlockPos, RavenousRelayTile> relays)
    {
        var yielders = new TreeMap<BlockPos, IEssenceReceiver>();
        for (var relay : relays.values())
        {
            for (var pos : relay.linkedReceivers())
            {
                if (!yielders.containsKey(pos) && level.isLoaded(pos) && level.getBlockEntity(pos) instanceof IEssenceReceiver receiver
                        && !receiver.isStore() && receiver.linkable())
                    yielders.put(pos, receiver);
            }
        }
        return yielders;
    }

    /**
     * Stores linked to any relay of the network, in a stable order.
     */
    private static Map<BlockPos, IEssenceReceiver> stores(Level level, Map<BlockPos, RavenousRelayTile> relays)
    {
        var stores = new TreeMap<BlockPos, IEssenceReceiver>();
        for (var relay : relays.values())
        {
            for (var pos : relay.linkedReceivers())
            {
                if (!stores.containsKey(pos) && level.isLoaded(pos) && level.getBlockEntity(pos) instanceof IEssenceReceiver receiver && receiver.isStore())
                    stores.put(pos, receiver);
            }
        }
        return stores;
    }

    /**
     * Shows essence flowing from a source down a path of relays into its receiver.
     */
    private static void showFlow(Map<BlockPos, Flow> flows, Path path, BlockPos sourcePos, EssenceType aspect)
    {
        for (var i = 0; i < path.relays().size(); i++)
        {
            var flow = flows.get(path.relays().get(i).getBlockPos());
            flow.aspect = aspect;
            addOnce(flow.targets, i + 1 < path.relays().size() ? path.relays().get(i + 1).getBlockPos() : path.receiverPos());
            if (i == 0)
                addOnce(flow.sources, sourcePos);
        }
    }

    private static float priority(RavenousCollectorTile collector, boolean flowing)
    {
        var storage = collector.storage();
        return storage.amount() / (float) storage.maximumAmount() + (flowing ? FLOWING_BONUS : 0);
    }

    /**
     * Relays reachable from the caller, keyed by position.
     */
    private static Map<BlockPos, RavenousRelayTile> gather(Level level, RavenousRelayTile caller)
    {
        var relays = new HashMap<BlockPos, RavenousRelayTile>();
        var queue = new ArrayDeque<RavenousRelayTile>();
        relays.put(caller.getBlockPos(), caller);
        queue.add(caller);

        while (!queue.isEmpty())
        {
            for (var pos : queue.poll().linkedRelays())
            {
                if (relays.containsKey(pos) || !level.isLoaded(pos))
                    continue;
                if (level instanceof ServerLevel server && ReactorScars.inDeadZone(server, pos))
                    continue;
                if (level.getBlockEntity(pos) instanceof RavenousRelayTile relay && !relay.isRemoved())
                {
                    relays.put(pos, relay);
                    queue.add(relay);
                }
            }
        }
        return relays;
    }

    /**
     * Shortest path of relays able to carry the aspect, from one linked to the source to one linked to a matching
     * storage.
     */
    @Nullable
    private static Path findPath(Level level, Map<BlockPos, RavenousRelayTile> relays, BiPredicate<BlockPos, EssenceType> carries,
                                 Predicate<RavenousRelayTile> linkedToSource, EssenceType aspect, Predicate<IEssenceReceiver> matches)
    {
        var parents = new HashMap<BlockPos, BlockPos>();
        var queue = new ArrayDeque<RavenousRelayTile>();
        relays.forEach((pos, relay) ->
        {
            if (linkedToSource.test(relay) && carries.test(pos, aspect))
            {
                parents.put(pos, pos);
                queue.add(relay);
            }
        });

        while (!queue.isEmpty())
        {
            var relay = queue.poll();
            for (var receiverPos : relay.linkedReceivers())
            {
                // A link is only as fresh as the relay's last scan, so a part set there since that refuses links is passed over
                if (level.isLoaded(receiverPos) && level.getBlockEntity(receiverPos) instanceof IEssenceReceiver receiver
                        && receiver.linkable() && matches.test(receiver))
                    return new Path(unwind(relays, parents, relay.getBlockPos()), receiverPos, receiver);
            }

            for (var next : relay.linkedRelays())
            {
                if (parents.containsKey(next) || !relays.containsKey(next) || !carries.test(next, aspect))
                    continue;
                parents.put(next, relay.getBlockPos());
                queue.add(relays.get(next));
            }
        }
        return null;
    }

    /**
     * Shortest path of relays able to carry the aspect, from one linked to a collector a Shatter Forge waits on to one linked to another collector
     * holding the aspect, which the forge draws on when no store has it.
     */
    @Nullable
    private static Path findCollectorPath(Level level, Map<BlockPos, RavenousRelayTile> relays, BiPredicate<BlockPos, EssenceType> carries,
                                          BlockPos collectorPos, EssenceType aspect)
    {
        var parents = new HashMap<BlockPos, BlockPos>();
        var queue = new ArrayDeque<RavenousRelayTile>();
        relays.forEach((pos, relay) ->
        {
            if (relay.linkedCollectors().contains(collectorPos) && carries.test(pos, aspect))
            {
                parents.put(pos, pos);
                queue.add(relay);
            }
        });

        while (!queue.isEmpty())
        {
            var relay = queue.poll();
            for (var pos : relay.linkedCollectors())
            {
                if (!pos.equals(collectorPos) && level.isLoaded(pos) && level.getBlockEntity(pos) instanceof RavenousCollectorTile other
                        && other.storage().type() == aspect && other.storage().amount() > 0 && !other.isFed())
                    return new Path(unwind(relays, parents, relay.getBlockPos()), pos, null);
            }

            for (var next : relay.linkedRelays())
            {
                if (parents.containsKey(next) || !relays.containsKey(next) || !carries.test(next, aspect))
                    continue;
                parents.put(next, relay.getBlockPos());
                queue.add(relays.get(next));
            }
        }
        return null;
    }

    /**
     * Storages holding the aspect, reachable through the relays linked to a collector. Nearer storages come first.
     */
    public static Map<BlockPos, IEssenceReceiver> suppliers(Level level, BlockPos collectorPos, EssenceType aspect)
    {
        var suppliers = new LinkedHashMap<BlockPos, IEssenceReceiver>();
        DirectFeed.storesSeenBy(level, collectorPos).forEach((pos, store) ->
        {
            if (store.amountOf(aspect) > 0)
                suppliers.put(pos, store);
        });
        // Only storages: a machine on the network holds its essence for its own work
        reachable(level, collectorPos, relay -> relay.linkedCollectors().contains(collectorPos), receiver -> receiver.isStore() && receiver.amountOf(aspect) > 0)
                .forEach(suppliers::putIfAbsent);
        return suppliers;
    }

    /**
     * Other collectors holding the aspect, reachable through the relays linked to a collector, nearer first. One a Shatter Forge waits on is left
     * out, since that forge counts on what it holds.
     */
    public static Map<BlockPos, RavenousCollectorTile> collectorSuppliers(Level level, BlockPos collectorPos, EssenceType aspect)
    {
        var collectors = new LinkedHashMap<BlockPos, RavenousCollectorTile>();
        var visited = new HashSet<BlockPos>();
        var queue = new ArrayDeque<RavenousRelayTile>();
        forEachTileInRange(level, collectorPos, RavenousRelayTile.RANGE, tile ->
        {
            if (tile instanceof RavenousRelayTile relay && relay.linkedCollectors().contains(collectorPos) && visited.add(relay.getBlockPos()))
                queue.add(relay);
        });
        while (!queue.isEmpty())
        {
            var relay = queue.poll();
            for (var pos : relay.linkedCollectors())
            {
                if (!pos.equals(collectorPos) && !collectors.containsKey(pos) && level.isLoaded(pos)
                        && level.getBlockEntity(pos) instanceof RavenousCollectorTile collector && collector.storage().type() == aspect
                        && collector.storage().amount() > 0 && !collector.isFed())
                    collectors.put(pos, collector);
            }
            for (var pos : relay.linkedRelays())
            {
                if (visited.add(pos) && level.isLoaded(pos) && level.getBlockEntity(pos) instanceof RavenousRelayTile next)
                    queue.add(next);
            }
        }
        return collectors;
    }

    /**
     * Storages holding the aspect, reachable through the relays linked to a receiver, the receiver itself left out. Nearer storages come first.
     */
    public static Map<BlockPos, IEssenceReceiver> suppliersOfReceiver(Level level, BlockPos receiverPos, EssenceType aspect)
    {
        var suppliers = seeing(level, receiverPos, receiver -> receiver.amountOf(aspect) > 0);
        reachable(level, receiverPos, relay -> relay.linkedReceivers().contains(receiverPos), receiver -> receiver.amountOf(aspect) > 0)
                .forEach(suppliers::putIfAbsent);
        suppliers.remove(receiverPos);
        return suppliers;
    }

    /**
     * Stores with room for the aspect, reachable through the relays linked to a receiver, for essence it gives back. Nearer stores come first.
     */
    public static Map<BlockPos, IEssenceReceiver> storesWithRoomOfReceiver(Level level, BlockPos receiverPos, EssenceType aspect)
    {
        var stores = seeing(level, receiverPos, receiver -> receiver.spaceFor(aspect) > 0);
        reachable(level, receiverPos, relay -> relay.linkedReceivers().contains(receiverPos),
                receiver -> receiver.isStore() && receiver.spaceFor(aspect) > 0).forEach(stores::putIfAbsent);
        stores.remove(receiverPos);
        return stores;
    }

    /**
     * Collectors of the aspect a receiver draws on, through the relays linked to it or seeing it straight, each once. A collector a Shatter Forge waits
     * on is left out, since it routes nothing.
     */
    public static Map<BlockPos, RavenousCollectorTile> collectorsOfReceiver(Level level, BlockPos receiverPos, EssenceType aspect)
    {
        var collectors = new LinkedHashMap<BlockPos, RavenousCollectorTile>();
        for (var collector : DirectFeed.collectorsSeeing(level, receiverPos, aspect))
            collectors.put(collector.getBlockPos(), collector);

        var visited = new HashSet<BlockPos>();
        var queue = new ArrayDeque<RavenousRelayTile>();
        forEachTileInRange(level, receiverPos, RavenousRelayTile.RANGE, tile ->
        {
            if (tile instanceof RavenousRelayTile relay && relay.linkedReceivers().contains(receiverPos) && visited.add(relay.getBlockPos()))
                queue.add(relay);
        });
        while (!queue.isEmpty())
        {
            var relay = queue.poll();
            for (var pos : relay.linkedCollectors())
            {
                if (!collectors.containsKey(pos) && level.isLoaded(pos) && level.getBlockEntity(pos) instanceof RavenousCollectorTile collector
                        && collector.storage().type() == aspect && !collector.isFed())
                    collectors.put(pos, collector);
            }
            for (var pos : relay.linkedRelays())
            {
                if (visited.add(pos) && level.isLoaded(pos) && level.getBlockEntity(pos) instanceof RavenousRelayTile next)
                    queue.add(next);
            }
        }
        return collectors;
    }

    /**
     * Stores that see a receiver straight, with no relay between, nearest first.
     */
    private static Map<BlockPos, IEssenceReceiver> seeing(Level level, BlockPos receiverPos, Predicate<IEssenceReceiver> wanted)
    {
        var center = Vec3.atCenterOf(receiverPos);
        var stores = new LinkedHashMap<BlockPos, IEssenceReceiver>();
        DirectFeed.storesSeeing(level, receiverPos).entrySet().stream()
                .filter(entry -> wanted.test(entry.getValue()))
                .sorted(Comparator.comparingDouble(entry -> Vec3.atCenterOf(entry.getKey()).distanceToSqr(center)))
                .forEach(entry -> stores.put(entry.getKey(), entry.getValue()));
        return stores;
    }

    private static Map<BlockPos, IEssenceReceiver> reachable(Level level, BlockPos origin, Predicate<RavenousRelayTile> linkedToOrigin, Predicate<IEssenceReceiver> wanted)
    {
        var suppliers = new LinkedHashMap<BlockPos, IEssenceReceiver>();
        var visited = new HashSet<BlockPos>();
        var queue = new ArrayDeque<RavenousRelayTile>();
        forEachTileInRange(level, origin, RavenousRelayTile.RANGE, tile ->
        {
            if (tile instanceof RavenousRelayTile relay && linkedToOrigin.test(relay) && visited.add(relay.getBlockPos()))
                queue.add(relay);
        });

        while (!queue.isEmpty())
        {
            var relay = queue.poll();
            for (var pos : relay.linkedReceivers())
            {
                if (!suppliers.containsKey(pos) && level.isLoaded(pos) && level.getBlockEntity(pos) instanceof IEssenceReceiver receiver
                        && wanted.test(receiver))
                    suppliers.put(pos, receiver);
            }
            for (var pos : relay.linkedRelays())
            {
                if (visited.add(pos) && level.isLoaded(pos) && level.getBlockEntity(pos) instanceof RavenousRelayTile next)
                    queue.add(next);
            }
        }
        return suppliers;
    }

    /**
     * Visits the block entities of loaded chunks within range of a block center.
     */
    /**
     * @return how much of an aspect some suppliers hold together, each pool counted once however many of them open onto it
     */
    public static int heldBy(java.util.Collection<IEssenceReceiver> suppliers, EssenceType aspect)
    {
        // An emptying pocket storage gives only part of the reserve an Aspect Fold opens onto, so each pool counts what the most of them hold
        var pools = new java.util.HashMap<Object, Long>();
        for (var supplier : suppliers)
            pools.merge(supplier.essencePool(), (long) supplier.amountOf(aspect), Math::max);
        long held = 0;
        for (var amount : pools.values())
            held += amount;
        return (int) Math.min(Integer.MAX_VALUE, held);
    }

    public static void forEachTileInRange(Level level, BlockPos origin, int range, Consumer<BlockEntity> action)
    {
        var center = Vec3.atCenterOf(origin);
        for (var chunkX = (origin.getX() - range) >> 4; chunkX <= (origin.getX() + range) >> 4; chunkX++)
        {
            for (var chunkZ = (origin.getZ() - range) >> 4; chunkZ <= (origin.getZ() + range) >> 4; chunkZ++)
            {
                var chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
                if (chunk == null)
                    continue;

                for (var tile : chunk.getBlockEntities().values())
                {
                    if (!tile.isRemoved() && Vec3.atCenterOf(tile.getBlockPos()).distanceTo(center) <= range)
                        action.accept(tile);
                }
            }
        }
    }

    private static boolean canCarry(Flow flow, EssenceType aspect)
    {
        return flow.aspect == EssenceRegistry.EMPTY || flow.aspect == aspect;
    }

    private static List<RavenousRelayTile> unwind(Map<BlockPos, RavenousRelayTile> relays, Map<BlockPos, BlockPos> parents, BlockPos last)
    {
        var path = new ArrayList<RavenousRelayTile>();
        var current = last;
        while (true)
        {
            path.addFirst(relays.get(current));
            var parent = parents.get(current);
            if (parent.equals(current))
                return path;
            current = parent;
        }
    }

    private static void addOnce(List<BlockPos> list, BlockPos pos)
    {
        if (!list.contains(pos))
            list.add(pos);
    }
}
