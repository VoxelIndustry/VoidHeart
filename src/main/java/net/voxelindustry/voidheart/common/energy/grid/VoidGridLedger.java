package net.voxelindustry.voidheart.common.energy.grid;

import net.minecraft.core.BlockPos;
import net.voxelindustry.voidheart.common.energy.IVoidHolder;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * One level's void grid between ticks: where energy waits, who asked for what, and what each pylon passed. Pure apart from block positions, so it is unit tested.
 * <ul>
 *     <li><b>Sources</b> offer, and what is accepted waits in transit at the source, up to what its pylons can pass in a tick. So a source runs only while
 *     something draws or a holder has room.</li>
 *     <li><b>Machines</b> draw. What a machine asked last tick is delivered ahead at the start of the next one, the longest-running machines first, so a
 *     steady draw keeps its power when a new machine starts. Anything beyond that is routed when it is asked.</li>
 *     <li><b>Holders</b> inside a field are filled from what is left in transit, and drained when transit isn't enough.</li>
 *     <li><b>Feeds</b>, a Reverse Field Fold's or a Deep field's reach into this grid, hand energy drawn elsewhere straight to the pylons they name. Each tops up at the start
 *     of a tick to what those pylons could pass, and serves machines as a holder's store does, never charging holders.</li>
 * </ul>
 * Energy only moves through pylons with cap left this tick, and is never lost on the way. What waits in transit or ahead at a machine is at most a tick's
 * worth, and isn't saved.
 */
public final class VoidGridLedger
{
    public interface Holders
    {
        @Nullable IVoidHolder at(BlockPos pos);
    }

    /**
     * Energy drawn from somewhere outside this grid and handed straight to some of its pylons.
     *
     * @param key    names the feed from tick to tick, so what it holds carries over
     * @param pylons the pylons it hands energy to, as indices into the layout given with it
     * @param source draws up to an amount from wherever the feed comes from, and returns what it got
     */
    public record Feed(Object key, int[] pylons, java.util.function.LongUnaryOperator source)
    {
    }

    /**
     * What a pylon passed on average over the last display window.
     *
     * @param arcs per arc touching the pylon, the pylon at its other end and the flow toward it, negative when it flows in
     * @param fed  every machine or holder the pylon handed energy to, with how much per tick
     */
    public record PylonDisplay(long throughput, Map<BlockPos, Long> arcs, Map<BlockPos, Long> fed)
    {
        public static final PylonDisplay IDLE = new PylonDisplay(0, Map.of(), Map.of());
    }

    // Larger than any real amount, small enough that sums never overflow
    private static final long LIMIT = 1L << 40;

    private static final class Consumer
    {
        long asked;
        long lastAsked;
        long since;
        long lastAskTick;
    }

    private GridLayout layout = GridLayout.EMPTY;
    private Map<BlockPos, int[]> holderPylons = Map.of();
    private Holders holders = pos -> null;

    private long   tick;
    private long[] capLeft = new long[0];

    private final Map<BlockPos, Long>     transit   = new HashMap<>();
    private final Map<BlockPos, Long>     ready     = new HashMap<>();
    // What of the transit at a position went back from a machine that stopped, which is no source's giving
    private final Map<BlockPos, Long>     returned  = new HashMap<>();
    private final Map<BlockPos, Consumer> consumers = new HashMap<>();
    private final Map<BlockPos, long[]>   holderUse = new HashMap<>();
    private final Map<Object, Long>       feedHeld  = new HashMap<>();
    private final Map<Object, Long>       feedTaken = new HashMap<>();
    private List<Feed>                    feeds     = List.of();
    private Map<BlockPos, java.util.Set<Object>> barred = Map.of();

    private long[]                    throughputSum = new long[0];
    private long[]                    arcSum        = new long[0];
    private List<Map<BlockPos, Long>> fedSum        = List.of();
    private final Map<BlockPos, Long> suppliedSum   = new HashMap<>();
    private int                       displayTicks;
    private int                       suppliedTicks;

