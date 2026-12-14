package net.voxelindustry.voidheart.common.ley.taint;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.LongSets;
import it.unimi.dsi.fastutil.objects.Object2DoubleMap;
import it.unimi.dsi.fastutil.objects.Object2DoubleMaps;
import it.unimi.dsi.fastutil.objects.Object2DoubleOpenHashMap;
import net.minecraft.core.UUIDUtil;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Who tainted each node: a share of its taint per player, which heals as the node does. Taint that credits nobody counts toward the node's total but
 * names no one. Pure, so it is unit tested.
 */
public final class TaintLedger
{
    /**
     * Stands for taint that credits nobody in a composition of gains. Never kept as a name.
     */
    public static final UUID NOBODY = new UUID(0, 0);

    /**
     * A name that heals from at least this much taint to under it, gaining nothing that window, is forgotten. One that never reached it stays until the
     * node heals clean, so slow, steady tainting still adds up.
     */
    public static final double MIN_SHARE = 1;

    private record Entry(long node, UUID player, double taint)
    {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.LONG.fieldOf("node").forGetter(Entry::node),
                UUIDUtil.CODEC.fieldOf("player").forGetter(Entry::player),
                Codec.DOUBLE.fieldOf("taint").forGetter(Entry::taint)
        ).apply(instance, Entry::new));
    }

    public static final Codec<TaintLedger> CODEC = Entry.CODEC.listOf().xmap(TaintLedger::new, TaintLedger::entries);

    private final Long2ObjectOpenHashMap<Object2DoubleOpenHashMap<UUID>> shares = new Long2ObjectOpenHashMap<>();

    public TaintLedger()
    {
    }

    private TaintLedger(List<Entry> entries)
    {
        entries.forEach(entry -> credit(entry.node(), entry.player(), entry.taint()));
    }

    /**
     * Names a player for a gain the node has already taken. Nobody, and gains of nothing, are ignored.
     */
    public void credit(long node, @Nullable UUID player, double amount)
    {
        if (player == null || player.equals(NOBODY) || !(amount > 0))
            return;
        shares.computeIfAbsent(node, key -> new Object2DoubleOpenHashMap<>()).addTo(player, amount);
    }

    /**
     * Keeps the names within the node's taint, scaling them all down evenly if they hold more.
     */
    public void cap(long node, double taint)
    {
        var named = shares.get(node);
        if (named == null)
            return;
        double total = total(named);
        if (total > taint)
            scale(node, named, taint / total, null);
    }

    /**
     * The node went from one taint to another with nothing gained: every share heals by the same part.
     */
    public void rescale(long node, double before, double after)
    {
        settle(node, before, Object2DoubleMaps.emptyMap(), 0, after);
    }

    /**
     * One window of a node: what each player gained in it, in taint, and what was gained in all, named or not, then healing to {@code after}. The old
     * taint and the new gains heal alike, so each share becomes {@code (share + gained) × after / (before + all gained)}.
     *
     * @param gained   taint each player gained this window; {@link #NOBODY} is ignored
     * @param allGains everything the node gained this window, named or not
     */
    public void settle(long node, double before, Object2DoubleMap<UUID> gained, double allGains, double after)
    {
        for (var entry : gained.object2DoubleEntrySet())
            credit(node, entry.getKey(), entry.getDoubleValue());
        var named = shares.get(node);
        if (named == null)
            return;
        if (!(after > 0))
        {
            shares.remove(node);
            return;
        }
        double whole = Math.max(0, before) + Math.max(0, allGains);
        double factor = whole > 0 ? Math.min(1, after / whole) : 1;
        scale(node, named, factor, gained);
        cap(node, after);
    }

    public void forget(long node)
    {
        shares.remove(node);
    }

    /**
     * Each named player's taint on the node.
     */
    public Object2DoubleMap<UUID> shares(long node)
    {
        var named = shares.get(node);
        return named == null ? Object2DoubleMaps.emptyMap() : Object2DoubleMaps.unmodifiable(named);
    }

    /**
     * The part of the node's taint held by the players matching, from 0 to 1.
     */
    public double shareOf(long node, double taint, Predicate<UUID> players)
    {
        if (!(taint > 0))
            return 0;
        double held = 0;
        for (var entry : shares(node).object2DoubleEntrySet())
        {
            if (players.test(entry.getKey()))
                held += entry.getDoubleValue();
        }
        return Math.clamp(held / taint, 0, 1);
    }

    public LongSet nodes()
    {
        return LongSets.unmodifiable(shares.keySet());
    }

    /**
     * Splits an amount among the players of a composition, in proportion to their part of it. {@link #NOBODY} keeps its part, so the split always sums
     * to the amount.
     */
    public static Object2DoubleMap<UUID> split(Object2DoubleMap<UUID> composition, double amount)
    {
        var split = new Object2DoubleOpenHashMap<UUID>();
        double total = total(composition);
        if (!(total > 0) || !(amount > 0))
            return split;
        for (var entry : composition.object2DoubleEntrySet())
        {
            if (entry.getDoubleValue() > 0)
                split.addTo(entry.getKey(), amount * entry.getDoubleValue() / total);
        }
        return split;
    }

    /**
     * @param justGained who gained this window, kept whatever they hold; null to forget nobody
     */
    private void scale(long node, Object2DoubleOpenHashMap<UUID> named, double factor, @Nullable Object2DoubleMap<UUID> justGained)
    {
        var iterator = named.object2DoubleEntrySet().iterator();
        while (iterator.hasNext())
        {
            var entry = iterator.next();
            double value = entry.getDoubleValue() * factor;
            boolean healedAway = justGained != null && entry.getDoubleValue() >= MIN_SHARE && value < MIN_SHARE && !(justGained.getDouble(entry.getKey()) > 0);
            if (healedAway || !(value > 0))
                iterator.remove();
            else
                entry.setValue(value);
        }
        if (named.isEmpty())
            shares.remove(node);
    }

    private static double total(Object2DoubleMap<UUID> map)
    {
        double total = 0;
        for (double value : map.values())
            total += Math.max(0, value);
        return total;
    }

    private List<Entry> entries()
    {
        var entries = new ArrayList<Entry>();
        shares.long2ObjectEntrySet().forEach(node -> node.getValue().object2DoubleEntrySet()
                .forEach(entry -> entries.add(new Entry(node.getLongKey(), entry.getKey(), entry.getDoubleValue()))));
        return entries;
    }
}
