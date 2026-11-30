package net.voxelindustry.voidheart.common.content.works;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * For each Officiant rebuilding a projector, by where it stands, the items its missing blocks take, which no craft may use. Saved with its owner's works
 * rather than on the Officiant, so after a load it holds before any Officiant has worked, whichever comes first.
 */
public final class BuildingHolds<K>
{
    private record Hold<K>(String at, K item, long count)
    {
    }

    private final Map<String, Map<K, Long>> holds = new HashMap<>();

    public static <K> Codec<BuildingHolds<K>> codec(Codec<K> items)
    {
        Codec<Hold<K>> hold = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("at").forGetter(Hold::at),
                items.fieldOf("item").forGetter(Hold::item),
                Codec.LONG.fieldOf("count").forGetter(Hold::count)
        ).apply(instance, Hold::new));
        return hold.listOf().xmap(BuildingHolds::of, BuildingHolds::list);
    }

    private static <K> BuildingHolds<K> of(List<Hold<K>> list)
    {
        var holds = new BuildingHolds<K>();
        for (var hold : list)
            holds.holds.computeIfAbsent(hold.at(), at -> new HashMap<>()).merge(hold.item(), hold.count(), Long::sum);
        return holds;
    }

    private List<Hold<K>> list()
    {
        var list = new ArrayList<Hold<K>>();
        holds.forEach((at, items) -> items.forEach((item, count) -> list.add(new Hold<>(at, item, count))));
        return list;
    }

    /**
     * Sets what the Officiant standing at that place holds for its building; nothing releases it.
     *
     * @return whether that changed anything, so the works need saving
     */
    public boolean hold(String at, Map<K, Long> items)
    {
        if (items.isEmpty())
            return holds.remove(at) != null;
        if (items.equals(holds.get(at)))
            return false;
        holds.put(at, new HashMap<>(items));
        return true;
    }

    /**
     * @return what every building holds, together
     */
    public Map<K, Long> held()
    {
        var held = new HashMap<K, Long>();
        holds.values().forEach(items -> items.forEach((item, count) -> held.merge(item, count, Long::sum)));
        return held;
    }

    public boolean isEmpty()
    {
        return holds.isEmpty();
    }
}
