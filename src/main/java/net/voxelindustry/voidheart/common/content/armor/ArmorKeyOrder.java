package net.voxelindustry.voidheart.common.content.armor;

import com.mojang.serialization.Codec;
import net.voxelindustry.voidheart.common.content.armor.ArmorKeys.Capability;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The order its wearer set the frame's keys after the racks' in. Each capability is named by its module, and a mount by its module and the cell it sits
 * on, since every module fits one grid only; the names listed come first in their order, then the rest in the frame's own order. A capability that
 * goes leaves the others in their order, a new one takes the next free key, and one put back before the next swap takes its old key again.
 */
public record ArmorKeyOrder(List<String> keys)
{
    public static final ArmorKeyOrder EMPTY = new ArmorKeyOrder(List.of());

    public static final Codec<ArmorKeyOrder> CODEC = Codec.STRING.listOf().xmap(ArmorKeyOrder::new, ArmorKeyOrder::keys);

    public ArmorKeyOrder
    {
        keys = List.copyOf(keys);
    }

    /**
     * The name a capability keeps its place by.
     */
    public static String key(Capability capability)
    {
        var name = capability.module().getSerializedName();
        var mount = capability.mount();
        return mount == null ? name : name + "@" + mount.x() + "," + mount.y();
    }

    /**
     * The capabilities in this order: those it names first, as it lists them, then the rest as they came.
     */
    public List<Capability> arrange(List<Capability> capabilities)
    {
        var arranged = new ArrayList<>(capabilities);
        arranged.sort((a, b) -> Integer.compare(rank(a), rank(b)));
        return arranged;
    }

    private int rank(Capability capability)
    {
        int index = keys.indexOf(key(capability));
        return index < 0 ? Integer.MAX_VALUE : index;
    }

    /**
     * The order once two of the arranged capabilities trade places, or this one when either index is off the list.
     */
    public ArmorKeyOrder swapped(List<Capability> arranged, int from, int to)
    {
        if (from < 0 || to < 0 || from >= arranged.size() || to >= arranged.size() || from == to)
            return this;
        var names = new ArrayList<String>();
        for (var capability : arranged)
            names.add(key(capability));
        Collections.swap(names, from, to);
        return new ArmorKeyOrder(names);
    }
}
