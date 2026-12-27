package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.content.rune.mark.GravenMarks;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.client.render.oculus.ReckoningHologram;
import net.voxelindustry.voidheart.client.screen.HoardScreen;
import net.voxelindustry.voidheart.common.content.beam.ForgeFrame;
import net.voxelindustry.voidheart.common.content.chthonian.ChthonianContent;
import net.voxelindustry.voidheart.common.content.crystal.BundleSize;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.RavenousCollectorTile;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.content.crystal.CrystalKind;
import net.voxelindustry.voidheart.common.content.hoard.HoardContent;
import net.voxelindustry.voidheart.common.content.hoard.HoardCofferTile;
import net.voxelindustry.voidheart.common.content.hoard.PocketHoard;
import net.voxelindustry.voidheart.common.content.oculus.OculusTableStructure;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.shatterforge.ShatterForgeLayout;
import net.voxelindustry.voidheart.common.content.works.OfficiantTile;
import net.voxelindustry.voidheart.common.content.works.WorksCatalogues;
import net.voxelindustry.voidheart.common.content.works.WorksContent;
import net.voxelindustry.voidheart.common.content.works.WorksState;
import net.voxelindustry.voidheart.common.energy.creative.CreativeEnergyContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartRecipes;
import net.voxelindustry.voidheart.common.world.VoidPocketState;

import java.util.List;
import net.voxelindustry.voidheart.common.content.works.WorksGraph;
import net.voxelindustry.voidheart.common.content.works.WorksPlan;
import java.util.function.Function;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A Memoriam Lens set in an Oculus Table makes a Reckoning: used with an empty hand it opens the owner's hoard on its works tab, which lists what the
 * Officiants' stations can make, draws the plan for a chosen item, begins it as an order whose progress it shows, and keeps a level in the hoard.
 * The table itself shows the running order as a map laid on it, a sigil while idle. Sneaking takes the lens back.
 */
public class ReckoningClientTest implements FabricClientGameTest
{
    private static final BlockPos WELL   = new BlockPos(0, FLAT_FEET - 3, 0);
    private static final BlockPos TABLE  = new BlockPos(8, FLAT_FEET, -6);
    private static final BlockPos ALTAR  = new BlockPos(0, FLAT_FEET, 8);
    private static final List<BlockPos> PILLARS = List.of(
            new BlockPos(-1, 0, 3), new BlockPos(1, 0, 3), new BlockPos(1, 0, -3), new BlockPos(-1, 0, -3),
            new BlockPos(3, 0, -1), new BlockPos(3, 0, 1), new BlockPos(-3, 0, -1), new BlockPos(-3, 0, 1));
    private static final BlockPos OCULUS = new BlockPos(-6, FLAT_FEET, -6);
    private static final BlockPos FORGE  = new BlockPos(-9, FLAT_FEET, 10);

    private static final ItemVariant PEARL = ItemVariant.of(VoidHeartItems.VOID_PEARL);
    private static final ItemVariant SHARD = ItemVariant.of(VoidHeartItems.ENDER_SHARD);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            // Survival, so setting the lens in uses it up
            server.runCommand("gamemode survival @a");
            context.waitTicks(20);
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

            server.runOnServer(ReckoningClientTest::buildBase);
            // Officiants make their stations known on their first ticks
            context.waitTicks(25);

