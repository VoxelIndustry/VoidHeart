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
 * and tests can hold off.
 */
public class BreachState extends SavedData
{
    public static final Codec<BreachState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Breach.CODEC.listOf().fieldOf("breaches").forGetter(BreachState::list),
            Codec.BOOL.optionalFieldOf("breaking", true).forGetter(BreachState::breaking)
    ).apply(instance, BreachState::new));

    public static final SavedDataType<BreachState> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(MODID, "breaches"),
            BreachState::new,
            CODEC,
            null);

    private final Long2ObjectLinkedOpenHashMap<Breach> byNode   = new Long2ObjectLinkedOpenHashMap<>();
    private       boolean                            breaking = true;

    public BreachState()
    {
    }

    private BreachState(List<Breach> breaches, boolean breaking)
    {
        breaches.forEach(breach -> byNode.put(breach.node(), breach));
        this.breaking = breaking;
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
}
