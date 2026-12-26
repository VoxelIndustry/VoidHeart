package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.client.scene.ResearchScenes;
import net.voxelindustry.voidheart.client.scene.Scene;
import net.voxelindustry.voidheart.client.scene.SceneFrame;
import net.voxelindustry.voidheart.client.scene.SceneView;
import net.voxelindustry.voidheart.common.content.underway.HatchBalance;
import net.voxelindustry.voidheart.client.screen.ResearchScreen;
import net.voxelindustry.voidheart.common.content.essence.RavenousRelayTile;
import net.voxelindustry.voidheart.common.content.portalframe.PortalFormer;
import net.voxelindustry.voidheart.common.content.portalframe.PortalFrameTile;
import net.voxelindustry.voidheart.common.content.secondheart.ventricle.HeartCradleTile;
import net.voxelindustry.voidheart.common.content.secondheart.ventricle.TwinVentricleContent;
import net.voxelindustry.voidheart.common.energy.distil.DistilContent;
import net.voxelindustry.voidheart.common.energy.distil.PitHeadTile;
import net.voxelindustry.voidheart.common.energy.grid.GridLayout;
import net.voxelindustry.voidheart.common.energy.grid.VoidGrid;
import net.voxelindustry.voidheart.common.energy.grid.VoidGridContent;
import net.voxelindustry.voidheart.common.energy.ley.LeyStoneBalance;
import net.voxelindustry.voidheart.common.energy.ley.LeyStoneContent;
import net.voxelindustry.voidheart.common.energy.reactor.ContravoidReactorTile;
import net.voxelindustry.voidheart.common.energy.storage.RubrumConstructTile;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Looks at every scene written after the first three, step by step, and holds what they teach to the game: each finished structure is set down in a real world,
 * where its own tile has to accept it, its pylons have to cover what the text says they feed, and its relays have to find what they are shown feeding.
 */
public class ResearchSceneScriptsClientTest implements FabricClientGameTest
{
    private static final BlockPos REPOSITORY = new BlockPos(0, FLAT_FEET, 3);

    // Far enough apart that no pylon of one scene reaches a pylon of another
    private static final BlockPos GRID_AT    = new BlockPos(30, FLAT_FEET, 60);
    private static final BlockPos REACTOR_AT = new BlockPos(-40, FLAT_FEET, 60);
    private static final BlockPos SPIKE_AT   = new BlockPos(-40, FLAT_FEET, -40);
    private static final BlockPos FISSURE_AT = new BlockPos(30, FLAT_FEET, -40);
    private static final BlockPos PORTAL_AT  = new BlockPos(80, FLAT_FEET, 0);
    private static final BlockPos HEART_AT   = new BlockPos(80, FLAT_FEET, 60);
    // Raised clear of the flat world's few layers, so the ground the scene digs stands whole in the air
    private static final BlockPos PIT_AT     = new BlockPos(-40, FLAT_FEET + 8, 10);

    private static final Identifier GRID    = id("void_energy");
    private static final Identifier REACTOR = id("contravoid_reactor");
    private static final Identifier SPIKE   = id("ley_conversion");
    private static final Identifier FISSURE = id("void_fissure");
    private static final Identifier STONES  = id("ley_sense");
    private static final Identifier PORTAL  = id("portal_flexion");
    private static final Identifier BARRIER = id("permeable_barrier");
    private static final Identifier HEART   = id("second_heart");
    private static final Identifier DOORS   = id("void_door");
    private static final Identifier RIFT    = id("rift_key");
    private static final Identifier HATCH   = id("underway_key");
    private static final Identifier WOVEN   = id("woven_runes");
    private static final Identifier FACES   = id("graven_faces");
    private static final Identifier SUPREME = id("supreme_glyphs");
    private static final Identifier BOUNDLESS  = id("boundless_archive");
    private static final Identifier PEARLS     = id("rubrum_pearls");
    private static final Identifier SUPERFLUID = id("superfluid_azurium");
    private static final Identifier COALESCENCE = id("coalescence");
    private static final Identifier PIT        = id("distilling_pit");

    private static final Map<Identifier, String> NAMES = Map.ofEntries(Map.entry(GRID, "grid"), Map.entry(REACTOR, "reactor"), Map.entry(SPIKE, "spike"),
            Map.entry(FISSURE, "fissure"), Map.entry(STONES, "stones"), Map.entry(PORTAL, "portal"), Map.entry(BARRIER, "barrier"), Map.entry(HEART, "heart"),
            Map.entry(DOORS, "doors"), Map.entry(RIFT, "rift"), Map.entry(HATCH, "hatch"), Map.entry(BOUNDLESS, "boundless"), Map.entry(PEARLS, "pearls"),
            Map.entry(SUPERFLUID, "superfluid"), Map.entry(COALESCENCE, "coalescence"), Map.entry(PIT, "pit"),
            Map.entry(FACES, "rune-smelter"), Map.entry(WOVEN, "rune-crop-farm"));
    private static final List<Identifier> ORDER = List.of(GRID, REACTOR, SPIKE, FISSURE, STONES, PORTAL, BARRIER, HEART, DOORS, RIFT, HATCH, BOUNDLESS, PEARLS,
            SUPERFLUID, COALESCENCE, PIT, FACES, WOVEN);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode survival @a");
            server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 0 10");
            server.runCommand("forceload add -64 -64 112 80");
            context.waitTicks(5);

