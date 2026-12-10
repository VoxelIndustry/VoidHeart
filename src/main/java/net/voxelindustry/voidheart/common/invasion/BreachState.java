package net.voxelindustry.voidheart.common.invasion;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Every broken node and its breach, kept on the overworld with the ley lattice they belong to, and whether Breached nodes may break at all, which review
 * and tests can hold off. A formed breach reset for review is kept apart among the remains until its invasion is deleted, as the flesh it grew still
 * stands and only its record tells where.
 */
public class BreachState extends SavedData
{
    public static final Codec<BreachState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Breach.CODEC.listOf().fieldOf("breaches").forGetter(BreachState::list),
            Codec.BOOL.optionalFieldOf("breaking", true).forGetter(BreachState::breaking),
            Breach.CODEC.listOf().optionalFieldOf("remains", List.of()).forGetter(BreachState::remainsList),
            BreachScar.CODEC.listOf().optionalFieldOf("scars", List.of()).forGetter(BreachState::scarList),
            BreachWithering.CODEC.listOf().optionalFieldOf("withering", List.of()).forGetter(BreachState::witheringList)
    ).apply(instance, BreachState::new));

    public static final SavedDataType<BreachState> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(MODID, "breaches"),
            BreachState::new,
            CODEC,
            null);

    private final Long2ObjectLinkedOpenHashMap<Breach> byNode   = new Long2ObjectLinkedOpenHashMap<>();
    private final Long2ObjectLinkedOpenHashMap<Breach> remains  = new Long2ObjectLinkedOpenHashMap<>();
    private       boolean                            breaking = true;
    private final Long2ObjectLinkedOpenHashMap<BreachScar> scars = new Long2ObjectLinkedOpenHashMap<>();
    private final List<BreachWithering>                withering = new ArrayList<>();

    public BreachState()
    {
    }

    private BreachState(List<Breach> breaches, boolean breaking, List<Breach> remains, List<BreachScar> scars, List<BreachWithering> withering)
    {
        breaches.forEach(breach -> byNode.put(breach.node(), breach));
        this.breaking = breaking;
        remains.forEach(breach -> this.remains.put(breach.node(), breach));
        scars.forEach(scar -> this.scars.put(scar.node(), scar));
        this.withering.addAll(withering);
    }

    /**
     * What a closed breach left on its node, or null if none was ever closed there.
     */
    public @Nullable BreachScar scar(long node)
    {
        return scars.get(node);
    }

    public Collection<BreachScar> scars()
    {
        return Collections.unmodifiableCollection(scars.values());
    }

    void scar(BreachScar scar)
    {
        scars.put(scar.node(), scar);
        setDirty();
    }

    /**
     * Drops a node's scar, for review.
     */
    public boolean heal(long node)
    {
        boolean healed = scars.remove(node) != null;
        if (healed)
            setDirty();
        return healed;
    }

    /**
     * Flesh dying back where a breach was closed or round its nexuses.
     */
    public List<BreachWithering> withering()
    {
        return Collections.unmodifiableList(withering);
    }

    void wither(BreachWithering dying)
    {
        withering.add(dying);
        setDirty();
    }

    /**
     * Withers each a few columns further, dropping those done.
     */
    void tickWithering(ServerLevel level, int columns)
    {
        if (withering.isEmpty())
            return;
        boolean moved = false;
        var held = InvasionPurge.held(level);
        for (var dying : withering)
            moved |= dying.tick(level, columns, held);
        moved |= withering.removeIf(BreachWithering::isDone);
        if (moved)
            setDirty();
    }

    /**
     * Whether Breached nodes roll to break; breaches already open grow either way.
     */
    public boolean breaking()
    {
        return breaking;
    }

    public void setBreaking(boolean breaking)
    {
        this.breaking = breaking;
        setDirty();
    }

    public static BreachState get(ServerLevel level)
    {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public @Nullable Breach breach(long node)
    {
        return byNode.get(node);
    }

    public boolean isBroken(long node)
    {
        return byNode.containsKey(node);
    }

    public Collection<Breach> all()
    {
        return Collections.unmodifiableCollection(byNode.values());
    }

    public boolean isEmpty()
    {
        return byNode.isEmpty();
    }

    public void add(Breach breach)
    {
        byNode.put(breach.node(), breach);
        setDirty();
    }

    public @Nullable Breach remove(long node)
    {
        var removed = byNode.remove(node);
        if (removed != null)
            setDirty();
        return removed;
    }

    /**
     * Formed breaches reset for review, whose flesh stands until their invasion is deleted.
     */
    public Collection<Breach> remains()
    {
        return Collections.unmodifiableCollection(remains.values());
    }

    public @Nullable Breach remainsOf(long node)
    {
        return remains.get(node);
    }

    /**
     * Keeps a reset breach among the remains, so deleting its invasion still finds the flesh it grew. A node reset again keeps whichever grew more:
     * its fronts share one seed, so the larger takes in every column the smaller did.
     */
    void leave(Breach breach)
    {
        var kept = remains.get(breach.node());
        if (kept != null && (kept.front() > breach.front() || kept.front() == breach.front() && kept.ribs() >= breach.ribs()))
            return;
        remains.put(breach.node(), breach);
        setDirty();
    }

    /**
     * Drops the remains of a node once its invasion is deleted.
     */
    void forget(long node)
    {
        if (remains.remove(node) != null)
            setDirty();
    }

    /**
     * Breaches change a little every tick they grow, so whatever changes one marks the whole state dirty through here.
     */
    public void changed()
    {
        setDirty();
    }

    private List<Breach> list()
    {
        return new ArrayList<>(byNode.values());
    }

    private List<Breach> remainsList()
    {
        return new ArrayList<>(remains.values());
    }

    private List<BreachScar> scarList()
    {
        return new ArrayList<>(scars.values());
    }

    private List<BreachWithering> witheringList()
    {
        return new ArrayList<>(withering);
    }
}
