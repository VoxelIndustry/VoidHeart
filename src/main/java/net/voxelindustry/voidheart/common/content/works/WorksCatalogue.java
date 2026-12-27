package net.voxelindustry.voidheart.common.content.works;

import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.altar.AltarIngredients;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.recipe.AltarRecipe;
import net.voxelindustry.voidheart.common.content.glebe.GlebeGathering;
import net.voxelindustry.voidheart.common.content.glebe.GlebeSapItem;
import net.voxelindustry.voidheart.common.content.athanor.AthanorLayout;
import net.voxelindustry.voidheart.common.recipe.AthanorRecipe;
import net.voxelindustry.voidheart.common.recipe.ShatterForgeRecipe;
import net.voxelindustry.voidheart.common.setup.VoidHeartRecipes;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/**
 * What one owner's stations can make, as the planner sees it: the altar rites, athanor brews and crafting-table recipes the owner has researched, the
 * smelting recipes of a Void Furnace, the stonecutter's cuts, and the forge recipes, whether or not a build their Officiants serve can run them. A rite changing one item
 * it is given is offered once for each such item in the hoard; with none held, one making VoidHeart's own item is still listed, awaiting it. Rites,
 * table, stonecutter, smelting and forge recipes are known even while no Officiant serves a station running them, so a plan can show what it is waiting
 * on; they come after every recipe a served station runs, and what only they make is offered as {@link #blocked}. The recipes the owner set aside, such as a wasteful way among several making one item, are never planned with, even
 * when that leaves an item no way to be made, until the owner brings them back; a craft already ordered with one still finds it.
 */
public final class WorksCatalogue
{
    private static final String VOID_HEART_RITE = "voidheart:altar/voidheart";

    private final Map<Item, List<WorksRecipe<ItemVariant>>> byOutput = new HashMap<>();
    private final Map<String, Object> sources = new HashMap<>();
    private Set<StationKind> served = Set.of();
    /** Ids of the forge recipes no build served can run, and of the brews no athanor served has the parts for. */
    private final Set<String> idle = new java.util.HashSet<>();
    /** Ids of the recipes only packing or unpacking a kind, such as a metal's block into ingots, whose packed or loose form the hoard lacks. */
    private final Set<String> emptyRepacks = new java.util.HashSet<>();
    /** What the hoard held when the catalogue was built. */
    private Map<ItemVariant, Long> stock = Map.of();
    /** Ids of the recipes the owner set aside. */
    private Set<String> setAside = Set.of();
    /** What the altar's rites turn the items held into, such as a sin infused into a weapon: VoidHeart's own work though the item is not. */
    private final Set<ItemVariant> riteResults = new java.util.HashSet<>();
    /** Every item some rite transforms, held or not. */
    private final Set<Item> riteCatalysts = new java.util.HashSet<>();

    /** What each rite changing an item it is given makes of a plain one, by the item it makes. */
    private final Map<ItemVariant, Awaited> awaited = new LinkedHashMap<>();

    /**
     * @param recipe   the rite's id
     * @param catalyst a plain item of the kind the rite works on
     */
    public record Awaited(Identifier recipe, ItemStack catalyst)
    {
    }

    /** Every kind of Glebe Sap, those the owner's side grows first, for what takes any. */
    private List<ItemVariant> saps = List.of();

    private WorksCatalogue()
    {
    }

    public static WorksCatalogue of(MinecraftServer server, UUID owner, Set<StationKind> stations, Set<ShatterForgeRecipe> forgeRecipes,
                                    Map<ItemVariant, Long> hoard)
    {
        return of(server, owner, stations, forgeRecipes, List.of(), AthanorLayout.MAX_CRUCIBLES, hoard, Set.of());
    }

