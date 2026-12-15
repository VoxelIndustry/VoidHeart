package net.voxelindustry.voidheart.common.recipe;

import com.google.gson.JsonObject;
import lombok.Getter;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.voxelindustry.steamlayer.recipe.RecipeBase;
import net.voxelindustry.steamlayer.recipe.RecipeCallback;
import net.voxelindustry.steamlayer.recipe.ingredient.ItemStackRecipeIngredient;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.setup.VoidHeartRecipes;

import java.util.List;
import java.util.Map;

public class ShatterForgeRecipe extends RecipeBase
{
    @Getter
    private int time;
    @Getter
    private int monolithCount;
    /**
     * Minimum amount of each aspect the incoming beam must carry, in monolith pairs.
     */
    @Getter
    private Map<EssenceType, Integer> aspects = Map.of();
    /**
     * Essence drained from the collectors on completion, split by each aspect's share of the requirement.
     */
    @Getter
    private int draw;
    /**
     * Void energy a working tick draws on a forge that takes power, 0 for a recipe drawing none. An old forge forges it without.
     */
    @Getter
    private long power;

    public ShatterForgeRecipe(Identifier identifier)
    {
        super(VoidHeartRecipes.SHATTER_FORGE_TYPE, identifier);
    }

    public ShatterForgeRecipe(Identifier identifier, ItemLike output, ItemLike input, int time, int monolithCount)
    {
        this(identifier, new ItemStack(output), new ItemStack(input), time, monolithCount);
    }

    public ShatterForgeRecipe(Identifier identifier, ItemStack output, ItemStack input, int time, int monolithCount)
    {
        this(identifier, new ItemStackRecipeIngredient(output, false), new ItemStackRecipeIngredient(input, false), time, monolithCount);
    }

    public ShatterForgeRecipe(Identifier identifier, ItemLike output, ItemLike input, int time, int monolithCount, Map<EssenceType, Integer> aspects, int draw)
    {
        this(identifier, new ItemStack(output), new ItemStack(input), time, monolithCount, aspects, draw);
    }

    public ShatterForgeRecipe(Identifier identifier, ItemStack output, ItemStack input, int time, int monolithCount, Map<EssenceType, Integer> aspects, int draw)
    {
        this(identifier, new ItemStackRecipeIngredient(output, false), new ItemStackRecipeIngredient(input, false), time, monolithCount, aspects, draw);
    }

    public ShatterForgeRecipe(Identifier identifier, ItemStackRecipeIngredient output, ItemStackRecipeIngredient input, int time, int monolithCount)
    {
        this(identifier, output, input, time, monolithCount, Map.of(), 0);
    }

    public ShatterForgeRecipe(Identifier identifier, ItemStackRecipeIngredient output, ItemStackRecipeIngredient input, int time, int monolithCount, Map<EssenceType, Integer> aspects, int draw)
    {
        this(identifier, output, List.of(input), time, monolithCount, aspects, draw, 0);
    }

    /**
     * @param inputs one ingredient for each pillar the forge takes them from, in no order
     */
    public ShatterForgeRecipe(Identifier identifier, ItemStackRecipeIngredient output, List<ItemStackRecipeIngredient> inputs, int time, int monolithCount,
                              Map<EssenceType, Integer> aspects, int draw, long power)
    {
        this(identifier);

        inputs.forEach(input -> addInputs(ItemStack.class, input));
        addOutputs(ItemStack.class, output);

        this.time = time;
        this.monolithCount = monolithCount;
        this.aspects = Map.copyOf(aspects);
        this.draw = draw;
        this.power = power;
    }

    /**
     * @return the ingredients, one to a pillar
     */
    public List<ItemStack> ingredients()
    {
        return getRecipeInputs(ItemStack.class).stream().map(ingredient -> ingredient.getRaw()).toList();
    }

    public int ingredientCount()
    {
        return getRecipeInputs(ItemStack.class).size();
    }

    public int totalAspectRequirement()
    {
        return aspects.values().stream().mapToInt(Integer::intValue).sum();
    }

    public ItemStack getOutput()
    {
        return this.getRecipeOutput(ItemStack.class, 0);
    }

    public RecipeBase onCraft(RecipeCallback onCraft)
    {
        super.onCraft = onCraft;
        return this;
    }

    @Override
    public void fromJson(JsonObject json)
    {
        super.fromJson(json);

        this.time = json.get("time").getAsInt();
        this.monolithCount = json.get("monolithCount").getAsInt();
        this.draw = json.has("draw") ? json.get("draw").getAsInt() : 0;
        this.power = json.has("power") ? json.get("power").getAsLong() : 0;

        this.aspects = RecipeAspects.withLegacyExperience(RecipeAspects.fromJson(json, "shatter forge"), json);
    }

    @Override
    public void toJson(JsonObject json)
    {
        json.addProperty("time", time);
        json.addProperty("monolithCount", monolithCount);
        if (draw != 0)
            json.addProperty("draw", draw);
        if (power != 0)
            json.addProperty("power", power);
        RecipeAspects.toJson(json, aspects);

        super.toJson(json);
    }

    @Override
    public void fromByteBuf(RegistryFriendlyByteBuf buffer)
    {
        super.fromByteBuf(buffer);

        this.time = buffer.readInt();
        this.monolithCount = buffer.readInt();

        this.aspects = RecipeAspects.fromByteBuf(buffer);
        this.draw = buffer.readInt();
        this.power = buffer.readVarLong();
    }

    @Override
    public void toByteBuf(RegistryFriendlyByteBuf buffer)
    {
        super.toByteBuf(buffer);

        buffer.writeInt(time);
        buffer.writeInt(monolithCount);

        RecipeAspects.toByteBuf(buffer, aspects);
        buffer.writeInt(draw);
        buffer.writeVarLong(power);
    }
}