    /**
     * @param holderPylons every holder inside a field, with the pylons covering it
     */
    public void setLayout(GridLayout layout, Map<BlockPos, int[]> holderPylons, Holders holders)
    {
        boolean same = layout.pylons().equals(this.layout.pylons()) && Arrays.deepEquals(layout.arcs(), this.layout.arcs());
        this.layout = layout;
        this.holderPylons = Map.copyOf(holderPylons);
        this.holders = holders;
        capLeft = layout.caps();
        // The periodic rebuild mostly finds the same layout, and keeps the display window running through it
        if (same)
            return;
        throughputSum = new long[layout.pylons().size()];
        arcSum = new long[layout.arcs().length];
        fedSum = new ArrayList<>();
        for (int i = 0; i < layout.pylons().size(); i++)
            fedSum.add(new HashMap<>());
        displayTicks = 0;
        suppliedSum.clear();
        suppliedTicks = 0;
    }

    public GridLayout layout()
    {
        return layout;
    }

    /**
     * The feeds reaching this grid, their pylons numbered by the current layout. What a feed no longer given held is lost, at most a tick's worth for
     * its pylons, as what waits in transit would be.
     */
    public void setFeeds(List<Feed> feeds)
    {
        setFeeds(feeds, Map.of());
    }

    /**
     * As {@link #setFeeds(List)}, with the feeds draws at some positions never take from. A portal's core is barred from the feed that came in through
     * it, so a feed going back out the same way, or a machine drawing through the portal from the other side, never takes what came from there, which
     * would only pass it back and forth. Those positions aren't delivered to ahead either, being served only as they draw.
     */
    public void setFeeds(List<Feed> feeds, Map<BlockPos, java.util.Set<Object>> barred)
    {
        this.barred = Map.copyOf(barred);
        this.feeds = List.copyOf(feeds);
        var keys = new java.util.HashSet<>();
        for (var feed : this.feeds)
            keys.add(feed.key());
        feedHeld.keySet().retainAll(keys);
        feedTaken.keySet().retainAll(keys);
    }

    /**
     * What a feed holds now, drawn and not yet handed on.
     */
    public long feedHeld(Object key)
    {
        return feedHeld.getOrDefault(key, 0L);
    }

    /**
     * What a feed handed on since the last call, then starts counting again.
     */
    public long takeFeedTaken(Object key)
    {
        var taken = feedTaken.remove(key);
        return taken == null ? 0 : taken;
    }

    /**
     * Tops each feed up to what its pylons could pass in a tick. Its source is drawn only for what it lacks, so a feed nothing takes from draws nothing.
     */
    private void fillFeeds()
    {
        for (var feed : feeds)
        {
            long room = 0;
            for (int pylon : feed.pylons())
                if (pylon >= 0 && pylon < layout.pylons().size())
                    room = Math.min(LIMIT, room + layout.pylons().get(pylon).cap());
            long held = feedHeld.getOrDefault(feed.key(), 0L);
            long want = room - held;
            if (want <= 0)
                continue;
            long got = Math.clamp(feed.source().applyAsLong(want), 0, want);
            if (got > 0)
                feedHeld.put(feed.key(), held + got);
        }
    }

    /**
     * Called before anything in the level ticks: caps refill, then last tick's asks are delivered ahead and holders are charged.
     */
    public void startTick(long tick)
    {
        this.tick = tick;
        capLeft = layout.caps();
        holderUse.clear();
        displayTicks++;
        suppliedTicks++;

        var iterator = consumers.entrySet().iterator();
        while (iterator.hasNext())
        {
            var entry = iterator.next();
            var consumer = entry.getValue();
            consumer.lastAsked = consumer.asked;
            consumer.asked = 0;
            if (tick - consumer.lastAskTick > VoidGridBalance.READY_EXPIRY_TICKS)
            {
                // Whatever waited for a machine that stopped goes back into the grid from where it stands
                long left = ready.getOrDefault(entry.getKey(), 0L);
                if (left > 0)
                {
                    transit.merge(entry.getKey(), left, Long::sum);
                    returned.merge(entry.getKey(), left, Long::sum);
                }
                ready.remove(entry.getKey());
                iterator.remove();
            }
        }
        fillFeeds();
        settle();
    }