    /**
     * @param stations     the kinds of station the owner's Officiants serve
     * @param forgeRecipes what the forges they serve can run
     * @param idleForge    the other forge recipes the owner may use, which no forge they serve can run; only those making VoidHeart's own items are
     *                     known, so what goes into a plan from outside, such as iron or obsidian, is still asked of the hoard
     * @param crucibles    the most crucibles of any athanor served able to brew, -1 when none can
     * @param hoard        what the owner's hoard holds, for the rites that change an item given
     * @param setAside     ids of the recipes the owner set aside
     */
    public static WorksCatalogue of(MinecraftServer server, UUID owner, Set<StationKind> stations, Set<ShatterForgeRecipe> forgeRecipes,
                                    List<ShatterForgeRecipe> idleForge, int crucibles,
                                    Map<ItemVariant, Long> hoard, Set<String> setAside)
    {
        var catalogue = new WorksCatalogue();
        catalogue.served = Set.copyOf(stations);
        catalogue.stock = new HashMap<>(hoard);
        // Kept in the order set aside, which the works view names the way brought back by
        catalogue.setAside = java.util.Collections.unmodifiableSequencedSet(new java.util.LinkedHashSet<>(setAside));
        catalogue.saps = GlebeSapItem.all(GlebeGathering.sapsGrown(server, owner)).stream().map(ItemVariant::of).toList();
        catalogue.addAltar(server, owner, hoard);
        if (stations.contains(StationKind.FORGE))
            forgeRecipes.forEach(catalogue::addForge);
        catalogue.addTable(server, owner);
        catalogue.addFurnace(server, owner);
        catalogue.addStonecutter(server, owner);
        catalogue.addSmithing(server, owner, hoard);
        catalogue.addAthanor(server, owner);
        catalogue.addGlebe(server, owner);
        catalogue.addIdleForge(idleForge, hoard);
        if (stations.contains(StationKind.ATHANOR))
            catalogue.idleBrews(crucibles);
        return catalogue;
    }

    /**
     * @return whether a served station runs the recipe: for a forge's or an athanor's, whether one as built can
     */
    public boolean canRun(WorksRecipe<ItemVariant> recipe)
    {
        return served.contains(recipe.station()) && !idle.contains(recipe.id());
    }

    /**
     * @return the recipes making the kind that the owner has not set aside, those a served station runs first, and none a forge or athanor served can't run
     */
    public List<WorksRecipe<ItemVariant>> recipesFor(ItemVariant item)
    {
        return allRecipesFor(item).stream().filter(recipe -> !setAside.contains(recipe.id()) && !idle.contains(recipe.id())).toList();
    }

    /**
     * @return {@link #recipesFor} for the kind a plan is for, with the forge recipes and brews no station served can run as built where nothing served
     * makes it, so its plan shows what it waits on. Unpacking a form the hoard lacks is left out then, which would only move the lack from the ingots to
     * their block
     */
    private List<WorksRecipe<ItemVariant>> recipesForTarget(ItemVariant item)
    {
        var usual = recipesFor(item);
        if (usual.stream().anyMatch(this::makes))
            return usual;
        var recipes = allRecipesFor(item).stream().filter(recipe -> !setAside.contains(recipe.id())).toList();
        if (recipes.size() == usual.size())
            return usual;
        return recipes.stream().filter(recipe -> !emptyRepacks.contains(recipe.id())).toList();
    }

    /**
     * @return whether a served station runs the recipe and it is more than packing or unpacking what the hoard lacks
     */
    private boolean makes(WorksRecipe<ItemVariant> recipe)
    {
        return canRun(recipe) && !emptyRepacks.contains(recipe.id());
    }

    /**
     * @return whether the recipe is one to offer its kind for: a served station runs it, and a plan for the kind would not wait on a forge or an athanor
     * instead, as it does when the recipe is set aside or merely unpacks a form the hoard lacks, and such a station's way is not set aside
     */
    private boolean offers(WorksRecipe<ItemVariant> recipe)
    {
        if (!canRun(recipe))
            return false;
        return makes(recipe) && !setAside.contains(recipe.id()) || allRecipesFor(recipe.outputs().getFirst().item()).stream()
                .noneMatch(way -> idle.contains(way.id()) && !setAside.contains(way.id()));
    }

    /**
     * @return every recipe making the kind, set aside or not, those a served station runs first
     */
    public List<WorksRecipe<ItemVariant>> allRecipesFor(ItemVariant item)
    {
        return byOutput.getOrDefault(item.getItem(), List.of()).stream().filter(recipe -> recipe.makes(item) > 0)
                .sorted(java.util.Comparator.comparing(recipe -> !canRun(recipe))).toList();
    }

