package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.voxelindustry.voidheart.client.screen.GravingScreen;
import net.voxelindustry.voidheart.client.screen.PinnedPage;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.GravingPrice;
import net.voxelindustry.voidheart.common.content.rune.GravingTableBlock;
import net.voxelindustry.voidheart.common.content.rune.GravingTableTile;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexPatterns;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplex;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplexes;
import net.voxelindustry.voidheart.common.content.rune.complex.RuneFace;
import net.voxelindustry.voidheart.common.content.rune.face.ComplexInscribing;
import net.voxelindustry.voidheart.common.content.rune.face.FacePower;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.overworld.ruin.RuneRuinPiece;
import net.voxelindustry.voidheart.common.world.overworld.ruin.RuneRuinPlan;
import net.voxelindustry.voidheart.common.world.overworld.ruin.RuneRuins;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Ruins whose complexes still run: the plot sows, reaps and stores, the kiln smelts what lies in one barrel into another, neither fed by anyone. A blank
 * tablet used on a rune takes a rubbing, which the Graving Table offers as a pattern at its whole price; a stranger's complex gives none. In a generated
 * overworld both kinds stand on level land with their complex laid once, and one broken stays broken when its chunk comes back.
 */
public class RuneRuinClientTest implements FabricClientGameTest
{
    private static final int      Y     = FLAT_FEET;
    private static final int      G     = FLAT_GROUND;
    private static final BlockPos TABLE = new BlockPos(0, Y, 2);
    private static final BlockPos PLOT  = new BlockPos(20, G, 0);
    private static final BlockPos KILN  = new BlockPos(52, G, 0);
    /** Land round a ruin may rise this far over its floor. */
    private static final int      MAX_WALL = 5;
    /** How many cells of the structure's spacing round the spawn are searched. */
    private static final int      CELLS = 3;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        int[] window = context.computeOnClient(minecraft -> new int[] { minecraft.getWindow().getWidth(), minecraft.getWindow().getHeight(),
                minecraft.options.guiScale().get() });
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        boolean hidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
        var pins = savePins(context);
        try
        {
            hideGui(context, false);
            context.runOnClient(minecraft ->
            {
                minecraft.options.setCameraType(CameraType.FIRST_PERSON);
                PinnedPage.unpin();
            });
            try (var world = context.worldBuilder().create())
            {
                flat(context, world);
            }
            try (var world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> settings.setSeed("rune ruins")).create())
            {
                generated(context, world);
            }
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            restorePins(context, pins);
            hideGui(context, hidden);
            resize(context, window[0], window[1], window[2]);
        }
    }

    private static void flat(ClientGameTestContext context, TestSingleplayerContext world)
    {
        var server = world.getServer();
        world.getConnection().waitForChunksRender();
        freezeTime(server, "noon");
        server.runCommand("gamerule spawn_mobs false");
        // Nothing grows by itself, so every crop reaped was grown by the runes
        server.runCommand("gamerule random_tick_speed 0");
        server.runCommand("gamemode survival @a");
        server.runCommand("clear @a");
        server.runCommand("execute as @p run voidheart rune forget all");

        int plot = build(context, server, RuneRuinPlan.Kind.PLOT, PLOT);
        plotRuns(context, server);
        int kiln = build(context, server, RuneRuinPlan.Kind.KILN, KILN);
        kilnRuns(context, server);
        server.runOnServer(minecraft ->
        {
            var laid = LaidComplexes.get(minecraft.overworld());
            expect(!laid.dark().contains(plot) && !laid.dark().contains(kiln), "A ruin's runes should never go dark");
        });
        reading(context, server);
        rubbing(context, server);
        strangers(server);
        graving(context, server);
        ownRubbing(context, server);
        command(server);
    }

    private static int build(ClientGameTestContext context, TestServerContext server, RuneRuinPlan.Kind kind, BlockPos corner)
    {
        tp(server, corner.getX() + 5.5, Y, 12.5);
        waitFor(context, server, 200, "The ruin's chunks should load", minecraft ->
                minecraft.overworld().isLoaded(corner.offset(-2, 0, -2)) && minecraft.overworld().isLoaded(corner.offset(15, 0, 15)));
        return server.computeOnServer(minecraft ->
        {
            var laid = RuneRuins.build(minecraft.overworld(), kind, Rotation.NONE, 5, corner);
            expect(laid != null, "The " + kind + " should find room for its complex");
            return laid.id();
        });
    }

    private static void plotRuns(ClientGameTestContext context, TestServerContext server)
    {
        var seeds = PLOT.offset(1, 1, 4);
        var harvest = PLOT.offset(10, 1, 6);
        server.runOnServer(minecraft ->
        {
            expect(count(minecraft, seeds, Items.WHEAT_SEEDS) >= 8, "The plot's barrel should hold seeds");
            expect(count(minecraft, seeds, Items.BONE_MEAL) >= 8, "The plot's barrel should hold bone meal");
        });
        int before = server.computeOnServer(minecraft -> count(minecraft, harvest, Items.WHEAT));
        aimFrom(context, server, PLOT.getX() + 5.5, Y + 3, 13.5, PLOT.getX() + 5.5, Y, 3.5);
        context.takeScreenshot("rune-ruin-plot");
        waitFor(context, server, 1200, "The plot should reap a crop into its barrel", minecraft -> count(minecraft, harvest, Items.WHEAT) >= before + 2);
        context.takeScreenshot("rune-ruin-plot-reaped");
    }

    private static void kilnRuns(ClientGameTestContext context, TestServerContext server)
    {
        var ore = KILN.offset(2, 1, 2);
        var smelted = KILN.offset(8, 1, 2);
        server.runOnServer(minecraft ->
        {
            expect(!barrel(minecraft, ore).isEmpty(), "The kiln should hold ore");
            // Cleared unopened, it would still roll its loot later
            expect(!barrel(minecraft, smelted).isEmpty(), "The kiln should hold metal");
            barrel(minecraft, ore).clearContent();
        });
        // What it already took out has to arrive before what it smelts is counted
        context.waitTicks(100);
        server.runOnServer(minecraft ->
        {
            barrel(minecraft, smelted).clearContent();
            barrel(minecraft, ore).setItem(0, new ItemStack(Items.RAW_IRON, 9));
        });
        aimFrom(context, server, KILN.getX() + 5.5, Y + 3, 11.5, KILN.getX() + 5.5, Y, 2.5);
        context.takeScreenshot("rune-ruin-kiln");
        waitFor(context, server, 1200, () -> "The kiln should smelt every ore into the other barrel, got " + server.computeOnServer(minecraft ->
                count(minecraft, smelted, Items.IRON_INGOT) + " with " + count(minecraft, ore, Items.RAW_IRON) + " left, raw " + count(minecraft, smelted, Items.RAW_IRON)),
                minecraft -> count(minecraft, smelted, Items.IRON_INGOT) == 9 && barrel(minecraft, ore).isEmpty());
        context.waitTicks(60);
        server.runOnServer(minecraft -> expect(count(minecraft, smelted, Items.IRON_INGOT) == 9, "Smelting should make nothing out of nothing"));
        context.takeScreenshot("rune-ruin-kiln-smelted");
    }

    /** Only who has studied the glyphs is told what a ruin's rune waits for. */
    private static void reading(ClientGameTestContext context, TestServerContext server)
    {
        aimAtSmelter(context, server);
        waitForClient(context, 200, "One who can't read should be told so", minecraft -> overlay(minecraft).equals(Component.translatable("voidheart.rune.carving.unread").getString()));
        server.runOnServer(minecraft -> knowledge(minecraft).grant(id("ley_glyphs")));
        aimFrom(context, server, KILN.getX() + 5.5, Y, 9.5, KILN.getX() + 5.5, Y + 4, 20, 5);
        context.runOnClient(minecraft -> minecraft.gui.hud.setOverlayMessage(Component.empty(), false));
        aimAtSmelter(context, server);
        waitForClient(context, 200, "One who reads glyphs should be told what it waits for", minecraft ->
                !overlay(minecraft).isEmpty() && !overlay(minecraft).equals(Component.translatable("voidheart.rune.carving.unread").getString()));
        context.takeScreenshot("rune-ruin-reading");
    }

    private static void aimAtSmelter(ClientGameTestContext context, TestServerContext server)
    {
        aimFrom(context, server, KILN.getX() + 5.5, Y, 6.8, KILN.getX() + 5.5, G + 1, 4.5, 5);
    }

    /** A blank tablet used by hand on the smelter's rune holds the Kiln Line, still blank. */
    private static void rubbing(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(RuneContent.GRAVEN_TABLET)));
        context.waitTicks(5);
        aimAtSmelter(context, server);
        context.getInput().pressKey(options -> options.keyUse);
        waitFor(context, server, 40, "A blank tablet used on a rune should take its rubbing", minecraft ->
        {
            var held = player(minecraft).getMainHandItem().get(VoidHeartDataComponents.RUNE_RUBBING);
            return held != null && ComplexPatterns.named("kiln_line").matches(held);
        });
        server.runOnServer(minecraft -> expect(!player(minecraft).getMainHandItem().has(VoidHeartDataComponents.RUNE_COMPLEX), "A rubbing should grave nothing"));
        waitForClient(context, 20, "Taking it should name it", minecraft -> overlay(minecraft).contains("Kiln Line"));
        context.waitTicks(3);
        context.takeScreenshot("rune-ruin-rubbing");
    }

    private static void strangers(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var block = new BlockPos(KILN.getX() + 5, G, 12);
            var face = new RuneFace(block, Direction.UP);
            var rune = GearRuneClientTest.rune(net.voxelindustry.voidheart.common.content.rune.RuneCarrier.COMPLEX_NODE, Glyph.FIERY, Glyph.TOUCH, Glyph.TREAD);
            var laid = LaidComplexes.get(level).lay(level, id -> new LaidComplex(id, List.of(new LaidComplex.Node(rune, List.of(face))), List.of()),
                    new FacePower(-1, UUID.randomUUID(), Map.of()));
            var tablet = new ItemStack(RuneContent.GRAVEN_TABLET);
            expect(!ComplexInscribing.use(player(minecraft), tablet, block, Direction.UP).consumesAction(), "A stranger's rune should refuse a rubbing");
            expect(!tablet.has(VoidHeartDataComponents.RUNE_RUBBING), "A refused rubbing should leave the tablet blank");
            LaidComplexes.get(level).erase(level, laid.id());
        });
    }

    /** The table shows the rubbing's card, tells what it lacks, and lays the whole complex for its price. */
    private static void graving(ClientGameTestContext context, TestServerContext server)
    {
        var kiln = ComplexPatterns.named("kiln_line");
        resize(context, 1600, 900, 3);
        tp(server, 0.5, Y, 0.5);
        waitFor(context, server, 200, "The table's chunk should load", minecraft -> minecraft.overworld().isLoaded(TABLE));
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            minecraft.overworld().setBlockAndUpdate(TABLE, RuneContent.GRAVING_TABLE.defaultBlockState());
            table(minecraft).setOwner(player.getUUID());
            table(minecraft).work().setItem(0, player.getMainHandItem().copy());
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            GravingTableBlock.open(player, TABLE);
        });
        waitForClient(context, 40, "The Graving Table's screen should open", minecraft -> minecraft.gui.screen() instanceof GravingScreen);
        waitForClient(context, 40, "The rubbing's card should show unasked", minecraft -> screen(minecraft).pinShown());
        expectNote(context, "Needs", "Without Woven Runes it should say what it needs");
        context.takeScreenshot("rune-ruin-table-untaught");

        server.runOnServer(minecraft ->
        {
            for (var research : List.of("greater_glyphs", "graven_faces", "woven_runes"))
                knowledge(minecraft).grant(id(research));
            knowledge(minecraft).attune(3);
        });
        expectNote(context, "Lacking", "A missing price should be told");
        expectClient(context, "The list should hold the rubbing first", minecraft -> screen(minecraft).patternPosition(kiln) != null);
        server.runOnServer(minecraft ->
        {
            var price = GravingPrice.of(kiln.design());
            var inventory = player(minecraft).getInventory();
            inventory.add(new ItemStack(RuneContent.LESSER_SLATE, price.slates().get(SlateSize.LESSER)));
            inventory.add(new ItemStack(VoidHeartItems.MEMORIAM_SHARD, price.memoriam()));
            inventory.add(new ItemStack(RuneContent.GRAVING_INK, price.ink()));
            table(minecraft).receive(EssenceRegistry.SUFFERING, 1_000);
            table(minecraft).receive(EssenceRegistry.FIERY, 1_000);
        });
        waitForClient(context, 40, "With its price at hand it should be ready to lay", minecraft -> screen(minecraft).layReady());
        context.takeScreenshot("rune-ruin-table");

        // Another pattern picked puts it aside, and its own plate brings it back
        click(context, context.computeOnClient(minecraft -> screen(minecraft).patternPosition(ComplexPatterns.named("item_line"))));
        waitForClient(context, 40, "Another pattern picked should show its own card", minecraft -> PinnedPage.isPatternPinned(id("item_line"))
                && screen(minecraft).patternNodePosition(1) != null && screen(minecraft).patternNodePosition(2) == null);
        click(context, context.computeOnClient(minecraft -> screen(minecraft).patternPosition(kiln)));
        waitForClient(context, 20, "Its plate should bring it back", minecraft -> screen(minecraft).patternNodePosition(2) != null);
        expectClient(context, "A rubbing should leave the player's pin as it was", minecraft -> PinnedPage.isPatternPinned(id("item_line")));
        // Its pin's mark puts it aside too
        click(context, context.computeOnClient(minecraft -> screen(minecraft).pinUnpinPosition()));
        waitForClient(context, 20, "Its pin should put it aside", minecraft -> screen(minecraft).patternNodePosition(2) == null);
        expectClient(context, "Putting it aside should not unpin the player's own", minecraft -> PinnedPage.isPatternPinned(id("item_line")));
        click(context, context.computeOnClient(minecraft -> screen(minecraft).patternPosition(kiln)));
        waitForClient(context, 20, "It should be ready again", minecraft -> screen(minecraft).patternNodePosition(2) != null && screen(minecraft).layReady());
        click(context, context.computeOnClient(minecraft -> screen(minecraft).layPosition()));
        waitForClient(context, 40, "The press should lay the whole Kiln Line", minecraft -> kiln.matches(screen(minecraft).getMenu().design()));
        server.runOnServer(minecraft ->
        {
            var inventory = player(minecraft).getInventory();
            expect(inventory.countItem(RuneContent.LESSER_SLATE) == 0 && inventory.countItem(RuneContent.GRAVING_INK) == 0
                    && inventory.countItem(VoidHeartItems.MEMORIAM_SHARD) == 0, "Laying should take the whole price");
        });
        context.getInput().setCursorPos(2, 2);
        context.waitTicks(5);
        context.takeScreenshot("rune-ruin-table-laid");

        // A rubbing of the very pattern pinned is one card, which its pin puts away whole
        var pinned = ComplexPatterns.named("item_line");
        expectClient(context, "The Item Line should still be pinned", minecraft -> PinnedPage.isPatternPinned(pinned.id()));
        layRubbing(server, pinned.design());
        waitForClient(context, 40, "The Item Line's rubbing should show", minecraft -> screen(minecraft).getMenu().rubbing() == pinned && screen(minecraft).pinShown());
        click(context, context.computeOnClient(minecraft -> screen(minecraft).pinUnpinPosition()));
        waitForClient(context, 20, "One press should put the rubbing and its pin away", minecraft -> !screen(minecraft).pinShown()
                && !PinnedPage.isPatternPinned(pinned.id()));
        // Put aside, it is only so until its tablet leaves
        server.runOnServer(minecraft -> table(minecraft).work().setItem(0, ItemStack.EMPTY));
        waitForClient(context, 40, "The table should be empty", minecraft -> !screen(minecraft).getMenu().onTablet());
        context.waitTicks(2);
        layRubbing(server, pinned.design());
        waitForClient(context, 40, "Another tablet's rubbing should show again", minecraft -> screen(minecraft).pinShown());
        // A press aimed at one tablet's rubbing lays nothing from another's
        server.runOnServer(minecraft ->
        {
            var menu = (net.voxelindustry.voidheart.common.content.rune.GravingMenu) player(minecraft).containerMenu;
            table(minecraft).work().setItem(0, rubbed(ComplexPatterns.named("quarry").design().toggled(0, 1)));
            var seen = menu.layPattern(menu.rubbing());
            table(minecraft).work().setItem(0, rubbed(kiln.design()));
            player(minecraft).setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            expect(!menu.press(player(minecraft), seen) && menu.design().isEmpty(), "A press should lay only the rubbing it was aimed at");
            expect(menu.press(player(minecraft), menu.layPattern(menu.rubbing())), "Aimed at the rubbing there it should lay it");
            player(minecraft).setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        });
        context.runOnClient(minecraft -> PinnedPage.unpin());
    }

    private static ItemStack rubbed(net.voxelindustry.voidheart.common.content.rune.complex.ComplexDesign design)
    {
        var tablet = new ItemStack(RuneContent.GRAVEN_TABLET);
        tablet.set(VoidHeartDataComponents.RUNE_RUBBING, design);
        return tablet;
    }

    private static void layRubbing(TestServerContext server, net.voxelindustry.voidheart.common.content.rune.complex.ComplexDesign design)
    {
        server.runOnServer(minecraft -> table(minecraft).work().setItem(0, rubbed(design)));
    }

    /** A complex of the player's own making, no known pattern, is offered as a rubbing that names each rune by its glyphs. */
    private static void ownRubbing(ClientGameTestContext context, TestServerContext server)
    {
        var quarry = ComplexPatterns.named("quarry").design().toggled(0, 1);
        server.runOnServer(minecraft ->
        {
            var tablet = new ItemStack(RuneContent.GRAVEN_TABLET);
            tablet.set(VoidHeartDataComponents.RUNE_RUBBING, quarry);
            table(minecraft).work().setItem(0, tablet);
        });
        waitForClient(context, 40, "The rubbing of an own complex should show", minecraft -> screen(minecraft).patternNodePosition(3) != null);
        context.waitTicks(3);
        context.takeScreenshot("rune-ruin-table-own");
        resize(context, 854, 480, 2);
        context.waitTicks(5);
        context.takeScreenshot("rune-ruin-table-own-small");
        server.runCommand("gamemode creative @a");
        server.runOnServer(minecraft ->
        {
            for (var research : List.of("supreme_glyphs"))
                knowledge(minecraft).grant(id(research));
            knowledge(minecraft).attune(5);
        });
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var menu = (net.voxelindustry.voidheart.common.content.rune.GravingMenu) player(minecraft).containerMenu;
            var rubbing = menu.rubbing();
            expect(rubbing != null && menu.press(player(minecraft), menu.layPattern(rubbing)), "The rubbing of an own complex should lay");
            expect(rubbing.matches(menu.design()), "It should lay just what was rubbed");

            // Deep memoriam answers for the temper and for the slate's memory, but never one shard for both
            var player = player(minecraft);
            var deep = GearRuneClientTest.rune(SlateSize.GREATER, net.voxelindustry.voidheart.common.content.rune.RuneCarrier.COMPLEX_NODE, Glyph.FIERY, Glyph.TOUCH,
                    Glyph.TREAD, Glyph.DEEP);
            var design = net.voxelindustry.voidheart.common.content.rune.complex.ComplexDesign.EMPTY.withNode(deep);
            var price = GravingPrice.of(design);
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            player.getInventory().clearContent();
            table(minecraft).receive(EssenceRegistry.FIERY, 1_000);
            player.getInventory().add(new ItemStack(RuneContent.slate(SlateSize.GREATER)));
            player.getInventory().add(new ItemStack(RuneContent.GRAVING_INK, price.ink()));
            var shard = net.voxelindustry.voidheart.common.content.crystal.CrystalBundles.shards(net.voxelindustry.voidheart.common.content.crystal.CrystalKind.MEMORIAM,
                    price.memoriam(), net.voxelindustry.voidheart.common.content.crystal.CrystalHabit.DEEP);
            player.getInventory().add(shard.copy());
            table(minecraft).work().setItem(0, rubbed(design));
            expect(!menu.press(player, menu.layPattern(menu.rubbing())), "One Deep memoriam should not pay twice");
            expect(player.getInventory().countItem(VoidHeartItems.MEMORIAM_SHARD) == price.memoriam(), "A refused price should take nothing");
            player.getInventory().add(shard.copyWithCount(price.shards().get(Glyph.DEEP)));
            expect(menu.press(player, menu.layPattern(menu.rubbing())), "With one for each it should lay");
            expect(player.getInventory().countItem(VoidHeartItems.MEMORIAM_SHARD) == 0, "Laying should take both");
            player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        });
        resize(context, 1600, 900, 3);
        context.setScreen(() -> null);
        context.waitTicks(3);
    }

    private static void command(TestServerContext server)
    {
        tp(server, 100.5, Y, 0.5);
        for (var kind : List.of("plot", "kiln"))
        {
            int before = server.computeOnServer(minecraft -> LaidComplexes.get(minecraft.overworld()).complexes().size());
            server.runCommand("execute as @p at @s run voidheart rune ruin " + kind);
            server.runOnServer(minecraft -> expect(LaidComplexes.get(minecraft.overworld()).complexes().size() == before + 1, "The command should build a working " + kind));
            tp(server, 130.5, Y, 0.5);
        }
    }

    // In generated land

    private record Site(BlockPos corner, RuneRuinPlan plan, int wall)
    {
    }

    private static void generated(ClientGameTestContext context, TestSingleplayerContext world)
    {
        var server = world.getServer();
        world.getConnection().waitForChunksRender();
        freezeTime(server, "noon");
        server.runCommand("gamemode spectator @a");
        hideGui(context, true);
        try
        {
            var sites = server.computeOnServer(RuneRuinClientTest::sites);
            System.out.println("[RuneRuin] " + sites.stream().map(site -> site.plan().kind() + " at " + site.corner().toShortString() + ", land " + site.wall() + " over its floor").toList());
            var kinds = EnumSet.noneOf(RuneRuinPlan.Kind.class);
            sites.forEach(site -> kinds.add(site.plan().kind()));
            expect(kinds.size() == RuneRuinPlan.Kind.values().length, "Both kinds should generate near the spawn, got " + kinds + " of " + sites.size());
            expect(sites.stream().allMatch(site -> site.wall() <= MAX_WALL), "No ruin should sit in a notch");

            for (var kind : RuneRuinPlan.Kind.values())
            {
                var site = sites.stream().filter(found -> found.plan().kind() == kind).findFirst().orElseThrow();
                visit(context, world, site);
            }
            staysBroken(context, server, sites.stream().filter(site -> site.plan().kind() == RuneRuinPlan.Kind.PLOT).findFirst().orElseThrow());
        }
        finally
        {
            hideGui(context, false);
        }
    }

    private static void visit(ClientGameTestContext context, TestSingleplayerContext world, Site site)
    {
        var server = world.getServer();
        var middle = site.corner().offset(site.plan().width() / 2, 1, site.plan().depth() / 2);
        var name = site.plan().kind().getSerializedName();
        aimFrom(context, server, middle.getX() + 7.5, middle.getY() + 7, middle.getZ() + 9.5, middle.getX() + 0.5, middle.getY(), middle.getZ() + 0.5);
        waitFor(context, server, 200, "The " + name + "'s complex should be laid as its chunk loads", minecraft -> complexAt(minecraft, site) != null);
        server.runOnServer(minecraft ->
        {
            var laid = LaidComplexes.get(minecraft.overworld());
            expect(laid.power(complexAt(minecraft, site).id()).ruined(), "A ruin's complex should be nobody's");
            expect(laid.complexes().stream().filter(complex -> complex.home() == complexAt(minecraft, site).home()).count() == 1, "It should be laid once");
        });
        // It runs where it was found
        if (site.plan().kind() == RuneRuinPlan.Kind.KILN)
        {
            var smelted = site.plan().pins().get(2).block().offset(site.corner());
            int before = server.computeOnServer(minecraft -> metal(minecraft, smelted));
            waitFor(context, server, 1200, "A generated kiln should smelt", minecraft -> metal(minecraft, smelted) > before);
        }
        else
        {
            var harvest = site.plan().pins().get(2).block().offset(site.corner());
            int before = server.computeOnServer(minecraft -> count(minecraft, harvest, Items.WHEAT));
            waitFor(context, server, 1200, "A generated plot should reap", minecraft -> count(minecraft, harvest, Items.WHEAT) > before);
        }
        world.getConnection().waitForChunksRender();
        context.waitTicks(20);
        context.takeScreenshot("rune-ruin-generated-" + name);
        // And level with it, to see how its floor meets the land
        aimFrom(context, server, middle.getX() + 0.5 - 8, middle.getY() + 2, middle.getZ() + 0.5 + 9, middle.getX() + 0.5, middle.getY(), middle.getZ() + 0.5);
        context.waitTicks(10);
        context.takeScreenshot("rune-ruin-generated-" + name + "-low");
    }

    /** A complex broken in a ruin isn't laid again as its chunk comes back. */
    private static void staysBroken(ClientGameTestContext context, TestServerContext server, Site site)
    {
        var middle = site.corner().offset(4, 12, 4);
        tpFlying(server, middle.getX(), middle.getY(), middle.getZ());
        waitFor(context, server, 200, "The ruin should be loaded with its complex", minecraft -> complexAt(minecraft, site) != null);
        // The plot's first rune is paid from its barrel, which was once read while the chunk holding both was still loading, hanging the game
        reload(context, server, site);
        waitFor(context, server, 200, "A complex should come back with its chunk, lit", minecraft ->
        {
            var complex = complexAt(minecraft, site);
            return complex != null && !LaidComplexes.get(minecraft.overworld()).dark().contains(complex.id());
        });
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.destroyBlock(site.plan().pins().get(1).block().offset(site.corner()), false);
        });
        waitFor(context, server, 100, "Breaking a rune's block should erase the complex", minecraft -> complexAt(minecraft, site) == null);
        reload(context, server, site);
        context.waitTicks(40);
        server.runOnServer(minecraft -> expect(complexAt(minecraft, site) == null, "A broken complex should not be laid again"));
    }

    private static void reload(ClientGameTestContext context, TestServerContext server, Site site)
    {
        var middle = site.corner().offset(4, 12, 4);
        server.runCommand("tp @a " + (middle.getX() + 2000) + " 200 " + middle.getZ());
        waitFor(context, server, 1200, "The ruin's chunk should unload", minecraft -> !minecraft.overworld().isLoaded(site.corner()));
        tpFlying(server, middle.getX(), middle.getY(), middle.getZ());
        waitFor(context, server, 400, "The ruin's chunk should come back", minecraft -> minecraft.overworld().isLoaded(site.corner()));
    }

    private static @org.jspecify.annotations.Nullable LaidComplex complexAt(MinecraftServer minecraft, Site site)
    {
        var start = site.plan().start();
        var graved = LaidComplexes.get(minecraft.overworld()).gravedOn(new RuneFace(start.block().offset(site.corner()), start.facing()));
        return graved == null ? null : graved.complex();
    }

    /** The rune ruins in the cells round the spawn, their chunks generated, and how far the land just outside each rises over its floor. */
    private static List<Site> sites(MinecraftServer minecraft)
    {
        var level = minecraft.overworld();
        var placement = (RandomSpreadStructurePlacement) minecraft.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET)
                .getOrThrow(ResourceKey.create(Registries.STRUCTURE_SET, id("rune_ruin"))).value().placement();
        var structure = minecraft.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(ResourceKey.create(Registries.STRUCTURE, id("rune_ruin"))).value();
        var spawn = player(minecraft).blockPosition();
        int cellX = Math.floorDiv(spawn.getX() >> 4, placement.spacing());
        int cellZ = Math.floorDiv(spawn.getZ() >> 4, placement.spacing());
        var sites = new ArrayList<Site>();
        for (int dx = -CELLS; dx <= CELLS; dx++)
            for (int dz = -CELLS; dz <= CELLS; dz++)
            {
                var at = placement.getPotentialStructureChunk(level.getSeed(), (cellX + dx) * placement.spacing(), (cellZ + dz) * placement.spacing());
                var start = level.getChunk(at.x(), at.z(), net.minecraft.world.level.chunk.status.ChunkStatus.STRUCTURE_STARTS).getStartForStructure(structure);
                if (start == null || !start.isValid() || !(start.getPieces().getFirst() instanceof RuneRuinPiece piece))
                    continue;
                var plan = piece.plan();
                var corner = piece.corner();
                int highest = Integer.MIN_VALUE;
                for (int x = -2; x < plan.width() + 2; x++)
                    for (int z = -2; z < plan.depth() + 2; z++)
                        if (x < 0 || z < 0 || x >= plan.width() || z >= plan.depth())
                            highest = Math.max(highest, land(minecraft, corner.getX() + x, corner.getZ() + z));
                sites.add(new Site(corner, plan, highest - corner.getY()));
            }
        return sites;
    }

    /** The land's own top block in a column, under any tree. */
    private static int land(MinecraftServer minecraft, int x, int z)
    {
        var level = minecraft.overworld();
        level.getChunk(x >> 4, z >> 4);
        int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        // A branch may hang over open air, so whatever holds nobody up is passed as well
        while (top > level.getMinY() && overLand(level, new BlockPos(x, top - 1, z)))
            top--;
        return top - 1;
    }

    private static boolean overLand(net.minecraft.server.level.ServerLevel level, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        return state.is(net.minecraft.tags.BlockTags.LOGS) || state.is(net.minecraft.tags.BlockTags.LEAVES) || state.getCollisionShape(level, pos).isEmpty();
    }

    private static int metal(MinecraftServer minecraft, BlockPos pos)
    {
        return count(minecraft, pos, Items.IRON_INGOT) + count(minecraft, pos, Items.COPPER_INGOT) + count(minecraft, pos, Items.GOLD_INGOT);
    }

    private static int count(MinecraftServer minecraft, BlockPos pos, Item item)
    {
        return barrel(minecraft, pos).countItem(item);
    }

    private static BarrelBlockEntity barrel(MinecraftServer minecraft, BlockPos pos)
    {
        expect(minecraft.overworld().getBlockEntity(pos) instanceof BarrelBlockEntity, "A barrel should stand at " + pos.toShortString());
        return (BarrelBlockEntity) minecraft.overworld().getBlockEntity(pos);
    }

    private static void expectNote(ClientGameTestContext context, String part, String message)
    {
        waitForClient(context, 40, message + ", got " + context.computeOnClient(RuneRuinClientTest::notes),
                minecraft -> notes(minecraft).stream().anyMatch(note -> note.contains(part)));
    }

    private static List<String> notes(Minecraft minecraft)
    {
        return minecraft.gui.screen() instanceof GravingScreen graving ? graving.pinNotes().stream().map(Component::getString).toList() : List.of();
    }

    private static GravingScreen screen(Minecraft minecraft)
    {
        return (GravingScreen) minecraft.gui.screen();
    }

    private static GravingTableTile table(MinecraftServer minecraft)
    {
        return (GravingTableTile) minecraft.overworld().getBlockEntity(TABLE);
    }
}
