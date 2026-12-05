package net.voxelindustry.voidheart.common.recipe;

import com.google.gson.JsonObject;
import lombok.Getter;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.steamlayer.recipe.RecipeBase;
import net.voxelindustry.steamlayer.recipe.RecipeCallback;
import net.voxelindustry.steamlayer.recipe.ingredient.ItemTagRecipeIngredient;
import net.voxelindustry.steamlayer.recipe.ingredient.RecipeIngredient;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.setup.VoidHeartRecipes;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

public class AltarRecipe extends RecipeBase
{
    @Getter
    private int time;
    /**
     * Experience points drained from the nearby experience skulls once every ingredient is eaten, least filled first.
     */
    @Getter
    private int experience;
    /**
     * Essence drunk through the relays reaching the altar once every ingredient is eaten, before any experience.
     */
    @Getter
    private Map<EssenceType, Integer> aspects = Map.of();

    /** What a catalyst must be for a recipe, by its id, beyond matching the recipe's first input, such as a slate whose rune the body can carry. */
    private static final Map<Identifier, Predicate<ItemStack>> CATALYST_RULES = new ConcurrentHashMap<>();

    /**
     * Sets what a catalyst must be for the recipe of this id to run on it, beyond matching its first input.
     */
    public static void catalystRule(Identifier recipe, Predicate<ItemStack> rule)
    {
        CATALYST_RULES.put(recipe, rule);
    }

    public AltarRecipe(Identifier identifier)
    {
        super(VoidHeartRecipes.ALTAR_TYPE, identifier);
    }

    /**
     * @param output a fixed stack, or an {@link net.voxelindustry.steamlayer.recipe.ingredient.ItemStackTransformIngredient} made from the catalyst
     */
    @SafeVarargs
    public AltarRecipe(Identifier identifier, RecipeIngredient<ItemStack> output, RecipeIngredient<ItemStack> catalyst, int time, RecipeIngredient<ItemStack>... ingredients)
    {
        this(identifier);

        addInputs(ItemStack.class, catalyst, ingredients);
        addOutputs(ItemStack.class, output);

        this.time = time;
    }

    /**
     * Recipe without an output, its effect is given by an onCraft callback.
     */
    @SafeVarargs
    public AltarRecipe(Identifier identifier, RecipeIngredient<ItemStack> catalyst, int time, RecipeIngredient<ItemStack>... ingredients)
    {
        this(identifier);

        addInputs(ItemStack.class, catalyst, ingredients);

        this.time = time;
    }

    /**
     * What the altar gives back for this catalyst: the fixed output, or the catalyst itself transformed.
     */
    public ItemStack resultFor(ItemStack catalyst)
    {
        return getRecipeOutput(ItemStack.class, 0, List.of(catalyst));
    }

    /**
     * A recipe that transforms its catalyst has nothing to do when the catalyst already is its result, such as a sin infused into a weapon of that sin, nor
     * on a catalyst its rule refuses.
     */
    public boolean changes(ItemStack catalyst)
    {
        var rule = CATALYST_RULES.get(getId());
        if (rule != null && !rule.test(catalyst))
            return false;
        if (!hasTransformingOutput())
            return true;
        return !ItemStack.matches(resultFor(catalyst), catalyst);
    }

    /**
     * Whether the catalyst is matched by a tag rather than by one item.
     */
    public boolean hasTagCatalyst()
    {
        var inputs = getRecipeInputs(ItemStack.class);
        return !inputs.isEmpty() && inputs.getFirst() instanceof ItemTagRecipeIngredient;
    }

    /**
     * Whether the recipe asks for one exact catalyst carrying components, rather than an item however it is.
     */
    public boolean hasComponentCatalyst()
    {
        var inputs = getRecipeInputs(ItemStack.class);
        return !inputs.isEmpty() && !(inputs.getFirst() instanceof ItemTagRecipeIngredient) && !inputs.getFirst().getRaw().getComponentsPatch().isEmpty();
    }

    /**
     * Every catalyst the recipe takes, one stack each, for displays.
     */
    public List<ItemStack> catalystChoices()
    {
        var inputs = getRecipeInputs(ItemStack.class);
        if (inputs.isEmpty())
            return List.of();
        if (inputs.getFirst() instanceof ItemTagRecipeIngredient tag)
            return tag.getMatchingStacks();
        return List.of(inputs.getFirst().getRaw());
    }

    /**
     * The result for each of {@link #catalystChoices()}, in the same order, so a display cycles both together.
     */
    public List<ItemStack> resultChoices()
    {
        if (!hasOutputType(ItemStack.class))
            return List.of();
        return catalystChoices().stream().map(this::resultFor).toList();
    }

    public AltarRecipe withExperience(int experience)
    {
        this.experience = experience;
        return this;
    }

    public AltarRecipe withAspects(Map<EssenceType, Integer> aspects)
    {
        this.aspects = Map.copyOf(aspects);
        return this;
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
        this.experience = json.has("experience") ? json.get("experience").getAsInt() : 0;
        this.aspects = RecipeAspects.fromJson(json, "altar");
    }

    @Override
    public void toJson(JsonObject json)
    {
        json.addProperty("time", time);
        if (experience != 0)
            json.addProperty("experience", experience);
        RecipeAspects.toJson(json, aspects);

        super.toJson(json);
    }

    @Override
    public void fromByteBuf(RegistryFriendlyByteBuf buffer)
    {
        super.fromByteBuf(buffer);

        this.time = buffer.readInt();
        this.experience = buffer.readInt();
        this.aspects = RecipeAspects.fromByteBuf(buffer);
    }

    @Override
    public void toByteBuf(RegistryFriendlyByteBuf buffer)
    {
        super.toByteBuf(buffer);

        buffer.writeInt(time);
        buffer.writeInt(experience);
        RecipeAspects.toByteBuf(buffer, aspects);
    }
}