    /**
     * @return the ids of the ways to make the kind, each once, and which of them the owner set aside, in the order set aside
     */
    public Ways waysFor(ItemVariant item)
    {
        var stations = new LinkedHashMap<String, StationKind>();
        allRecipesFor(item).forEach(recipe -> stations.putIfAbsent(recipe.id(), recipe.station()));
        var aside = setAside.stream().filter(stations::containsKey).map(id -> new Aside(id, stations.get(id))).toList();
        return new Ways(List.copyOf(stations.keySet()), aside);
    }

    public record Aside(String id, StationKind station)
    {
    }

    public record Ways(List<String> ids, List<Aside> setAside)
    {
        /**
         * @return whether the kind has more than one way to make it, or one set aside, so the player has a choice to make
         */
        public boolean isChoice()
        {
            return ids.size() > 1 || !setAside.isEmpty();
        }
    }

    /**
     * The works help the mod's own progression, not stand in for a storage-and-autocrafting mod: only VoidHeart's own items and blocks may be ordered,
     * and what the altar's rites make of other items ({@link #canOrder}). What goes into them may come from anywhere, so any recipe can still be planned
     * as an intermediate.
     */
    public static boolean orderable(ItemVariant item)
    {
        return orderable(BuiltInRegistries.ITEM.getKey(item.getItem()));
    }

    /**
     * @return whether the item is VoidHeart's own, or what one of the altar's rites makes of an item held
     */
    public boolean canOrder(ItemVariant item)
    {
        return orderable(item) || riteResults.contains(item);
    }

    /**
     * @return whether a level kept for the item may still be filled, whatever the hoard holds now
     */
    public boolean canKeep(ItemVariant item)
    {
        return orderable(item) || riteCatalysts.contains(item.getItem());
    }

    /**
     * @return whether the owner may use the recipe, any recipe when there is no owner, as for the catalogue of everything the works know
     */
    private static boolean usable(MinecraftServer server, @org.jetbrains.annotations.Nullable UUID owner, Identifier recipe)
    {
        return owner == null || Knowledge.canUse(server, owner, recipe);
    }

    /**
     * @return every kind some recipe in it makes
     */
    public java.util.Set<Item> made()
    {
        return java.util.Collections.unmodifiableSet(byOutput.keySet());
    }

    public static boolean orderable(Identifier id)
    {
        return VoidHeart.MODID.equals(id.getNamespace());
    }

    /**
     * @return every orderable kind some recipe a served station runs makes, and those a served altar's rite awaits an item for
     */
    public java.util.Set<ItemVariant> outputs()
    {
        var outputs = new java.util.LinkedHashSet<ItemVariant>();
        // A kind whose every way is set aside is still offered, so its plan shows it lacking and its ways can be brought back
        byOutput.values().forEach(recipes -> recipes.stream().filter(this::offers)
                .map(recipe -> recipe.outputs().getFirst().item()).filter(this::canOrder).forEach(outputs::add));
        if (served.contains(StationKind.ALTAR))
            awaited.keySet().stream().filter(item -> awaited(item) != null).forEach(outputs::add);
        return outputs;
    }

    /**
     * What a kind that can't be made now waits on.
     *
     * @param station the station that would make it
     * @param recipe  the recipe it would run
     */
    public record Blocked(StationKind station, String recipe)
    {
    }

    /**
     * @return every orderable kind the owner knows how to make that no served station can, with the way a plan for it takes, those of {@link #outputs} left
     * out
     */
    public Map<ItemVariant, Blocked> blocked()
    {
        var outputs = outputs();
        var blocked = new LinkedHashMap<ItemVariant, Blocked>();
        var chooser = WorksPlan.chooser(this::recipesForTarget, stock);
        for (var recipes : byOutput.values())
            for (var recipe : recipes)
            {
                var item = recipe.outputs().getFirst().item();
                if (outputs.contains(item) || blocked.containsKey(item) || !canOrder(item))
                    continue;
                var chosen = chooser.apply(item);
                var way = chosen == null ? recipe : chosen;
                blocked.put(item, new Blocked(way.station(), way.id()));
            }
        for (var item : awaited.keySet())
        {
            var waiting = awaited(item);
            if (waiting != null && !outputs.contains(item))
                blocked.putIfAbsent(item, new Blocked(StationKind.ALTAR, waiting.recipe().toString()));
        }
        return blocked;
    }

