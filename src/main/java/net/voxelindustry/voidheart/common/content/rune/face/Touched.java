package net.voxelindustry.voidheart.common.content.rune.face;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * What a rune of a complex touched when it acted, which every rune its edges point to is aimed at: the creature it went at, the blocks and items it acted on,
 * the point it all happened around, what it carried into the containers at other runes' places, and what it laid before those places.
 */
public record Touched(@Nullable LivingEntity creature, List<BlockPos> blocks, List<ItemEntity> items, Vec3 point, List<Stored> stored, List<Dropped> dropped,
                      boolean carried)
{
    /**
     * Items a rune carried into the container at a place, so the rune there passes on only those, never what else it holds.
     *
     * @param before how many of that item the container held before, so what of them was taken out since is not made up from its own stock
     */
    public record Stored(Carrying.Place place, ItemStack stack, long before)
    {
        public Stored
        {
            stack = stack.copy();
        }
    }

    /**
     * Items a rune laid before a place, what its container had no room for, so the rune there passes them on too, never other items lying there.
     *
     * @param stack what was laid, so they are still found should the item merge with another stack lying there
     * @param since when it was laid among the merges followed, so only those after are followed for it
     */
    public record Dropped(Carrying.Place place, ItemEntity item, ItemStack stack, long since)
    {
        public Dropped
        {
            stack = stack.copy();
        }

        /** Items laid now, as they lie. */
        public Dropped(Carrying.Place place, ItemEntity item)
        {
            this(place, item, item.getItem(), Carrying.order());
        }
    }

    public Touched
    {
        blocks = List.copyOf(blocks);
        items = List.copyOf(items);
        stored = List.copyOf(stored);
        dropped = List.copyOf(dropped);
    }

    public Touched(@Nullable LivingEntity creature, List<BlockPos> blocks, List<ItemEntity> items, Vec3 point)
    {
        this(creature, blocks, items, point, List.of(), List.of(), false);
    }

    public static Touched creature(@Nullable LivingEntity creature, Vec3 point)
    {
        return new Touched(creature, List.of(), List.of(), creature == null ? point : creature.getBoundingBox().getCenter());
    }

    /**
     * What a rune carried along its edges, whose items touched are those it laid down. It counts as a delivery even with nothing kept of it, as when a
     * container took it all without showing it, so no rune downstream reaches for other items in its stead.
     */
    public static Touched carried(List<BlockPos> blocks, Vec3 point, List<Stored> stored, List<Dropped> dropped)
    {
        return new Touched(null, blocks, dropped.stream().map(Dropped::item).toList(), point, stored, dropped, true);
    }

    /** This and what the same rune touched besides, around this one's point. */
    public Touched and(Touched more)
    {
        return new Touched(creature != null ? creature : more.creature, joined(blocks, more.blocks), joined(items, more.items), point,
                joined(stored, more.stored), joined(dropped, more.dropped), carried || more.carried);
    }

    private static <T> List<T> joined(List<T> first, List<T> second)
    {
        var all = new ArrayList<T>(first);
        all.addAll(second);
        return all;
    }
}