    private void settle()
    {
        var waiting = new ArrayList<Map.Entry<BlockPos, Consumer>>();
        for (var entry : consumers.entrySet())
            if (entry.getValue().lastAsked > ready.getOrDefault(entry.getKey(), 0L) && !barred.containsKey(entry.getKey()))
                waiting.add(entry);
        waiting.sort(Comparator.<Map.Entry<BlockPos, Consumer>>comparingLong(entry -> entry.getValue().since)
                .thenComparingLong(entry -> entry.getKey().asLong()));

        var supplies = new Supplies();
        supplies.addTransit();
        supplies.addStored();
        supplies.addFeeds();

        var demands = new ArrayList<GridRouter.Demand>();
        var targets = new ArrayList<BlockPos>();
        for (var entry : waiting)
        {
            int[] pylons = layout.covering(entry.getKey());
            if (pylons.length == 0)
                continue;
            demands.add(new GridRouter.Demand(entry.getValue().lastAsked - ready.getOrDefault(entry.getKey(), 0L), pylons, true));
            targets.add(entry.getKey());
        }
        int machines = demands.size();
        for (var holder : sortedHolders())
        {
            var found = holders.at(holder.getKey());
            long room = found == null ? 0 : found.insert(Math.min(LIMIT, rateLeft(holder.getKey(), found, 1)), true);
            if (room <= 0)
                continue;
            demands.add(new GridRouter.Demand(room, holder.getValue(), false));
            targets.add(holder.getKey());
        }
        if (demands.isEmpty() || supplies.isEmpty())
            return;

        var result = GridRouter.route(capLeft, layout.arcs(), supplies.list, demands);
        supplies.take(result);
        for (int i = 0; i < demands.size(); i++)
        {
            long delivered = result.delivered()[i];
            if (delivered <= 0)
                continue;
            if (i < machines)
                ready.merge(targets.get(i), delivered, Long::sum);
            else
                insert(targets.get(i), delivered);
        }
        record(result, demands, targets);
    }

    /**
     * What could be drawn at pos now: what waits for it, and what could still be routed to it this tick.
     */
    public long available(BlockPos pos)
    {
        long waiting = ready.getOrDefault(pos, 0L);
        int[] pylons = layout.covering(pos);
        if (pylons.length == 0)
            return waiting;

        var supplies = new Supplies();
        supplies.addTransit();
        supplies.addStored();
        supplies.addFeeds(barred.get(pos));
        if (supplies.isEmpty())
            return waiting;
        var result = GridRouter.route(capLeft.clone(), layout.arcs(), supplies.list, List.of(new GridRouter.Demand(LIMIT, pylons, true)));
        return waiting + result.delivered()[0];
    }

    /**
     * A pylon of a group energy can pass between: joined by arcs, or by a source or store standing in fields of both.
     */
    private record Pool(VoidGridLedger ledger, int pylon)
    {
    }

    /**
     * Every pylon of the groups a draw at pos is routed from. Draws whose pylons don't meet never take from each other, past what waits at their own
     * position. Naming each pylon rather than the group keeps two draws on one group meeting even when a source joining it to another is drained or
     * offers between them.
     */
    public java.util.Set<Object> poolsOf(BlockPos pos)
    {
        int[] covering = layout.covering(pos);
        if (covering.length == 0)
            return java.util.Set.of();

        var roots = poolRoots();
        var groups = new java.util.HashSet<Integer>();
        for (int pylon : covering)
            groups.add(rootOf(roots, pylon));
        var pools = new java.util.HashSet<Object>();
        for (int pylon = 0; pylon < roots.length; pylon++)
            if (groups.contains(rootOf(roots, pylon)))
                pools.add(new Pool(this, pylon));
        return pools;
    }

    /**
     * Whether a draw at pos could be routed from any of these pylons. Only arcs carry energy from one pylon to another, so this is joined by arcs, not
     * as {@link #poolsOf} groups them: a store or source standing in fields of several passes on only what it holds itself.
     */
    public boolean joins(BlockPos pos, int[] pylons)
    {
        if (pylons.length == 0 || layout.covering(pos).length == 0)
            return false;
        var joined = joinedByArcs(pos);
        for (int pylon : pylons)
            if (pylon >= 0 && joined.get(pylon))
                return true;
        return false;
    }