    /**
     * @return the rite that would make the item were something it works on in the hoard, or null when it can be made now or no rite waits so
     */
    public @Nullable Awaited awaited(ItemVariant item)
    {
        var waiting = awaited.get(item);
        if (waiting == null || !allRecipesFor(item).isEmpty())
            return null;
        // The rite runs on something held, so it makes that item's own kind instead. Another rite or recipe making the same item doesn't count
        var rite = waiting.recipe().toString();
        return byOutput.getOrDefault(item.getItem(), List.of()).stream().anyMatch(recipe -> recipe.id().equals(rite)) ? null : waiting;
    }

    public Function<ItemVariant, List<WorksRecipe<ItemVariant>>> lookup()
    {
        return this::recipesFor;
    }

    /**
     * @return the lookup for a plan or an order a player asks for, which may wait on a forge or an athanor that can't run it as built for the kind
     * itself, while the ingredients such a station would make are still asked of the hoard
     */
    public Function<ItemVariant, List<WorksRecipe<ItemVariant>>> lookupFor(ItemVariant target)
    {
        return item -> item.equals(target) ? recipesForTarget(item) : recipesFor(item);
    }

    /**
     * @return every recipe with that id, several for a rite changing whichever item it is given
     */
    public List<WorksRecipe<ItemVariant>> byId(String id)
    {
        return byOutput.values().stream().flatMap(List::stream).filter(recipe -> recipe.id().equals(id)).toList();
    }

    /**
     * @return the station's own recipe behind an id: an {@link AltarRecipe}, a {@link ShatterForgeRecipe}, or a crafting, smelting, stonecutting or smithing {@link RecipeHolder}
     */
    public @Nullable Object source(String id)
    {
        return sources.get(id);
    }

    private void add(WorksRecipe<ItemVariant> recipe, Object source)
    {
        byOutput.computeIfAbsent(recipe.outputs().getFirst().item().getItem(), item -> new ArrayList<>()).add(recipe);
        sources.put(recipe.id(), source);
    }

    private static WorksRecipe.Ingredient<ItemVariant> exactly(ItemStack stack)
    {
        return new WorksRecipe.Ingredient<>(List.of(ItemVariant.of(stack)), Math.max(1, stack.getCount()));
    }

    /** What a brew takes for one of its ingredients: the item itself, or any sap where it names none. */
    private WorksRecipe.Ingredient<ItemVariant> asBrewTakes(ItemStack wanted)
    {
        return GlebeSapItem.anyServes(wanted) ? new WorksRecipe.Ingredient<>(saps, Math.max(1, wanted.getCount())) : exactly(wanted);
    }

    /**
     * What the altar takes for the item a rite waits on: the item itself, and every variant held it takes as well, such as a bundle grown in a cradle,
     * which carries where it grew ({@link AltarIngredients#accepts}).
     */
    private WorksRecipe.Ingredient<ItemVariant> asAltarTakes(ItemStack wanted, Map<Item, List<ItemVariant>> heldByItem)
    {
        return asAltarTakes(wanted, List.of(wanted), heldByItem);
    }

    /**
     * What a pillar may hold for a rite, whichever of several things will do ({@link AltarIngredients#choices}).
     */
    private WorksRecipe.Ingredient<ItemVariant> asPillarTakes(ItemStack wanted, Map<Item, List<ItemVariant>> heldByItem)
    {
        return asAltarTakes(wanted, AltarIngredients.choices(wanted), heldByItem);
    }

