package net.voxelindustry.voidheart.common.content.works;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.item.ItemArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.voxelindustry.voidheart.common.content.hoard.HoardKey;
import net.voxelindustry.voidheart.common.content.hoard.HoardLogs;
import net.voxelindustry.voidheart.common.content.hoard.HoardLedger;
import net.voxelindustry.voidheart.common.content.hoard.PocketHoard;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.item.LoreBlockItem;
import net.voxelindustry.voidheart.common.item.LoreItem;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The works: Officiants serving stations from the hoard, and the orders they work through. Registered once at startup.
 */
public final class WorksContent
{
    public static Block OFFICIANT;
    /** Set in an Oculus Table, it turns the table to planning works. */
    public static Item  MEMORIAM_LENS;

    public static BlockEntityType<OfficiantTile> OFFICIANT_TILE;

    private static final int KEEP_TICKS = 100;

    private WorksContent()
    {
    }

    public static void register()
    {
        OFFICIANT = VoidHeartBlocks.registerBlock("officiant", OfficiantBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .strength(3F, 6F)
                .pushReaction(PushReaction.IMMOVEABLE)
                .sound(SoundType.STONE), (block, properties) -> new LoreBlockItem(block, properties, MODID + ".officiant.lore"));
        MEMORIAM_LENS = VoidHeartItems.registerItem("memoriam_lens", properties -> new LoreItem(properties, MODID + ".memoriam_lens.lore"));
        WorksPayloads.register();
        OfficiantFolds.register();
        ServerTickEvents.END_SERVER_TICK.register(WorksContent::keepLevels);
        ReckoningSync.register();
        ItemKnowing.register();
        VoidHeartTiles.registerTile(OFFICIANT_TILE = FabricBlockEntityTypeBuilder.create(OfficiantTile::new, OFFICIANT).build(), "officiant");
    }