    /**
     * Pylons grouped by what energy can pass between: arcs, and sources, stores and feeds standing in fields of several.
     */
    private int[] poolRoots()
    {
        var roots = new int[layout.pylons().size()];
        for (int i = 0; i < roots.length; i++)
            roots[i] = i;
        for (int[] arc : layout.arcs())
            join(roots, arc[0], arc[1]);
        for (int[] pylons : holderPylons.values())
            for (int pylon : pylons)
                join(roots, pylons[0], pylon);
        for (var source : transit.keySet())
        {
            int[] pylons = layout.covering(source);
            for (int pylon : pylons)
                join(roots, pylons[0], pylon);
        }
        for (var feed : feeds)
            for (int pylon : feed.pylons())
                if (valid(feed.pylons()[0], roots.length) && valid(pylon, roots.length))
                    join(roots, feed.pylons()[0], pylon);
        return roots;
    }

    private static boolean valid(int pylon, int count)
    {
        return pylon >= 0 && pylon < count;
    }

    /**
     * Every pylon joined by arcs to one whose field covers pos, those covering it included. A feed handing energy back into these would only pass
     * what it drew from them round again.
     */
    public java.util.BitSet joinedByArcs(BlockPos pos)
    {
        return joinedByArcs(layout.covering(pos));
    }

    /**
     * Every pylon joined by arcs to any of these, those included.
     */
    public java.util.BitSet joinedByArcs(int[] pylons)
    {
        var roots = new int[layout.pylons().size()];
        for (int i = 0; i < roots.length; i++)
            roots[i] = i;
        for (int[] arc : layout.arcs())
            join(roots, arc[0], arc[1]);
        var groups = new java.util.HashSet<Integer>();
        for (int pylon : pylons)
            if (valid(pylon, roots.length))
                groups.add(rootOf(roots, pylon));
        var joined = new java.util.BitSet(roots.length);
        for (int pylon = 0; pylon < roots.length; pylon++)
            if (groups.contains(rootOf(roots, pylon)))
                joined.set(pylon);
        return joined;
    }

    private static int rootOf(int[] roots, int pylon)
    {
        while (roots[pylon] != pylon)
        {
            roots[pylon] = roots[roots[pylon]];
            pylon = roots[pylon];
        }
        return pylon;
    }

    /**
     * Joins two groups under the lower of their roots, so a group is always named by its lowest pylon whatever order it was joined in.
     */
    private static void join(int[] roots, int first, int second)
    {
        int a = rootOf(roots, first);
        int b = rootOf(roots, second);
        roots[Math.max(a, b)] = Math.min(a, b);
    }

    public long draw(BlockPos pos, long amount)
    {
        if (amount <= 0)
            return 0;

        int[] pylons = layout.covering(pos);
        if (pylons.length > 0)
        {
            var consumer = consumers.computeIfAbsent(pos.immutable(), key -> new Consumer());
            if (consumer.since == 0 || tick - consumer.lastAskTick > VoidGridBalance.STREAK_GRACE_TICKS)
                consumer.since = tick;
            consumer.lastAskTick = tick;
            consumer.asked = Math.min(LIMIT, consumer.asked + amount);
        }

        long waiting = ready.getOrDefault(pos, 0L);
        long got = Math.min(amount, waiting);
        if (got > 0)
        {
            if (waiting == got)
                ready.remove(pos);
            else
                ready.put(pos, waiting - got);
        }
        if (got >= amount || pylons.length == 0)
            return got;

        var supplies = new Supplies();
        supplies.addTransit();
        supplies.addStored();
        supplies.addFeeds(barred.get(pos));
        if (supplies.isEmpty())
            return got;

        var demand = List.of(new GridRouter.Demand(Math.min(LIMIT, amount - got), pylons, true));
        var result = GridRouter.route(capLeft, layout.arcs(), supplies.list, demand);
        supplies.take(result);
        record(result, demand, List.of(pos));
        return got + result.delivered()[0];
    }