    private WorksRecipe.Ingredient<ItemVariant> asAltarTakes(ItemStack wanted, List<ItemStack> choices, Map<Item, List<ItemVariant>> heldByItem)
    {
        if (GlebeSapItem.anyServes(wanted))
            return asBrewTakes(wanted);
        var options = new ArrayList<ItemVariant>();
        for (var choice : choices)
        {
            options.add(ItemVariant.of(choice));
            for (var held : heldByItem.getOrDefault(choice.getItem(), List.of()))
                if (!options.contains(held) && AltarIngredients.accepts(held.toStack(), wanted))
                    options.add(held);
        }
        return new WorksRecipe.Ingredient<>(options, Math.max(1, wanted.getCount()));
    }

    private void addAltar(MinecraftServer server, UUID owner, Map<ItemVariant, Long> hoard)
    {
        var category = VoidHeartRecipes.ALTAR_CATEGORY;
        var heldByItem = new HashMap<Item, List<ItemVariant>>();
        hoard.keySet().forEach(held -> heldByItem.computeIfAbsent(held.getItem(), item -> new ArrayList<>()).add(held));
        var all = new ArrayList<AltarRecipe>(category.getRecipes());
        all.addAll(category.getVanillaRecipes());
        for (var recipe : all)
        {
            var id = recipe.getId().toString();
            if (id.equals(VOID_HEART_RITE) || !recipe.hasOutputType(ItemStack.class) || !usable(server, owner, recipe.getId()))
                continue;

            var inputs = recipe.getRecipeInputs(ItemStack.class);
            var pillars = new ArrayList<WorksRecipe.Ingredient<ItemVariant>>();
            for (int index = 1; index < inputs.size(); index++)
                pillars.add(asPillarTakes(inputs.get(index).getRaw(), heldByItem));
            var essence = new LinkedHashMap<String, Integer>();
            recipe.getAspects().forEach((aspect, amount) -> essence.put(aspect.identifier().toString(), amount));

            if (!recipe.hasTransformingOutput())
            {
                var catalysts = recipe.catalystChoices().stream().flatMap(choice -> asAltarTakes(choice, heldByItem).options().stream()).distinct().toList();
                var result = recipe.resultFor(recipe.catalystChoices().getFirst());
                var ingredients = new ArrayList<WorksRecipe.Ingredient<ItemVariant>>();
                ingredients.add(new WorksRecipe.Ingredient<>(catalysts, 1));
                ingredients.addAll(pillars);
                add(new WorksRecipe<>(id, StationKind.ALTAR, List.of(new WorksRecipe.Stack<>(ItemVariant.of(result), result.getCount())), ingredients, List.of(), essence),
                        recipe);
                continue;
            }

            // A rite changing the item it is given is offered for each such item held. Its source is known whatever is held, so a craft already
            // begun still finds it once its item has left the hoard
            sources.putIfAbsent(id, recipe);
            recipe.catalystChoices().forEach(choice -> riteCatalysts.add(choice.getItem()));
            // A rite taking any of a tag, such as a sin infusion, makes no one item until something is held
            if (!recipe.hasTagCatalyst())
            {
                var catalyst = recipe.catalystChoices().getFirst();
                var plain = ItemVariant.of(recipe.resultFor(catalyst));
                if (orderable(plain))
                    awaited.put(plain, new Awaited(recipe.getId(), catalyst));
            }
            for (var held : hoard.keySet())
            {
                var stack = held.toStack();
                if (!AltarIngredients.catalystMatches(inputs.getFirst(), stack) || !recipe.changes(stack))
                    continue;
                var result = recipe.resultFor(stack);
                // A rite only taking something away, such as a cleansing, gives back an item the table or another mod made: not the rite's own work
                if (adds(stack, result))
                    riteResults.add(ItemVariant.of(result));
                var ingredients = new ArrayList<WorksRecipe.Ingredient<ItemVariant>>();
                ingredients.add(new WorksRecipe.Ingredient<>(List.of(held), 1));
                ingredients.addAll(pillars);
                add(new WorksRecipe<>(id, StationKind.ALTAR, List.of(new WorksRecipe.Stack<>(ItemVariant.of(result), 1)), ingredients, List.of(), essence), recipe);
            }
        }
    }

    /**
     * @return whether the result carries a component the catalyst lacked, or holds one with another value
     */
    static boolean adds(ItemStack catalyst, ItemStack result)
    {
        var components = result.getComponents();
        return result.getComponentsPatch().split().added().keySet().stream()
                .anyMatch(type -> !java.util.Objects.equals(catalyst.getComponents().get(type), components.get(type)));
    }

