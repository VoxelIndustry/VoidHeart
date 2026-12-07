package net.voxelindustry.voidheart.common.content.crystal;

import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;

import java.util.List;

/**
 * A bundle broken in the grid into exactly the shards it is worth. Bundles always come off whole, so this is the only way to shards, and it gives the
 * same count every time, so nothing here or in a cradle multiplies crystal. The shards keep the bundle's habit, and a bundle that soaked any taint breaks
 * Fouled, as it does in the world.
 */
public class BundleShatteringRecipe extends CrystalShapelessRecipe
{
    public static final RecipeSerializer<BundleShatteringRecipe> SERIALIZER = serializer(BundleShatteringRecipe::new);

    public BundleShatteringRecipe(Recipe.CommonInfo commonInfo, CraftingRecipe.CraftingBookInfo bookInfo, ItemStackTemplate result, List<Ingredient> ingredients)
    {
        super(commonInfo, bookInfo, result, ingredients);
    }

    @Override
    @SuppressWarnings({ "unchecked", "rawtypes" })
    public RecipeSerializer<ShapelessRecipe> getSerializer()
    {
        return (RecipeSerializer) SERIALIZER;
    }

    @Override
    public ItemStack assemble(CraftingInput input)
    {
        var shards = super.assemble(input);
        for (int slot = 0; slot < input.size(); slot++)
        {
            var stack = input.getItem(slot);
            if (CrystalBundles.bundleOf(stack) != null)
                return CrystalBundles.withHabit(shards, CrystalBundles.soakOf(stack) > 0 ? CrystalHabit.FOULED : CrystalBundles.habitOf(stack));
        }
        return shards;
    }

    public static RecipeOutput writing(RecipeOutput output)
    {
        return writingAs(output, SERIALIZER);
    }
}
