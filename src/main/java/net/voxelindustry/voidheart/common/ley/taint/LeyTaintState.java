package net.voxelindustry.voidheart.common.ley.taint;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.LongSets;
import it.unimi.dsi.fastutil.objects.Object2DoubleMap;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.voxelindustry.voidheart.common.energy.FoundationBalance;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Each ley node's taint, keyed by node id and kept apart from the frozen lattice regions. Clean nodes aren't stored.
 */
public class LeyTaintState extends SavedData
{
    private record Entry(long node, float taint)
    {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.LONG.fieldOf("node").forGetter(Entry::node),
                Codec.FLOAT.fieldOf("taint").forGetter(Entry::taint)
        ).apply(instance, Entry::new));
    }

    public static final Codec<LeyTaintState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Entry.CODEC.listOf().fieldOf("nodes").forGetter(LeyTaintState::entries),
            // Read into a fresh ledger when absent, and always written, so an older save's attribution is kept from its first save on
            TaintLedger.CODEC.optionalFieldOf("tainters").forGetter(state -> Optional.of(state.ledger))
    ).apply(instance, (entries, ledger) -> new LeyTaintState(entries, ledger.orElseGet(TaintLedger::new))));

    public static final SavedDataType<LeyTaintState> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(MODID, "ley_taint"),
            LeyTaintState::new,
            CODEC,
            null);

    private final Long2FloatOpenHashMap taintByNode = new Long2FloatOpenHashMap();
    private final TaintLedger ledger;

    public LeyTaintState()
    {
        ledger = new TaintLedger();
    }

    private LeyTaintState(List<Entry> entries, TaintLedger ledger)
    {
        this.ledger = ledger;
        // Saved values may be stale or hand-edited, so they go through the same clamp as live changes
        entries.forEach(entry -> store(entry.node(), entry.taint()));
        for (long node : new LongArrayList(ledger.nodes()))
            ledger.cap(node, taint(node));
    }

    /**
     * Node ids belong to the overworld lattice, so taint is always kept there, whichever level asks.
     */
    public static LeyTaintState get(ServerLevel level)
    {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public float taint(long nodeId)
    {
        return taintByNode.getOrDefault(nodeId, 0F);
    }

    /**
     * Amount may be negative, as a node heals. Taint stays between 0 and {@link FoundationBalance#MAX_TAINT}.
     */
    public void add(long nodeId, float amount)
    {
        add(nodeId, amount, null);
    }

    /**
     * As {@link #add(long, float)}, a gain naming the player it came from, for as much as the node took.
     */
    public void add(long nodeId, float amount, @Nullable UUID player)
    {
        if (Float.isNaN(amount))
            return;
        float before = taint(nodeId);
        set(nodeId, before + amount);
        float taken = taint(nodeId) - before;
        if (taken > 0 && player != null)
        {
            ledger.credit(nodeId, player, taken);
            setDirty();
        }
    }

    /**
     * Sets the taint, healing every name on the node by the same part if it falls.
     */
    public void set(long nodeId, float taint)
    {
        float before = taint(nodeId);
        if (Float.isNaN(taint) || before == clamp(taint))
            return;
        store(nodeId, taint);
        if (taint(nodeId) < before)
            ledger.rescale(nodeId, before, taint(nodeId));
        setDirty();
    }

    /**
     * One window of a node: what each player gained in it, everything gained, and the taint it heals to. See {@link TaintLedger#settle}.
     */
    public void settle(long nodeId, float after, Object2DoubleMap<UUID> gained, double allGains)
    {
        float before = taint(nodeId);
        ledger.settle(nodeId, before, gained, allGains, clamp(after));
        if (before != clamp(after))
            store(nodeId, after);
        if (before != clamp(after) || !gained.isEmpty())
            setDirty();
    }

    /**
     * Who tainted each node. Read only: change it through this state, so it stays in step with the taint.
     */
    public TaintLedger ledger()
    {
        return ledger;
    }

    /**
     * Every node holding some taint.
     */
    public LongSet tainted()
    {
        return LongSets.unmodifiable(taintByNode.keySet());
    }

    private void store(long nodeId, float taint)
    {
        float clamped = clamp(taint);
        if (clamped <= 0)
            taintByNode.remove(nodeId);
        else
            taintByNode.put(nodeId, clamped);
    }

    private static float clamp(float taint)
    {
        return Float.isNaN(taint) ? 0 : Mth.clamp(taint, 0, FoundationBalance.MAX_TAINT);
    }

    private List<Entry> entries()
    {
        var entries = new ArrayList<Entry>(taintByNode.size());
        taintByNode.long2FloatEntrySet().forEach(entry -> entries.add(new Entry(entry.getLongKey(), entry.getFloatValue())));
        return entries;
    }
}