    private void addForge(ShatterForgeRecipe recipe)
    {
        // One ingredient to each source pillar
        var inputs = recipe.ingredients().stream().map(input -> exactly(input.copyWithCount(1))).toList();
        var output = recipe.getRecipeOutputs(ItemStack.class).getFirst().getRaw();
        add(new WorksRecipe<>(recipe.getId().toString(), StationKind.FORGE, List.of(new WorksRecipe.Stack<>(ItemVariant.of(output), output.getCount())),
                inputs, List.of(), Map.of()), recipe);
    }

    /**
     * The forge recipes no build served can run, added last since they only stand in where no other way does.
     */
    private void addIdleForge(List<ShatterForgeRecipe> recipes, Map<ItemVariant, Long> hoard)
    {
        var ids = new java.util.HashSet<String>();
        for (var recipe : recipes)
        {
            if (!orderable(ItemVariant.of(recipe.getRecipeOutputs(ItemStack.class).getFirst().getRaw())))
                continue;
            addForge(recipe);
            ids.add(recipe.getId().toString());
        }
        idle.addAll(ids);
        for (var ways : byOutput.values())
            for (var way : ways)
                if (WorksGraph.isRepack(way) && hoard.getOrDefault(way.inputs().getFirst().options().getFirst(), 0L) < way.inputs().getFirst().count())
                    emptyRepacks.add(way.id());
    }

    /** A brew takes its base, then a crucible for each reagent. */
    private void idleBrews(int crucibles)
    {
        for (var ways : byOutput.values())
            for (var way : ways)
                if (way.station() == StationKind.ATHANOR && way.inputs().size() - 1 > crucibles)
                    idle.add(way.id());
    }

    private void addTable(MinecraftServer server, UUID owner)
    {
        for (var holder : server.getRecipeManager().getRecipes())
        {
            if (!(holder.value() instanceof CraftingRecipe crafting) || !(crafting instanceof ShapedRecipe || crafting instanceof ShapelessRecipe))
                continue;
            var id = holder.id().identifier();
            if (!usable(server, owner, id))
                continue;

            var slots = slotsOf(crafting);
            if (slots == null)
                continue;
            var input = inputOf(crafting, slots, ingredient -> ingredient.items().findFirst().map(item -> new ItemStack(item.value())).orElse(ItemStack.EMPTY));
            var result = crafting.assemble(input);
            if (result.isEmpty())
                continue;

            var counts = new LinkedHashMap<List<ItemVariant>, Long>();
            for (var slot : slots)
                slot.ifPresent(ingredient -> counts.merge(ingredient.items().map(item -> ItemVariant.of(item.value())).toList(), 1L, Long::sum));
            var ingredients = counts.entrySet().stream().map(entry -> new WorksRecipe.Ingredient<>(entry.getKey(), entry.getValue())).toList();
            var remainders = crafting.getRemainingItems(input).stream().filter(stack -> !stack.isEmpty())
                    .map(stack -> new WorksRecipe.Stack<>(ItemVariant.of(stack), (long) stack.getCount())).toList();

            add(new WorksRecipe<>(id.toString(), StationKind.TABLE, List.of(new WorksRecipe.Stack<>(ItemVariant.of(result), result.getCount())), ingredients,
                    remainders, Map.of()), holder);
        }
    }

    /**
     * Every smelting recipe, one input item for one result, as a Void Furnace runs them.
     */
    private void addFurnace(MinecraftServer server, UUID owner)
    {
        for (var holder : server.getRecipeManager().getRecipes())
        {
            if (!(holder.value() instanceof SmeltingRecipe smelting))
                continue;
            var id = holder.id().identifier();
            if (!usable(server, owner, id))
                continue;

            var options = smelting.input().items().map(item -> ItemVariant.of(item.value())).distinct().toList();
            if (options.isEmpty())
                continue;
            var result = smelting.assemble(new SingleRecipeInput(options.getFirst().toStack()));
            if (result.isEmpty())
                continue;
            add(new WorksRecipe<>(id.toString(), StationKind.FURNACE, List.of(new WorksRecipe.Stack<>(ItemVariant.of(result), result.getCount())),
                    List.of(new WorksRecipe.Ingredient<>(options, 1)), List.of(), Map.of()), holder);
        }
    }