    /**
     * Accepts into transit up to what the source's pylons could pass in a tick, less what still waits there.
     */
    public long offer(BlockPos pos, long amount)
    {
        if (amount <= 0)
            return 0;
        int[] pylons = layout.covering(pos);
        if (pylons.length == 0)
            return 0;

        long capacity = 0;
        for (int pylon : pylons)
            capacity += layout.pylons().get(pylon).cap();
        long waiting = transit.getOrDefault(pos, 0L);
        long accepted = Math.clamp(capacity - waiting, 0, amount);
        if (accepted > 0)
            transit.put(pos.immutable(), waiting + accepted);
        return accepted;
    }

    /**
     * Averages over the ticks since the last call, per pylon of the current layout, then starts a new window.
     */
    public List<PylonDisplay> takeDisplay()
    {
        var displays = new ArrayList<PylonDisplay>();
        int ticks = Math.max(1, displayTicks);
        var pylons = layout.pylons();
        for (int i = 0; i < pylons.size(); i++)
        {
            var arcs = new HashMap<BlockPos, Long>();
            for (int arc : layout.arcsOf(i))
            {
                var ends = layout.arcs()[arc];
                boolean first = ends[0] == i;
                var other = pylons.get(first ? ends[1] : ends[0]).pos();
                arcs.put(other, (first ? arcSum[arc] : -arcSum[arc]) / ticks);
            }
            var fed = new HashMap<BlockPos, Long>();
            fedSum.get(i).forEach((pos, sum) ->
            {
                long average = sum / ticks;
                if (average > 0)
                    fed.put(pos, average);
            });
            displays.add(new PylonDisplay(throughputSum[i] / ticks, arcs, fed));
        }

        Arrays.fill(throughputSum, 0);
        Arrays.fill(arcSum, 0);
        fedSum.forEach(Map::clear);
        displayTicks = 0;
        return displays;
    }

    /**
     * What each source gave into the grid and each holder gave out of its store, per tick on average over the ticks since the last call, then starts
     * a new window. Feeds are left out, having no place in this level.
     */
    public Map<BlockPos, Long> takeSupplied()
    {
        int ticks = Math.max(1, suppliedTicks);
        var supplied = new HashMap<BlockPos, Long>();
        suppliedSum.forEach((pos, sum) ->
        {
            long average = sum / ticks;
            if (average > 0)
                supplied.put(pos, average);
        });
        suppliedSum.clear();
        suppliedTicks = 0;
        return supplied;
    }

    /**
     * Every holder inside a field.
     */
    public java.util.Set<BlockPos> holders()
    {
        return holderPylons.keySet();
    }

    /**
     * Whether a pylon passing this much on average runs at its cap, so what more its field asks for waits. A twentieth short still counts, since
     * a pylon full only some ticks of the window averages under its cap.
     */
    public static boolean saturated(long throughput, long cap)
    {
        return cap > 0 && throughput >= cap - cap / 20;
    }

    public long transitAt(BlockPos pos)
    {
        return transit.getOrDefault(pos, 0L);
    }

    public long readyAt(BlockPos pos)
    {
        return ready.getOrDefault(pos, 0L);
    }

    public long capLeft(int pylon)
    {
        return capLeft[pylon];
    }

    public void clear()
    {
        transit.clear();
        returned.clear();
        ready.clear();
        consumers.clear();
        holderUse.clear();
        feedHeld.clear();
        feedTaken.clear();
        suppliedSum.clear();
    }

    private List<Map.Entry<BlockPos, int[]>> sortedHolders()
    {
        var sorted = new ArrayList<>(holderPylons.entrySet());
        sorted.sort(Comparator.comparingLong(entry -> entry.getKey().asLong()));
        return sorted;
    }

    /**
     * @param way 0 to extract, 1 to insert; a holder's rate holds per tick in each direction
     */
    private long rateLeft(BlockPos pos, IVoidHolder holder, int way)
    {
        var use = holderUse.get(pos);
        return Math.max(0, Math.min(LIMIT, way == 0 ? holder.maxRateOut() : holder.maxRateIn()) - (use == null ? 0 : use[way]));
    }

    private void insert(BlockPos pos, long amount)
    {
        var holder = holders.at(pos);
        if (holder == null)
            return;
        long inserted = holder.insert(amount, false);
        holderUse.computeIfAbsent(pos, key -> new long[2])[1] += inserted;
    }