            server.runOnServer(ResearchSceneScriptsClientTest::assertEveryStepHasItsText);
            server.runOnServer(ResearchSceneScriptsClientTest::assertEveryScenePlaysThrough);
            server.runOnServer(ResearchSceneScriptsClientTest::assertStonesStandInReach);
            server.runOnServer(ResearchSceneScriptsClientTest::assertPortalFrameForms);
            server.runOnServer(ResearchSceneScriptsClientTest::assertCrystalsGrowAsTheGameLets);

            // The fissure stays out of the world: nothing breaks one, and what it gives is read from the game's own numbers
            server.runOnServer(minecraft ->
            {
                var level = minecraft.overworld();
                build(level, GRID_AT, scene(GRID));
                build(level, REACTOR_AT, scene(REACTOR));
                build(level, SPIKE_AT, scene(SPIKE));
                build(level, PIT_AT, scene(PIT));
            });
            waitFor(context, server, 80, "The grid scene's construct should form", minecraft ->
                    minecraft.overworld().getBlockEntity(construct()) instanceof RubrumConstructTile tile && tile.isFormed());
            waitFor(context, server, 80, "The reactor scene's shell should complete its reactor", minecraft ->
                    minecraft.overworld().getBlockEntity(REACTOR_AT.above()) instanceof ContravoidReactorTile tile && tile.isComplete());
            waitFor(context, server, 120, "The grid scene's two pylons should arc", minecraft ->
            {
                var grid = VoidGrid.get(minecraft.overworld());
                return grid != null && grid.layout().arcs().length == 1;
            });
            // Its pylons arc with each other, so it is built once the grid scene's single arc has been counted
            server.runOnServer(minecraft -> build(minecraft.overworld(), HEART_AT, scene(HEART)));
            waitFor(context, server, 80, "The heart scene's chamber should complete its cradle", minecraft ->
                    minecraft.overworld().getBlockEntity(HEART_AT) instanceof HeartCradleTile tile && tile.isComplete());
            waitFor(context, server, 120, "Every relay of the scenes should find what it is shown feeding",
                    minecraft -> relaysLinked(minecraft.overworld()));
            server.runOnServer(ResearchSceneScriptsClientTest::assertFieldsCover);
            waitFor(context, server, 120, "The pit scene's Head should count the three bands it shows, each with its coils",
                    minecraft -> minecraft.overworld().getBlockEntity(pitHead()) instanceof PitHeadTile head && head.formed() && head.depth() == 3
                            && head.bands().stream().allMatch(band -> band.whole() && band.coils() == 2) && head.bands().get(1).taps().size() == 1);

