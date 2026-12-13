package net.voxelindustry.voidheart.common.content.altar;

import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;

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
        if (laid.isEmpty() || wanted.isEmpty() || !ItemStack.isSameItem(laid, wanted))
            return false;
        return ItemStack.isSameItemSameComponents(withoutGrowthMarks(laid, wanted), wanted);
    }

    /**
     * The laid stack without the marks of growth the wanted one doesn't carry itself.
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
        return plain;
    }
}
