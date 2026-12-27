package net.voxelindustry.voidheart.common.content.hoard;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.commands.arguments.item.ItemArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.content.hoard.shelf.HoardShelfBlock;
import net.voxelindustry.voidheart.common.content.hoard.shelf.HoardShelfTile;
import net.voxelindustry.voidheart.common.content.hoard.shelf.ShelfPayloads;
import net.voxelindustry.voidheart.common.item.LoreBlockItem;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Hoard: items kept in a pocket as data, given room by coffers in that pocket, and reached through Folds anywhere. Registered once at startup.
 */
public final class HoardContent
{
    public static Block HOARD_COFFER;
    public static Block FOLD;
    public static Block ASPECT_FOLD;
    public static Block HOARD_SHELF;

    public static BlockEntityType<HoardCofferTile> HOARD_COFFER_TILE;
    public static BlockEntityType<FoldTile>        FOLD_TILE;
    public static BlockEntityType<AspectFoldTile>  ASPECT_FOLD_TILE;
    public static BlockEntityType<HoardShelfTile>  HOARD_SHELF_TILE;

    public static ExtendedMenuType<HoardMenu, HoardMenu.Opening> HOARD_MENU;

    public static HoardBagItem HOARD_BAG;
    public static HoardBagItem RECKONING_BAG;

    private HoardContent()
    {
    }