    /**
     * Every stonecutting recipe, one input item for its cut, as a stonecutter runs them.
     */
    private void addStonecutter(MinecraftServer server, UUID owner)
    {
        for (var holder : server.getRecipeManager().getRecipes())
        {
            if (!(holder.value() instanceof StonecutterRecipe cutting))
                continue;
            var id = holder.id().identifier();
            if (!usable(server, owner, id))
                continue;

            var options = cutting.input().items().map(item -> ItemVariant.of(item.value())).distinct().toList();
            if (options.isEmpty())
                continue;
            var result = cutting.assemble(new SingleRecipeInput(options.getFirst().toStack()));
            if (result.isEmpty())
                continue;
            add(new WorksRecipe<>(id.toString(), StationKind.STONECUTTER, List.of(new WorksRecipe.Stack<>(ItemVariant.of(result), result.getCount())),
                    List.of(new WorksRecipe.Ingredient<>(options, 1)), List.of(), Map.of()), holder);
        }
    }

    /**
     * Every smithing upgrade the owner may use, its template, base and addition each one ingredient in that order, those the recipe has. The plain base
     * is offered as a crafting table's input is, and each piece held that the upgrade takes, such as worn or enchanted armour, is offered once as an altar
     * rite's catalyst is, since the upgrade keeps all it carries. Trims are left to players.
     */
    private void addSmithing(MinecraftServer server, UUID owner, Map<ItemVariant, Long> hoard)
    {
        for (var holder : server.getRecipeManager().getRecipes())
        {
            if (!(holder.value() instanceof SmithingTransformRecipe smithing))
                continue;
            var id = holder.id().identifier();
            if (!usable(server, owner, id))
                continue;

            var template = smithing.templateIngredient().map(WorksCatalogue::optionsOf).orElse(null);
            var addition = smithing.additionIngredient().map(WorksCatalogue::optionsOf).orElse(null);
            var bases = optionsOf(smithing.baseIngredient());
            if (bases.isEmpty() || (template != null && template.isEmpty()) || (addition != null && addition.isEmpty()))
                continue;
            sources.putIfAbsent(id.toString(), holder);

            addSmithing(id.toString(), smithing, template, bases, addition, holder);
            for (var held : hoard.keySet())
            {
                if (!bases.contains(held) && smithing.baseIngredient().test(held.toStack()))
                    addSmithing(id.toString(), smithing, template, List.of(held), addition, holder);
            }
        }
    }

    private void addSmithing(String id, SmithingTransformRecipe smithing, @Nullable List<ItemVariant> template, List<ItemVariant> bases,
                             @Nullable List<ItemVariant> addition, RecipeHolder<?> holder)
    {
        var first = new ArrayList<ItemStack>();
        if (template != null)
            first.add(template.getFirst().toStack());
        first.add(bases.getFirst().toStack());
        if (addition != null)
            first.add(addition.getFirst().toStack());
        var input = smithingInput(smithing, first);
        if (input == null)
            return;
        var result = smithing.assemble(input);
        if (result.isEmpty())
            return;

        var ingredients = new ArrayList<WorksRecipe.Ingredient<ItemVariant>>();
        if (template != null)
            ingredients.add(new WorksRecipe.Ingredient<>(template, 1));
        ingredients.add(new WorksRecipe.Ingredient<>(bases, 1));
        if (addition != null)
            ingredients.add(new WorksRecipe.Ingredient<>(addition, 1));
        add(new WorksRecipe<>(id, StationKind.SMITHING, List.of(new WorksRecipe.Stack<>(ItemVariant.of(result), result.getCount())), ingredients, List.of(),
                Map.of()), holder);
    }

    private static List<ItemVariant> optionsOf(Ingredient ingredient)
    {
        return ingredient.items().map(item -> ItemVariant.of(item.value())).distinct().toList();
    }