            checkTrimmedGraph();
            setLens(context, server);
            checkUnpoweredRefuses(context, server);
            openReckoning(context, server);
            checkPlan(context, server);
            checkOrder(context, server);
            checkKeep(context, server);
            checkKeptOrderCancelled(context, server);
            checkCovenantWorks(context, server);
            checkEssencePlan(context, server);
            checkAwaitedRite(context, server);
            checkCraftLeftoversNotFromHoard(server);
            checkRoster(context, server);
            checkUnservedTable(context, server);
            checkUnfitForge(context, server);
            checkHoardTab(context, server);
            takeLensBack(context, server);
            server.runCommand("gamemode creative @a");
        }
    }

    /**
     * A rail from iron ingots unpacked from a block shows the ingots as wanted while the hoard holds no block, and keeps the unpacking once it holds one.
     */
    private static void checkTrimmedGraph()
    {
        int table = net.voxelindustry.voidheart.common.content.works.StationKind.TABLE.ordinal();
        java.util.function.LongFunction<WorksGraph> rail = blocksHeld -> new WorksGraph(List.of(
                new WorksGraph.Node(ItemVariant.of(Items.RAIL), 16, 0, 1, "rail", table, 0, false),
                new WorksGraph.Node(ItemVariant.of(Items.IRON_INGOT), 6, 0, 1, "ingots_from_block", table, 0, true),
                new WorksGraph.Node(ItemVariant.of(Items.IRON_BLOCK), 1, blocksHeld, 0, "", -1, 1 - blocksHeld, false),
                new WorksGraph.Node(ItemVariant.of(Items.STICK), 1, 1, 0, "", -1, 0, false)),
                List.of(new WorksGraph.Edge(0, 1, 6), new WorksGraph.Edge(1, 2, 1), new WorksGraph.Edge(0, 3, 1)), java.util.Map.of(), List.of());

        var trimmed = rail.apply(0).trimmed();
        expect(trimmed.nodes().stream().map(node -> node.item().getItem()).toList().equals(List.of(Items.RAIL, Items.IRON_INGOT, Items.STICK)),
                "the trimmed rail shows " + trimmed.nodes());
        expect(!trimmed.nodes().get(1).isMade() && trimmed.nodes().get(1).lacking() == 6, "the ingots are not shown as wanted: " + trimmed.nodes().get(1));
        expect(trimmed.edges().equals(List.of(new WorksGraph.Edge(0, 1, 6), new WorksGraph.Edge(0, 2, 1))), "the trimmed rail's arcs are " + trimmed.edges());
        var held = rail.apply(1);
        expect(held.trimmed() == held, "a block in the hoard was trimmed from the plan");
    }

    private static PocketHoard.Hoard hoard(MinecraftServer minecraft)
    {
        return PocketHoard.get(minecraft).of(player(minecraft).getUUID());
    }

    private static long held(MinecraftServer minecraft, ItemLike item)
    {
        return hoard(minecraft).count(ItemVariant.of(item));
    }

    private static void officiant(ServerLevel level, BlockPos pos, MinecraftServer minecraft)
    {
        level.setBlockAndUpdate(pos, WorksContent.OFFICIANT.defaultBlockState());
        ((OfficiantTile) level.getBlockEntity(pos)).setOwner(player(minecraft).getUUID());
    }

    /**
     * A pocket with a large coffer, a field covering the stations, an Officiant under a crafting table and an altar, and an Oculus Table.
     */
    private static void buildBase(MinecraftServer minecraft)
    {
        var owner = player(minecraft).getUUID();
        var pockets = VoidPocketState.getVoidPocketState(minecraft.overworld());
        pockets.createPocket(minecraft.getLevel(VoidHeart.VOID_WORLD_KEY), owner);
        var voidLevel = minecraft.getLevel(VoidHeart.VOID_WORLD_KEY);
        var coffer = pockets.getHeartData(owner).pocketPos().offset(3, 0, 3);
        voidLevel.setBlockAndUpdate(coffer, HoardContent.HOARD_COFFER.defaultBlockState());
        ((HoardCofferTile) voidLevel.getBlockEntity(coffer)).setBundle(new ItemStack(CrystalBundles.bundle(CrystalKind.MEMORIAM, BundleSize.LARGE)));

        var level = minecraft.overworld();
        level.setBlockAndUpdate(WELL, CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState());
        level.setBlockAndUpdate(TABLE, Blocks.CRAFTING_TABLE.defaultBlockState());
        officiant(level, TABLE.below(), minecraft);
        level.setBlockAndUpdate(ALTAR, VoidHeartBlocks.VOID_ALTAR.defaultBlockState());
        for (var offset : PILLARS)
            level.setBlockAndUpdate(ALTAR.offset(offset), VoidHeartBlocks.VOID_PILLAR.defaultBlockState());
        officiant(level, ALTAR.below(), minecraft);

        Knowledge.lockOf(minecraft.registryAccess(), id("altar/void_pearl")).ifPresent(knowledge(minecraft)::grant);
        // Granted before any catalogue is built, since one stays cached a while and would not see research done later
        Knowledge.lockOf(minecraft.registryAccess(), id("altar/beam_focus")).ifPresent(knowledge(minecraft)::grant);
        hoard(minecraft).insert(ItemVariant.of(Items.ENDER_PEARL), 1);
        hoard(minecraft).insert(ItemVariant.of(Items.OBSIDIAN), 2);
        hoard(minecraft).insert(ItemVariant.of(Items.COBBLESTONE), 300);
    }

    private static <T> T onScreen(ClientGameTestContext context, Function<HoardScreen, T> read)
    {
        return context.computeOnClient(minecraft ->
        {
            if (!(minecraft.gui.screen() instanceof HoardScreen screen))
                throw new AssertionError("expected the Reckoning open, found " + minecraft.gui.screen());
            return read.apply(screen);
        });
    }

    private static void clickControl(ClientGameTestContext context, String name)
    {
        click(context, onScreen(context, screen -> screen.worksControl(name)));
        context.waitTicks(3);
    }

    private static void waitOnScreen(ClientGameTestContext context, int maxTicks, String message, Function<HoardScreen, Boolean> condition)
    {
        for (int tick = 0; tick < maxTicks; tick++)
        {
            if (onScreen(context, condition))
                return;
            context.waitTick();
        }
        throw new AssertionError(message);
    }

    private static void shot(ClientGameTestContext context, String name)
    {
        context.getInput().pressKey(InputConstants.KEY_F1);
        context.takeScreenshot(name);
        context.getInput().pressKey(InputConstants.KEY_F1);
    }

    /**
     * A lens used on the table is set in and used up.
     */
    private static void setLens(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("item replace entity @a weapon.mainhand with voidheart:memoriam_lens");
        server.runCommand("fill " + (OCULUS.getX() - 1) + " " + OCULUS.getY() + " " + (OCULUS.getZ() - 1) + " " + (OCULUS.getX() + 1) + " " + OCULUS.getY() + " "
                + (OCULUS.getZ() + 1) + " voidheart:oculus_table");
        context.waitTicks(10);
        aimFrom(context, server, OCULUS.getX() + 0.5, FLAT_FEET, OCULUS.getZ() - 2.5, OCULUS.getX() + 0.5, OCULUS.getY() + 0.6, OCULUS.getZ() + 0.5, 5);
        rightClick(context);
        server.runOnServer(minecraft ->
        {
            var tile = OculusTableStructure.getTile(minecraft.overworld(), OCULUS);
            expect(tile != null && tile.getView().reckoning(), "the lens was not set in the table");
            expect(player(minecraft).getMainHandItem().isEmpty(), "the lens was not used up: " + player(minecraft).getMainHandItem());
        });
        context.waitTicks(20);
        expect(context.computeOnClient(minecraft -> ReckoningHologram.shown()) == null, "the table shows an order before any was begun");
        server.runCommand("gamemode spectator @a");
        tableView(context, server, "reckoning-hologram-idle", 0, 1.2, 2.8);
        server.runCommand("gamemode survival @a");
        aimAtTable(context, server);
    }

    private static void aimAtTable(ClientGameTestContext context, TestServerContext server)
    {
        aimFrom(context, server, OCULUS.getX() + 0.5, FLAT_FEET, OCULUS.getZ() - 2.5, OCULUS.getX() + 0.5, OCULUS.getY() + 0.6, OCULUS.getZ() + 0.5, 5);
    }

    /**
     * A shot of the table from its centre's offset, looking at the middle of its top, once the map has turned to face that side.
     */
    private static void tableView(ClientGameTestContext context, TestServerContext server, String name, double dx, double dy, double dz)
    {
        double x = OCULUS.getX() + 0.5;
        double z = OCULUS.getZ() + 0.5;
        // A half turn of the map takes 20 ticks
        aimFrom(context, server, x + dx, FLAT_FEET + dy, z + dz, x, OCULUS.getY() + 0.5, z, 25);
        shot(context, name);
    }

    /**
     * With no field around it the Reckoning won't open, as a Fold won't, so neither is a free door onto the hoard.
     */
    private static void checkUnpoweredRefuses(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> minecraft.overworld().removeBlock(WELL, false));
        context.waitTicks(5);
        rightClick(context);
        context.waitTicks(10);
        expect(context.computeOnClient(minecraft -> !(minecraft.gui.screen() instanceof HoardScreen)), "an unpowered Reckoning opened onto the hoard");
        server.runOnServer(minecraft -> minecraft.overworld().setBlockAndUpdate(WELL, CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState()));
        context.waitTicks(5);
    }

    /**
     * An empty hand opens the Reckoning on the works tab, listing what the table and altar can make.
     */
    private static void openReckoning(ClientGameTestContext context, TestServerContext server)
    {
        rightClick(context);
        waitOnScreen(context, 40, "the Reckoning listed nothing makeable",
                screen -> screen.getMenu().isWorks() && screen.worksShown() && screen.getMenu().getMakeable().contains(PEARL)
                        && screen.getMenu().getMakeable().contains(SHARD));
        shot(context, "reckoning-list");
    }

    /**
     * A Void Pearl chosen draws its plan through the table's ender and obsidian shards; two of them lack what the hoard holds.
     */
    private static void checkPlan(ClientGameTestContext context, TestServerContext server)
    {
        click(context, onScreen(context, screen -> screen.makeableCenter(PEARL)));
        waitOnScreen(context, 40, "no plan came for the Void Pearl",
                screen -> screen.getMenu().getPlan() != null && screen.getMenu().getPlan().item().equals(PEARL));
        var nodes = onScreen(context, screen -> screen.getMenu().getPlan().graph().nodes());
        expect(nodes.size() >= 4, "the Void Pearl plan drew only " + nodes);
        expect(nodes.stream().allMatch(node -> node.lacking() == 0), "the Void Pearl plan lacks " + nodes);
        expect(nodes.stream().anyMatch(node -> node.item().equals(SHARD) && node.isMade()), "the plan makes no ender shards: " + nodes);

        int shard = nodes.indexOf(nodes.stream().filter(node -> node.item().equals(SHARD)).findFirst().orElseThrow());
        hover(context, onScreen(context, screen -> screen.nodeCenter(shard)));
        shot(context, "reckoning-plan");

        // The wheel zooms the graph and dragging pans it, and the plates are still aimed at where they are drawn
        var center = onScreen(context, HoardScreen::worksRegionCenter);
        hover(context, center);
        context.getInput().scroll(1);
        context.getInput().scroll(1);
        context.waitTicks(2);
        var zoom = onScreen(context, HoardScreen::worksZoom);
        expect(zoom > 1.3F, "two notches zoomed the graph to " + zoom);
        double scale = context.computeOnClient(minecraft -> minecraft.getWindow().getGuiScale());
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(1);
        context.getInput().moveCursor(-24 * scale, -12 * scale);
        context.waitTicks(2);
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
        var pan = onScreen(context, HoardScreen::worksPan);
        expect(pan[0] < -10 && pan[1] < -4, "dragging panned the graph to " + pan[0] + ", " + pan[1]);
        hover(context, onScreen(context, screen -> screen.nodeCenter(shard)));
        shot(context, "reckoning-plan-zoomed");
        expect(onScreen(context, screen -> screen.getMenu().getPlan() != null), "panning lost the plan");
        hover(context, center);
        context.getInput().scroll(-1);
        context.getInput().scroll(-1);
        context.waitTicks(2);

        clickControl(context, "more");
        waitOnScreen(context, 40, "no plan came for two Void Pearls", screen -> screen.getMenu().getPlan() != null && screen.getMenu().getPlan().count() == 2);
        var lacking = onScreen(context, screen -> screen.getMenu().getPlan().graph().nodes().stream().filter(node -> node.lacking() > 0).count());
        expect(lacking > 0, "two Void Pearls lack nothing from one ender pearl");
        var begin = onScreen(context, screen -> screen.worksControlText("begin"));
        expect(begin.equals("Queue anyway"), "a plan lacking ingredients offers " + begin);
        hover(context, new int[] { 2, 2 });
        shot(context, "reckoning-plan-lacking");
        // Hovered, the whisper lists everything the plan lacks
        hover(context, onScreen(context, HoardScreen::whisperCenter));
        shot(context, "reckoning-lacking-list");
        clickControl(context, "less");
        waitOnScreen(context, 40, "the plan did not go back to one", screen -> screen.getMenu().getPlan() != null && screen.getMenu().getPlan().count() == 1);
        expect(onScreen(context, screen -> screen.worksControlText("begin")).equals("Begin"), "a plan lacking nothing does not offer Begin");

        // An amount typed in plans that many, and Escape goes back a step rather than closing the screen
        click(context, onScreen(context, screen -> screen.worksControl("amount")));
        for (int i = 0; i < 4; i++)
            context.getInput().pressKey(InputConstants.KEY_BACKSPACE);
        context.getInput().typeChars("12");
        waitOnScreen(context, 40, "no plan came for twelve typed Void Pearls", screen -> screen.getMenu().getPlan() != null && screen.getMenu().getPlan().count() == 12);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(2);
        expect(onScreen(context, screen -> !screen.worksGraphShown()), "Escape did not go back from the plan");
        click(context, onScreen(context, screen -> screen.makeableCenter(PEARL)));
        waitOnScreen(context, 40, "the plan never came back", screen -> screen.getMenu().getPlan() != null && screen.getMenu().getPlan().item().equals(PEARL));
        for (int i = 0; i < 11; i++)
            clickControl(context, "less");
        waitOnScreen(context, 40, "the plan did not go back to one", screen -> screen.getMenu().getPlan() != null && screen.getMenu().getPlan().count() == 1);
    }

    /**
     * Begun, the plan becomes an order the Officiants work, shown with its progress until the pearl is in the hoard.
     */
    private static void checkOrder(ClientGameTestContext context, TestServerContext server)
    {
        clickControl(context, "begin");
        waitOnScreen(context, 40, "the order never showed", screen -> screen.getMenu().getJobs().size() == 1);
        server.runOnServer(minecraft -> expect(WorksState.get(minecraft).of(player(minecraft).getUUID()).jobs().size() == 1, "the order was not queued"));
        click(context, onScreen(context, screen -> screen.jobCenter(0)));

        // The order shown once the altar is at work: the shards are done and the pearl is being made
        waitFor(context, server, 900, "the altar never started the Void Pearl",
                minecraft -> ((net.voxelindustry.voidheart.common.content.altar.VoidAltarTile) minecraft.overworld().getBlockEntity(ALTAR)).isCrafting());
        waitOnScreen(context, 40, "the order left the view while its last craft was worked",
                screen -> screen.getMenu().getJobs().size() == 1 && screen.getMenu().getJobs().getFirst().working().values().stream().anyMatch(working -> working > 0));
        expect(onScreen(context, screen -> screen.getMenu().getJobs().getFirst().graph().nodes().size()) >= 4, "the order shows no plan");
        context.waitTicks(10);
        hover(context, new int[] { 2, 2 });
        shot(context, "reckoning-order");
        checkHologram(context, server);

        // Opened again, the Reckoning no longer lists the order
        server.runCommand("gamemode survival @a");
        aimAtTable(context, server);
        rightClick(context);
        waitOnScreen(context, 60, "the finished order still shows", screen -> screen.worksShown() && screen.getMenu().getJobs().isEmpty());
    }

    /**
     * The table shows the order at work as a map, frozen mid-craft while the camera moves, then flares and sinks once it is done.
     */
    private static void checkHologram(ClientGameTestContext context, TestServerContext server)
    {
        context.runOnClient(minecraft -> minecraft.player.closeContainer());
        context.waitTicks(3);
        server.runCommand("tick freeze");
        server.runCommand("gamemode spectator @a");
        var shownOrder = context.computeOnClient(minecraft -> ReckoningHologram.shown());
        expect(shownOrder != null && shownOrder.working().values().stream().anyMatch(working -> working > 0), "the table shows no order at work: " + shownOrder);

        tableView(context, server, "reckoning-hologram-south", 0, 1.1, 2.6);
        var drawn = context.computeOnClient(minecraft -> ReckoningHologram.drawnLastFrame());
        expect(drawn >= 4, "the table drew " + drawn + " items of the order");
        tableView(context, server, "reckoning-hologram-east", 2.8, 0.6, 0.3);
        tableView(context, server, "reckoning-hologram-top", 0.05, 2.6, 0.25);
        for (int step = 0; step < 6; step++)
            tableView(context, server, "reckoning-hologram-sweep-" + step, -0.3 + step * 0.12, 1.1, 2.4 - step * 0.05);
        server.runCommand("tick unfreeze");

        tableView(context, server, "reckoning-hologram-south-running", 0, 1.1, 2.6);
        waitFor(context, server, 2000, "no Void Pearl reached the hoard", minecraft -> held(minecraft, VoidHeartItems.VOID_PEARL) == 1);
        for (int tick = 0; tick < 60 && context.computeOnClient(minecraft -> ReckoningHologram.shown()) != null; tick++)
            context.waitTick();
        expect(context.computeOnClient(minecraft -> ReckoningHologram.shown()) == null, "the table still shows the finished order");
        shot(context, "reckoning-hologram-flare");
        context.waitTicks(12);
        shot(context, "reckoning-hologram-sinking");
        context.waitTicks(30);
        shot(context, "reckoning-hologram-after");
    }

    /**
     * Four ender shards kept: the level is ordered from the ender pearl in the hoard, and lifting it stops keeping them.
     */
    private static void checkKeep(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> hoard(minecraft).insert(ItemVariant.of(Items.ENDER_PEARL), 1));
        click(context, onScreen(context, screen -> screen.makeableCenter(SHARD)));
        waitOnScreen(context, 40, "no plan came for ender shards", screen -> screen.getMenu().getPlan() != null && screen.getMenu().getPlan().item().equals(SHARD));
        for (int step = 0; step < 3; step++)
            clickControl(context, "more");
        waitOnScreen(context, 40, "no plan came for four ender shards", screen -> screen.getMenu().getPlan() != null && screen.getMenu().getPlan().count() == 4);
        clickControl(context, "keep");
        waitOnScreen(context, 40, "the keep never showed", screen -> screen.getMenu().getKeeps().stream().anyMatch(kept -> kept.item().equals(SHARD) && kept.level() == 4));
        shot(context, "reckoning-kept");
        waitFor(context, server, 600, "the kept ender shards were never made", minecraft -> held(minecraft, VoidHeartItems.ENDER_SHARD) >= 4);

        clickControl(context, "keep");
        waitOnScreen(context, 40, "the keep was not lifted", screen -> screen.getMenu().getKeeps().isEmpty());
        server.runOnServer(minecraft -> expect(WorksState.get(minecraft).owner(player(minecraft).getUUID()).keeps().isEmpty(), "the server still keeps a level"));
        clickControl(context, "back");
    }

    /**
     * An order placed to keep an item, waiting for ingredients: cancelled, it takes the level with it and never comes back.
     */
    private static void checkKeptOrderCancelled(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            expect(held(minecraft, Items.ENDER_PEARL) == 0, "an ender pearl is left, so the kept order would not wait");
            var state = WorksState.get(minecraft);
            state.owner(player(minecraft).getUUID()).keeps().put(SHARD, held(minecraft, VoidHeartItems.ENDER_SHARD) + 4);
            state.setDirty();
        });
        waitOnScreen(context, 160, "the kept level was never ordered", screen -> screen.getMenu().getJobs().size() == 1);
        click(context, onScreen(context, screen -> screen.jobCenter(0)));
        context.waitTicks(3);
        clickControl(context, "cancel");
        waitOnScreen(context, 40, "the kept order was not cancelled", screen -> screen.getMenu().getJobs().isEmpty());
        // Levels are looked at every hundred ticks
        context.waitTicks(220);
        server.runOnServer(minecraft ->
        {
            var works = WorksState.get(minecraft).owner(player(minecraft).getUUID());
            expect(works.queue().jobs().isEmpty(), "the cancelled order came back: " + works.queue().jobs());
            expect(works.keeps().isEmpty(), "the cancelled order's level is still kept: " + works.keeps());
        });
        expect(onScreen(context, screen -> screen.getMenu().getJobs().isEmpty() && screen.getMenu().getKeeps().isEmpty()), "the screen still shows the cancelled level");
    }

    /**
     * A Fold planned from the hoard drinks Stillness, drawn as a leaf of the graph in the aspect's colour.
     */
    private static void checkEssencePlan(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            Knowledge.lockOf(minecraft.registryAccess(), id("altar/fold")).ifPresent(knowledge(minecraft)::grant);
            hoard(minecraft).insert(ItemVariant.of(Items.HOPPER), 1);
            hoard(minecraft).insert(ItemVariant.of(VoidHeartItems.COVETOUS_COPPER_INGOT), 4);
            hoard(minecraft).insert(ItemVariant.of(VoidHeartItems.VOID_PEARL), 1);
            hoard(minecraft).insert(ItemVariant.of(VoidHeartItems.ENDER_SHARD), 2);
            hoard(minecraft).insert(ItemVariant.of(net.voxelindustry.voidheart.common.content.crystal.CrystalBundles.shard(CrystalKind.AZURIUM)), 1);
        });
        var fold = ItemVariant.of(net.voxelindustry.voidheart.common.content.hoard.HoardContent.FOLD);
        waitOnScreen(context, 60, "the Fold never became makeable", screen -> screen.getMenu().getMakeable().contains(fold));
        click(context, onScreen(context, screen -> screen.makeableCenter(fold)));
        waitOnScreen(context, 40, "no plan came for the Fold", screen -> screen.getMenu().getPlan() != null && screen.getMenu().getPlan().item().equals(fold));
        var graph = onScreen(context, screen -> screen.getMenu().getPlan().graph());
        var count = onScreen(context, screen -> screen.getMenu().getPlan().count());
        expect(graph.drinks().size() == 1 && graph.drinks().getFirst().aspect().equals("voidheart:stillness") && graph.drinks().getFirst().amount() == 1_500 * count,
                "the plan for " + count + " Folds drinks " + graph.drinks());
        // The leaf comes after the kinds the view shows, which leaves out unpacking what the hoard holds no packed form of
        var shown = graph.trimmed();
        expect(shown.drinks().size() == 1, "the Fold's drink was trimmed from the view: " + shown.drinks());
        hover(context, onScreen(context, screen -> screen.nodeCenter(shown.nodes().size())));
        shot(context, "reckoning-plan-essence");
        clickControl(context, "back");
    }

    /**
     * With no inscribed slate held, the Graven Mark is still listed and its plan says what it awaits; one held lists the mark of its rune instead.
     */
    private static void checkAwaitedRite(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> Knowledge.lockOf(minecraft.registryAccess(), GravenMarks.RECIPE).ifPresent(knowledge(minecraft)::grant));
        var mark = ItemVariant.of(RuneContent.GRAVEN_MARK);
        waitOnScreen(context, 260, "the Graven Mark was not listed with no slate held", screen -> screen.getMenu().getMakeable().contains(mark));
        click(context, onScreen(context, screen -> screen.makeableCenter(mark)));
        waitOnScreen(context, 40, "no plan came for the Graven Mark", screen -> screen.getMenu().getPlan() != null && screen.getMenu().getPlan().item().equals(mark));
        var whisper = onScreen(context, HoardScreen::worksWhisper);
        expect(whisper.equals("Hoard a body-rune slate"), "the Graven Mark's plan says " + whisper);
        hover(context, onScreen(context, screen -> screen.nodeCenter(0)));
        shot(context, "reckoning-plan-awaiting");
        clickControl(context, "begin");
        context.waitTicks(10);
        expect(onScreen(context, screen -> screen.getMenu().getJobs().isEmpty()), "an order began for a mark with no slate to take");

        // A slate hoarded while the plan is open takes the view back to the list, where the mark of its rune stands instead
        var slate = new ItemStack(RuneContent.LESSER_SLATE);
        slate.set(VoidHeartDataComponents.RUNE, GearRuneClientTest.rune(RuneCarrier.BODY, Glyph.STILLNESS, Glyph.TOUCH, Glyph.WOUND));
        server.runOnServer(minecraft -> hoard(minecraft).insert(ItemVariant.of(slate), 1));
        waitOnScreen(context, 80, "the plan stayed awaiting a slate already hoarded",
                screen -> screen.worksWhisper().equals("Choose what to make") && !screen.getMenu().getMakeable().contains(mark)
                        && screen.getMenu().getMakeable().stream().anyMatch(item -> item.getItem() == RuneContent.GRAVEN_MARK));
        server.runOnServer(minecraft -> hoard(minecraft).extract(ItemVariant.of(slate), 1));
    }

    /**
     * A Beam Focus asks for three Ravenous Gold, one per pillar. With none in the hoard, one block unpacked would give all three, but no block is held,
     * nor cut gold to make one: none of the three is counted as from the hoard, and the view shows all three as lacking.
     */
    private static void checkCraftLeftoversNotFromHoard(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var gold = ItemVariant.of(VoidHeartItems.RAVENOUS_GOLD_INGOT);
            hoard(minecraft).extract(gold, hoard(minecraft).count(gold));
            var owner = player(minecraft).getUUID();
            var plan = net.voxelindustry.voidheart.common.content.works.WorksPlan.plan(
                    net.voxelindustry.voidheart.common.content.works.WorksCatalogues.of(minecraft, owner, hoard(minecraft)).lookup(), hoard(minecraft).view(),
                    ItemVariant.of(net.voxelindustry.voidheart.common.setup.VoidHeartBlocks.BEAM_FOCUS), 1);
            var node = plan.nodes().get(gold);
            expect(node != null && node.needed() == 3 && node.fromStock() == 0, "the Beam Focus plan takes Ravenous Gold as " + node);
            var shown = WorksGraph.of(plan).trimmed().nodes().stream().filter(candidate -> candidate.item().equals(gold)).findFirst().orElseThrow();
            expect(shown.lacking() == 3, "the view shows " + shown.lacking() + " Ravenous Gold lacking of 3, none held");
        });
    }

    /**
     * The roster lists both Officiants: the table's and the altar's.
     */
    private static void checkRoster(ClientGameTestContext context, TestServerContext server)
    {
        // The test window is narrow enough that a centred Reckoning would push the slab of orders off its left edge
        var sideLeft = onScreen(context, HoardScreen::worksSideLeft);
        expect(sideLeft >= 0, "the slab of orders starts at " + sideLeft + ", off the screen");
        clickControl(context, "stations");
        waitOnScreen(context, 60, "the roster never listed both Officiants", screen -> screen.getMenu().getRoster().size() == 2);
        hover(context, new int[] { 2, 2 });
        shot(context, "reckoning-roster");
        clickControl(context, "back");
        expect(onScreen(context, screen -> screen.makeableCenter(PEARL) != null), "going back from the roster did not list what can be made");
    }

    /**
     * With its table taken away, a Void Pearl from an ender pearl still plans its shards at the table, and the plan says no Officiant serves one.
     */
    private static void checkUnservedTable(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            minecraft.overworld().removeBlock(TABLE, false);
            hoard(minecraft).extract(SHARD, held(minecraft, VoidHeartItems.ENDER_SHARD));
            hoard(minecraft).insert(ItemVariant.of(Items.ENDER_PEARL), 1);
        });
        var table = net.voxelindustry.voidheart.common.content.works.StationKind.TABLE.ordinal();
        waitOnScreen(context, 100, "the roster still shows a table", screen -> !screen.getMenu().getRoster().isEmpty()
                && screen.getMenu().getRoster().stream().noneMatch(station -> station.station() == table));
        // What only the table makes leaves the list before the plates are aimed at
        waitOnScreen(context, 100, "the ender shards are still offered without a table", screen -> !screen.getMenu().getMakeable().contains(SHARD));
        // They are still listed, greyed out, saying why under the cursor
        expect(onScreen(context, screen -> screen.getMenu().getBlocked().containsKey(SHARD)), "the ender shards are not listed as waiting on a table");
        expect(onScreen(context, screen -> screen.worksWhy(SHARD)).equals(List.of("No table Officiant")),
                "the ender shards say " + onScreen(context, screen -> screen.worksWhy(SHARD)));
        hover(context, onScreen(context, screen -> screen.makeableCenter(SHARD)));
        shot(context, "reckoning-unserved-list");
        var aim = onScreen(context, screen -> screen.makeableCenter(PEARL));
        expect(aim != null, "the Void Pearl is not offered without a table: " + onScreen(context, screen -> screen.getMenu().getMakeable().size()));
        click(context, aim);
        waitOnScreen(context, 40, "no plan came for the Void Pearl", screen -> screen.getMenu().getPlan() != null && screen.getMenu().getPlan().item().equals(PEARL));
        expect(onScreen(context, screen -> screen.getMenu().getPlan().graph().nodes().stream().anyMatch(node -> node.station() == table)),
                "the plan made no shards at the table no Officiant serves");
        var whisper = onScreen(context, HoardScreen::worksWhisper);
        expect(whisper.equals("No table Officiant"), "the plan says " + whisper);
        shot(context, "reckoning-plan-unserved");

        // Queued anyway, with two more orders, the panel shows them as one branch, each waiting on the table
        var asked = onScreen(context, screen -> screen.getMenu().getPlan().count());
        clickControl(context, "begin");
        waitOnScreen(context, 60, "the order begun never showed", screen -> screen.getMenu().getJobs().size() == 1);
        var begun = onScreen(context, screen -> screen.getMenu().getJobs().getFirst());
        expect(begun.what().equals(PEARL.toStack().getHoverName().getString()) && begun.count() == asked,
                "Begin queued " + begun.count() + " " + begun.what() + ", expected " + asked + " Void Pearl");
        server.runOnServer(minecraft ->
        {
            net.voxelindustry.voidheart.common.content.works.WorksContent.order(minecraft, player(minecraft).getUUID(), SHARD, 8);
            net.voxelindustry.voidheart.common.content.works.WorksContent.order(minecraft, player(minecraft).getUUID(), PEARL, 2);
        });
        waitOnScreen(context, 60, "the three orders never showed", screen -> screen.getMenu().getJobs().size() == 3);
        hover(context, onScreen(context, screen -> screen.jobCenter(1)));
        shot(context, "reckoning-side-orders");
        server.runOnServer(minecraft ->
        {
            var works = WorksState.get(minecraft).edit(player(minecraft).getUUID());
            works.jobs().forEach(job -> works.cancel(job.id()));
        });
        waitOnScreen(context, 60, "the orders were never cancelled", screen -> screen.getMenu().getJobs().isEmpty());
        server.runOnServer(minecraft -> minecraft.overworld().setBlockAndUpdate(TABLE, Blocks.CRAFTING_TABLE.defaultBlockState()));
    }

    private static String waitedOn(ClientGameTestContext context, ItemVariant item)
    {
        return onScreen(context, screen -> String.join(", ", screen.worksWhy(item)));
    }

    /**
     * With no Officiant serving a forge, an athanor or a smithing table, what they make is greyed out for want of one. Under a forge one pair short,
     * Arrogant Iron says so instead, in the list, in its plan and on an order for it; under a longer one it is offered, while Listless Lead lacks the
     * Stillness a Fiery beam can't give and an upgraded plate still lacks pairs.
     */
    private static void checkUnfitForge(ClientGameTestContext context, TestServerContext server)
    {
        var iron = ItemVariant.of(VoidHeartItems.ARROGANT_IRON_INGOT);
        var lead = ItemVariant.of(VoidHeartItems.LISTLESS_LEAD_INGOT);
        var chestplate = ItemVariant.of(ChthonianContent.CHTHONIAN_ARMOR.get(ArmorType.CHESTPLATE));
        var oil = new ItemVariant[1];
        server.runOnServer(minecraft ->
        {
            for (var recipe : List.of("shatterforge/arrogant_iron_ingot_from_iron_ingot", "shatterforge/listless_lead_ingot_from_iron_block", "athanor/arcane_oil"))
                Knowledge.lockOf(minecraft.registryAccess(), id(recipe)).ifPresent(knowledge(minecraft)::grant);
            knowledge(minecraft).grant(id("chthonian_armor"));
            oil[0] = VoidHeartRecipes.ATHANOR_CATEGORY.getRecipe(id("athanor/arcane_oil")).map(recipe -> ItemVariant.of(recipe.getOutput())).orElseThrow();
            // Any change to the hoard has the catalogue built again, with the research just granted
            hoard(minecraft).insert(ItemVariant.of(Items.IRON_INGOT), 4);
        });
        waitOnScreen(context, 260, "what a forge, an athanor and a smithing table make was never greyed out", screen ->
                screen.getMenu().getBlocked().keySet().containsAll(List.of(iron, oil[0], chestplate)));
        expect(waitedOn(context, iron).equals("No forge Officiant"), "without a forge Arrogant Iron says " + waitedOn(context, iron));
        expect(waitedOn(context, oil[0]).equals("No athanor Officiant"), "without an athanor its oil says " + waitedOn(context, oil[0]));
        expect(waitedOn(context, chestplate).equals("No smithing table Officiant"), "without a smithing table the chestplate says " + waitedOn(context, chestplate));
        hover(context, onScreen(context, screen -> screen.makeableCenter(oil[0])));
        shot(context, "reckoning-no-athanor");

        server.runOnServer(minecraft -> buildForge(minecraft, 1));
        waitOnScreen(context, 200, "Arrogant Iron never said the forge is short", screen -> screen.worksWhy(iron).equals(List.of("Forge has 2 of 3 column pairs")));
        expect(onScreen(context, screen -> !screen.getMenu().getMakeable().contains(iron)), "Arrogant Iron is offered by a forge too short for it");
        checkForgeWays(server);
        hover(context, onScreen(context, screen -> screen.makeableCenter(iron)));
        shot(context, "reckoning-forge-short");

        click(context, onScreen(context, screen -> screen.makeableCenter(iron)));
        waitOnScreen(context, 40, "no plan came for Arrogant Iron", screen -> screen.getMenu().getPlan() != null && screen.getMenu().getPlan().item().equals(iron));
        expect(onScreen(context, HoardScreen::worksWhisper).equals("Forge has 2 of 3 column pairs"), "the plan says " + onScreen(context, HoardScreen::worksWhisper));
        waitOnScreen(context, 20, "a plan the forge can't run offers Begin", screen -> screen.worksControlText("begin").equals("Queue anyway"));
        hover(context, onScreen(context, screen -> screen.nodeCenter(0)));
        shot(context, "reckoning-forge-short-plan");
        clickControl(context, "begin");
        waitOnScreen(context, 60, "the order for Arrogant Iron never showed", screen -> screen.getMenu().getJobs().size() == 1);
        hover(context, onScreen(context, screen -> screen.jobCenter(0)));
        shot(context, "reckoning-forge-short-order");
        server.runOnServer(minecraft ->
        {
            expect(WorksContent.orderIfMakeable(minecraft, player(minecraft).getUUID(), iron, 1, java.util.Map.of()) == 0,
                    "a rebuild would queue Arrogant Iron at a forge that can't run it");
            var works = WorksState.get(minecraft).edit(player(minecraft).getUUID());
            works.jobs().forEach(job -> works.cancel(job.id()));
            clearForge(minecraft, 1);
            buildForge(minecraft, 2);
        });

        waitOnScreen(context, 200, "the longer forge never offered Arrogant Iron", screen -> screen.getMenu().getMakeable().contains(iron));
        expect(!onScreen(context, screen -> screen.getMenu().getBlocked().containsKey(iron)), "Arrogant Iron is both offered and greyed out");
        waitOnScreen(context, 40, "Listless Lead never said its beam lacks Stillness", screen -> screen.worksWhy(lead).size() == 1
                && screen.worksWhy(lead).getFirst().startsWith("Forge beam lacks") && screen.worksWhy(lead).getFirst().endsWith("Stillness"));
        hover(context, onScreen(context, screen -> screen.makeableCenter(lead)));
        shot(context, "reckoning-forge-lacks-stillness");
        server.runOnServer(minecraft -> clearForge(minecraft, 2));
        waitOnScreen(context, 200, "Arrogant Iron is still offered with its forge gone", screen -> !screen.getMenu().getMakeable().contains(iron));
        checkShortAthanor(context, server, oil[0]);
    }

    /**
     * An athanor served with no crucible greys its oil out saying so, in the list, its plan and on an order for it; given its crucibles, it offers it.
     */
    private static void checkShortAthanor(ClientGameTestContext context, TestServerContext server, ItemVariant oil)
    {
        var spot = FORGE.offset(0, 0, 12);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(spot.above(), VoidHeartBlocks.ASPECT_INTAKE.defaultBlockState());
            level.setBlockAndUpdate(spot.above(2), VoidHeartBlocks.ATHANOR.defaultBlockState());
            level.setBlockAndUpdate(spot.above(3), VoidHeartBlocks.ALEMBIC.defaultBlockState());
            officiant(level, spot, minecraft);
        });
        waitOnScreen(context, 260, "the oil never said its athanor lacks crucibles", screen -> screen.worksWhy(oil).size() == 1
                && screen.worksWhy(oil).getFirst().startsWith("Athanor has 0 of"));
        expect(onScreen(context, screen -> !screen.getMenu().getMakeable().contains(oil)), "the oil is offered by an athanor with no crucible");
        hover(context, onScreen(context, screen -> screen.makeableCenter(oil)));
        shot(context, "reckoning-athanor-short");
        click(context, onScreen(context, screen -> screen.makeableCenter(oil)));
        waitOnScreen(context, 60, "the plan never said the athanor lacks crucibles", screen -> screen.worksWhisper().startsWith("Athanor has 0 of"));
        hover(context, onScreen(context, screen -> screen.nodeCenter(0)));
        shot(context, "reckoning-athanor-short-plan");
        clickControl(context, "begin");
        waitOnScreen(context, 60, "the order for the oil never showed", screen -> screen.getMenu().getJobs().size() == 1);
        hover(context, onScreen(context, screen -> screen.jobCenter(0)));
        shot(context, "reckoning-athanor-short-order");
        server.runOnServer(minecraft ->
        {
            var works = WorksState.get(minecraft).edit(player(minecraft).getUUID());
            works.jobs().forEach(job -> works.cancel(job.id()));
            var level = minecraft.overworld();
            for (var side : Direction.Plane.HORIZONTAL)
                level.setBlockAndUpdate(spot.above(2).relative(side), VoidHeartBlocks.CRUCIBLE.defaultBlockState());
        });
        waitOnScreen(context, 260, "the athanor with its crucibles never offered the oil", screen -> screen.getMenu().getMakeable().contains(oil));
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (var side : Direction.Plane.HORIZONTAL)
                level.removeBlock(spot.above(2).relative(side), false);
            for (int up = 3; up >= 0; up--)
                level.removeBlock(spot.above(up), false);
        });
    }

    /**
     * Under the forge too short, with a table served: a few nuggets short of an ingot don't hide the forge from the plan for Ravenous Gold, nor does an
     * iron block whose unpacking is set aside from Arrogant Iron's; with the forge's way set aside too, it is offered so its ways can be brought back.
     */
    private static void checkForgeWays(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var owner = player(minecraft).getUUID();
            var hoard = hoard(minecraft);
            var gold = ItemVariant.of(VoidHeartItems.RAVENOUS_GOLD_INGOT);
            var goldWay = "voidheart:shatterforge/ravenous_gold_ingot_from_gold_ingot";
            Knowledge.lockOf(minecraft.registryAccess(), id("shatterforge/ravenous_gold_ingot_from_gold_ingot")).ifPresent(knowledge(minecraft)::grant);
            var nugget = ItemVariant.of(VoidHeartItems.RAVENOUS_GOLD_NUGGET);
            hoard.insert(nugget, 4);
            var catalogue = WorksCatalogues.of(minecraft, owner, hoard);
            expect(catalogue.blocked().containsKey(gold) && catalogue.blocked().get(gold).recipe().equals(goldWay), "four nuggets in, Ravenous Gold waits on "
                    + catalogue.blocked().get(gold));
            var plan = WorksPlan.plan(catalogue.lookupFor(gold), hoard.view(), gold, 1);
            expect(plan.nodes().get(gold).recipe().id().equals(goldWay), "four nuggets in, the plan makes Ravenous Gold by " + plan.nodes().get(gold).recipe());
            hoard.extract(nugget, 4);

            var iron = ItemVariant.of(VoidHeartItems.ARROGANT_IRON_INGOT);
            var block = ItemVariant.of(VoidHeartBlocks.ARROGANT_IRON_BLOCK);
            var setAside = WorksState.get(minecraft).owner(owner).setAside();
            hoard.insert(block, 1);
            setAside.add("voidheart:arrogant_iron_ingot");
            var unpackAside = WorksCatalogues.of(minecraft, owner, hoard);
            expect(!unpackAside.outputs().contains(iron) && unpackAside.blocked().containsKey(iron), "Arrogant Iron is offered with only the forge's way left");
            hoard.extract(block, 1);
            setAside.clear();
            setAside.add("voidheart:shatterforge/arrogant_iron_ingot_from_iron_ingot");
            var forgeAside = WorksCatalogues.of(minecraft, owner, hoard);
            expect(forgeAside.outputs().contains(iron) && !forgeAside.blocked().containsKey(iron), "Arrogant Iron waits on " + forgeAside.blocked().get(iron)
                    + " with the forge's way set aside");
            setAside.clear();
        });
    }

    /** A forge with its Officiant, its beam tuned to Fiery. */
    private static void buildForge(MinecraftServer minecraft, int pairs)
    {
        var level = minecraft.overworld();
        level.setBlockAndUpdate(FORGE, VoidHeartBlocks.SHATTER_FORGE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_AXIS, Direction.Axis.Z));
        for (var expected : ShatterForgeLayout.expected(FORGE, Direction.NORTH, pairs, ForgeFrame.GRAVEN))
            level.setBlockAndUpdate(expected.pos(), (expected.part() == ShatterForgeLayout.Part.PILLAR ? VoidHeartBlocks.VOID_PILLAR : VoidHeartBlocks.VOID_CONDUIT)
                    .defaultBlockState());
        for (var spot : ShatterForgeLayout.optionalCollectors(FORGE, Direction.NORTH, pairs, ForgeFrame.GRAVEN))
        {
            level.setBlockAndUpdate(spot, VoidHeartBlocks.RAVENOUS_COLLECTOR.defaultBlockState());
            ((RavenousCollectorTile) level.getBlockEntity(spot)).storage().attune(EssenceRegistry.FIERY);
        }
        officiant(level, ShatterForgeLayout.endSlot(FORGE, Direction.NORTH, pairs, ForgeFrame.GRAVEN).below(), minecraft);
    }

    private static void clearForge(MinecraftServer minecraft, int pairs)
    {
        var level = minecraft.overworld();
        level.removeBlock(ShatterForgeLayout.endSlot(FORGE, Direction.NORTH, pairs, ForgeFrame.GRAVEN).below(), false);
        ShatterForgeLayout.optionalCollectors(FORGE, Direction.NORTH, pairs, ForgeFrame.GRAVEN).forEach(spot -> level.removeBlock(spot, false));
        ShatterForgeLayout.expected(FORGE, Direction.NORTH, pairs, ForgeFrame.GRAVEN).forEach(expected -> level.removeBlock(expected.pos(), false));
        level.removeBlock(FORGE, false);
    }

    /**
     * The hoard tab shows the hoard and the inventory, as a Fold's view does.
     */
    private static void checkHoardTab(ClientGameTestContext context, TestServerContext server)
    {
        clickControl(context, "hoard");
        expect(!onScreen(context, HoardScreen::worksShown), "the hoard tab did not show");
        shot(context, "reckoning-hoard-tab");
        clickControl(context, "works");
        expect(onScreen(context, HoardScreen::worksShown), "the works tab did not come back");
        context.runOnClient(minecraft -> minecraft.player.closeContainer());
        context.waitTicks(3);
    }

    /**
     * Sneaking with an empty hand takes the lens back, and the table is an Oculus Table again.
     */
    private static void takeLensBack(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setShiftKeyDown(true);
            useOn(player, OCULUS);
            player.setShiftKeyDown(false);
            var tile = OculusTableStructure.getTile(minecraft.overworld(), OCULUS);
            expect(tile != null && !tile.getView().reckoning(), "the table still holds the lens");
            expect(player.getInventory().countItem(WorksContent.MEMORIAM_LENS) == 1, "the lens did not come back");
        });
    }

    private static final java.util.UUID MATE = java.util.UUID.fromString("2b7d5e1a-8c4f-4f0e-b1a2-6d3c9e8f7a12");

    private static net.voxelindustry.voidheart.common.content.hoard.HoardKey covenantKey(MinecraftServer minecraft)
    {
        return net.voxelindustry.voidheart.common.content.hoard.HoardKey.covenant(net.voxelindustry.voidheart.common.content.covenant.Covenants
                .of(minecraft, player(minecraft).getUUID()).orElseThrow(() -> new AssertionError("the player is in no covenant")).id());
    }

    private static PocketHoard.Hoard covenantHoard(MinecraftServer minecraft)
    {
        return PocketHoard.get(minecraft).of(covenantKey(minecraft));
    }

    private static void shardPlan(ClientGameTestContext context)
    {
        click(context, onScreen(context, screen -> screen.makeableCenter(SHARD)));
        waitOnScreen(context, 40, "no plan came for ender shards", screen -> screen.getMenu().getPlan() != null && screen.getMenu().getPlan().item().equals(SHARD));
    }

    private static long pearlsFromStock(ClientGameTestContext context)
    {
        return onScreen(context, screen -> screen.getMenu().getPlan().graph().nodes().stream()
                .filter(node -> node.item().equals(ItemVariant.of(Items.ENDER_PEARL))).mapToLong(node -> node.fromStock()).sum());
    }

    /**
     * Alone, the Reckoning has no switch. Joined to a mate's covenant, it is greyed out on the player's own works, which never take the covenant's pearl,
     * until the mate lets them draw. Then it opens on the covenant's works: ender shards are planned from the covenant's hoard, ordered into the
     * covenant's queue in the player's name and made there by the Officiant widened to it. Turned to the player's own works, it stays so, and their own
     * orders now draw on the covenant's hoard where theirs falls short.
     */
    private static void checkCovenantWorks(ClientGameTestContext context, TestServerContext server)
    {
        expect(!onScreen(context, screen -> screen.getMenu().isWorksScopeAvailable()), "the switch to a covenant's works shows with no covenant");
        server.runOnServer(minecraft ->
        {
            var self = player(minecraft).getUUID();
            var covenants = net.voxelindustry.voidheart.common.content.covenant.Covenants.get(minecraft);
            expect(covenants.change(book -> book.invite(MATE, self)).done() && covenants.change(book -> book.accept(self, MATE)).done(),
                    "the player should join a mate's covenant");
            // Room a member's coffer would lend, set straight on the covenant's hoard
            covenantHoard(minecraft).setCoffer(new BlockPos(0, -60, 0), 256);
            covenantHoard(minecraft).insert(ItemVariant.of(Items.ENDER_PEARL), 1);
            hoard(minecraft).extract(ItemVariant.of(Items.ENDER_PEARL), hoard(minecraft).count(ItemVariant.of(Items.ENDER_PEARL)));
            ((OfficiantTile) minecraft.overworld().getBlockEntity(TABLE.below())).toggleWidening(player(minecraft));
        });
        waitOnScreen(context, 60, "the switch never showed greyed out on the player's own works", screen -> screen.getMenu().isWorksScopeAvailable()
                && screen.getMenu().isWorksScopeLocked() && !screen.getMenu().isWorksForCovenant());
        context.waitTicks(5);
        shot(context, "reckoning-covenant-locked");
        shardPlan(context);
        expect(pearlsFromStock(context) == 0, "the player's own works took the covenant's pearl without being let draw");
        clickControl(context, "back");

        server.runOnServer(minecraft -> expect(net.voxelindustry.voidheart.common.content.covenant.Covenants.get(minecraft)
                .change(book -> book.allowDrawing(MATE, player(minecraft).getUUID(), true)).done(), "the mate could not let the player draw"));
        waitOnScreen(context, 60, "the Reckoning never turned to the covenant's works", screen -> screen.getMenu().isWorksScopeAvailable()
                && !screen.getMenu().isWorksScopeLocked() && screen.getMenu().isWorksForCovenant());
        context.waitTicks(5);
        shot(context, "reckoning-covenant-works");

        shardPlan(context);
        expect(pearlsFromStock(context) >= 1, "the covenant's plan does not take the ender pearl from the covenant's hoard");
        clickControl(context, "begin");
        waitOnScreen(context, 40, "the covenant's order never showed", screen -> screen.getMenu().getJobs().size() == 1);
        server.runOnServer(minecraft ->
        {
            var covenantJobs = WorksState.get(minecraft).of(covenantKey(minecraft)).jobs();
            expect(covenantJobs.size() == 1 && player(minecraft).getUUID().equals(covenantJobs.getFirst().orderer()),
                    "the order was not queued for the covenant in the player's name: " + covenantJobs);
            expect(WorksState.get(minecraft).of(player(minecraft).getUUID()).jobs().isEmpty(), "the covenant's order went into the player's own queue");
        });
        waitFor(context, server, 300, "the widened Officiant never made the covenant's ender shards",
                minecraft -> covenantHoard(minecraft).count(SHARD) >= 4);
        waitOnScreen(context, 100, "the covenant's finished order still shows", screen -> screen.getMenu().getJobs().isEmpty());

        // The covenant's log shows the craft as what it made, under the player who ordered it
        clickControl(context, "log");
        waitOnScreen(context, 40, "the covenant's log does not show the shards the player had made", screen -> screen.logShown()
                && screen.getMenu().getLogEvents().stream().anyMatch(event -> event.member().equals(net.minecraft.client.Minecraft.getInstance().player.getUUID())
                && event.lines().stream().anyMatch(line -> line.kind() == net.voxelindustry.voidheart.common.content.hoard.HoardLedger.Kind.CRAFTED
                && line.item().filter(item -> item.getItem() == SHARD.getItem()).isPresent())));
        shot(context, "reckoning-covenant-log");
        clickControl(context, "works");

        // Turned to the player's own works, and remembered so; their own plan now draws on the covenant's pearl
        clickControl(context, "scope");
        waitOnScreen(context, 40, "the Reckoning never turned to the player's own works", screen -> !screen.getMenu().isWorksForCovenant());
        server.runOnServer(minecraft ->
        {
            expect(!WorksState.get(minecraft).prefersCovenant(player(minecraft).getUUID()), "turning to the player's own works was not remembered");
            covenantHoard(minecraft).insert(ItemVariant.of(Items.ENDER_PEARL), 1);
        });
        shardPlan(context);
        expect(pearlsFromStock(context) >= 1, "the player's own plan does not draw on the covenant's pearl once let draw");
        clickControl(context, "back");

        server.runOnServer(minecraft ->
        {
            ((OfficiantTile) minecraft.overworld().getBlockEntity(TABLE.below())).toggleWidening(player(minecraft));
            covenantHoard(minecraft).extract(SHARD, covenantHoard(minecraft).count(SHARD));
            covenantHoard(minecraft).extract(ItemVariant.of(Items.ENDER_PEARL), 1);
            expect(net.voxelindustry.voidheart.common.content.covenant.Covenants.get(minecraft).change(book -> book.leave(player(minecraft).getUUID())).done(),
                    "the player could not leave");
        });
        waitOnScreen(context, 60, "the switch still shows out of the covenant", screen -> !screen.getMenu().isWorksScopeAvailable());
    }
}