    public static void register()
    {
        HOARD_COFFER = VoidHeartBlocks.registerBlock("hoard_coffer", HoardCofferBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_ORANGE)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .strength(3F, 6F)
                .pushReaction(PushReaction.IMMOVEABLE)
                .sound(SoundType.COPPER), (block, properties) -> new LoreBlockItem(block, properties, MODID + ".hoard_coffer.lore"));
        FOLD = VoidHeartBlocks.registerBlock("fold", FoldBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_ORANGE)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .strength(3F, 6F)
                .lightLevel(state -> 4)
                .pushReaction(PushReaction.IMMOVEABLE)
                .sound(SoundType.COPPER), (block, properties) -> new LoreBlockItem(block, properties, MODID + ".fold.lore"));
        ASPECT_FOLD = VoidHeartBlocks.registerBlock("aspect_fold", AspectFoldBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.GOLD)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .strength(3F, 6F)
                .lightLevel(state -> 6)
                .pushReaction(PushReaction.IMMOVEABLE)
                .sound(SoundType.METAL), (block, properties) -> new LoreBlockItem(block, properties, MODID + ".aspect_fold.lore"));
        HOARD_SHELF = VoidHeartBlocks.registerBlock("hoard_shelf", HoardShelfBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_ORANGE)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .strength(2F, 6F)
                .pushReaction(PushReaction.IMMOVEABLE)
                .sound(SoundType.COPPER), (block, properties) -> new LoreBlockItem(block, properties, MODID + ".hoard_shelf.lore"));

        HOARD_BAG = net.voxelindustry.voidheart.common.setup.VoidHeartItems.registerItem("hoard_bag", HoardBagItem::new);
        RECKONING_BAG = net.voxelindustry.voidheart.common.setup.VoidHeartItems.registerItem("reckoning_bag", properties -> new HoardBagItem(properties, true));

        VoidHeartTiles.registerTile(HOARD_COFFER_TILE = FabricBlockEntityTypeBuilder.create(HoardCofferTile::new, HOARD_COFFER).build(), "hoard_coffer");
        VoidHeartTiles.registerTile(FOLD_TILE = FabricBlockEntityTypeBuilder.create(FoldTile::new, FOLD).build(), "fold");
        VoidHeartTiles.registerTile(ASPECT_FOLD_TILE = FabricBlockEntityTypeBuilder.create(AspectFoldTile::new, ASPECT_FOLD).build(), "aspect_fold");
        VoidHeartTiles.registerTile(HOARD_SHELF_TILE = FabricBlockEntityTypeBuilder.create(HoardShelfTile::new, HOARD_SHELF).build(), "hoard_shelf");

        ItemStorage.SIDED.registerForBlockEntity((fold, direction) -> fold.storage(), FOLD_TILE);

        HOARD_MENU = Registry.register(BuiltInRegistries.MENU, Identifier.fromNamespaceAndPath(MODID, "hoard"),
                new ExtendedMenuType<>(HoardMenu::new, HoardMenu.Opening.STREAM_CODEC));
        HoardPayloads.register();
        HoardLogPayloads.register();
        ShelfPayloads.register();
        ReserveVessels.register();
        Covenants.onParting(HoardPartings::parted);
    }

    private static final SimpleCommandExceptionType NO_COVENANT = new SimpleCommandExceptionType(Component.literal("You are in no covenant"));

    private static final SimpleCommandExceptionType ONE_PLAYER = new SimpleCommandExceptionType(Component.literal("Name exactly one player"));

    /** Finds the hoard a review command works on. */
    @FunctionalInterface
    private interface HoardSource
    {
        PocketHoard.Hoard of(CommandContext<CommandSourceStack> context) throws CommandSyntaxException;
    }

    /** A review command's work on the hoard it found. */
    @FunctionalInterface
    private interface HoardCommand
    {
        int run(CommandContext<CommandSourceStack> context, PocketHoard.Hoard hoard) throws CommandSyntaxException;
    }

    /**
     * Adds /voidheart hoard, on the caller's own pocket: list, fill an item, capacity, clear, and the essence reserve; and /voidheart hoard covenant,
     * the same on their covenant's hoard, with its log.
     */
    public static void registerCommands(LiteralArgumentBuilder<CommandSourceStack> builder, CommandBuildContext registries)
    {
        builder.then(hoardCommands(literal("hoard"), registries, HoardContent::callerHoard)
                .then(literal("of").then(hoardCommands(argument("player", GameProfileArgument.gameProfile()), registries, HoardContent::playerHoard)
                        .executes(HoardContent::openOf)))
                .then(hoardCommands(literal("covenant"), registries, HoardContent::covenantHoard)
                        .then(literal("log").executes(on(HoardContent::covenantHoard, HoardContent::log)))));
    }

    /**
     * Adds the review commands to a node, each working on the hoard the source finds.
     */
    private static <T extends ArgumentBuilder<CommandSourceStack, T>> T hoardCommands(T node, CommandBuildContext registries, HoardSource source)
    {
        return node
                .then(literal("list").executes(on(source, HoardContent::list)))
                .then(literal("capacity").executes(on(source, HoardContent::capacity)))
                .then(literal("clear").executes(on(source, HoardContent::clear)))
                .then(literal("reserve").executes(on(source, HoardContent::reserve))
                        .then(argument("aspect", net.minecraft.commands.arguments.IdentifierArgument.id())
                                .then(argument("amount", IntegerArgumentType.integer(1)).executes(on(source, HoardContent::pour)))))
                .then(literal("fill").then(argument("item", ItemArgument.item(registries))
                        .then(argument("count", IntegerArgumentType.integer(1))
                                .executes(on(source, HoardContent::fill)))));
    }

    private static com.mojang.brigadier.Command<CommandSourceStack> on(HoardSource source, HoardCommand command)
    {
        return context -> command.run(context, source.of(context));
    }

    private static PocketHoard.Hoard callerHoard(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        return PocketHoard.get(context.getSource().getServer()).of(player.getUUID());
    }

    /**
     * Opens the named player's hoard on the caller's screen, whether that player is online or not.
     */
    private static int openOf(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var admin = context.getSource().getPlayerOrException();
        var profiles = GameProfileArgument.getGameProfiles(context, "player");
        if (profiles.size() != 1)
            throw ONE_PLAYER.create();
        var owner = profiles.iterator().next();
        HoardMenu.openOf(admin, owner.id(), Component.literal("Hoard of " + owner.name()));
        return 1;
    }

    /**
     * @return the hoard of the named player, online or not
     */
    private static PocketHoard.Hoard playerHoard(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var profiles = GameProfileArgument.getGameProfiles(context, "player");
        if (profiles.size() != 1)
            throw ONE_PLAYER.create();
        return PocketHoard.get(context.getSource().getServer()).of(profiles.iterator().next().id());
    }

    /**
     * @return the hoard of the caller's covenant
     */
    private static PocketHoard.Hoard covenantHoard(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var server = context.getSource().getServer();
        var covenant = Covenants.of(server, player.getUUID()).orElseThrow(NO_COVENANT::create);
        return PocketHoard.get(server).ofCovenant(covenant.id());
    }

    private static String title(PocketHoard.Hoard hoard)
    {
        return hoard.key().isCovenant() ? "Covenant hoard" : "Hoard";
    }

    private static int list(CommandContext<CommandSourceStack> context, PocketHoard.Hoard hoard)
    {
        var source = context.getSource();
        source.sendSuccess(() -> Component.literal(title(hoard) + ": " + hoard.total() + "/" + hoard.capacity() + " in " + hoard.view().size() + " kind(s)"), false);
        hoard.view().forEach((variant, count) -> source.sendSuccess(() -> Component.literal(count + " ").append(variant.toStack().getHoverName()), false));
        return hoard.view().size();
    }

    private static int capacity(CommandContext<CommandSourceStack> context, PocketHoard.Hoard hoard)
    {
        context.getSource().sendSuccess(() -> Component.literal(hoard.cofferCount() + " coffer(s) give room for " + hoard.capacity()), false);
        return (int) Math.min(Integer.MAX_VALUE, hoard.capacity());
    }

    private static int clear(CommandContext<CommandSourceStack> context, PocketHoard.Hoard hoard)
    {
        hoard.clear();
        context.getSource().sendSuccess(() -> Component.literal(title(hoard) + " emptied"), false);
        return 1;
    }

    private static int reserve(CommandContext<CommandSourceStack> context, PocketHoard.Hoard hoard)
    {
        var reserve = hoard.reserve();
        var source = context.getSource();
        source.sendSuccess(() -> Component.literal("Reserve: " + reserve.slots().size() + " vessel slot(s), " + reserve.freeCapacity() + " free room"), false);
        reserve.amounts().forEach((aspect, amount) -> source.sendSuccess(() -> Component.translatable(aspect.translatableName())
                .append(" " + amount + "/" + reserve.capacityOf(aspect)), false));
        return reserve.amounts().size();
    }

    /**
     * Pours essence straight into the reserve, for review.
     */
    private static int pour(CommandContext<CommandSourceStack> context, PocketHoard.Hoard hoard) throws CommandSyntaxException
    {
        var id = net.minecraft.commands.arguments.IdentifierArgument.getId(context, "aspect");
        var aspect = net.voxelindustry.voidheart.common.content.essence.EssenceRegistry.ESSENCE_REGISTRY.getValue(id);
        var put = hoard.insertEssence(aspect, IntegerArgumentType.getInteger(context, "amount"));
        HoardLogs.essence(context.getSource().getServer(), hoard.key(), context.getSource().getPlayerOrException().getUUID(), HoardLedger.Kind.PUT, aspect, put);
        context.getSource().sendSuccess(() -> Component.literal("Poured " + put + " ").append(Component.translatable(aspect.translatableName())), false);
        return (int) put;
    }

    private static int fill(CommandContext<CommandSourceStack> context, PocketHoard.Hoard hoard) throws CommandSyntaxException
    {
        var stack = ItemArgument.getItem(context, "item").createItemStack(1);
        var put = hoard.insert(ItemVariant.of(stack), IntegerArgumentType.getInteger(context, "count"));
        HoardLogs.item(context.getSource().getServer(), hoard.key(), context.getSource().getPlayerOrException().getUUID(), HoardLedger.Kind.PUT,
                ItemVariant.of(stack), put);
        context.getSource().sendSuccess(() -> Component.literal("Put " + put + " ").append(stack.getHoverName()).append(" in the " + title(hoard).toLowerCase(java.util.Locale.ROOT)), false);
        return (int) put;
    }

    /** How many of the newest events the log command shows. */
    private static final int LOG_SHOWN = 20;

    /**
     * Shows the newest events of the covenant's ledger, a line per member per period.
     */
    private static int log(CommandContext<CommandSourceStack> context, PocketHoard.Hoard hoard)
    {
        var source = context.getSource();
        var server = source.getServer();
        var page = HoardLogs.get(server).of(hoard.key().id()).map(ledger -> ledger.page(null, LOG_SHOWN)).orElse(java.util.List.of());
        if (page.isEmpty())
            source.sendSuccess(() -> Component.literal("Nothing in the covenant's log"), false);
        var format = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(java.time.ZoneOffset.UTC);
        for (var event : page)
        {
            var name = net.voxelindustry.voidheart.common.content.covenant.CovenantPayloads.nameOf(server, event.member());
            var line = Component.literal(format.format(java.time.Instant.ofEpochMilli(event.start())) + (event.day() ? " (day) " : " ")
                    + (name.isEmpty() ? event.member().toString() : name) + ":");
            for (var moved : event.lines())
            {
                line.append(" " + moved.kind().name().toLowerCase(java.util.Locale.ROOT) + " " + moved.count() + " ");
                line.append(moved.subject().<Component>map(item -> item.toStack().getHoverName(), aspect -> Component.translatable(aspect.translatableName())));
                line.append(";");
            }
            source.sendSuccess(() -> line, false);
        }
        return page.size();
    }
}
