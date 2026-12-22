package net.voxelindustry.voidheart.common.content.research;

import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import net.voxelindustry.steamlayer.recipe.ingredient.ItemStackTransformIngredient;
import net.voxelindustry.steamlayer.recipe.ingredient.ItemTagRecipeIngredient;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.recipe.AltarRecipe;
import net.voxelindustry.voidheart.common.recipe.AthanorRecipe;
import net.voxelindustry.voidheart.common.recipe.ShatterForgeRecipe;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * A recipe told plainly, for the repository's pages: recipes only exist on the server, so what a page shows of them is sent over when the screen opens.
 *
 * @param inputs     for the altar, what goes on the altar itself comes first, and for the athanor the base set in its core, then one reagent per crucible
 * @param output     empty for a rite that makes no item
 * @param monoliths  monolith pairs a forge needs for it, 0 elsewhere
 * @param research   the research that locks it, if any
 * @param pattern      the cells of a shaped crafting recipe, row by row, empty for a recipe with no shape
 * @param patternWidth how many of those cells make a row, 0 for a recipe with no shape
 * @param aspects      essence of each aspect, by id, the athanor's intake gathers before the brew starts or the altar drinks through its relays
 * @param rite         for an altar rite that changes what is laid on the altar rather than making an item, which rite it is and all it takes
 */
