package net.voxelindustry.voidheart.common.content.works;

import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.hoard.PocketHoard;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Picks a recipe's ingredients out of a hoard: for each ingredient, the first option the hoard still holds enough of once the earlier ingredients are
 * counted out.
 */
final class Ingredients
{
    private Ingredients()
    {
    }

    /**
     * @return the kind and count taken for each ingredient, in the recipe's order, or null when the hoard falls short
     */
    static @Nullable List<WorksRecipe.Stack<ItemVariant>> plan(WorksRecipe<ItemVariant> recipe, PocketHoard.Hoard hoard)
    {
        return plan(recipe, hoard, Map.of());
    }

    /**
     * @param held what of the hoard is spoken for, such as the blocks a rebuild waits to lay, and is never picked
     */
    static @Nullable List<WorksRecipe.Stack<ItemVariant>> plan(WorksRecipe<ItemVariant> recipe, PocketHoard.Hoard hoard, Map<ItemVariant, Long> held)
    {
        return pick(recipe, hoard::count, held);
    }

    static @Nullable List<WorksRecipe.Stack<ItemVariant>> plan(WorksRecipe<ItemVariant> recipe, Stock<ItemVariant> stock)
    {
        return pick(recipe, stock::count, Map.of());
    }

    /**
     * The first option of each ingredient that what is had, less what is held, covers.
     *
     * @return the kind and count taken for each ingredient, in the recipe's order, or null when it falls short
     */
    static <K> @Nullable List<WorksRecipe.Stack<K>> pick(WorksRecipe<K> recipe, java.util.function.ToLongFunction<K> has, Map<K, Long> held)
    {
        var counted = new HashMap<K, Long>();
        var picks = new ArrayList<WorksRecipe.Stack<K>>();
        for (var ingredient : recipe.inputs())
        {
            WorksRecipe.Stack<K> pick = null;
            for (var option : ingredient.options())
            {
                if (spare(has.applyAsLong(option), held.getOrDefault(option, 0L)) - counted.getOrDefault(option, 0L) >= ingredient.count())
                {
                    pick = new WorksRecipe.Stack<>(option, ingredient.count());
                    break;
                }
            }
            if (pick == null)
                return null;
            counted.merge(pick.item(), pick.count(), Long::sum);
            picks.add(pick);
        }
        return picks;
    }

    /**
     * For a recipe of one ingredient, such as a smelting recipe: the option the hoard holds most of, and how many crafts of it can start together in one
     * stack, up to most.
     *
     * @return null when the hoard holds too little of every option, or most is below one
     */
    static @Nullable WorksRecipe.Stack<ItemVariant> batch(WorksRecipe<ItemVariant> recipe, PocketHoard.Hoard hoard, long most)
    {
        return batch(recipe, hoard, Map.of(), most);
    }

    static @Nullable WorksRecipe.Stack<ItemVariant> batch(WorksRecipe<ItemVariant> recipe, PocketHoard.Hoard hoard, Map<ItemVariant, Long> held, long most)
    {
        return batch(recipe, Stock.holding(Drawing.of(hoard), held), most);
    }

    static @Nullable WorksRecipe.Stack<ItemVariant> batch(WorksRecipe<ItemVariant> recipe, Stock<ItemVariant> stock, long most)
    {
        if (most < 1 || recipe.inputs().size() != 1)
            return null;
        var ingredient = recipe.inputs().getFirst();
        var each = Math.max(1, ingredient.count());
        WorksRecipe.Stack<ItemVariant> best = null;
        for (var option : ingredient.options())
        {
            var crafts = stock.count(option) / each;
            if (crafts > 0 && (best == null || crafts > best.count()))
                best = new WorksRecipe.Stack<>(option, crafts);
        }
        if (best == null)
            return null;
        // As many crafts as one stack of the input holds, and as one stack of each result takes, since the furnace holds one of each
        var perStack = (long) Math.max(1, best.item().toStack().getMaxStackSize() / each);
        for (var output : recipe.outputs())
            perStack = Math.min(perStack, Math.max(1, output.item().toStack().getMaxStackSize() / Math.max(1, output.count())));
        return new WorksRecipe.Stack<>(best.item(), Math.min(Math.min(best.count(), most), perStack));
    }

    /**
     * Takes the crafts {@link #batch} finds out of the hoard, as one stack.
     */
    static List<ItemStack> takeBatch(WorksRecipe<ItemVariant> recipe, PocketHoard.Hoard hoard, Map<ItemVariant, Long> held, int crafts)
    {
        return takeBatch(recipe, Stock.holding(Drawing.of(hoard), held), crafts);
    }

    static List<ItemStack> takeBatch(WorksRecipe<ItemVariant> recipe, Stock<ItemVariant> stock, int crafts)
    {
        var stacks = new ArrayList<ItemStack>();
        var pick = batch(recipe, stock, crafts);
        if (pick == null)
            return stacks;
        var taken = stock.extract(pick.item(), pick.count() * Math.max(1, recipe.inputs().getFirst().count()));
        stacks.add(pick.item().toStack((int) taken));
        return stacks;
    }

    /** What may be used of what is had, once what is held back is set aside. */
    static long spare(long has, long held)
    {
        return Math.max(0, has - held);
    }

    static long count(List<WorksRecipe.Stack<ItemVariant>> picks)
    {
        return picks.stream().mapToLong(WorksRecipe.Stack::count).sum();
    }

    static long items(List<ItemStack> stacks)
    {
        return stacks.stream().mapToLong(ItemStack::getCount).sum();
    }

    /**
     * Takes the ingredients out of the hoard, one stack per ingredient in the recipe's order. Call only after {@link #plan} found them all.
     */
    static List<ItemStack> take(WorksRecipe<ItemVariant> recipe, PocketHoard.Hoard hoard, Map<ItemVariant, Long> held)
    {
        return take(recipe, Stock.holding(Drawing.of(hoard), held));
    }

    /**
     * Takes the ingredients out of the stock, one stack per ingredient in the recipe's order. Call only after {@link #plan} found them all.
     */
    static List<ItemStack> take(WorksRecipe<ItemVariant> recipe, Stock<ItemVariant> stock)
    {
        var picks = plan(recipe, stock);
        var stacks = new ArrayList<ItemStack>();
        if (picks == null)
            return stacks;
        for (var pick : picks)
        {
            var taken = stock.extract(pick.item(), pick.count());
            stacks.add(pick.item().toStack((int) taken));
        }
        return stacks;
    }
}