            server.runOnServer(minecraft ->
            {
                var player = player(minecraft);
                player.level().setBlockAndUpdate(REPOSITORY, Blocks.LECTERN.defaultBlockState());
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.KNOWLEDGE_TABLET));
                use(player);
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                use(player);
                var data = knowledge(minecraft);
                ResearchScenes.researches().forEach(data::grant);
            });
            context.waitFor(client -> client.gui.screen() instanceof ResearchScreen);
            context.waitTicks(30);
            resize(context, 854, 480, 2);

            for (var research : ORDER)
            {
                context.runOnClient(client -> screen(client).showScene(research));
                context.waitTicks(3);
                if (!context.computeOnClient(client -> screen(client).sceneOpen()))
                    throw new AssertionError("The research " + research + " should have a scene to open");
                hover(context, new int[] { 2, 2 });
                captureSteps(context, NAMES.get(research));
                if (research.equals(GRID))
                    assertGridMoments(context);
                if (research.equals(SPIKE))
                    captureMoment(context, "spike-sneak-click", 2, 118);
                if (research.equals(FISSURE))
                    captureMoment(context, "fissure-tearing", 1, 132);
                if (research.equals(REACTOR))
                    captureMoment(context, "reactor-igniting", 4, 75);
                if (research.equals(RIFT))
                {
                    captureMoment(context, "rift-rising", 1, 40);
                    captureMoment(context, "rift-collapsing", 4, 32);
                }
                if (research.equals(HATCH))
                    assertHatch(context);
                if (research.equals(BARRIER))
                    captureMoment(context, "barrier-first-corner", 1, 34);
                if (research.equals(BOUNDLESS))
                {
                    captureMoment(context, "boundless-seeded", 1, 40);
                    captureMoment(context, "boundless-thinking", 2, 90);
                    captureMoment(context, "boundless-pressed", 4, 60);
                }
                if (research.equals(PEARLS))
                {
                    captureMoment(context, "pearls-shed", 0, 70);
                    captureMoment(context, "pearls-kindled", 1, 70);
                    captureMoment(context, "pearls-fed", 3, 140);
                    captureMoment(context, "pearls-choir", 4, 150);
                    captureMoment(context, "pearls-picked", 5, 70);
                }
                if (research.equals(SUPERFLUID))
                {
                    captureMoment(context, "superfluid-pouring", 2, 60);
                    captureMoment(context, "superfluid-wound", 2, 215);
                    captureMoment(context, "superfluid-drawing", 3, 44);
                }
                if (research.equals(COALESCENCE))
                {
                    captureMoment(context, "coalescence-pressing", 2, 150);
                    captureMoment(context, "coalescence-bound", 3, 60);
                }
                if (research.equals(PIT))
                {
                    captureMoment(context, "pit-dug", 1, 160);
                    captureMoment(context, "pit-tapped", 4, 120);
                    captureMoment(context, "pit-paced", 5, 60);
                }
                if (research.equals(FACES))
                {
                    captureMoment(context, "rune-smelter-graved", 0, 75);
                    captureMoment(context, "rune-smelter-dropped", 1, 36);
                    captureMoment(context, "rune-smelter-smelted", 1, 70);
                    captureMoment(context, "rune-smelter-carved", 2, 80);
                    captureMoment(context, "rune-smelter-sand", 2, 112);
                    captureMoment(context, "rune-smelter-glass", 2, 150);
                }
                if (research.equals(WOVEN))
                {
                    captureMoment(context, "rune-crop-farm-pinning", 1, 62);
                    captureMoment(context, "rune-crop-farm-spreading", 1, 135);
                    captureMoment(context, "rune-crop-farm-keying", 2, 38);
                    captureMoment(context, "rune-crop-farm-sowing", 3, 58);
                    captureMoment(context, "rune-crop-farm-reaping", 4, 63);
                    captureMoment(context, "rune-crop-farm-again", 4, 170);
                }
                if (research.equals(HEART))
                {
                    captureMoment(context, "heart-offering", 4, 60);
                    captureMoment(context, "heart-tear", 7, 50);
                    captureMoment(context, "heart-stops", 8, 4);
                }
                context.getInput().pressKey(InputConstants.KEY_ESCAPE);
                context.waitTicks(3);
            }

            // The supreme glyphs' research shows two scenes, one on each tab
            context.runOnClient(client -> screen(client).showScene(SUPREME));
            context.waitTicks(3);
            expect(context.computeOnClient(client -> screen(client).sceneTabs()) == 2, "The supreme glyphs' research should show two scenes");
            hover(context, new int[] { 2, 2 });
            captureSteps(context, "rune-tree-farm");
            captureMoment(context, "rune-tree-farm-pinning", 1, 95);
            captureMoment(context, "rune-tree-farm-spreading", 1, 170);
            captureMoment(context, "rune-tree-farm-keying", 2, 40);
            captureMoment(context, "rune-tree-farm-grown", 3, 105);
            captureMoment(context, "rune-tree-farm-felling", 4, 45);
            captureMoment(context, "rune-tree-farm-gleaning", 5, 76);
            click(context, context.computeOnClient(client -> screen(client).sceneTabCentre(1)));
            context.waitTicks(3);
            expect(context.computeOnClient(client -> screen(client).sceneTab()) == 1, "A click on the second tab should show the second scene");
            captureSteps(context, "rune-quarry");
            captureMoment(context, "rune-quarry-pinning", 1, 95);
            captureMoment(context, "rune-quarry-digging", 2, 16);
            captureMoment(context, "rune-quarry-dug", 2, 110);
            captureMoment(context, "rune-quarry-deeper", 3, 120);
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(3);

            // The widest stages are the ones a small window squeezes most, and a large one draws the most of
            context.runOnClient(client -> screen(client).showScene(STONES));
            context.waitTicks(3);
            resize(context, 640, 480, 2);
            context.runOnClient(client -> screen(client).holdScene(4));
            context.waitTicks(3);
            context.takeScreenshot("research-scripts-stones-window-320x240-ward");
            context.getInput().pressKey(InputConstants.KEY_F);
            context.waitTicks(3);
            resize(context, 1920, 1080, 2);
            context.runOnClient(client -> screen(client).holdScene(4));
            context.waitTicks(3);
            context.takeScreenshot("research-scripts-stones-full-960x540-ward");
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(3);
            context.runOnClient(client -> screen(client).showScene(GRID));
            context.waitTicks(3);
            context.getInput().pressKey(InputConstants.KEY_F);
            context.waitTicks(3);
            context.runOnClient(client -> screen(client).holdScene(3));
            context.waitTicks(3);
            context.takeScreenshot("research-scripts-grid-full-960x540-arc");
            context.getInput().pressKey(InputConstants.KEY_F);
            context.waitTicks(3);
            resize(context, 854, 480, 2);
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(3);

            context.runOnClient(client -> client.player.closeContainer());
            context.waitFor(client -> client.gui.screen() == null);
            server.runCommand("forceload remove all");
        }
    }

    /**
     * The grid's scene is open: a click shows where it lands, and what the pointer rests on is named.
     */
    private static void assertGridMoments(ClientGameTestContext context)
    {
        captureMoment(context, "grid-click", 1, 24);
        captureMoment(context, "grid-count", 5, 40);

        context.runOnClient(client -> screen(client).holdScene(0));
        context.waitTicks(3);
        var pylon = context.computeOnClient(client -> screen(client).scenePoint(0.5, 0.5, 0.5));
        hover(context, pylon);
        var named = context.computeOnClient(client -> screen(client).sceneNameAt(pylon));
        var expected = context.computeOnClient(client -> VoidGridContent.AZURIUM_PYLON.getName().getString());
        if (!expected.equals(named))
            throw new AssertionError("Pointing at the pylon should name it, got " + named);
        context.takeScreenshot("research-scripts-grid-hover-name");

        var floor = context.computeOnClient(client -> screen(client).scenePoint(4.5, 0, 2.5));
        var nothing = context.computeOnClient(client -> screen(client).sceneNameAt(floor));
        if (nothing != null)
            throw new AssertionError("The floor is nothing to name, got " + nothing);
        hover(context, new int[] { 2, 2 });
    }

    private static void captureSteps(ClientGameTestContext context, String name)
    {
        int steps = context.computeOnClient(client -> screen(client).sceneSteps());
        for (int step = 0; step < steps; step++)
        {
            int held = step;
            context.runOnClient(client -> screen(client).holdScene(held));
            context.waitTicks(2);
            context.takeScreenshot("research-scripts-" + name + "-step" + step);
        }
    }

    /**
     * The hatch's scene, checked on what it computes as well as looked at: the shield whole, broken after six blows, the key struck four times, the shield
     * whole again with the key's hits kept, and the key gone once the hatch opens. The lit shield is swept close with its frame held still.
     */
    private static void assertHatch(ClientGameTestContext context)
    {
        // One still frame with the shield whole, the camera turning around it and close to its panes in small steps
        for (int shot = 0; shot <= 7; shot++)
        {
            var view = new SceneView(200 + shot * 4, 30 + shot * 0.5F, 7, 4, 0.9F, 4);
            context.runOnClient(client -> screen(client).holdScene(2, 60, view));
            context.waitTicks(2);
            context.takeScreenshot("research-scripts-hatch-shield-sweep-" + shot);
        }

        captureMoment(context, "hatch-shield-up", 2, 60);
        var whole = key(context);
        expect(whole.rise() == 1 && allLit(whole, 0.99F), "The hatch scene's shield should stand whole once risen, rise " + whole.rise());

        captureMoment(context, "hatch-first-blow", 3, 45);
        captureMoment(context, "hatch-centurion-strike", 3, 66);
        captureMoment(context, "hatch-shield-down", 3, 118);
        var broken = key(context);
        expect(allDark(broken) && broken.keyHits() == HatchBalance.KEY_HITS, "Six blows should put out every pane and leave the key whole, hits " + broken.keyHits());

        captureMoment(context, "hatch-key-struck", 4, 41);
        captureMoment(context, "hatch-key-struck-four", 4, 90);
        int struck = key(context).keyHits();
        expect(struck == HatchBalance.KEY_HITS - 4, "The bare key should have taken four blows, " + (HatchBalance.KEY_HITS - struck));

        captureMoment(context, "hatch-falling", 5, 40);
        var creatures = context.computeOnClient(client -> screen(client).sceneFrame().creatures());
        expect(creatures.size() == 2 && creatures.stream().filter(creature -> creature.dying() >= 0).count() == 1,
                "One creature should be gone and another falling, " + creatures.size() + " left");

        captureMoment(context, "hatch-reformed", 6, 80);
        var reformed = key(context);
        expect(reformed.rise() == 1 && allLit(reformed, 0.99F) && reformed.keyHits() == struck, "The shield should come back whole and the key keep its hits");

        captureMoment(context, "hatch-leaves", 7, 32);
        captureMoment(context, "hatch-stairs", 7, 110);
        expect(context.computeOnClient(client -> screen(client).sceneFrame().keys().isEmpty()), "The key should be gone once the hatch opens");
        var opened = context.computeOnClient(client -> screen(client).sceneFrame().blocks());
        var shown = new java.util.HashMap<BlockPos, net.minecraft.world.level.block.state.BlockState>();
        opened.forEach(block -> shown.put(block.pos(), block.state()));
        for (int u = 1; u < 7; u++)
        {
            for (int v = 1; v < 7; v++)
            {
                var plate = shown.get(new BlockPos(u, -1, v));
                expect(plate == null || !plate.is(VoidHeartBlocks.UNDERWAY_HATCH), "The opened hatch should have no plate left at " + u + ", " + v);
            }
        }
        expect(shown.get(new BlockPos(0, -1, 0)) != null && shown.get(new BlockPos(0, -1, 0)).is(VoidHeartBlocks.UNDERWAY_HAZARD_ARMOUR),
                "The coaming should stay once the hatch opens");
        // A stair for every block of rise down the west lanes, the top one level with the floor
        for (int rise = 1; rise <= 4; rise++)
        {
            for (int lane = 1; lane <= 2; lane++)
            {
                var step = shown.get(new BlockPos(lane, -rise, rise));
                expect(step != null && step.is(VoidHeartBlocks.UNDERWAY_STEEL_STAIRS), "The opened hatch should have a stair at " + lane + ", " + -rise + ", " + rise);
            }
        }
    }

    private static SceneFrame.ShownKey key(ClientGameTestContext context)
    {
        var keys = context.computeOnClient(client -> screen(client).sceneFrame().keys());
        expect(keys.size() == 1, "The hatch scene should show one key, " + keys.size());
        return keys.getFirst();
    }

    private static boolean allLit(SceneFrame.ShownKey key, float least)
    {
        for (float light : key.light())
        {
            if (light < least)
                return false;
        }
        return true;
    }

    private static boolean allDark(SceneFrame.ShownKey key)
    {
        for (float light : key.light())
        {
            if (light > 0)
                return false;
        }
        return true;
    }

    private static void captureMoment(ClientGameTestContext context, String name, int step, int offset)
    {
        context.runOnClient(client -> screen(client).holdScene(step, offset));
        context.waitTicks(2);
        context.takeScreenshot("research-scripts-" + name);
    }

    private static Scene scene(Identifier research)
    {
        return ResearchScenes.of(research).orElseThrow();
    }

    /**
     * A scene stands a bundle in a construct's socket as a block, where the game keeps it in the construct: those stay out of the world.
     */
    private static void build(ServerLevel level, BlockPos origin, Scene scene)
    {
        var finished = scene.finished();
        var pylons = new HashSet<BlockPos>();
        finished.stream().filter(place -> place.state().is(VoidGridContent.AZURIUM_PYLON)).forEach(place -> pylons.add(place.pos()));
        for (var place : finished)
        {
            boolean bundle = net.voxelindustry.voidheart.common.energy.storage.ConstructBundles.bundleOf(new ItemStack(place.state().getBlock())) != null;
            if (!bundle || pylons.contains(place.pos().below()))
                level.setBlockAndUpdate(origin.offset(place.pos()), place.state());
        }
    }

    private static BlockPos pitHead()
    {
        return blocksOf(scene(PIT), PIT_AT, place -> place.state().is(DistilContent.PIT_HEAD)).getFirst();
    }

    private static BlockPos construct()
    {
        return scene(GRID).finished().stream()
                .filter(place -> place.state().is(net.voxelindustry.voidheart.common.energy.storage.RubrumContent.RUBRUM_CONSTRUCT_CORE))
                .map(place -> GRID_AT.offset(place.pos())).findFirst().orElseThrow();
    }

    private static List<BlockPos> blocksOf(Scene scene, BlockPos origin, Predicate<Scene.Place> which)
    {
        return scene.finished().stream().filter(which).map(place -> origin.offset(place.pos())).toList();
    }

    /**
     * The engine's relay has to reach the engine, and each of the reactor's relays the intake on its side.
     */
    private static boolean relaysLinked(ServerLevel level)
    {
        var gridRelays = blocksOf(scene(GRID), GRID_AT, place -> place.state().is(VoidHeartBlocks.RAVENOUS_RELAY));
        var engines = blocksOf(scene(GRID), GRID_AT, place -> place.state().is(net.voxelindustry.voidheart.common.energy.engine.RavenousEngineContent.RAVENOUS_ENGINE));
        for (var relay : gridRelays)
        {
            if (!(level.getBlockEntity(relay) instanceof RavenousRelayTile tile) || tile.linkedReceivers().stream().noneMatch(engines::contains))
                return false;
        }

        var reactorRelays = blocksOf(scene(REACTOR), REACTOR_AT, place -> place.state().is(VoidHeartBlocks.RAVENOUS_RELAY));
        var intakes = new HashSet<>(blocksOf(scene(REACTOR), REACTOR_AT, place -> place.state().is(net.voxelindustry.voidheart.common.energy.reactor.ContravoidReactorContent.REACTOR_INTAKE)));
        var fed = new HashSet<BlockPos>();
        for (var relay : reactorRelays)
        {
            if (level.getBlockEntity(relay) instanceof RavenousRelayTile tile)
                tile.linkedReceivers().stream().filter(intakes::contains).forEach(fed::add);
        }
        if (gridRelays.size() != 1 || reactorRelays.size() != 2 || fed.size() != 2)
            return false;

        var heartRelays = blocksOf(scene(HEART), HEART_AT, place -> place.state().is(VoidHeartBlocks.RAVENOUS_RELAY));
        var basins = new HashSet<>(blocksOf(scene(HEART), HEART_AT, place -> place.state().is(TwinVentricleContent.VENTRICLE_BASIN)));
        var filled = new HashSet<BlockPos>();
        for (var relay : heartRelays)
        {
            if (level.getBlockEntity(relay) instanceof RavenousRelayTile tile)
                tile.linkedReceivers().stream().filter(basins::contains).forEach(filled::add);
        }
        if (heartRelays.size() != 2 || basins.size() != 2 || filled.size() != 2)
            return false;

        // The pit's relay has to see both the tap it draws from and the storage it carries to
        var pitRelays = blocksOf(scene(PIT), PIT_AT, place -> place.state().is(VoidHeartBlocks.RAVENOUS_RELAY));
        var pitEnds = blocksOf(scene(PIT), PIT_AT, place -> place.state().is(DistilContent.PIT_TAP) || place.state().is(VoidHeartBlocks.RAVENOUS_STORAGE));
        return pitRelays.size() == 1 && pitEnds.size() == 2 && level.getBlockEntity(pitRelays.getFirst()) instanceof RavenousRelayTile pitRelay
                && pitRelay.linkedReceivers().containsAll(pitEnds);
    }

    /**
     * What a scene shows inside a field has to stand inside one.
     */
    private static void assertFieldsCover(MinecraftServer minecraft)
    {
        var level = minecraft.overworld();
        expect(covered(level, construct()), "The grid scene's construct should stand in a pylon's field");
        for (var engine : blocksOf(scene(GRID), GRID_AT, place -> place.state().is(net.voxelindustry.voidheart.common.energy.engine.RavenousEngineContent.RAVENOUS_ENGINE)))
            expect(covered(level, engine), "The grid scene's engine should stand in a pylon's field");
        expect(covered(level, REACTOR_AT.above()), "The reactor scene's core should stand in the field it lights from");
        expect(covered(level, SPIKE_AT), "The spike scene's spike should stand in a pylon's field");
        expect(covered(level, pitHead()), "The pit scene's Head should stand in a pylon's field");
        long carried = VoidGrid.pylonsCovering(level, HEART_AT).stream().mapToLong(GridLayout.Pylon::cap).sum();
        expect(carried >= net.voxelindustry.voidheart.common.content.secondheart.ventricle.VentricleBalance.ENERGY_PER_TICK,
                "The heart scene's pylons should pass all the rite draws, they pass " + carried);

        // The fissure and the portal are not built, so their pylons are held to the same rule by hand
        for (var research : List.of(FISSURE, PORTAL))
        {
            var finished = scene(research).finished();
            var bundles = finished.stream().filter(place -> place.state().is(VoidHeartBlocks.SMALL_AZURIUM_BUNDLE)).map(Scene.Place::pos).toList();
            expect(bundles.size() == 1, "The scene of " + research + " should show one small bundle, it shows " + bundles.size());
            var small = net.voxelindustry.voidheart.common.energy.grid.PylonBundle.SMALL;
            var pylon = new GridLayout.Pylon(bundles.getFirst().below(), bundles.getFirst(), small.radius(), small.cap());
            var fed = research.equals(FISSURE) ? BlockPos.ZERO
                    : finished.stream().filter(place -> place.state().is(VoidHeartBlocks.PORTAL_FRAME_CORE)).map(Scene.Place::pos)
                    .filter(pylon::covers).findFirst().orElse(null);
            expect(fed != null && pylon.covers(fed), "The scene of " + research + " should stand what it feeds inside its pylon's field");
        }
    }

    private static boolean covered(ServerLevel level, BlockPos pos)
    {
        return !VoidGrid.pylonsCovering(level, pos).isEmpty();
    }

    /**
     * The stones scene draws its distances shorter than the most the game allows, never longer.
     */
    private static void assertStonesStandInReach(MinecraftServer minecraft)
    {
        var finished = scene(STONES).finished();
        var stones = finished.stream().filter(place -> place.state().is(LeyStoneContent.LEY_STONE)
                        && place.state().getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.DOUBLE_BLOCK_HALF)
                        == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER)
                .map(Scene.Place::pos).sorted(java.util.Comparator.comparingInt(BlockPos::getX)).toList();
        expect(stones.size() == 2, "The stones scene should raise two stones, it raises " + stones.size());

        // Its ley line runs along Z through X 0
        expect(Math.abs(stones.get(0).getX()) <= LeyStoneBalance.STONE_REACH, "The first stone should stand in reach of the line");
        expect(stones.get(1).getX() > LeyStoneBalance.STONE_REACH, "The second stone should stand out of the line's reach, or it shows no chain");
        expect(stones.get(1).getX() - stones.get(0).getX() <= LeyStoneBalance.STONE_REACH, "The second stone should stand in reach of the first");

        int supply = LeyStoneBalance.STONE_SUPPLY_RADIUS * LeyStoneBalance.STONE_SUPPLY_RADIUS;
        for (var machine : List.of(LeyStoneContent.LEY_WARD, LeyStoneContent.LEY_GROWER))
        {
            var pos = finished.stream().filter(place -> place.state().is(machine)).map(Scene.Place::pos).findFirst().orElseThrow();
            expect(stones.stream().anyMatch(stone -> stone.distSqr(pos) <= supply), "The " + machine.getName().getString() + " should stand in a stone's supply");
        }
    }

    /**
     * The bricks the portal scene raises have to flood into the opening it then fills.
     */
    private static void assertPortalFrameForms(MinecraftServer minecraft)
    {
        var finished = scene(PORTAL).finished();
        var cores = finished.stream().filter(place -> place.state().is(VoidHeartBlocks.PORTAL_FRAME_CORE)).toList();
        expect(cores.size() == 2, "The portal scene should form two portals, it forms " + cores.size());

        var frame = new HashSet<BlockPos>();
        var way = new HashSet<BlockPos>();
        for (var place : finished)
        {
            if (place.state().is(VoidHeartBlocks.PORTAL_FRAME) || place.state().is(VoidHeartBlocks.PORTAL_FRAME_CORE))
                frame.add(place.pos());
            else if (place.state().is(VoidHeartBlocks.PORTAL_INTERIOR))
                way.add(place.pos());
        }

        for (var core : cores)
        {
            var facing = core.state().getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING);
            var found = PortalFormer.tryFloodFill(core.pos(), 16, frame::contains, pos -> !frame.contains(pos), facing, PortalFrameTile.getAdjacentDirection(facing));
            expect(!found.getLeft().equals(found.getRight()), "The frame around " + core.pos() + " should form a portal");
            var inside = new HashSet<BlockPos>();
            BlockPos.betweenClosed(found.getLeft(), found.getRight()).forEach(pos ->
            {
                if (!frame.contains(pos))
                    inside.add(pos.immutable());
            });
            expect(way.containsAll(inside) && !inside.isEmpty(), "The way shown inside " + core.pos() + " should be the opening its frame floods to, " + inside);
            expect(facing == Direction.SOUTH, "The core should face the side the scene clicks it from");
        }
    }

    /**
     * The crystal scenes stand their pieces where the game would let them grow, and show what they teach: the memoriam grown and its column made
     * boundless, the first pearl ripe and its choir together, and the ring wound from the whole bundle then drawn off.
     */
    private static void assertCrystalsGrowAsTheGameLets(MinecraftServer minecraft)
    {
        var boundless = scene(BOUNDLESS);
        var cradle = boundless.cues().stream().filter(Scene.Cradle.class::isInstance).map(Scene.Cradle.class::cast).findFirst().orElseThrow();
        int radius = net.voxelindustry.voidheart.common.content.research.Knowledge.columnRadius();
        expect(Math.abs(cradle.pos().getX()) <= radius && Math.abs(cradle.pos().getZ()) <= radius,
                "The boundless scene's cradle should stand within the repository's reach");
        var timeline = boundless.timeline(key -> 0);
        var thought = net.voxelindustry.voidheart.client.scene.SceneFrame.of(boundless, timeline, timeline.at(3, 0));
        expect(thought.cradles().size() == 1 && thought.cradles().getFirst().grown() >= cradle.held().getLast().level() - 1E-3,
                "The boundless scene's memoriam should be fully grown before the harvest");
        var end = net.voxelindustry.voidheart.client.scene.SceneFrame.of(boundless, timeline, timeline.total());
        expect(end.cradles().isEmpty(), "The boundless scene's cradle should be harvested by the end");
        expect(boundless.finished().stream().anyMatch(place -> place.state().is(VoidHeartBlocks.KNOWLEDGE_COLUMN)
                        && net.voxelindustry.voidheart.common.content.research.KnowledgeColumnBlock.boundlessMaskOf(place.state()) != 0),
                "The boundless scene should leave a column boundless");

        var pearls = scene(PEARLS);
        var hung = pearls.cues().stream().filter(Scene.Pearl.class::isInstance).map(Scene.Pearl.class::cast).toList();
        expect(hung.size() == net.voxelindustry.voidheart.common.energy.pearl.PearlBalance.MAX_CHOIR, "The pearl scene should hang a full choir");
        for (var pearl : hung)
        {
            expect(pearls.finished().stream().anyMatch(place -> place.pos().equals(pearl.pos().above()) && place.state().is(Blocks.IRON_CHAIN))
                    || pearls.floor().stream().anyMatch(place -> place.pos().equals(pearl.pos().above()) && place.state().is(Blocks.IRON_CHAIN)),
                    "Every pearl of the scene should hang under a chain, " + pearl.pos());
            expect(hung.stream().anyMatch(other -> other != pearl
                            && other.pos().distSqr(pearl.pos()) <= net.voxelindustry.voidheart.common.energy.pearl.PearlBalance.REACH * net.voxelindustry.voidheart.common.energy.pearl.PearlBalance.REACH),
                    "Every pearl of the scene's choir should reach another, " + pearl.pos());
        }
        var pearlTimeline = pearls.timeline(key -> 0);
        var picking = net.voxelindustry.voidheart.client.scene.SceneFrame.of(pearls, pearlTimeline, pearlTimeline.at(5, 30));
        expect(picking.pearls().stream().anyMatch(pearl -> pearl.pos().equals(hung.getFirst().pos()) && pearl.share() >= 1),
                "The first pearl should be ripe when it is picked");
        expect(picking.pearls().stream().filter(pearl -> pearl.sync() >= 1).count() == hung.size(), "The choir should all be in step by the pick");

        var superfluid = scene(SUPERFLUID);
        var pearl = superfluid.cues().stream().filter(Scene.Pearl.class::isInstance).map(Scene.Pearl.class::cast).findFirst().orElseThrow();
        var pouring = superfluid.cues().stream().filter(Scene.Cradle.class::isInstance).map(Scene.Cradle.class::cast).findFirst().orElseThrow();
        expect(Math.sqrt(pearl.pos().distSqr(pouring.pos())) <= net.voxelindustry.voidheart.common.energy.superfluid.SuperfluidBalance.REACH,
                "The superfluid scene's cradle should stand within pouring reach of the pearl");
        var fluidTimeline = superfluid.timeline(key -> 0);
        var wound = net.voxelindustry.voidheart.client.scene.SceneFrame.of(superfluid, fluidTimeline, fluidTimeline.at(3, 0));
        expect(Math.abs(wound.pearls().getFirst().units() - net.voxelindustry.voidheart.common.energy.superfluid.SuperfluidBalance.RING_UNITS) < 1,
                "A large bundle's worth should wind exactly one ring");
        expect(wound.cradles().isEmpty(), "The cradle should have poured all it held");
        var drawn = net.voxelindustry.voidheart.client.scene.SceneFrame.of(superfluid, fluidTimeline, fluidTimeline.total());
        expect(drawn.pearls().getFirst().units() < 1, "The tesseract should draw the ring off");

        var coalescence = scene(COALESCENCE);
        var presser = coalescence.cues().stream().filter(Scene.Pearl.class::isInstance).map(Scene.Pearl.class::cast).findFirst().orElseThrow();
        var lens = coalescence.cues().stream().filter(Scene.Lens.class::isInstance).map(Scene.Lens.class::cast).findFirst().orElseThrow();
        var vessel = presser.pos().below(lens.below());
        expect(lens.below() > 1 && lens.below() <= net.voxelindustry.voidheart.common.energy.pearl.PearlBalance.VESSEL_REACH,
                "The coalescence scene's vessel should stand one to three blocks of air under the pearl");
        for (int depth = 1; depth < lens.below(); depth++)
        {
            var between = presser.pos().below(depth);
            expect(coalescence.finished().stream().noneMatch(place -> place.pos().equals(between))
                   && coalescence.floor().stream().noneMatch(place -> place.pos().equals(between)), "Only air should lie between the pearl and its vessel");
        }
        expect(coalescence.finished().stream().anyMatch(place -> place.pos().equals(vessel)
                        && place.state().getValue(net.voxelindustry.voidheart.common.content.coalescence.BoundlessVesselBlock.FILL)
                           != net.voxelindustry.voidheart.common.content.coalescence.VesselFill.EMPTY),
                "The coalescence scene's vessel should end full");
        var pressTimeline = coalescence.timeline(key -> 0);
        double before = net.voxelindustry.voidheart.client.scene.SceneFrame.of(coalescence, pressTimeline, pressTimeline.at(3, 0)).pearls().getFirst().units();
        double after = net.voxelindustry.voidheart.client.scene.SceneFrame.of(coalescence, pressTimeline, pressTimeline.total()).pearls().getFirst().units();
        expect(Math.abs(before - after - net.voxelindustry.voidheart.common.energy.superfluid.SuperfluidBalance.RING_UNITS) < 1,
                "Binding should unwind exactly one ring");
    }

    /**
     * A step without its line would show its key on the tablet.
     */
    private static void assertEveryStepHasItsText(MinecraftServer minecraft)
    {
        var language = net.minecraft.locale.Language.getInstance();
        for (var research : ResearchScenes.researches())
        {
            for (var scene : ResearchScenes.all(research))
            {
                expect(language.has(scene.titleKey()), "The scene of " + research + " has no title, " + scene.titleKey());
                for (int step = 0; step < scene.steps().size(); step++)
                    expect(language.has(scene.textKey(step)), "A step has no text, " + scene.textKey(step));
            }
        }
    }

    /**
     * Every moment a cue waits for must fall on the scene's timeline, or drawing it crashes the screen.
     */
    private static void assertEveryScenePlaysThrough(MinecraftServer minecraft)
    {
        for (var research : ResearchScenes.researches())
        {
            var scene = scene(research);
            var timeline = scene.timeline(key -> 0);
            for (int tick = 0; tick <= timeline.total() + 1; tick++)
            {
                try
                {
                    net.voxelindustry.voidheart.client.scene.SceneFrame.of(scene, timeline, tick);
                }
                catch (RuntimeException e)
                {
                    throw new AssertionError("The scene of " + research + " fails to draw at tick " + tick, e);
                }
            }
        }
    }

    private static ResearchScreen screen(Minecraft client)
    {
        return (ResearchScreen) client.gui.screen();
    }

    private static void use(ServerPlayer player)
    {
        useOn(player, REPOSITORY);
    }
}
