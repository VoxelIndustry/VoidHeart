package net.voxelindustry.voidheart.common.content.research;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.function.ToIntFunction;

/**
 * Items a research of the fourth tier asks besides its insights, taken from the player's inventory when it is revealed. Only what the deepest of the void
 * gives can pay them, so they gate a research the way a price in insights cannot.
 *
 * @param item  what is offered
 * @param count how many of it
 */
public record Offering(Identifier item, int count)
{
    public static final Codec<Offering> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.fieldOf("item").forGetter(Offering::item),
            Codec.intRange(1, 64).optionalFieldOf("count", 1).forGetter(Offering::count)
    ).apply(instance, Offering::new));
    public static final Codec<List<Offering>> LIST_CODEC = CODEC.listOf().validate(Offering::distinct);

    private static DataResult<List<Offering>> distinct(List<Offering> offerings)
    {
        var items = new HashSet<Identifier>();
        for (var offering : offerings)
        {
            if (!items.add(offering.item()))
                return DataResult.error(() -> "Offering " + offering.item() + " is listed more than once, give it one entry with the whole count");
        }
        return DataResult.success(offerings);
    }

    /** The offerings not yet covered by what is held, each with how many are still missing. */
    public static List<Offering> lacking(List<Offering> offerings, ToIntFunction<Identifier> held)
    {
        var lacking = new ArrayList<Offering>();
        for (var offering : offerings)
        {
            int missing = offering.count() - held.applyAsInt(offering.item());
            if (missing > 0)
                lacking.add(new Offering(offering.item(), missing));
        }
        return lacking;
    }

    /** Whether this inventory holds every offering. */
    public static boolean carried(Inventory inventory, List<Offering> offerings)
    {
        return lacking(offerings, item -> held(inventory, item)).isEmpty();
    }

    /** How many of this item the inventory holds, anywhere in it. */
    public static int held(Inventory inventory, Identifier item)
    {
        if (!BuiltInRegistries.ITEM.containsKey(item))
            return 0;
        var wanted = BuiltInRegistries.ITEM.getValue(item);
        int count = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++)
        {
            var stack = inventory.getItem(slot);
            if (stack.is(wanted))
                count += stack.getCount();
        }
        return count;
    }

    /** Takes every offering out of the inventory. Only called once {@link #carried} said they are all there. */
    public static void take(Inventory inventory, List<Offering> offerings)
    {
        for (var offering : offerings)
        {
            var wanted = BuiltInRegistries.ITEM.getValue(offering.item());
            int left = offering.count();
            for (int slot = 0; slot < inventory.getContainerSize() && left > 0; slot++)
            {
                var stack = inventory.getItem(slot);
                if (!stack.is(wanted))
                    continue;
                int taken = Math.min(left, stack.getCount());
                stack.shrink(taken);
                left -= taken;
            }
        }
        inventory.setChanged();
    }

    /** One of the item, to show it. */
    public ItemStack shown()
    {
        return BuiltInRegistries.ITEM.containsKey(item) ? new ItemStack(BuiltInRegistries.ITEM.getValue(item), count) : ItemStack.EMPTY;
    }
}
