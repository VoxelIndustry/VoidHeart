package net.voxelindustry.voidheart.common.content.crystal;

import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Set;

/**
 * Loose shards bound by hand into a plain bundle, at a loss the cradle never takes: the early way to a bundle of the size a machine asks for. Only plain
 * crystal binds. A habit would be lost or, for Fouled crystal, washed out, which only scouring may do.
 */
public class ShardBindingRecipe extends CrystalShapelessRecipe
{
    /**
     * The crystals a void network is built from, taught with Void Current. Memoriam is found only below, after it, and waits for the cradle.
     */
    public static final Set<CrystalKind> BINDS = Set.of(CrystalKind.AZURIUM, CrystalKind.RUBRUM);

    public static final RecipeSerializer<ShardBindingRecipe> SERIALIZER = serializer(ShardBindingRecipe::new);

    public ShardBindingRecipe(Recipe.CommonInfo commonInfo, CraftingRecipe.CraftingBookInfo bookInfo, ItemStackTemplate result, List<Ingredient> ingredients)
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
    public boolean matches(CraftingInput input, Level level)
    {
        for (int slot = 0; slot < input.size(); slot++)
        {
            var stack = input.getItem(slot);
            if (CrystalBundles.habitOf(stack).isHabit() || CrystalBundles.soakOf(stack) > 0)
                return false;
        }
        return super.matches(input, level);
    }

    public static RecipeOutput writing(RecipeOutput output)
    {
        return writingAs(output, SERIALIZER);
    }
}
