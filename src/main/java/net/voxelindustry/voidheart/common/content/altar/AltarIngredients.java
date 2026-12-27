package net.voxelindustry.voidheart.common.content.altar;

import net.minecraft.world.item.ItemStack;
import net.voxelindustry.steamlayer.recipe.ingredient.RecipeIngredient;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.recipe.AltarRecipe;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartRecipes;

import java.util.List;
import java.util.stream.Stream;

/**
 * Whether an item laid on a pillar is what a rite waits on. Recipes name a bundle as the bare item, and a bundle grown in a cradle carries the marks of its
 * growth (a plain habit, what it soaked, where it grew), which don't change what it is for a rite that doesn't ask for them. A rite that does ask for a habit, such as a Fouled
 * bundle, still takes only that one.
 */
public final class AltarIngredients
{
    private AltarIngredients()
    {
    }

    /**
     * @param laid   what lies on a pillar
     * @param wanted what the rite waits on
     */
    public static boolean accepts(ItemStack laid, ItemStack wanted)
    {
        if (ItemStack.isSameItemSameComponents(laid, wanted))
            return true;
        // A Core made at the altar serves wherever one taken from a Dragoon is asked for
        if (wanted.is(VoidHeartItems.KERNACIAN_CORE) && laid.is(VoidHeartItems.SYNTHETIC_KERNACIAN_CORE))
            return true;
        if (laid.isEmpty() || wanted.isEmpty() || !ItemStack.isSameItem(laid, wanted))
            return false;
        return ItemStack.isSameItemSameComponents(withoutGrowthMarks(laid, wanted), wanted);
    }

    /**
     * What a pillar may hold for a rite that waits on this, what it names first.
     */
    public static List<ItemStack> choices(ItemStack wanted)
    {
        return wanted.is(VoidHeartItems.KERNACIAN_CORE) ? List.of(wanted, new ItemStack(VoidHeartItems.SYNTHETIC_KERNACIAN_CORE, wanted.getCount())) : List.of(wanted);
    }

    /**
     * Every rite taking this catalyst. A rite naming its catalyst with exact components, such as the Grudge Ward around a Wrung bundle, is found for a
     * grown one too, though the bundle also carries where it grew.
     */
    public static Stream<AltarRecipe> recipesFor(ItemStack catalyst)
    {
        var found = VoidHeartRecipes.ALTAR_CATEGORY.findRecipes(catalyst);
        var plain = withoutGrowthMarks(catalyst, ItemStack.EMPTY);
        if (ItemStack.isSameItemSameComponents(plain, catalyst))
            return found;
        return Stream.concat(found, VoidHeartRecipes.ALTAR_CATEGORY.findRecipes(plain)).distinct();
    }

    /**
     * Whether a rite's catalyst ingredient takes this stack, marks of growth aside.
     */
    public static boolean catalystMatches(RecipeIngredient<ItemStack> ingredient, ItemStack catalyst)
    {
        return ingredient.match(catalyst) || ingredient.match(withoutGrowthMarks(catalyst, ItemStack.EMPTY));
    }

    /**
     * The laid stack without the marks of growth the wanted one doesn't carry itself, a crystal's or the temper of a glebe's sap.
     */
    private static ItemStack withoutGrowthMarks(ItemStack laid, ItemStack wanted)
    {
        var plain = laid.copy();
        if (!wanted.has(VoidHeartDataComponents.CRYSTAL_HABIT) && plain.get(VoidHeartDataComponents.CRYSTAL_HABIT) == CrystalHabit.PLAIN)
            plain.remove(VoidHeartDataComponents.CRYSTAL_HABIT);
        if (!wanted.has(VoidHeartDataComponents.CRYSTAL_SOAK))
            plain.remove(VoidHeartDataComponents.CRYSTAL_SOAK);
        if (!wanted.has(VoidHeartDataComponents.CRYSTAL_PLACE))
            plain.remove(VoidHeartDataComponents.CRYSTAL_PLACE);
        if (!wanted.has(GlebeContent.SAP_TEMPER))
            plain.remove(GlebeContent.SAP_TEMPER);
        return plain;
    }
}
