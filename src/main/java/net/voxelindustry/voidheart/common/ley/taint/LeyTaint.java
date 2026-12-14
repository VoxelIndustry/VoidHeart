package net.voxelindustry.voidheart.common.ley.taint;

import it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.objects.Object2DoubleMap;
import it.unimi.dsi.fastutil.objects.Object2DoubleOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.voxelindustry.voidheart.common.content.salt.SaltWard;
import net.voxelindustry.voidheart.common.invasion.BreachClosing;
import net.voxelindustry.voidheart.common.invasion.Breaches;
import net.voxelindustry.voidheart.common.ley.TaintStage;
import net.voxelindustry.voidheart.common.ley.flow.LatticeLeyFlow;
import net.voxelindustry.voidheart.common.ley.flow.LeyFlowBalance;
import net.voxelindustry.voidheart.common.ley.flow.LeyTopology;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * Taint over time: gains from conversion and from anything calling {@code Ley.addTaint}, the share passed downstream,
 * slowing by salt, and healing that never stops, though a node scarred by a closed breach heals no lower than its scar. Runs once per {@link LeyFlowBalance#WINDOW_TICKS} on the overworld.
 */
public final class LeyTaint
{
    private static final double WINDOW_MINUTES = LeyFlowBalance.WINDOW_TICKS / 1200D;

    /**
     * Ley converted per node this window, summed over ticks.
     */
    private static final Long2DoubleOpenHashMap CONVERTED = new Long2DoubleOpenHashMap();
    /** The same ley, each part times how greedily it was drawn, so a Fouled spike taints twice as much for the same claim. */
    private static final Long2DoubleOpenHashMap WEIGHTED  = new Long2DoubleOpenHashMap();
    /**
     * Taint added directly this window, already applied to its node and waiting to pass downstream.
     */
    private static final Long2DoubleOpenHashMap DIRECT_GAINS = new Long2DoubleOpenHashMap();
    /** The weighted ley converted per node this window, by who converted it; {@link TaintLedger#NOBODY} for an unowned converter. */
    private static final Long2ObjectOpenHashMap<Object2DoubleOpenHashMap<UUID>> CONVERTED_BY = new Long2ObjectOpenHashMap<>();
    /** The direct gains per node this window, by who made them, so their share downstream carries the same names. */
    private static final Long2ObjectOpenHashMap<Object2DoubleOpenHashMap<UUID>> DIRECT_BY    = new Long2ObjectOpenHashMap<>();
    private static final Object2DoubleOpenHashMap<UUID> EMPTY = new Object2DoubleOpenHashMap<>();
    private static final Long2LongOpenHashMap SALT_CHECKED_AT = new Long2LongOpenHashMap();
    private static final LongOpenHashSet SALTED = new LongOpenHashSet();

    private LeyTaint()
    {
    }

    public static float taint(ServerLevel level, long nodeId)
    {
        return LeyTaintState.get(level).taint(nodeId);
    }

    public static TaintStage stage(ServerLevel level, long nodeId)
    {
        return LeyTaintMath.stage(taint(level, nodeId));
    }

    /**
     * A gain is slowed by salt near the node, applied now, and passed downstream at the end of the window.
     * A negative amount heals and stays on the node.
     */
    public static void add(ServerLevel level, long nodeId, float amount)
    {
        add(level, nodeId, amount, null);
    }

    /**
     * As {@link #add(ServerLevel, long, float)}, naming the player whose machine or doing it was. Null credits nobody.
     */
    public static void add(ServerLevel level, long nodeId, float amount, @Nullable UUID player)
    {
        if (!(amount > 0))
        {
            // Healing stops at a scar's floor
            if (amount < 0)
            {
                var state = LeyTaintState.get(level);
                float before = state.taint(nodeId);
                state.set(nodeId, BreachClosing.healed(before, before + amount, Breaches.isScarred(level, nodeId)));
            }
            return;
        }

        float gain = (float) (amount * LeyTaintMath.saltFactor(isSalted(level, nodeId)));
        LeyTaintState.get(level).add(nodeId, gain, player);
        DIRECT_GAINS.addTo(nodeId, gain);
        byWho(DIRECT_BY, nodeId).addTo(player == null ? TaintLedger.NOBODY : player, gain);
    }

    public static void set(ServerLevel level, long nodeId, float taint)
    {
        LeyTaintState.get(level).set(nodeId, taint);
    }

    /**
     * Converting ley taints its node once a window, by the share of the node's flow converted on it and its lines.
     */
    public static void recordConversion(long nodeId, double ley)
    {
        recordConversion(nodeId, ley, 1);
    }

    /**
     * Converting drawn with a weight: the share of flow is the ley alone, so the threshold and curve stay the same, and the gain it makes is scaled by the
     * weight.
     */
    public static void recordConversion(long nodeId, double ley, double weight)
    {
        recordConversion(nodeId, ley, weight, null);
    }

    /**
     * As {@link #recordConversion(long, double, double)}, naming whose converter drew it. Null credits nobody.
     */
    public static void recordConversion(long nodeId, double ley, double weight, @Nullable UUID player)
    {
        if (ley > 0)
        {
            CONVERTED.addTo(nodeId, ley);
            WEIGHTED.addTo(nodeId, ley * Math.max(0, weight));
            byWho(CONVERTED_BY, nodeId).addTo(player == null ? TaintLedger.NOBODY : player, ley * Math.max(0, weight));
        }
    }

    private static Object2DoubleOpenHashMap<UUID> byWho(Long2ObjectOpenHashMap<Object2DoubleOpenHashMap<UUID>> map, long nodeId)
    {
        return map.computeIfAbsent(nodeId, key -> new Object2DoubleOpenHashMap<>());
    }

    public static void tick(ServerLevel overworld)
    {
        if (overworld.getGameTime() % LeyFlowBalance.WINDOW_TICKS != 0)
            return;

        var topology = LeyTopology.get(overworld);
        if (topology.isPresent())
            window(overworld, topology.get());
        LatticeLeyFlow.pruneClaims(overworld.getGameTime());
        LeyTaintSync.send(overworld);
    }

    private static void window(ServerLevel level, LeyTopology topology)
    {
        var state = LeyTaintState.get(level);
        var gains = new Long2DoubleOpenHashMap();
        var sources = new Long2DoubleOpenHashMap();
        // Who each node's gain this window came from, per minute, and who each source's spread carries
        var gainedBy = new Long2ObjectOpenHashMap<Object2DoubleOpenHashMap<UUID>>();
        var sourceBy = new Long2ObjectOpenHashMap<Object2DoubleOpenHashMap<UUID>>();

        for (var entry : CONVERTED.long2DoubleEntrySet())
        {
            long node = entry.getLongKey();
            double flow = LatticeLeyFlow.nodeFlow(level, node);
            double share = flow > 0 ? entry.getDoubleValue() / LeyFlowBalance.WINDOW_TICKS / flow : 1;
            double weight = entry.getDoubleValue() > 0 ? WEIGHTED.get(node) / entry.getDoubleValue() : 1;
            double gain = LeyTaintMath.gainPerMinute(share) * weight * LeyTaintMath.saltFactor(isSalted(level, node));
            if (gain > 0)
            {
                gains.addTo(node, gain);
                sources.addTo(node, gain);
                var split = TaintLedger.split(CONVERTED_BY.getOrDefault(node, EMPTY), gain);
                addAll(byWho(gainedBy, node), split);
                addAll(byWho(sourceBy, node), split);
            }
        }
        DIRECT_GAINS.long2DoubleEntrySet().forEach(entry ->
        {
            sources.addTo(entry.getLongKey(), entry.getDoubleValue() / WINDOW_MINUTES);
            addAll(byWho(sourceBy, entry.getLongKey()), TaintLedger.split(DIRECT_BY.getOrDefault(entry.getLongKey(), EMPTY), entry.getDoubleValue() / WINDOW_MINUTES));
        });

        for (var source : sources.long2DoubleEntrySet())
        {
            var carried = sourceBy.getOrDefault(source.getLongKey(), EMPTY);
            LeyTaintMath.spread(source.getLongKey(), source.getDoubleValue(), topology::downstream, node -> isSalted(level, node))
                    .long2DoubleEntrySet()
                    .forEach(reached ->
                    {
                        gains.addTo(reached.getLongKey(), reached.getDoubleValue());
                        addAll(byWho(gainedBy, reached.getLongKey()), TaintLedger.split(carried, reached.getDoubleValue()));
                    });
        }

        var nodes = new LongOpenHashSet(state.tainted());
        nodes.addAll(gains.keySet());
        nodes.addAll(state.ledger().nodes());
        for (long node : nodes)
        {
            float before = state.taint(node);
            float after = BreachClosing.healed(before, LeyTaintMath.step(before, gains.get(node), WINDOW_MINUTES), Breaches.isScarred(level, node));
            var named = new Object2DoubleOpenHashMap<UUID>();
            gainedBy.getOrDefault(node, EMPTY).object2DoubleEntrySet().forEach(entry ->
            {
                if (!entry.getKey().equals(TaintLedger.NOBODY))
                    named.addTo(entry.getKey(), entry.getDoubleValue() * WINDOW_MINUTES);
            });
            state.settle(node, after, named, gains.get(node) * WINDOW_MINUTES);
        }

        CONVERTED.clear();
        WEIGHTED.clear();
        DIRECT_GAINS.clear();
        CONVERTED_BY.clear();
        DIRECT_BY.clear();
    }

    private static void addAll(Object2DoubleOpenHashMap<UUID> into, Object2DoubleMap<UUID> from)
    {
        from.object2DoubleEntrySet().forEach(entry -> into.addTo(entry.getKey(), entry.getDoubleValue()));
    }

    /**
     * Whether salt lies within {@link LeyFlowBalance#SALT_RANGE} blocks of the node, looked for again every
     * {@link LeyFlowBalance#SALT_CHECK_TICKS}. Unloaded ground keeps what was last seen there.
     */
    public static boolean isSalted(ServerLevel level, long nodeId)
    {
        long now = level.getGameTime();
        long checkedAt = SALT_CHECKED_AT.getOrDefault(nodeId, Long.MIN_VALUE);
        if (checkedAt != Long.MIN_VALUE && now - checkedAt < LeyFlowBalance.SALT_CHECK_TICKS && now >= checkedAt)
            return SALTED.contains(nodeId);

        var node = LeyTopology.get(level).flatMap(topology -> topology.node(nodeId));
        if (node.isEmpty() || !level.isLoaded(new BlockPos(node.get().x(), 0, node.get().z())))
            return SALTED.contains(nodeId);

        boolean salted = scanForSalt(level, node.get().x(), node.get().z());
        SALT_CHECKED_AT.put(nodeId, now);
        if (salted)
            SALTED.add(nodeId);
        else
            SALTED.remove(nodeId);
        return salted;
    }

    private static boolean scanForSalt(ServerLevel level, int nodeX, int nodeZ)
    {
        int range = LeyFlowBalance.SALT_RANGE;
        int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, nodeX, nodeZ);
        var pos = new BlockPos.MutableBlockPos();
        for (int dx = -range; dx <= range; dx++)
        {
            for (int dz = -range; dz <= range; dz++)
            {
                if (dx * dx + dz * dz > range * range || !level.isLoaded(pos.set(nodeX + dx, ground, nodeZ + dz)))
                    continue;
                for (int y = ground - LeyFlowBalance.SALT_HEIGHT; y <= ground + LeyFlowBalance.SALT_HEIGHT; y++)
                {
                    if (SaltWard.isSalt(level, pos.set(nodeX + dx, y, nodeZ + dz)))
                        return true;
                }
            }
        }
        return false;
    }

    /**
     * Salt laid or swept takes effect at the next check; this forgets every check, for commands and tests.
     */
    public static void forgetSalt()
    {
        SALT_CHECKED_AT.clear();
        SALTED.clear();
    }

    public static void clear()
    {
        CONVERTED.clear();
        WEIGHTED.clear();
        DIRECT_GAINS.clear();
        CONVERTED_BY.clear();
        DIRECT_BY.clear();
        forgetSalt();
    }
}
