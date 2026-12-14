package net.voxelindustry.voidheart.common.invasion.keep;

import com.mojang.serialization.Codec;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Every keep, by node, kept in the overworld beside the flesh breaches. A node broken as a keep is never also a flesh breach.
 */
public class KeepState extends SavedData
{
    public static final Codec<KeepState> CODEC = KeepBreach.CODEC.listOf()
            .fieldOf("keeps")
            .codec()
            .xmap(KeepState::new, state -> List.copyOf(state.byNode.values()));

    public static final SavedDataType<KeepState> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(MODID, "keeps"),
            KeepState::new,
            CODEC,
            null);

    private final Long2ObjectLinkedOpenHashMap<KeepBreach> byNode = new Long2ObjectLinkedOpenHashMap<>();

    public KeepState()
    {
    }

    private KeepState(List<KeepBreach> keeps)
    {
        keeps.forEach(keep -> byNode.put(keep.node(), keep));
    }

    public static KeepState get(ServerLevel level)
    {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public boolean isBroken(long node)
    {
        return byNode.containsKey(node);
    }

    public @Nullable KeepBreach get(long node)
    {
        return byNode.get(node);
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