public record RecipeSheet(Kind kind, List<Part> inputs, Optional<Part> output, int monoliths, Optional<Identifier> research,
                          List<Optional<Identifier>> pattern, int patternWidth, Map<Identifier, Integer> aspects, Optional<Rite> rite)
{
    private static final int GRID = 3;

    public RecipeSheet(Kind kind, List<Part> inputs, Optional<Part> output, int monoliths, Optional<Identifier> research)
    {
        this(kind, inputs, output, monoliths, research, List.of(), 0);
    }

    public RecipeSheet(Kind kind, List<Part> inputs, Optional<Part> output, int monoliths, Optional<Identifier> research,
                       List<Optional<Identifier>> pattern, int patternWidth)
    {
        this(kind, inputs, output, monoliths, research, pattern, patternWidth, Map.of());
    }

    public RecipeSheet(Kind kind, List<Part> inputs, Optional<Part> output, int monoliths, Optional<Identifier> research,
                       List<Optional<Identifier>> pattern, int patternWidth, Map<Identifier, Integer> aspects)
    {
        this(kind, inputs, output, monoliths, research, pattern, patternWidth, aspects, Optional.empty());
    }

    public enum Kind
    {
        ALTAR,
        FORGE,
        CRAFTING,
        ATHANOR,
        /** The smithing table's upgrade: the template, the base and the addition, in the table's order. */
        SMITHING
    }

    /**
     * @param components what sets the item apart from a plain one, such as the temper of a glebe's sap
     */
    public record Part(Identifier item, int count, DataComponentPatch components)
    {
        public Part(Identifier item, int count)
        {
            this(item, count, DataComponentPatch.EMPTY);
        }

        public ItemStack stack()
        {
            return new ItemStack(BuiltInRegistries.ITEM.wrapAsHolder(BuiltInRegistries.ITEM.getValue(item)), count, components);
        }

        static final StreamCodec<RegistryFriendlyByteBuf, Part> STREAM_CODEC = StreamCodec.composite(
                Identifier.STREAM_CODEC, Part::item,
                ByteBufCodecs.VAR_INT, Part::count,
                DataComponentPatch.STREAM_CODEC, Part::components,
                Part::new);
    }

    /**
     * A rite that leaves what is laid on the altar the same item, changed: shown from its research rather than from an item's page.
     *
     * @param recipe    the rite's recipe, which names it
     * @param catalysts every item the altar takes for it, in the order they are shown
     */
    public record Rite(Identifier recipe, List<Identifier> catalysts)
    {
        static final StreamCodec<RegistryFriendlyByteBuf, Rite> STREAM_CODEC = StreamCodec.composite(
                Identifier.STREAM_CODEC, Rite::recipe,
                Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()), Rite::catalysts,
                Rite::new);
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, RecipeSheet> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(index -> Kind.values()[index], Kind::ordinal), RecipeSheet::kind,
            Part.STREAM_CODEC.apply(ByteBufCodecs.list()), RecipeSheet::inputs,
            ByteBufCodecs.optional(Part.STREAM_CODEC), RecipeSheet::output,
            ByteBufCodecs.VAR_INT, RecipeSheet::monoliths,
            ByteBufCodecs.optional(Identifier.STREAM_CODEC), RecipeSheet::research,
            ByteBufCodecs.optional(Identifier.STREAM_CODEC).apply(ByteBufCodecs.list()), RecipeSheet::pattern,
            ByteBufCodecs.VAR_INT, RecipeSheet::patternWidth,
            ByteBufCodecs.map(LinkedHashMap::new, Identifier.STREAM_CODEC, ByteBufCodecs.VAR_INT), sheet -> new LinkedHashMap<>(sheet.aspects()),
            ByteBufCodecs.optional(Rite.STREAM_CODEC), RecipeSheet::rite,
            RecipeSheet::new);

    private static Part partOf(ItemStack stack)
    {
        return new Part(BuiltInRegistries.ITEM.getKey(stack.getItem()), stack.getCount());
    }

    public static List<RecipeSheet> collect(MinecraftServer server)
    {
        var registries = server.registryAccess();
        var sheets = new ArrayList<RecipeSheet>();
        var withPages = Knowledge.tree(registries).values().stream().flatMap(node -> java.util.stream.Stream.concat(node.unlocks().stream(), node.pages().stream()))
                .collect(Collectors.toSet());

        // A category only lists the recipes added to it in code, those loaded from data are found in the game's recipes
        for (var holder : server.getRecipeManager().getRecipes())
        {
            var research = Knowledge.researchNaming(registries, holder.id().identifier());
            if (holder.value() instanceof AltarRecipe recipe)
                sheets.add(steamLayerSheet(Kind.ALTAR, recipe, 0, research).withAspects(recipe.getAspects()).withRite(riteOf(holder.id().identifier(), recipe)));
            else if (holder.value() instanceof ShatterForgeRecipe recipe)
                sheets.add(steamLayerSheet(Kind.FORGE, recipe, recipe.getMonolithCount(), research));
            else if (holder.value() instanceof AthanorRecipe recipe)
                sheets.add(athanorSheet(recipe, research));
            else if (holder.value() instanceof CraftingRecipe recipe)
                craftingSheet(server, recipe, research).filter(sheet -> withPages.contains(sheet.output().map(Part::item).orElse(null))).ifPresent(sheets::add);
            else if (holder.value() instanceof SmithingTransformRecipe recipe)
                smithingSheet(server, recipe, research).filter(sheet -> withPages.contains(sheet.output().map(Part::item).orElse(null))).ifPresent(sheets::add);
        }
        return sheets;
    }

    private RecipeSheet withAspects(Map<EssenceType, Integer> drunk)
    {
        var byId = new LinkedHashMap<Identifier, Integer>();
        drunk.entrySet().stream()
                .sorted(Map.Entry.comparingByKey(Comparator.comparing(type -> type.identifier().toString())))
                .forEach(entry -> byId.put(entry.getKey().identifier(), entry.getValue()));
        return new RecipeSheet(kind, inputs, output, monoliths, research, pattern, patternWidth, byId, rite);
    }

    private RecipeSheet withRite(Optional<Rite> rite)
    {
        return new RecipeSheet(kind, inputs, output, monoliths, research, pattern, patternWidth, aspects, rite);
    }

    /** A rite whose output keeps the item laid on the altar, only changing it, along with every item that altar slot takes. */
    private static Optional<Rite> riteOf(Identifier id, AltarRecipe recipe)
    {
        var outputs = recipe.getRecipeOutputs(ItemStack.class);
        if (outputs.size() != 1 || !(outputs.getFirst() instanceof ItemStackTransformIngredient transform) || transform.getItem() != null)
            return Optional.empty();

        var altar = recipe.getRecipeInputs(ItemStack.class).getFirst();
        var catalysts = altar instanceof ItemTagRecipeIngredient tag ? tag.getMatchingStacks() : List.of(altar.getRaw());
        return Optional.of(new Rite(id, catalysts.stream().map(stack -> BuiltInRegistries.ITEM.getKey(stack.getItem())).distinct().toList()));
    }

    private static RecipeSheet steamLayerSheet(Kind kind, net.voxelindustry.steamlayer.recipe.RecipeBase recipe, int monoliths, Optional<Identifier> research)
    {
        var rawInputs = recipe.getRecipeInputs(ItemStack.class).stream().map(ingredient -> ingredient.getRaw()).toList();
        var inputs = rawInputs.stream().map(RecipeSheet::partOf).toList();
        // An output made from the catalyst is shown made from the first catalyst the recipe takes
        var result = recipe.hasOutputType(ItemStack.class) ? recipe.getRecipeOutput(ItemStack.class, 0, rawInputs) : ItemStack.EMPTY;
        var output = result.isEmpty() ? Optional.<Part>empty() : Optional.of(partOf(result));
        return new RecipeSheet(kind, merged(inputs, kind == Kind.ALTAR ? 1 : 0), output, monoliths, research);
    }

    /**
     * Each crucible holds one reagent, so the same reagent twice stays two crucibles rather than one count.
     */
    private static RecipeSheet athanorSheet(AthanorRecipe recipe, Optional<Identifier> research)
    {
        var inputs = recipe.getRecipeInputs(ItemStack.class).stream().map(ingredient -> ingredient.getRaw())
                .map(stack -> new Part(BuiltInRegistries.ITEM.getKey(stack.getItem()), stack.getCount(), stack.getComponentsPatch())).toList();
        var output = recipe.getOutput();
        // Ordered by name, so the same recipe reads the same on every page
        var aspects = new LinkedHashMap<Identifier, Integer>();
        recipe.getAspects().entrySet().stream()
                .sorted(Map.Entry.comparingByKey(java.util.Comparator.comparing(type -> type.identifier().toString())))
                .forEach(entry -> aspects.put(entry.getKey().identifier(), entry.getValue()));
        return new RecipeSheet(Kind.ATHANOR, inputs, output.isEmpty() ? Optional.empty() : Optional.of(partOf(output)), 0, research, List.of(), 0, aspects);
    }

    private static Optional<RecipeSheet> craftingSheet(MinecraftServer server, CraftingRecipe recipe, Optional<Identifier> research)
    {
        var inputs = new ArrayList<Part>();
        for (var ingredient : recipe.placementInfo().ingredients())
            ingredient.items().findFirst().ifPresent(item -> inputs.add(new Part(BuiltInRegistries.ITEM.getKey(item.value()), 1)));

        var displays = recipe.display();
        if (displays.isEmpty())
            return Optional.empty();

        var result = displays.getFirst().result().resolveForFirstStack(SlotDisplayContext.fromLevel(server.overworld()));
        var pattern = new ArrayList<Optional<Identifier>>();
        int patternWidth = 0;
        if (recipe instanceof ShapedRecipe shaped)
        {
            patternWidth = shaped.getWidth();
            for (var cell : shaped.getIngredients())
                pattern.add(cell.flatMap(ingredient -> ingredient.items().findFirst()).map(item -> BuiltInRegistries.ITEM.getKey(item.value())));
        }
        return Optional.of(new RecipeSheet(Kind.CRAFTING, merged(inputs, 0), result.isEmpty() ? Optional.empty() : Optional.of(partOf(result)), 0, research, pattern, patternWidth));
    }

    /**
     * An upgrade at the smithing table, its three slots kept apart and in order, an empty one left out.
     */
    private static Optional<RecipeSheet> smithingSheet(MinecraftServer server, SmithingTransformRecipe recipe, Optional<Identifier> research)
    {
        var inputs = java.util.stream.Stream.of(recipe.templateIngredient(), Optional.of(recipe.baseIngredient()), recipe.additionIngredient())
                .flatMap(Optional::stream)
                .flatMap(ingredient -> ingredient.items().findFirst().stream())
                .map(item -> new Part(BuiltInRegistries.ITEM.getKey(item.value()), 1))
                .toList();

        var displays = recipe.display();
        if (displays.isEmpty() || inputs.isEmpty())
            return Optional.empty();
        var result = displays.getFirst().result().resolveForFirstStack(SlotDisplayContext.fromLevel(server.overworld()));
        return result.isEmpty() ? Optional.empty() : Optional.of(new RecipeSheet(Kind.SMITHING, inputs, Optional.of(partOf(result)), 0, research));
    }

    /**
     * The same item named several times becomes one count, past the first few inputs that are held apart.
     */
    private static List<Part> merged(List<Part> parts, int keptApart)
    {
        var merged = new ArrayList<>(parts.subList(0, Math.min(keptApart, parts.size())));
        var counts = new LinkedHashMap<Identifier, Integer>();
        for (var part : parts.subList(Math.min(keptApart, parts.size()), parts.size()))
            counts.merge(part.item(), part.count(), Integer::sum);
        counts.forEach((item, count) -> merged.add(new Part(item, count)));
        return merged;
    }

    /**
     * The nine cells of a crafting table with the pattern in their middle, empty for a recipe with no shape.
     */
    public List<Optional<Identifier>> gridCells()
    {
        if (patternWidth <= 0)
            return List.of();

        var cells = new ArrayList<Optional<Identifier>>(GRID * GRID);
        for (int index = 0; index < GRID * GRID; index++)
            cells.add(Optional.empty());

        int height = pattern.size() / patternWidth;
        int left = (GRID - patternWidth) / 2;
        int top = (GRID - height) / 2;
        for (int index = 0; index < pattern.size(); index++)
            cells.set((top + index / patternWidth) * GRID + left + index % patternWidth, pattern.get(index));
        return cells;
    }

    /**
     * The sheets a page about this item may show as how it is made: a recipe a research still locks stays hidden until that research is done.
     */
    public static List<RecipeSheet> making(List<RecipeSheet> sheets, Identifier item, List<Identifier> completed)
    {
        // Two recipes that read the same on a page (one wanting a habit of bundle the page can't show) are one card, whichever research teaches them
        var seen = new HashSet<RecipeSheet>();
        return sheets.stream()
                .filter(sheet -> sheet.output().filter(output -> output.item().equals(item)).isPresent())
                .filter(sheet -> sheet.research().isEmpty() || completed.contains(sheet.research().get()))
                .filter(sheet -> seen.add(new RecipeSheet(sheet.kind, sheet.inputs, sheet.output, sheet.monoliths, Optional.empty(), sheet.pattern, sheet.patternWidth, sheet.aspects, sheet.rite)))
                .toList();
    }

    /**
     * The rites a research teaches that change what is laid on the altar, which no item's page shows, in the order the research names them.
     */
    public static List<RecipeSheet> ritesOf(List<RecipeSheet> sheets, Identifier research, List<Identifier> recipes)
    {
        return sheets.stream()
                .filter(sheet -> sheet.rite().isPresent() && sheet.research().filter(research::equals).isPresent())
                .sorted(Comparator.comparingInt(sheet -> recipes.indexOf(sheet.rite().get().recipe())))
                .toList();
    }

    /**
     * Whether something about making this item is still hidden behind a research.
     */
    public static boolean hasLockedMaking(List<RecipeSheet> sheets, Identifier item, List<Identifier> completed)
    {
        return sheets.stream()
                .filter(sheet -> sheet.output().filter(output -> output.item().equals(item)).isPresent())
                .anyMatch(sheet -> sheet.research().isPresent() && !completed.contains(sheet.research().get()));
    }

    /**
     * What this item goes on to make, once each, among the recipes already open to the player.
     */
    public static List<Identifier> usedFor(List<RecipeSheet> sheets, Identifier item, List<Identifier> completed)
    {
        return sheets.stream()
                .filter(sheet -> sheet.research().isEmpty() || completed.contains(sheet.research().get()))
                .filter(sheet -> sheet.output().isPresent())
                .filter(sheet -> sheet.inputs().stream().anyMatch(input -> input.item().equals(item)))
                .map(sheet -> sheet.output().get().item())
                .filter(output -> !output.equals(item))
                .distinct()
                .sorted()
                .toList();
    }
}