    /**
     * Lays a smithing upgrade's slots out from its ingredients in the catalogue's order, template, base and addition, those the recipe has, one of each.
     *
     * @return null when too few are given
     */
    static @Nullable SmithingRecipeInput smithingInput(SmithingTransformRecipe recipe, List<ItemStack> ingredients)
    {
        int needed = 1 + (recipe.templateIngredient().isPresent() ? 1 : 0) + (recipe.additionIngredient().isPresent() ? 1 : 0);
        if (ingredients.size() < needed)
            return null;
        int index = 0;
        var template = recipe.templateIngredient().isPresent() ? ingredients.get(index++).copyWithCount(1) : ItemStack.EMPTY;
        var base = ingredients.get(index++).copyWithCount(1);
        var addition = recipe.additionIngredient().isPresent() ? ingredients.get(index).copyWithCount(1) : ItemStack.EMPTY;
        return new SmithingRecipeInput(template, base, addition);
    }

    /**
     * What an Officiant under a Trellis gathers from the owner's glebes: fruit of each taste from nothing, sap of each temper from a glass bottle.
     */
    private void addGlebe(MinecraftServer server, UUID owner)
    {
        for (var gathered : net.voxelindustry.voidheart.common.content.glebe.GlebeGathering.gatherings(server, owner))
        {
            var inputs = net.voxelindustry.voidheart.common.content.glebe.GlebeGathering.takes(gathered).stream().map(WorksCatalogue::exactly).toList();
            add(new WorksRecipe<>(gathered.id(), StationKind.GLEBE, List.of(new WorksRecipe.Stack<>(ItemVariant.of(gathered.result()), 1)), inputs, List.of(),
                    Map.of()), gathered);
        }
    }

    /**
     * Every athanor brew the owner has researched, plain: its base first, then its reagents, one crucible each. Refined brews are left to players.
     */
    private void addAthanor(MinecraftServer server, UUID owner)
    {
        var all = new ArrayList<AthanorRecipe>(VoidHeartRecipes.ATHANOR_CATEGORY.getVanillaRecipes());
        all.addAll(VoidHeartRecipes.ATHANOR_CATEGORY.getRecipes());
        for (var recipe : all)
        {
            var output = recipe.getOutput();
            if (output.isEmpty() || !usable(server, owner, recipe.getId()))
                continue;
            var ingredients = new ArrayList<WorksRecipe.Ingredient<ItemVariant>>();
            ingredients.add(asBrewTakes(recipe.getBase().getRaw().copyWithCount(1)));
            recipe.getReagents().forEach(reagent -> ingredients.add(asBrewTakes(reagent.getRaw())));
            var essence = new LinkedHashMap<String, Integer>();
            recipe.getAspects().forEach((aspect, amount) -> essence.put(aspect.identifier().toString(), amount));
            add(new WorksRecipe<>(recipe.getId().toString(), StationKind.ATHANOR, List.of(new WorksRecipe.Stack<>(ItemVariant.of(output), output.getCount())),
                    ingredients, List.of(), essence), recipe);
        }
    }

    /**
     * @return a crafting recipe's grid, one optional ingredient per slot, or null for one it can't lay out
     */
    static @Nullable List<java.util.Optional<Ingredient>> slotsOf(CraftingRecipe recipe)
    {
        if (recipe instanceof ShapedRecipe shaped)
            return shaped.getIngredients();
        if (recipe instanceof ShapelessRecipe shapeless)
            return shapeless.placementInfo().ingredients().stream().map(java.util.Optional::of).toList();
        return null;
    }

    /**
     * Lays a crafting recipe's grid out with an item chosen for each ingredient.
     */
    static CraftingInput inputOf(CraftingRecipe recipe, List<java.util.Optional<Ingredient>> slots, Function<Ingredient, ItemStack> choose)
    {
        var stacks = slots.stream().map(slot -> slot.map(choose).orElse(ItemStack.EMPTY)).toList();
        if (recipe instanceof ShapedRecipe shaped)
            return CraftingInput.of(shaped.getWidth(), shaped.getHeight(), stacks);
        return CraftingInput.of(stacks.size(), 1, stacks);
    }
}
