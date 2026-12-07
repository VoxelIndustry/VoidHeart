package net.voxelindustry.voidheart.common.content.crystal;

import com.mojang.datafixers.util.Function4;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.Registry;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.stream.Stream;

/**
 * A shapeless crafting recipe over crystal that minds what the crystal carries: its habit and the taint it soaked. It keeps the vanilla shape on disk,
 * so the recipe book and REI show it as any other.
 */
public abstract class CrystalShapelessRecipe extends ShapelessRecipe
{
    protected final ItemStackTemplate result;
    protected final List<Ingredient>  ingredients;

    protected CrystalShapelessRecipe(Recipe.CommonInfo commonInfo, CraftingRecipe.CraftingBookInfo bookInfo, ItemStackTemplate result, List<Ingredient> ingredients)
    {
        super(commonInfo, bookInfo, result, ingredients);
        this.result = result;
        this.ingredients = ingredients;
    }

    protected static <R extends CrystalShapelessRecipe> RecipeSerializer<R> serializer(
            Function4<Recipe.CommonInfo, CraftingRecipe.CraftingBookInfo, ItemStackTemplate, List<Ingredient>, R> factory)
    {
        MapCodec<R> mapCodec = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Recipe.CommonInfo.MAP_CODEC.forGetter(recipe -> recipe.commonInfo),
                CraftingRecipe.CraftingBookInfo.MAP_CODEC.forGetter(recipe -> recipe.bookInfo),
                ItemStackTemplate.CODEC.fieldOf("result").forGetter(recipe -> recipe.result),
                Ingredient.CODEC.listOf(1, 9).fieldOf("ingredients").forGetter(recipe -> recipe.ingredients)
        ).apply(instance, factory));
        StreamCodec<RegistryFriendlyByteBuf, R> streamCodec = StreamCodec.composite(
                Recipe.CommonInfo.STREAM_CODEC, recipe -> recipe.commonInfo,
                CraftingRecipe.CraftingBookInfo.STREAM_CODEC, recipe -> recipe.bookInfo,
                ItemStackTemplate.STREAM_CODEC, recipe -> recipe.result,
                Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list()), recipe -> recipe.ingredients,
                factory);
        return new RecipeSerializer<>(mapCodec, streamCodec);
    }

    /**
     * For datagen: an output that writes the shapeless recipes saved to it through the given serializer, since both share one shape on disk.
     */
    protected static RecipeOutput writingAs(RecipeOutput output, RecipeSerializer<? extends CrystalShapelessRecipe> serializer)
    {
        return new RecipeOutput()
        {
            @Override
            public void accept(ResourceKey<Recipe<?>> id, Recipe<?> recipe, @Nullable AdvancementHolder advancement)
            {
                if (!(recipe instanceof ShapelessRecipe shapeless))
                    throw new IllegalArgumentException("Only shapeless recipes are written as crystal recipes: " + id);
                var json = ShapelessRecipe.MAP_CODEC.codec().encodeStart(JsonOps.INSTANCE, shapeless).getOrThrow();
                output.accept(id, serializer.codec().codec().parse(JsonOps.INSTANCE, json).getOrThrow(), advancement);
            }

            @Override
            public Advancement.Builder advancement()
            {
                return output.advancement();
            }

            @Override
            public <S> HolderGetter<S> lookup(ResourceKey<? extends Registry<? extends S>> key)
            {
                return output.lookup(key);
            }

            @Override
            @SuppressWarnings("deprecation")
            public <S> Stream<Holder.Reference<S>> listContextElements(ResourceKey<? extends Registry<? extends S>> key)
            {
                return output.listContextElements(key);
            }
        };
    }
}