    private void record(GridRouter.Result result, List<GridRouter.Demand> demands, List<BlockPos> targets)
    {
        for (int i = 0; i < throughputSum.length; i++)
            throughputSum[i] += result.throughput()[i];
        for (int i = 0; i < arcSum.length; i++)
            arcSum[i] += result.arcFlow()[i];
        for (int i = 0; i < demands.size(); i++)
        {
            var pylons = demands.get(i).pylons();
            for (int j = 0; j < pylons.length; j++)
                if (result.fed()[i][j] > 0)
                    fedSum.get(pylons[j]).merge(targets.get(i), result.fed()[i][j], Long::sum);
        }
    }

    /**
     * Transit first, then holders, each with the pylons covering it, then feeds with the pylons they name.
     */
    private final class Supplies
    {
        final List<GridRouter.Supply> list      = new ArrayList<>();
        final List<@Nullable BlockPos> positions = new ArrayList<>();
        // The feed behind each supply, or null for transit or a holder
        final List<@Nullable Object>  feedKeys  = new ArrayList<>();

        void addTransit()
        {
            var sorted = new ArrayList<>(transit.entrySet());
            sorted.sort(Comparator.comparingLong(entry -> entry.getKey().asLong()));
            for (var entry : sorted)
            {
                int[] pylons = layout.covering(entry.getKey());
                if (pylons.length == 0 || entry.getValue() <= 0)
                    continue;
                list.add(new GridRouter.Supply(entry.getValue(), pylons, false));
                positions.add(entry.getKey());
                feedKeys.add(null);
            }
        }

        void addStored()
        {
            for (var entry : sortedHolders())
            {
                var holder = holders.at(entry.getKey());
                if (holder == null)
                    continue;
                long stored = holder.extract(Math.min(LIMIT, rateLeft(entry.getKey(), holder, 0)), true);
                if (stored <= 0)
                    continue;
                list.add(new GridRouter.Supply(stored, entry.getValue(), true));
                positions.add(entry.getKey());
                feedKeys.add(null);
            }
        }

        /**
         * As stores, so a feed serves machines and never fills a holder: what it brings is drawn from elsewhere for what draws here.
         */
        void addFeeds()
        {
            addFeeds(null);
        }

        /**
         * @param skip feeds a draw here never takes from, or null for none
         */
        void addFeeds(java.util.@Nullable Set<Object> skip)
        {
            for (var feed : feeds)
            {
                long held = feedHeld.getOrDefault(feed.key(), 0L);
                if (held <= 0 || feed.pylons().length == 0 || skip != null && skip.contains(feed.key()))
                    continue;
                list.add(new GridRouter.Supply(held, feed.pylons(), true));
                positions.add(null);
                feedKeys.add(feed.key());
            }
        }

        boolean isEmpty()
        {
            return list.isEmpty();
        }

        void take(GridRouter.Result result)
        {
            for (int i = 0; i < list.size(); i++)
            {
                long taken = result.taken()[i];
                if (taken <= 0)
                    continue;
                var feedKey = feedKeys.get(i);
                if (feedKey != null)
                {
                    long left = feedHeld.getOrDefault(feedKey, 0L) - taken;
                    if (left > 0)
                        feedHeld.put(feedKey, left);
                    else
                        feedHeld.remove(feedKey);
                    feedTaken.merge(feedKey, taken, Long::sum);
                    continue;
                }
                var pos = positions.get(i);
                if (list.get(i).stored())
                {
                    var holder = holders.at(pos);
                    if (holder != null)
                    {
                        long extracted = holder.extract(taken, false);
                        holderUse.computeIfAbsent(pos, key -> new long[2])[0] += extracted;
                        if (extracted > 0)
                            suppliedSum.merge(pos, extracted, Long::sum);
                    }
                }
                else
                {
                    long back = returned.getOrDefault(pos, 0L);
                    long fromBack = Math.min(taken, back);
                    if (back > fromBack)
                        returned.put(pos, back - fromBack);
                    else
                        returned.remove(pos);
                    if (taken > fromBack)
                        suppliedSum.merge(pos, taken - fromBack, Long::sum);
                    long left = transit.getOrDefault(pos, 0L) - taken;
                    if (left > 0)
                        transit.put(pos, left);
                    else
                        transit.remove(pos);
                }
            }
        }
    }
}
