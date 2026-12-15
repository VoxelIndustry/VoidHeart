package net.voxelindustry.voidheart.common.invasion.keep;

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
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Every keep, by node, kept in the overworld beside the flesh breaches, and the outposts they planted, by id. A node broken as a keep is never also a flesh
 * breach. {@link #all} holds the keeps alone; {@link #sites} the outposts too, for what raises and mans both.
 */
public class KeepState extends SavedData
{
    public static final Codec<KeepState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            KeepBreach.CODEC.listOf().fieldOf("keeps").forGetter(state -> List.copyOf(state.byNode.values())),
            KeepBreach.CODEC.listOf().optionalFieldOf("outposts", List.of()).forGetter(state -> List.copyOf(state.outposts.values()))
    ).apply(instance, KeepState::new));

    public static final SavedDataType<KeepState> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(MODID, "keeps"),
            KeepState::new,
            CODEC,
            null);

    private final Long2ObjectLinkedOpenHashMap<KeepBreach> byNode   = new Long2ObjectLinkedOpenHashMap<>();
    private final Long2ObjectLinkedOpenHashMap<KeepBreach> outposts = new Long2ObjectLinkedOpenHashMap<>();

    public KeepState()
    {
    }

    private KeepState(List<KeepBreach> keeps, List<KeepBreach> outposts)
    {
        keeps.forEach(keep -> byNode.put(keep.node(), keep));
        // An outpost whose keep is gone is forgotten; its beacon puts itself out as it is next loaded
        outposts.stream().filter(outpost -> outpost.isOutpost() && byNode.containsKey(outpost.keepNode()))
                .forEach(outpost -> this.outposts.put(outpost.node(), outpost));
    }

    public static KeepState get(ServerLevel level)
    {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public boolean isBroken(long node)
    {
        return byNode.containsKey(node);
    }

    /** A keep by its node, or an outpost by its id. */
    public @Nullable KeepBreach get(long node)
    {
        var keep = byNode.get(node);
        return keep != null ? keep : outposts.get(node);
    }

    /** Every keep and every outpost. */
    public List<KeepBreach> sites()
    {
        var sites = new ArrayList<KeepBreach>(byNode.size() + outposts.size());
        sites.addAll(byNode.values());
        sites.addAll(outposts.values());
        return sites;
    }

    /** The outposts a keep holds. */
    public List<KeepBreach> outposts(long keepNode)
    {
        var held = new ArrayList<KeepBreach>();
        for (var outpost : outposts.values())
        {
            if (outpost.keepNode() == keepNode)
                held.add(outpost);
        }
        return held;
    }

    public void addOutpost(KeepBreach outpost)
    {
        outposts.put(outpost.node(), outpost);
        setDirty();
    }

    public @Nullable KeepBreach removeOutpost(long id)
    {
        var removed = outposts.remove(id);
        if (removed != null)
            setDirty();
        return removed;
    }

    public Collection<KeepBreach> all()
    {
        return byNode.values();
    }

    public boolean isEmpty()
    {
        return byNode.isEmpty();
    }

    public void add(KeepBreach keep)
    {
        byNode.put(keep.node(), keep);
        setDirty();
    }

    public @Nullable KeepBreach remove(long node)
    {
        var removed = byNode.remove(node);
        if (removed != null)
            setDirty();
        return removed;
    }

    public void changed()
    {
        setDirty();
    }
}