    /**
     * Adds /voidheart works, on the caller's own orders: order an item, list the orders, cancel one; and /voidheart works covenant, the same on their
     * covenant's.
     */
    public static void registerCommands(LiteralArgumentBuilder<CommandSourceStack> builder, CommandBuildContext registries)
    {
        builder.then(literal("works")
                .then(orders(literal("covenant"), registries, true))
                .then(literal("order").then(argument("item", ItemArgument.item(registries))
                        .then(argument("count", IntegerArgumentType.integer(1)).executes(context -> order(context, false)))))
                .then(literal("jobs").executes(context -> jobs(context, false)))
                .then(literal("cancel").then(argument("job", IntegerArgumentType.integer(1)).executes(context -> cancel(context, false)))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> orders(LiteralArgumentBuilder<CommandSourceStack> builder, CommandBuildContext registries, boolean covenant)
    {
        return builder
                .then(literal("order").then(argument("item", ItemArgument.item(registries))
                        .then(argument("count", IntegerArgumentType.integer(1)).executes(context -> order(context, covenant)))))
                .then(literal("jobs").executes(context -> jobs(context, covenant)))
                .then(literal("cancel").then(argument("job", IntegerArgumentType.integer(1)).executes(context -> cancel(context, covenant))));
    }

    private static UUID caller(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        return context.getSource().getPlayerOrException().getUUID();
    }

    /**
     * @return the works the command is on, the caller's own or their covenant's, or null after telling them they are in none
     */
    private static @Nullable HoardKey scope(CommandContext<CommandSourceStack> context, boolean covenant) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        if (!covenant)
            return HoardKey.personal(player.getUUID());
        var joined = Covenants.of(context.getSource().getServer(), player.getUUID());
        if (joined.isEmpty())
        {
            context.getSource().sendFailure(Component.literal("You are in no covenant"));
            return null;
        }
        if (!joined.get().mayDraw(player.getUUID()))
        {
            context.getSource().sendFailure(Component.literal("Your covenant's owner has not let you draw on its hoard"));
            return null;
        }
        return HoardKey.covenant(joined.get().id());
    }

    /**
     * @param plan the plan drawn, null when the item can't be ordered at all
     * @param job  the order's id, 0 when nothing needed crafting
     */
    public record Ordered(@Nullable WorksPlan<ItemVariant> plan, int job)
    {
    }

    /**
     * Plans the order against the hoard and queues its crafts with the plan drawn for them. What is lacking doesn't stop it: those crafts wait for it.
     */
    public static Ordered order(MinecraftServer server, UUID owner, ItemVariant item, long asked)
    {
        return order(server, HoardKey.personal(owner), owner, item, asked);
    }

    /**
     * Plans the order with the orderer's research, against what they may draw on, and queues its crafts into the hoard the key names with the plan drawn
     * for them. A covenant's hoard takes orders only from members let draw on it.
     *
     * @param orderer who places it, whose research every craft of its plan is checked against, then and when an Officiant takes it
     */
    public static Ordered order(MinecraftServer server, HoardKey scope, UUID orderer, ItemVariant item, long asked)
    {
        var count = Math.clamp(asked, 1, WorksBalance.MAX_ORDER);
        var stock = Drawing.stock(server, scope, orderer);
        if (stock == null)
            return new Ordered(null, 0);
        var hoard = PocketHoard.get(server).of(scope);
        var catalogue = WorksCatalogues.of(server, scope, orderer, hoard);
        if (!catalogue.canOrder(item))
            return new Ordered(null, 0);
        var plan = WorksPlan.plan(catalogue.lookupFor(item), stock.view(), item, count);
        var tasks = tasksOf(plan);
        if (tasks.isEmpty())
            return new Ordered(plan, 0);
        var state = WorksState.get(server);
        var job = state.edit(scope).order(item.toStack().getHoverName().getString(), count, tasks, orderer, server.overworld().getGameTime());
        state.works(scope).graphs().put(job, WorksGraph.of(plan));
        return new Ordered(plan, job);
    }

    /**
     * Orders the item only if the hoard, less what is held back, holds everything its crafts need and the owner's stations can make it, so an order
     * never waits on what isn't there.
     *
     * @param held what of the hoard is spoken for and mustn't be crafted away
     * @return the order's id, or 0 when it can't be made now
     */
    public static int orderIfMakeable(MinecraftServer server, UUID owner, ItemVariant item, long asked, Map<ItemVariant, Long> held)
    {
        var count = Math.clamp(asked, 1, WorksBalance.MAX_ORDER);
        var hoard = PocketHoard.get(server).of(owner);
        var catalogue = WorksCatalogues.of(server, owner, hoard);
        if (!catalogue.canOrder(item))
            return 0;
        var plan = WorksPlan.plan(catalogue.lookup(), spare(hoard, held), item, count);
        var tasks = tasksOf(plan);
        if (!plan.isComplete() || tasks.isEmpty())
            return 0;
        var state = WorksState.get(server);
        var job = state.edit(owner).order(item.toStack().getHoverName().getString(), count, tasks, owner, server.overworld().getGameTime());
        state.owner(owner).graphs().put(job, WorksGraph.of(plan));
        return job;
    }

    /** The hoard less what is held back from crafts. */
    private static Map<ItemVariant, Long> spare(PocketHoard.Hoard hoard, Map<ItemVariant, Long> held)
    {
        var stock = new java.util.HashMap<>(hoard.view());
        held.forEach((kind, amount) -> stock.computeIfPresent(kind, (key, has) -> Math.max(0, has - amount)));
        return stock;
    }

    private static List<WorksQueue.Task> tasksOf(WorksPlan<ItemVariant> plan)
    {
        return plan.tasks().stream().map(task -> new WorksQueue.Task(task.recipe().id(), task.recipe().station(), task.crafts())).toList();
    }

    /** The hoard and catalogues each hoard's idle orders were last worked out against, so they are only worked out again once either changes. */
    private static final java.util.Map<HoardKey, List<Object>> REPLANNED = new java.util.HashMap<>();

    /**
     * @return every player's works and every covenant's, each with the key of its hoard
     */
    private static List<java.util.Map.Entry<HoardKey, WorksState.Owner>> everyWorks(WorksState state)
    {
        var all = new java.util.ArrayList<java.util.Map.Entry<HoardKey, WorksState.Owner>>();
        state.owners().forEach((owner, works) -> all.add(java.util.Map.entry(HoardKey.personal(owner), works)));
        state.covenants().forEach((covenant, works) -> all.add(java.util.Map.entry(HoardKey.covenant(covenant), works)));
        return all;
    }

    /**
     * @return who placed the order, whose research it is planned with: a player's own orders are always theirs, and a covenant's order saved without
     * one is no one's
     */
    static @Nullable UUID ordererOf(HoardKey scope, WorksQueue.Job job)
    {
        if (!scope.isCovenant())
            return scope.id();
        return job.orderer();
    }

    /**
     * Every few seconds, an order none of whose crafts is being worked is worked out again against the hoard as it now stands, so what was brought
     * since is used: a kind first planned from what the hoard lacked may now be taken as it is, or made another way. An order whose item is all made
     * goes, with whatever was left of the crafts planned for it. Each order is worked out with its orderer's research.
     */
    private static void replanIdle(MinecraftServer server)
    {
        var state = WorksState.get(server);
        for (var entry : everyWorks(state))
        {
            var scope = entry.getKey();
            var works = entry.getValue();
            if (works.queue().jobs().isEmpty())
                continue;
            var hoard = PocketHoard.get(server).of(scope);
            var catalogues = new java.util.LinkedHashMap<UUID, WorksCatalogue>();
            // What each orderer may draw on: their own hoard less what their rebuilds hold back, then the covenant's if they may
            var stocks = new java.util.HashMap<UUID, Map<ItemVariant, Long>>();
            for (var job : works.queue().jobs())
            {
                var orderer = ordererOf(scope, job);
                if (orderer == null)
                    continue;
                var stock = Drawing.stock(server, scope, orderer);
                if (stock == null)
                    continue;
                catalogues.computeIfAbsent(orderer, researcher -> WorksCatalogues.of(server, scope, researcher, hoard));
                stocks.computeIfAbsent(orderer, who -> stock.view());
            }
            var seen = List.<Object>of(stocks, catalogues.values().stream().map(System::identityHashCode).toList(), works.queue().jobs().hashCode());
            if (seen.equals(REPLANNED.get(scope)))
                continue;

            boolean changed = false;
            for (var job : works.queue().jobs())
            {
                var graph = works.graphs().get(job.id());
                var orderer = ordererOf(scope, job);
                if (orderer == null || !stocks.containsKey(orderer) || graph == null || graph.nodes().isEmpty()
                        || job.tasks().stream().anyMatch(task -> task.working() > 0))
                    continue;
                var catalogue = catalogues.get(orderer);
                var target = graph.nodes().getFirst();
                var crafts = job.tasks().stream().filter(task -> task.recipe().equals(target.recipe())).mapToLong(WorksQueue.Task::remaining).sum();
                if (crafts <= 0)
                {
                    // The item itself is made: what was planned for it and is still waiting is no longer needed
                    works.queue().cancel(job.id());
                    changed = true;
                    continue;
                }
                var recipes = catalogue.byId(target.recipe());
                var makes = recipes.isEmpty() ? 1 : Math.max(1, recipes.getFirst().makes(target.item()));
                var plan = WorksPlan.plan(catalogue.lookupFor(target.item()), stocks.get(orderer), target.item(),
                        Math.min(crafts * makes, WorksBalance.MAX_ORDER));
                var tasks = WorksQueue.merged(tasksOf(plan));
                var left = job.tasks().stream().filter(task -> task.remaining() > 0).toList();
                if (tasks.isEmpty())
                    continue;
                // The same crafts may now find what they lacked in the hoard: the graph shows that even when the crafts stay as they are
                boolean replaced = !tasks.equals(left) && works.queue().replan(job.id(), tasks);
                var graphNow = WorksGraph.of(plan);
                if ((replaced || tasks.equals(left)) && !graphNow.equals(graph))
                {
                    works.graphs().put(job.id(), graphNow);
                    changed = true;
                }
                changed |= replaced;
            }
            if (changed)
            {
                works.tidy();
                state.setDirty();
            }
            REPLANNED.put(scope, List.<Object>of(stocks, catalogues.values().stream().map(System::identityHashCode).toList(), works.queue().jobs().hashCode()));
        }
    }

    /**
     * Every few seconds, each kept item the hoard holds too few of is ordered up to its level, unless its last order is still running. A covenant's
     * levels are ordered by whoever set them.
     */
    private static void keepLevels(MinecraftServer server)
    {
        if (server.getTickCount() % KEEP_TICKS != 0)
            return;
        replanIdle(server);
        var state = WorksState.get(server);
        for (var entry : everyWorks(state))
        {
            var scope = entry.getKey();
            var works = entry.getValue();
            if (works.keeps().isEmpty())
                continue;
            works.tidy();
            var hoard = PocketHoard.get(server).of(scope);
            for (var keep : List.copyOf(works.keeps().entrySet()))
            {
                var kept = keep.getKey();
                var keeper = scope.isCovenant() ? works.keepers().get(kept) : scope.id();
                // A level kept before only VoidHeart's own items could be, or by no one, is never filled again, so it goes, and its order with it, as
                // when a player sets its level to nothing
                if (keeper == null || !WorksCatalogues.of(server, scope, keeper, hoard).canKeep(kept))
                {
                    works.keeps().remove(kept);
                    var job = works.keepJobs().remove(kept);
                    if (job != null)
                        works.queue().cancel(job);
                    continue;
                }
                var held = hoard.count(kept);
                if (works.keepJobs().containsKey(kept) || held >= keep.getValue())
                    continue;
                var ordered = order(server, scope, keeper, kept, keep.getValue() - held);
                if (ordered.job() != 0)
                    works.keepJobs().put(kept, ordered.job());
            }
            state.setDirty();
        }
    }

    private static int order(CommandContext<CommandSourceStack> context, boolean covenant) throws CommandSyntaxException
    {
        var scope = scope(context, covenant);
        if (scope == null)
            return 0;
        var item = ItemVariant.of(ItemArgument.getItem(context, "item").createItemStack(1));
        var count = IntegerArgumentType.getInteger(context, "count");
        var source = context.getSource();
        var plan = order(source.getServer(), scope, caller(context), item, count).plan();
        if (plan == null)
        {
            source.sendFailure(Component.literal("The works only make VoidHeart's own items and blocks, and what its rites make of others, and only what you have researched"));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("Queued " + plan.tasks().stream().mapToLong(WorksPlan.Task::crafts).sum() + " craft(s), essence " + plan.essence()), false);
        plan.lacking().forEach((kind, lacking) -> source.sendSuccess(() -> Component.literal("Lacking " + lacking + " ").append(kind.toStack().getHoverName()), false));
        return plan.tasks().size();
    }

    private static int jobs(CommandContext<CommandSourceStack> context, boolean covenant) throws CommandSyntaxException
    {
        var scope = scope(context, covenant);
        if (scope == null)
            return 0;
        var server = context.getSource().getServer();
        var jobs = WorksState.get(server).of(scope).jobs();
        context.getSource().sendSuccess(() -> Component.literal(jobs.size() + " order(s)"), false);
        for (var job : jobs)
        {
            var left = job.tasks().stream().mapToLong(WorksQueue.Task::remaining).sum();
            var by = job.orderer() == null || !scope.isCovenant() ? ""
                    : " by " + net.voxelindustry.voidheart.common.util.ProfileUtil.cachedName(server, job.orderer()).orElse(job.orderer().toString());
            context.getSource().sendSuccess(() -> Component.literal("#" + job.id() + " " + job.count() + " " + job.what() + by + ", " + left + " craft(s) left"), false);
        }
        return jobs.size();
    }

    /**
     * Cancels an order as a player asked. One placed to keep an item takes its level with it, or it would be ordered again seconds later.
     *
     * @return whether there was such an order
     */
    public static boolean cancelAsked(MinecraftServer server, HoardKey scope, int job, UUID by)
    {
        if (!cancel(server, scope, job, by))
            return false;
        WorksState.get(server).works(scope).stopKeepingFor(job);
        return true;
    }

    /**
     * Cancels an order, counting what it was to make under a player in the covenant's ledger when it was the covenant's. A level it was placed to keep
     * stays.
     *
     * @return whether there was such an order
     */
    public static boolean cancel(MinecraftServer server, HoardKey scope, int job, UUID by)
    {
        var state = WorksState.get(server);
        var found = state.of(scope).jobs().stream().filter(existing -> existing.id() == job).findFirst();
        if (found.isEmpty())
            return false;
        var graph = state.works(scope).graphs().get(job);
        state.edit(scope).cancel(job);
        if (graph != null && !graph.nodes().isEmpty())
            HoardLogs.item(server, scope, by, HoardLedger.Kind.CANCELLED, graph.nodes().getFirst().item(), found.get().count());
        return true;
    }

    private static int cancel(CommandContext<CommandSourceStack> context, boolean covenant) throws CommandSyntaxException
    {
        var scope = scope(context, covenant);
        if (scope == null)
            return 0;
        var job = IntegerArgumentType.getInteger(context, "job");
        var cancelled = cancelAsked(context.getSource().getServer(), scope, job, context.getSource().getPlayerOrException().getUUID());
        context.getSource().sendSuccess(() -> Component.literal(cancelled ? "Cancelled order #" + job : "No order #" + job), false);
        return cancelled ? 1 : 0;
    }
}
