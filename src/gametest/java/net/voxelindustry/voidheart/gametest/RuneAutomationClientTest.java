package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.rune.ComplexRender;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexGraph;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexLayout;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexSurfaces;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplex;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplexes;
import net.voxelindustry.voidheart.common.content.rune.complex.RuneFace;
import net.voxelindustry.voidheart.common.content.rune.face.FacePower;
import net.voxelindustry.voidheart.common.content.rune.face.RuneKeys;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Rune complexes running a quarry and a tree farm on their own.
 * <p>
 * Quarry: two Greater Tide runes of Suffering, Burst and Block on a ceiling dig out the whole area under them a layer at a time, as deep as they reach, and
 * carry every drop to two chests, the first filling before the second takes the rest. A breaker whose chest is full breaks nothing until there is room.
 * <p>
 * Tree farm: a planter keyed to spruce saplings, on the input barrel, plants a sapling from it and grows it with the barrel's bone meal. A feller keyed to
 * spruce logs leaves the sapling be and carries the grown trunk to the log barrel. Four gleaners carry the leaves' drops on, saplings back into the input
 * barrel and everything else to the output barrel, and the farm goes round again unattended.
 * <p>
 * Sorting: a rune keyed by sneak-using an item on it carries only that kind on, and once keyed by an empty hand, anything again.
 * <p>
 * Answering: a rune answering a sensor spreads its own form from what the sensor touched. Tools: a breaker breaks with the tool its barrel holds, and ores
 * let their experience out. Fluids: a breaker leaves the block holding water back.
 * <p>
 * Crop farms, wheat then carrots: a planter and a harvester keyed to the seed tend one row of farmland, the harvester taking only ripe crops.
 * <p>
 * Then a breaker whose store won't take a drop keeps breaking, a planter lays only plain blocks, and keying a rune with a pearl throws nothing.
 */
public class RuneAutomationClientTest implements FabricClientGameTest
{
    private static final int G = FLAT_GROUND;
    private static final int Y = FLAT_FEET;
    /** The quarry's ceiling, its runes facing down onto an open row and the stone under it. */
    private static final int C = G + 12;
    /** How many layers of stone a breaker digs: as far as it reaches, less the open row under the ceiling. */
    private static final int QUARRY_DEPTH = 7;
    private static final int CHEST_A_COBBLESTONE = 60;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamerule random_tick_speed 0");
                server.runCommand("gamemode creative @a");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);

                quarry(context, server);
                backpressure(context, server);
                treeFarm(context, server);
                sorting(context, server);
                answering(context, server);
                tools(context, server);
                fluids(context, server);
                cropFarm(context, server, 330, "wheat", Items.WHEAT_SEEDS, Blocks.WHEAT, Items.WHEAT);
                cropFarm(context, server, 380, "carrot", Items.CARROT, Blocks.CARROTS, Items.CARROT);
                keyedStore(context, server);
                plainPlanting(context, server);
                keyingOnTheClient(context, server);
            }
            finally
            {
                server.runCommand("gamerule random_tick_speed 3");
                restoreClient(context, server, saved);
            }
        }
    }

    private static void quarry(ClientGameTestContext context, TestServerContext server)
    {
        // Built only once the chunks it stands in are loaded, else the fills land nowhere
        tp(server, 203.5, Y, 10.5);
        waitFor(context, server, 200, "The quarry's chunks should load", minecraft ->
                minecraft.overworld().isLoaded(new BlockPos(184, Y, -20)) && minecraft.overworld().isLoaded(new BlockPos(224, Y, 20)));
        clearArea(server, 204);
        server.runCommand("fill 197 " + C + " -4 209 " + C + " 3 stone");
        server.runCommand("fill 197 " + (C - 1) + " -4 209 " + (C - 1) + " 3 air");
        server.runCommand("fill 198 " + (C - 2 - QUARRY_DEPTH) + " -2 207 " + (C - 2) + " 3 stone");
        server.runCommand("setblock 200 " + (C - 3) + " 0 iron_ore");
        server.runCommand("setblock 204 " + (C - 5) + " 1 diamond_ore");
        server.runCommand("setblock 206 " + (C - 1 - QUARRY_DEPTH) + " 2 gold_ore");
        context.waitTicks(10);

        var breaker = GearRuneClientTest.rune(SlateSize.GREATER, RuneCarrier.COMPLEX_NODE, Glyph.SUFFERING, Glyph.BURST, Glyph.BLOCK, Glyph.TIDE);
        var sink = GearRuneClientTest.rune(RuneCarrier.COMPLEX_NODE, Glyph.SUFFERING, Glyph.TOUCH, Glyph.ITEM, Glyph.ANSWER);
        int[] anchors = {200, 204};
        var sinkA = new BlockPos(201, C, -3);
        var sinkB = new BlockPos(205, C, -3);
        int id = server.computeOnServer(minecraft ->
        {
            var nodes = new ArrayList<LaidComplex.Node>();
            for (int x : anchors)
                nodes.add(new LaidComplex.Node(breaker, square(new RuneFace(new BlockPos(x, C, 0), Direction.DOWN), 2)));
            nodes.add(new LaidComplex.Node(sink, List.of(new RuneFace(sinkA, Direction.DOWN))));
            nodes.add(new LaidComplex.Node(sink, List.of(new RuneFace(sinkB, Direction.DOWN))));
            var lines = new ArrayList<LaidComplex.Line>();
            for (int b = 0; b < anchors.length; b++)
            {
                lines.add(new LaidComplex.Line(b, 2, row(anchors[b], sinkA.getX(), C, -2, Direction.DOWN)));
                lines.add(new LaidComplex.Line(b, 3, row(anchors[b], sinkB.getX(), C, -2, Direction.DOWN)));
            }
            return laid(minecraft).lay(minecraft.overworld(), complex -> new LaidComplex(complex, List.copyOf(nodes), List.copyOf(lines)),
                    new FacePower(-1, player(minecraft).getUUID(), Map.of(Glyph.SUFFERING, FacePower.capacity(4)))).id();
        });
        // Laid while their fronts were open, as a player must, the chests set in after
        server.runCommand("setblock 201 " + (C - 1) + " -3 chest");
        server.runCommand("setblock 205 " + (C - 1) + " -3 chest");
        server.runOnServer(minecraft ->
        {
            var chest = (Container) minecraft.overworld().getBlockEntity(sinkA.below());
            for (int slot = 0; slot < chest.getContainerSize() - 1; slot++)
                chest.setItem(slot, new ItemStack(Items.DIRT, 64));
            chest.setItem(chest.getContainerSize() - 1, new ItemStack(Items.COBBLESTONE, CHEST_A_COBBLESTONE));
        });

        // Charge kept full, as a player feeding the complex would
        waitFor(context, server, 1200, () -> "The breakers should dig out the whole area " + QUARRY_DEPTH + " layers deep, "
                + server.computeOnServer(RuneAutomationClientTest::quarryLeft) + " blocks left", minecraft ->
        {
            laid(minecraft).power(id).set(Glyph.SUFFERING, FacePower.capacity(4));
            return quarryLeft(minecraft) == 0;
        });
        context.waitTicks(20);
        server.runOnServer(minecraft ->
        {
            var a = sinkA.below();
            var b = sinkB.below();
            int dug = 8 * 4 * QUARRY_DEPTH;
            int cobblestone = held(minecraft, a, Items.COBBLESTONE) + held(minecraft, b, Items.COBBLESTONE);
            System.out.println("[rune-automation] quarry dug " + dug + " blocks; chest A " + contents(minecraft, a) + "; chest B " + contents(minecraft, b));
            expect(held(minecraft, a, Items.COBBLESTONE) == 64, "The first chest should fill its last stack first, holds " + held(minecraft, a, Items.COBBLESTONE));
            expect(cobblestone == CHEST_A_COBBLESTONE + dug - 3, "Every stone broken should be stored as cobblestone, " + cobblestone + " stored");
            expect(held(minecraft, b, Items.RAW_IRON) == 1 && held(minecraft, b, Items.DIAMOND) == 1 && held(minecraft, b, Items.RAW_GOLD) == 1,
                    "Each ore's drop should go to the second chest once the first is full");
            int lying = lying(minecraft, new AABB(195, C - 14, -6, 212, C, 6));
            expect(lying == 0, "No drop should be left lying, " + lying + " are");

            var level = minecraft.overworld();
            expect(level.getBlockState(new BlockPos(202, C - 2 - QUARRY_DEPTH, 0)).is(Blocks.STONE), "The dig should stop as deep as the breakers reach");
            expect(level.getBlockState(new BlockPos(198, C - 2, 0)).is(Blocks.STONE) && level.getBlockState(new BlockPos(207, C - 2, 0)).is(Blocks.STONE)
                   && level.getBlockState(new BlockPos(202, C - 2, -2)).is(Blocks.STONE) && level.getBlockState(new BlockPos(202, C - 2, 3)).is(Blocks.STONE),
                    "The stone past the breakers' widened squares should stay");
        });
        // The near wall the breakers leave is cut away once checked, so the screenshot looks into the dug pit
        server.runCommand("fill 198 " + (C - 2 - QUARRY_DEPTH) + " 3 207 " + (C - 2) + " 3 air");
        aimFrom(context, server, 202.5, C - 2, 9.5, 202.5, C - 7, 0.5, 10);
        context.takeScreenshot("rune-automation-quarry");
        reset(server, new BlockPos(204, C, 0));
    }

    /** Blocks still standing in the area the two breakers work, down to the depth they reach. */
    private static int quarryLeft(MinecraftServer minecraft)
    {
        int left = 0;
        for (var pos : BlockPos.betweenClosed(199, C - 1 - QUARRY_DEPTH, -1, 206, C - 2, 2))
            if (!minecraft.overworld().getBlockState(pos).isAir())
                left++;
        return left;
    }

    /**
     * A breaker whose only chest is full breaks nothing, and leaves nothing lying, until the chest has room again.
     */
    private static void backpressure(ClientGameTestContext context, TestServerContext server)
    {
        var anchor = new BlockPos(220, G, 10);
        var barrel = new BlockPos(223, G, 10);
        server.runCommand("fill 220 " + Y + " 10 221 " + Y + " 11 stone");
        server.runCommand("setblock 223 " + G + " 10 barrel[facing=up]");
        tp(server, 221.5, Y, 15.5);
        var breaker = GearRuneClientTest.rune(SlateSize.GREATER, RuneCarrier.COMPLEX_NODE, Glyph.SUFFERING, Glyph.TOUCH, Glyph.BLOCK, Glyph.TIDE);
        var sink = GearRuneClientTest.rune(RuneCarrier.COMPLEX_NODE, Glyph.SUFFERING, Glyph.TOUCH, Glyph.ITEM, Glyph.ANSWER);
        int id = server.computeOnServer(minecraft ->
        {
            var full = (Container) minecraft.overworld().getBlockEntity(barrel);
            for (int slot = 0; slot < full.getContainerSize(); slot++)
                full.setItem(slot, new ItemStack(Items.DIRT, 64));
            return laid(minecraft).lay(minecraft.overworld(), complex -> new LaidComplex(complex, List.of(
                            new LaidComplex.Node(breaker, square(new RuneFace(anchor, Direction.UP), 2)),
                            new LaidComplex.Node(sink, List.of(new RuneFace(barrel, Direction.UP)))),
                    List.of(new LaidComplex.Line(0, 1, List.of(new RuneFace(new BlockPos(222, G, 10), Direction.UP))))),
                    new FacePower(-1, player(minecraft).getUUID(), Map.of(Glyph.SUFFERING, FacePower.capacity(2)))).id();
        });
        context.waitTicks(130);
        server.runOnServer(minecraft ->
        {
            int standing = 0;
            for (var pos : BlockPos.betweenClosed(220, Y, 10, 221, Y, 11))
                if (minecraft.overworld().getBlockState(pos).is(Blocks.STONE))
                    standing++;
            expect(standing == 4, "A breaker whose chest is full should break nothing, " + (4 - standing) + " broken");
            expect(lying(minecraft, new AABB(217, G, 7, 226, Y + 3, 14)) == 0, "A breaker whose chest is full should leave nothing lying");
            laid(minecraft).power(id).set(Glyph.SUFFERING, FacePower.capacity(2));
            ((Container) minecraft.overworld().getBlockEntity(barrel)).setItem(0, ItemStack.EMPTY);
        });
        waitFor(context, server, 100, "Once the chest has room the breaker should break and store again", minecraft -> held(minecraft, barrel, Items.COBBLESTONE) == 4);
        expect(server.computeOnServer(minecraft -> lying(minecraft, new AABB(217, G, 7, 226, Y + 3, 14))) == 0, "Nothing broken should be left lying");
        reset(server, anchor);
    }

    /**
     * A tree farm that runs on its own: planted from the input barrel, grown with its bone meal, felled to the log barrel, its leaves' drops sorted back.
     * The leaves are decayed here as random ticks would decay them, since random ticks would grow the sapling too and hide whether the bone meal did.
     */
    private static void treeFarm(ClientGameTestContext context, TestServerContext server)
    {
        clearArea(server, 240);
        var spot = new BlockPos(240, Y, 0);
        var input = new BlockPos(239, Y, 0);
        var logBarrel = new BlockPos(241, Y, -2);
        var output = new BlockPos(244, G, 3);
        server.runCommand("setblock 240 " + G + " 0 dirt");
        server.runCommand("fill 241 " + Y + " -2 241 " + (Y + 1) + " 1 stone");
        server.runCommand("setblock 239 " + Y + " 0 barrel[facing=east]");
        server.runCommand("setblock 241 " + Y + " -2 barrel[facing=west]");
        server.runCommand("setblock 244 " + G + " 3 barrel[facing=up]");
        tp(server, 234.5, Y, 8.5);
        context.waitTicks(10);

        var planter = GearRuneClientTest.rune(RuneCarrier.COMPLEX_NODE, Glyph.OFFERING, Glyph.TOUCH, Glyph.BLOCK, Glyph.TIDE);
        var feller = GearRuneClientTest.rune(SlateSize.GREATER, RuneCarrier.COMPLEX_NODE, Glyph.SUFFERING, Glyph.CHAIN, Glyph.BLOCK, Glyph.TIDE);
        var gleaner = GearRuneClientTest.rune(SlateSize.GREATER, RuneCarrier.COMPLEX_NODE, Glyph.SUFFERING, Glyph.BURST, Glyph.ITEM, Glyph.TIDE);
        var sink = GearRuneClientTest.rune(RuneCarrier.COMPLEX_NODE, Glyph.SUFFERING, Glyph.TOUCH, Glyph.ITEM, Glyph.ANSWER);
        int[] ids = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var owner = player(minecraft).getUUID();
            var laid = laid(minecraft);
            var barrel = (Container) level.getBlockEntity(input);
            barrel.setItem(0, new ItemStack(Items.SPRUCE_SAPLING, 1));
            barrel.setItem(1, new ItemStack(Items.BONE_MEAL, 64));
            int fellId = laid.lay(level, id -> new LaidComplex(id, List.of(
                            new LaidComplex.Node(feller, square(new RuneFace(spot.east(), Direction.WEST), 2)).keyed(RuneKeys.of(Items.SPRUCE_LOG)),
                            new LaidComplex.Node(sink, List.of(new RuneFace(logBarrel, Direction.WEST)))),
                    List.of(new LaidComplex.Line(0, 1, List.of(new RuneFace(new BlockPos(241, Y, -1), Direction.WEST))))),
                    new FacePower(-1, owner, Map.of(Glyph.SUFFERING, FacePower.capacity(2)))).id();
            // The gleaners and the planter share a complex, so the gleaners can hand saplings to the planter's barrel before the output's
            var gleaners = List.of(new BlockPos(237, G, -1), new BlockPos(242, G, -1), new BlockPos(239, G, -4), new BlockPos(239, G, 3));
            var nodes = new ArrayList<LaidComplex.Node>();
            for (var anchor : gleaners)
                nodes.add(new LaidComplex.Node(gleaner, square(new RuneFace(anchor, Direction.UP), 2)));
            nodes.add(new LaidComplex.Node(planter, List.of(new RuneFace(input, Direction.EAST))).keyed(RuneKeys.of(Items.SPRUCE_SAPLING)));
            nodes.add(new LaidComplex.Node(sink, List.of(new RuneFace(output, Direction.UP))));
            var lines = List.of(
                    new LaidComplex.Line(0, 4, up(List.of(new BlockPos(238, G, 1), new BlockPos(239, G, 1)))),
                    new LaidComplex.Line(0, 5, up(List.of(new BlockPos(238, G, 1), new BlockPos(238, G, 2), new BlockPos(238, G, 3), new BlockPos(238, G, 4),
                            new BlockPos(238, G, 5), new BlockPos(239, G, 5), new BlockPos(240, G, 5), new BlockPos(241, G, 5), new BlockPos(242, G, 5),
                            new BlockPos(243, G, 5), new BlockPos(244, G, 5), new BlockPos(244, G, 4)))),
                    new LaidComplex.Line(1, 4, up(List.of(new BlockPos(242, G, 1), new BlockPos(242, G, 2), new BlockPos(241, G, 2), new BlockPos(240, G, 2),
                            new BlockPos(239, G, 2), new BlockPos(239, G, 1)))),
                    new LaidComplex.Line(1, 5, up(List.of(new BlockPos(243, G, 1), new BlockPos(243, G, 2), new BlockPos(244, G, 2)))),
                    new LaidComplex.Line(2, 4, up(List.of(new BlockPos(239, G, -2), new BlockPos(239, G, -1)))),
                    new LaidComplex.Line(2, 5, up(List.of(new BlockPos(241, G, -3), new BlockPos(242, G, -3), new BlockPos(243, G, -3), new BlockPos(244, G, -3),
                            new BlockPos(244, G, -2), new BlockPos(244, G, -1), new BlockPos(244, G, 0), new BlockPos(244, G, 1), new BlockPos(244, G, 2)))),
                    new LaidComplex.Line(3, 4, up(List.of(new BlockPos(239, G, 2), new BlockPos(239, G, 1)))),
                    new LaidComplex.Line(3, 5, up(List.of(new BlockPos(241, G, 3), new BlockPos(242, G, 3), new BlockPos(243, G, 3)))));
            int farmId = laid.lay(level, id -> new LaidComplex(id, List.copyOf(nodes), lines),
                    new FacePower(-1, owner, Map.of(Glyph.SUFFERING, FacePower.capacity(5)))).id();
            return new int[] {fellId, farmId};
        });

        waitFor(context, server, 120, "The planter should set the input barrel's sapling on the spot", minecraft ->
                minecraft.overworld().getBlockState(spot).is(Blocks.SPRUCE_SAPLING) || minecraft.overworld().getBlockState(spot).is(Blocks.SPRUCE_LOG)
                || held(minecraft, logBarrel, Items.SPRUCE_LOG) > 0);
        expect(server.computeOnServer(minecraft -> held(minecraft, input, Items.SPRUCE_SAPLING)) == 0, "Planting should spend the barrel's sapling");

        // Charge kept full, as a player feeding the complexes would
        waitFor(context, server, 1600, () -> "The planter should grow the sapling with bone meal and the feller carry the whole trunk off, "
                + server.computeOnServer(minecraft -> held(minecraft, logBarrel, Items.SPRUCE_LOG)) + " logs stored", minecraft ->
        {
            keepCharged(minecraft, ids);
            return held(minecraft, logBarrel, Items.SPRUCE_LOG) >= 4 && count(minecraft, Blocks.SPRUCE_LOG) == 0;
        });
        int firstLogs = server.computeOnServer(minecraft -> held(minecraft, logBarrel, Items.SPRUCE_LOG));
        int boneMeal = server.computeOnServer(minecraft -> held(minecraft, input, Items.BONE_MEAL));
        expect(boneMeal <= 62, "Growing the spruce should spend bone meal, " + (64 - boneMeal) + " spent");
        expect(server.computeOnServer(RuneAutomationClientTest::lyingAroundTree) == 0, "Felling should leave nothing lying");
        aimFrom(context, server, 234.5, Y + 2, 8.5, 240.5, Y + 4, 0.5, 10);
        context.takeScreenshot("rune-automation-tree-felled");

        // The leaves decay, and a few drops more are thrown in so both kinds surely fall
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (var pos : BlockPos.betweenClosed(234, Y, -6, 246, Y + 14, 6))
            {
                var state = level.getBlockState(pos);
                if (state.is(Blocks.SPRUCE_LEAVES))
                {
                    Block.dropResources(state, level, pos);
                    level.removeBlock(pos, false);
                }
            }
            level.addFreshEntity(new ItemEntity(level, 238.5, Y + 0.2, 1.5, new ItemStack(Items.SPRUCE_SAPLING)));
            level.addFreshEntity(new ItemEntity(level, 242.5, Y + 0.2, -0.5, new ItemStack(Items.STICK, 3)));
        });
        waitFor(context, server, 400, () -> "The gleaners should carry every leaf drop off, " + server.computeOnServer(RuneAutomationClientTest::lyingAroundTree)
                + " lie about", minecraft ->
        {
            keepCharged(minecraft, ids);
            return lyingAroundTree(minecraft) == 0;
        });
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            System.out.println("[rune-automation] first spruce " + firstLogs + " logs, " + (64 - boneMeal) + " bone meal; input " + contents(minecraft, input)
                               + "; output " + contents(minecraft, output) + "; spot " + level.getBlockState(spot));
            expect(held(minecraft, output, Items.SPRUCE_SAPLING) == 0, "No sapling should reach the output barrel");
            expect(held(minecraft, output, Items.STICK) >= 3, "The sticks should go to the output barrel, " + held(minecraft, output, Items.STICK) + " there");
            expect(held(minecraft, input, Items.STICK) == 0, "No stick should reach the input barrel");
            boolean replanted = level.getBlockState(spot).is(Blocks.SPRUCE_SAPLING) || level.getBlockState(spot).is(Blocks.SPRUCE_LOG)
                                || held(minecraft, logBarrel, Items.SPRUCE_LOG) > firstLogs;
            expect(held(minecraft, input, Items.SPRUCE_SAPLING) >= 1 || replanted, "The saplings should go back to the input barrel");
        });

        waitFor(context, server, 1600, () -> "The farm should go round again on its own, replanting, growing and felling, "
                + server.computeOnServer(minecraft -> held(minecraft, logBarrel, Items.SPRUCE_LOG)) + " logs stored", minecraft ->
        {
            keepCharged(minecraft, ids);
            return held(minecraft, logBarrel, Items.SPRUCE_LOG) > firstLogs && count(minecraft, Blocks.SPRUCE_LOG) == 0;
        });
        aimFrom(context, server, 234.5, Y + 2, 8.5, 240.5, Y + 2, 0.5, 10);
        context.takeScreenshot("rune-automation-tree-farm");
        reset(server, spot);
    }

    private static void keepCharged(MinecraftServer minecraft, int[] ids)
    {
        laid(minecraft).power(ids[0]).set(Glyph.SUFFERING, FacePower.capacity(2));
        laid(minecraft).power(ids[1]).set(Glyph.SUFFERING, FacePower.capacity(5));
    }

    /**
     * A feeder keyed by sneak-using a sapling on it carries only the barrel's saplings on, and once its key is cleared with an empty hand, the sticks too.
     */
    private static void sorting(ClientGameTestContext context, TestServerContext server)
    {
        var from = new BlockPos(250, G, -10);
        var to = from.east(2);
        server.runCommand("setblock " + from.getX() + " " + G + " " + from.getZ() + " barrel[facing=up]");
        server.runCommand("setblock " + to.getX() + " " + G + " " + to.getZ() + " barrel[facing=up]");
        tp(server, 251.5, Y, -6.5);
        var feeder = GearRuneClientTest.rune(RuneCarrier.COMPLEX_NODE, Glyph.SUFFERING, Glyph.TOUCH, Glyph.ITEM, Glyph.SIGNAL);
        var sink = GearRuneClientTest.rune(RuneCarrier.COMPLEX_NODE, Glyph.SUFFERING, Glyph.TOUCH, Glyph.ITEM, Glyph.ANSWER);
        server.runOnServer(minecraft ->
        {
            var barrel = (Container) minecraft.overworld().getBlockEntity(from);
            barrel.setItem(0, new ItemStack(Items.STICK, 5));
            barrel.setItem(1, new ItemStack(Items.SPRUCE_SAPLING, 3));
            laid(minecraft).lay(minecraft.overworld(), id -> new LaidComplex(id, List.of(new LaidComplex.Node(feeder, List.of(new RuneFace(from, Direction.UP))),
                            new LaidComplex.Node(sink, List.of(new RuneFace(to, Direction.UP)))),
                    List.of(new LaidComplex.Line(0, 1, List.of(new RuneFace(from.east(), Direction.UP))))),
                    new FacePower(-1, player(minecraft).getUUID(), Map.of(Glyph.SUFFERING, FacePower.capacity(2))));
        });
        // A log would stand on the barrel if the use went on to place it, so keying with one first shows it doesn't
        key(server, from, new ItemStack(Items.SPRUCE_LOG));
        expect(server.computeOnServer(minecraft -> RuneKeys.of(Items.SPRUCE_LOG).equals(keyOn(minecraft, from))), "Sneak-using a log should key the feeder");
        key(server, from, new ItemStack(Items.SPRUCE_SAPLING));
        expect(server.computeOnServer(minecraft -> RuneKeys.of(Items.SPRUCE_SAPLING).equals(keyOn(minecraft, from))), "Sneak-using a sapling should key the feeder");
        context.waitTicks(2);
        expect(overlay(context).contains("keyed"), "Keying should say so, got " + overlay(context));
        expect(server.computeOnServer(minecraft -> held(minecraft, from, Items.SPRUCE_SAPLING)) == 3, "Keying should neither place nor spend the sapling");
        aimFrom(context, server, from.getX() + 0.5, Y + 1, from.getZ() + 2.5, from.getX() + 0.5, G + 1, from.getZ() + 0.5, 5);
        context.takeScreenshot("rune-automation-keyed");

        context.waitTicks(10);
        var signal = (from.getX() - 1) + " " + G + " " + from.getZ();
        server.runCommand("setblock " + signal + " redstone_block");
        waitFor(context, server, 60, "The keyed feeder should carry the barrel's saplings on", minecraft -> held(minecraft, to, Items.SPRUCE_SAPLING) == 3);
        context.waitTicks(10);
        expect(server.computeOnServer(minecraft -> held(minecraft, to, Items.STICK)) == 0, "The keyed feeder should leave the sticks be");
        expect(server.computeOnServer(minecraft -> held(minecraft, from, Items.STICK)) == 5, "The sticks should stay in their barrel");

        key(server, from, ItemStack.EMPTY);
        expect(server.computeOnServer(minecraft -> keyOn(minecraft, from) == null), "Sneak-using an empty hand should clear the key");
        server.runCommand("setblock " + signal + " air");
        context.waitTicks(10);
        // Rising while the rune still rests from carrying the saplings, the signal is held until the rest is over
        server.runCommand("setblock " + signal + " redstone_block");
        waitFor(context, server, RuneBalance.FACE_REST_TICKS + 60, "With its key cleared the feeder should carry the sticks on too, the signal held through its rest",
                minecraft -> held(minecraft, to, Items.STICK) == 5);
        reset(server, from);
    }

    /**
     * A sensor and an actor: a signalled Contravoid rune breaks the foot of a log column, and the Chain rune answering it, keyed to oak logs, spreads its own
     * form from that emptied block and carries the whole column off, where before it could act only on the block the sensor touched.
     */
    private static void answering(ClientGameTestContext context, TestServerContext server)
    {
        clearArea(server, 260);
        var foot = new BlockPos(260, Y, 0);
        var barrel = new BlockPos(262, G, 3);
        server.runCommand("fill 260 " + Y + " 0 260 " + (Y + 4) + " 0 oak_log");
        server.runCommand("setblock 259 " + Y + " 0 stone");
        server.runCommand("setblock 262 " + G + " 3 barrel[facing=up]");
        tp(server, 256.5, Y, 6.5);
        var sensor = GearRuneClientTest.rune(RuneCarrier.COMPLEX_NODE, Glyph.CONTRAVOID, Glyph.TOUCH, Glyph.BLOCK, Glyph.SIGNAL);
        var feller = GearRuneClientTest.rune(SlateSize.GREATER, RuneCarrier.COMPLEX_NODE, Glyph.SUFFERING, Glyph.CHAIN, Glyph.BLOCK, Glyph.ANSWER);
        var sink = GearRuneClientTest.rune(RuneCarrier.COMPLEX_NODE, Glyph.SUFFERING, Glyph.TOUCH, Glyph.ITEM, Glyph.ANSWER);
        server.runOnServer(minecraft -> laid(minecraft).lay(minecraft.overworld(), id -> new LaidComplex(id, List.of(
                        new LaidComplex.Node(sensor, List.of(new RuneFace(foot.west(), Direction.EAST))),
                        // Keyed, or from the emptied foot it would spread into the ground as readily as up the column
                        new LaidComplex.Node(feller, square(new RuneFace(new BlockPos(257, G, 2), Direction.UP), 2)).keyed(RuneKeys.of(Items.OAK_LOG)),
                        new LaidComplex.Node(sink, List.of(new RuneFace(barrel, Direction.UP)))),
                List.of(new LaidComplex.Line(0, 1, up(List.of(new BlockPos(258, G, 0), new BlockPos(258, G, 1)))),
                        new LaidComplex.Line(1, 2, up(List.of(new BlockPos(259, G, 3), new BlockPos(260, G, 3), new BlockPos(261, G, 3)))))),
                new FacePower(-1, player(minecraft).getUUID(), Map.of(Glyph.CONTRAVOID, FacePower.capacity(1), Glyph.SUFFERING, FacePower.capacity(2)))));
        context.waitTicks(10);
        server.runCommand("setblock 258 " + Y + " 0 redstone_block");
        waitFor(context, server, 100, () -> "The answering Chain rune should carry the column above the broken foot, " + server.computeOnServer(
                minecraft -> held(minecraft, barrel, Items.OAK_LOG)) + " logs stored", minecraft -> held(minecraft, barrel, Items.OAK_LOG) == 4);
        server.runOnServer(minecraft ->
        {
            for (int y = Y; y <= Y + 4; y++)
                expect(minecraft.overworld().getBlockState(new BlockPos(260, y, 0)).isAir(), "The whole column should be gone, " + y + " stands");
            expect(minecraft.overworld().getBlockState(new BlockPos(260, G, 0)).is(Blocks.GRASS_BLOCK), "The keyed Chain should leave the ground under the foot");
        });
        reset(server, foot);
    }

    /**
     * A breaker on a barrel breaks with the tool the barrel holds, Silk Touch keeping an ore whole and the tool wearing by one use; one with no tool gives the
     * plain drop. Both let the ore's experience out.
     */
    private static void tools(ClientGameTestContext context, TestServerContext server)
    {
        var lent = new BlockPos(270, Y, 0);
        var bare = new BlockPos(270, Y, 4);
        server.runCommand("fill 270 " + Y + " 0 270 " + Y + " 6 stone");
        server.runCommand("setblock 270 " + Y + " 0 barrel[facing=east]");
        server.runCommand("setblock 270 " + Y + " 2 barrel[facing=east]");
        server.runCommand("setblock 270 " + Y + " 4 barrel[facing=east]");
        server.runCommand("setblock 270 " + Y + " 6 barrel[facing=east]");
        server.runCommand("setblock 271 " + Y + " 0 iron_ore");
        server.runCommand("setblock 271 " + Y + " 4 diamond_ore");
        tp(server, 280.5, Y, 3.5);
        var breaker = GearRuneClientTest.rune(RuneCarrier.COMPLEX_NODE, Glyph.SUFFERING, Glyph.TOUCH, Glyph.BLOCK, Glyph.SIGNAL);
        var sink = GearRuneClientTest.rune(RuneCarrier.COMPLEX_NODE, Glyph.SUFFERING, Glyph.TOUCH, Glyph.ITEM, Glyph.ANSWER);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
            pickaxe.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), 1);
            ((Container) level.getBlockEntity(lent)).setItem(0, pickaxe);
            for (var at : List.of(lent, bare))
                laid(minecraft).lay(level, id -> new LaidComplex(id, List.of(new LaidComplex.Node(breaker, List.of(new RuneFace(at, Direction.EAST))),
                                new LaidComplex.Node(sink, List.of(new RuneFace(at.south(2), Direction.EAST)))),
                        List.of(new LaidComplex.Line(0, 1, List.of(new RuneFace(at.south(), Direction.EAST))))),
                        new FacePower(-1, player(minecraft).getUUID(), Map.of(Glyph.SUFFERING, FacePower.capacity(2))));
        });
        context.waitTicks(10);
        server.runCommand("setblock 269 " + Y + " 0 redstone_block");
        server.runCommand("setblock 269 " + Y + " 4 redstone_block");
        waitFor(context, server, 60, "Both breakers should break their ore", minecraft ->
                minecraft.overworld().getBlockState(lent.east()).isAir() && minecraft.overworld().getBlockState(bare.east()).isAir());
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            expect(held(minecraft, lent.south(2), Items.IRON_ORE) == 1 && held(minecraft, lent.south(2), Items.RAW_IRON) == 0,
                    "The Silk Touch pickaxe should keep the iron ore whole, got " + contents(minecraft, lent.south(2)));
            var worn = ((Container) level.getBlockEntity(lent)).getItem(0);
            expect(worn.is(Items.DIAMOND_PICKAXE) && worn.getDamageValue() == 1, "The pickaxe should wear by one use, " + worn.getDamageValue() + " worn");
            expect(held(minecraft, bare.south(2), Items.DIAMOND) == 1, "With no tool the diamond ore should give a diamond, got " + contents(minecraft, bare.south(2)));
            int orbs = level.getEntitiesOfClass(ExperienceOrb.class, new AABB(bare.east()).inflate(2)).size();
            expect(orbs > 0, "Breaking the diamond ore should let its experience out");
        });
        reset(server, lent);
    }

    /**
     * A breaker leaves the block that holds water back, so its dig stops short of the water rather than letting it in, and takes the rest.
     */
    private static void fluids(ClientGameTestContext context, TestServerContext server)
    {
        clearArea(server, 290);
        var anchor = new BlockPos(290, G, 0);
        var barrel = new BlockPos(294, G, 3);
        server.runCommand("fill 290 " + Y + " 0 291 " + Y + " 1 stone");
        server.runCommand("fill 292 " + Y + " -1 293 " + (Y + 1) + " 1 glass");
        server.runCommand("setblock 292 " + Y + " 0 water");
        server.runCommand("setblock 294 " + G + " 3 barrel[facing=up]");
        tp(server, 290.5, Y, 7.5);
        var breaker = GearRuneClientTest.rune(SlateSize.GREATER, RuneCarrier.COMPLEX_NODE, Glyph.SUFFERING, Glyph.TOUCH, Glyph.BLOCK, Glyph.SIGNAL);
        var sink = GearRuneClientTest.rune(RuneCarrier.COMPLEX_NODE, Glyph.SUFFERING, Glyph.TOUCH, Glyph.ITEM, Glyph.ANSWER);
        server.runOnServer(minecraft -> laid(minecraft).lay(minecraft.overworld(), id -> new LaidComplex(id, List.of(
                        new LaidComplex.Node(breaker, square(new RuneFace(anchor, Direction.UP), 2)),
                        new LaidComplex.Node(sink, List.of(new RuneFace(barrel, Direction.UP)))),
                List.of(new LaidComplex.Line(0, 1, up(List.of(new BlockPos(291, G, 3), new BlockPos(292, G, 3), new BlockPos(293, G, 3)))))),
                new FacePower(-1, player(minecraft).getUUID(), Map.of(Glyph.SUFFERING, FacePower.capacity(2)))));
        context.waitTicks(10);
        server.runCommand("setblock 289 " + G + " 0 redstone_block");
        waitFor(context, server, 60, "The breaker should take the stone away from the water", minecraft -> held(minecraft, barrel, Items.COBBLESTONE) == 3);
        context.waitTicks(10);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            expect(level.getBlockState(new BlockPos(291, Y, 0)).is(Blocks.STONE), "The stone holding the water back should stay");
            expect(level.getFluidState(new BlockPos(291, Y, 1)).isEmpty() && level.getFluidState(new BlockPos(290, Y, 0)).isEmpty(),
                    "No water should come in where the stone was taken");
        });
        reset(server, anchor);
    }

    /**
     * A crop farm in one row of eight farmland, run by Lesser runes: a Bolt planter keyed to the seed, on the seed barrel at the row's west end, plants the
     * nearest open farmland or grows the nearest crop with the barrel's bone meal; a Bolt harvester keyed to the same seed, on a wall at the east end, breaks
     * the nearest ripe crop along the row and carries its
     * drops back, seeds to the seed barrel first, the rest to a store. Without bone meal the crops never ripen, and the harvester leaves them standing.
     *
     * @param seed    what is planted, also the key of both runes
     * @param produce what the farm is for, counted wherever it ends up
     */
    private static void cropFarm(ClientGameTestContext context, TestServerContext server, int x0, String name, Item seed, Block crop, Item produce)
    {
        clearArea(server, x0 + 4);
        tp(server, x0 + 4.5, Y, 7.5);
        waitFor(context, server, 200, "The farm's chunks should load", minecraft ->
                minecraft.overworld().isLoaded(new BlockPos(x0 - 2, Y, -4)) && minecraft.overworld().isLoaded(new BlockPos(x0 + 12, Y, 4)));
        var input = new BlockPos(x0, Y, 0);
        var wall = new BlockPos(x0 + 9, Y, 0);
        var store = new BlockPos(x0 + 9, Y, 2);
        server.runCommand("fill " + (x0 + 1) + " " + G + " 0 " + (x0 + 8) + " " + G + " 0 farmland[moisture=7]");
        server.runCommand("setblock " + (x0 + 4) + " " + G + " -1 water");
        // The seed barrel set in a short wall: a lone block's faces join no others, so a tablet could lay nothing from it
        server.runCommand("fill " + x0 + " " + Y + " -1 " + x0 + " " + Y + " 2 stone");
        server.runCommand("setblock " + x0 + " " + Y + " 0 barrel[facing=east]");
        server.runCommand("fill " + (x0 + 9) + " " + Y + " 0 " + (x0 + 9) + " " + Y + " 1 stone");
        server.runCommand("setblock " + (x0 + 9) + " " + Y + " 2 barrel[facing=west]");
        context.waitTicks(10);

        // Lesser slates hold a Bolt but not a Beam: each beat the planter plants or grows the nearest crop it can, the harvester takes the nearest ripe one
        var planter = GearRuneClientTest.rune(RuneCarrier.COMPLEX_NODE, Glyph.OFFERING, Glyph.BOLT, Glyph.BLOCK, Glyph.TIDE);
        var harvester = GearRuneClientTest.rune(RuneCarrier.COMPLEX_NODE, Glyph.SUFFERING, Glyph.BOLT, Glyph.BLOCK, Glyph.TIDE);
        var sink = GearRuneClientTest.rune(RuneCarrier.COMPLEX_NODE, Glyph.SUFFERING, Glyph.TOUCH, Glyph.ITEM, Glyph.ANSWER);
        int seeds = 8;
        int id = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            ((Container) level.getBlockEntity(input)).setItem(0, new ItemStack(seed, seeds));
            // Laid as a Graven Tablet lays it, from the planter's face with the harvester and the store pinned
            List<Rune> runes = List.of(planter, harvester, sink);
            var graph = new ComplexGraph(runes.stream().map(Rune::slate).toList(), List.of(new ComplexGraph.Edge(1, 0), new ComplexGraph.Edge(1, 2)));
            var layout = ComplexLayout.solve(graph, ComplexSurfaces.around(level, input, ComplexLayout.Reach.DEFAULT.steps()),
                    new RuneFace(input, Direction.EAST), ComplexLayout.Reach.DEFAULT,
                    Map.of(1, new RuneFace(wall, Direction.WEST), 2, new RuneFace(store, Direction.WEST)));
            expect(layout.complete(), "A tablet should lay the " + name + " farm, refused " + layout.refusal() + " at " + layout.stuck());
            return laid(minecraft).lay(level, laidId ->
                    {
                        var complex = LaidComplex.of(laidId, runes, graph, layout);
                        var nodes = new ArrayList<>(complex.nodes());
                        nodes.set(0, nodes.get(0).keyed(RuneKeys.of(seed)));
                        nodes.set(1, nodes.get(1).keyed(RuneKeys.of(seed)));
                        return new LaidComplex(laidId, List.copyOf(nodes), complex.lines());
                    },
                    new FacePower(-1, player(minecraft).getUUID(), Map.of(Glyph.SUFFERING, FacePower.capacity(2)))).id();
        });
        int[] ids = {id};

        // No bone meal and no random ticks: planted crops never ripen, and the harvester must leave them be
        waitFor(context, server, 800, () -> "The planter should plant the whole row with the barrel's " + name + ", "
                + server.computeOnServer(minecraft -> count(minecraft, crop, x0)) + " planted", minecraft ->
        {
            laid(minecraft).power(ids[0]).set(Glyph.SUFFERING, FacePower.capacity(2));
            return count(minecraft, crop, x0) == seeds;
        });
        context.waitTicks(RuneBalance.TIDE_TICKS * 4);
        server.runOnServer(minecraft ->
        {
            expect(count(minecraft, crop, x0) == seeds, "The harvester should leave the unripe " + name + " standing, " + count(minecraft, crop, x0) + " stand");
            expect(contents(minecraft, store).equals("{}"), "Nothing should be harvested while the " + name + " is unripe, store " + contents(minecraft, store));
            ((Container) minecraft.overworld().getBlockEntity(input)).setItem(1, new ItemStack(Items.BONE_MEAL, 64));
            ((Container) minecraft.overworld().getBlockEntity(input)).setItem(2, new ItemStack(Items.BONE_MEAL, 64));
        });

        int wanted = 12;
        waitFor(context, server, 3200, () -> "The farm should go round, growing, harvesting and replanting, "
                + server.computeOnServer(minecraft -> harvested(minecraft, input, store, crop, x0, seed, produce, seeds)) + " " + name + " harvested", minecraft ->
        {
            laid(minecraft).power(ids[0]).set(Glyph.SUFFERING, FacePower.capacity(2));
            return harvested(minecraft, input, store, crop, x0, seed, produce, seeds) >= wanted;
        });
        server.runOnServer(minecraft ->
        {
            System.out.println("[rune-automation] " + name + " farm: seed barrel " + contents(minecraft, input) + "; store " + contents(minecraft, store)
                               + "; standing " + count(minecraft, crop, x0) + "; harvested " + harvested(minecraft, input, store, crop, x0, seed, produce, seeds));
            expect(held(minecraft, store, seed) == 0 || held(minecraft, input, seed) > 0, "Seeds should go back to the seed barrel before the store");
            expect(held(minecraft, input, Items.BONE_MEAL) < 128, "Growing should spend bone meal");
            expect(lying(minecraft, new AABB(x0 - 2, G, -3, x0 + 12, Y + 4, 4)) == 0, "Every drop should go into a barrel");
            expect(minecraft.overworld().getBlockState(new BlockPos(x0 + 1, G, 0)).is(Blocks.FARMLAND), "The farmland should stay");
        });
        aimFrom(context, server, x0 + 4.5, Y + 2, 6.5, x0 + 4.5, Y, 0.5, 10);
        context.takeScreenshot("rune-automation-" + name + "-farm");
        reset(server, input);
    }

    /**
     * A breaker whose only store is keyed to cobblestone lays a diamond before it, which the store won't take, and keeps breaking rather than stall on the
     * diamond ore.
     */
    private static void keyedStore(ClientGameTestContext context, TestServerContext server)
    {
        clearArea(server, 420);
        tp(server, 424.5, Y, 7.5);
        waitFor(context, server, 200, "The store's chunks should load", minecraft -> minecraft.overworld().isLoaded(new BlockPos(430, Y, 4)));
        var breakerAt = new BlockPos(420, Y, 0);
        var store = new BlockPos(420, Y, 2);
        server.runCommand("fill 420 " + Y + " 0 420 " + Y + " 2 stone");
        server.runCommand("setblock 420 " + Y + " 2 barrel[facing=east]");
        server.runCommand("setblock 421 " + Y + " 0 stone");
        server.runCommand("setblock 422 " + Y + " 0 diamond_ore");
        server.runCommand("setblock 423 " + Y + " 0 stone");
        var breaker = GearRuneClientTest.rune(RuneCarrier.COMPLEX_NODE, Glyph.SUFFERING, Glyph.BOLT, Glyph.BLOCK, Glyph.TIDE);
        var sink = GearRuneClientTest.rune(RuneCarrier.COMPLEX_NODE, Glyph.SUFFERING, Glyph.TOUCH, Glyph.ITEM, Glyph.ANSWER);
        int id = server.computeOnServer(minecraft -> laid(minecraft).lay(minecraft.overworld(), laidId -> new LaidComplex(laidId, List.of(
                        new LaidComplex.Node(breaker, List.of(new RuneFace(breakerAt, Direction.EAST))),
                        new LaidComplex.Node(sink, List.of(new RuneFace(store, Direction.EAST))).keyed(RuneKeys.of(Items.COBBLESTONE))),
                List.of(new LaidComplex.Line(0, 1, List.of(new RuneFace(breakerAt.south(), Direction.EAST))))),
                new FacePower(-1, player(minecraft).getUUID(), Map.of(Glyph.SUFFERING, FacePower.capacity(2)))).id());
        waitFor(context, server, RuneBalance.TIDE_TICKS * 8, "The breaker should break past the diamond ore its store won't take", minecraft ->
        {
            laid(minecraft).power(id).set(Glyph.SUFFERING, FacePower.capacity(2));
            return minecraft.overworld().getBlockState(new BlockPos(423, Y, 0)).isAir();
        });
        context.waitTicks(10);
        server.runOnServer(minecraft ->
        {
            expect(held(minecraft, store, Items.COBBLESTONE) == 2, "Both stones should be stored, store " + contents(minecraft, store));
            expect(held(minecraft, store, Items.DIAMOND) == 0, "The store keyed to cobblestone should take no diamond");
            var diamonds = minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(store).inflate(3), item -> item.getItem().is(Items.DIAMOND));
            expect(diamonds.size() == 1, "The diamond should be laid before the store, " + diamonds.size() + " lie there");
        });
        reset(server, breakerAt);
    }

    /**
     * A planter lays only plain blocks: a shulker box holding things and a bed stay in its barrel, and a plain block put in beside them is planted.
     */
    private static void plainPlanting(ClientGameTestContext context, TestServerContext server)
    {
        clearArea(server, 440);
        tp(server, 444.5, Y, 7.5);
        waitFor(context, server, 200, "The planter's chunks should load", minecraft -> minecraft.overworld().isLoaded(new BlockPos(450, Y, 4)));
        var barrel = new BlockPos(440, Y, 0);
        var front = barrel.east();
        server.runCommand("fill 440 " + Y + " -1 440 " + Y + " 1 stone");
        server.runCommand("setblock 440 " + Y + " 0 barrel[facing=east]");
        var planter = GearRuneClientTest.rune(RuneCarrier.COMPLEX_NODE, Glyph.OFFERING, Glyph.TOUCH, Glyph.BLOCK, Glyph.TIDE);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var shulker = new ItemStack(Items.SHULKER_BOX);
            shulker.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIAMOND, 3))));
            var container = (Container) level.getBlockEntity(barrel);
            container.setItem(0, shulker);
            container.setItem(1, new ItemStack(Items.STRAW_BED));
            laid(minecraft).lay(level, id -> new LaidComplex(id, List.of(new LaidComplex.Node(planter, List.of(new RuneFace(barrel, Direction.EAST)))), List.of()),
                    new FacePower(-1, player(minecraft).getUUID(), Map.of()));
        });
        context.waitTicks(RuneBalance.TIDE_TICKS * 3);
        server.runOnServer(minecraft ->
        {
            expect(minecraft.overworld().getBlockState(front).isAir(), "Neither the filled shulker box nor the bed should be planted, "
                    + minecraft.overworld().getBlockState(front) + " stands");
            expect(held(minecraft, barrel, Items.SHULKER_BOX) == 1 && held(minecraft, barrel, Items.STRAW_BED) == 1, "Both should stay in the barrel");
            ((Container) minecraft.overworld().getBlockEntity(barrel)).setItem(2, new ItemStack(Items.COBBLESTONE, 4));
        });
        waitFor(context, server, RuneBalance.TIDE_TICKS * 3, "A plain block put in should be planted", minecraft ->
                minecraft.overworld().getBlockState(front).is(Blocks.COBBLESTONE));
        reset(server, barrel);
    }

    /**
     * Sneak-using an ender pearl on a rune keys it and throws nothing, the client leaving the use to the server rather than also using the item.
     */
    private static void keyingOnTheClient(ClientGameTestContext context, TestServerContext server)
    {
        clearArea(server, 460);
        tp(server, 460.5, Y, 2.5);
        waitFor(context, server, 200, "The rune's chunks should load", minecraft -> minecraft.overworld().isLoaded(new BlockPos(460, Y, 0)));
        var block = new BlockPos(460, G, 0);
        var face = new RuneFace(block, Direction.UP);
        var rune = GearRuneClientTest.rune(RuneCarrier.COMPLEX_NODE, Glyph.SUFFERING, Glyph.TOUCH, Glyph.BLOCK, Glyph.SIGNAL);
        server.runOnServer(minecraft ->
        {
            laid(minecraft).lay(minecraft.overworld(), id -> new LaidComplex(id, List.of(new LaidComplex.Node(rune, List.of(face))), List.of()),
                    new FacePower(-1, player(minecraft).getUUID(), Map.of()));
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.ENDER_PEARL, 4));
        });
        aimCamera(server, 460.5, Y, 2.5, 460.5, G + 1, 0.5);
        waitForClient(context, 40, "The client should know the rune and hold the pearls", minecraft -> minecraft.player.getMainHandItem().is(Items.ENDER_PEARL)
                && ComplexRender.shown().stream().anyMatch(complex -> complex.nodes().stream().anyMatch(node -> node.faces().contains(face))));
        context.getInput().holdKey(options -> options.keyShift);
        try
        {
            context.waitTicks(3);
            rightClick(context);
        }
        finally
        {
            context.getInput().releaseKey(options -> options.keyShift);
        }
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            expect(RuneKeys.of(Items.ENDER_PEARL).equals(keyOn(minecraft, block)), "The rune should be keyed to the pearl, keyed " + keyOn(minecraft, block));
            var thrown = minecraft.overworld().getEntitiesOfClass(ThrownEnderpearl.class, new AABB(block).inflate(40));
            expect(thrown.isEmpty(), "Keying should throw no pearl, " + thrown.size() + " thrown");
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        });
        reset(server, block);
    }

    /** How much of the produce the farm has made: all of it in both barrels and on the row, less the seeds it started with when the produce is the seed. */
    private static int harvested(MinecraftServer minecraft, BlockPos input, BlockPos store, Block crop, int x0, Item seed, Item produce, int seeds)
    {
        int all = held(minecraft, input, produce) + held(minecraft, store, produce);
        return produce == seed ? all + count(minecraft, crop, x0) - seeds : all;
    }

    private static int count(MinecraftServer minecraft, Block block, int x0)
    {
        int found = 0;
        for (var pos : BlockPos.betweenClosed(x0 + 1, Y, 0, x0 + 8, Y, 0))
            if (minecraft.overworld().getBlockState(pos).is(block))
                found++;
        return found;
    }

    /**
     * Sneak-uses a stack, or an empty hand, on the top of a block, as the player keying the rune there, and checks the use went to keying alone: nothing
     * placed over the block and the stack in hand neither spent nor changed.
     */
    private static void key(TestServerContext server, BlockPos block, ItemStack held)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var level = minecraft.overworld();
            var before = player.getMainHandItem().copy();
            var above = level.getBlockState(block.above());
            player.setItemInHand(InteractionHand.MAIN_HAND, held.copy());
            player.setShiftKeyDown(true);
            var hit = new BlockHitResult(Vec3.atCenterOf(block).add(0, 0.5, 0), Direction.UP, block, false);
            player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
            player.setShiftKeyDown(false);
            expect(ItemStack.matches(player.getMainHandItem(), held), "Keying should leave the stack in hand as it was, holds " + player.getMainHandItem());
            expect(level.getBlockState(block.above()) == above, "Keying should place nothing, " + level.getBlockState(block.above()) + " stands over the rune");
            player.setItemInHand(InteractionHand.MAIN_HAND, before);
        });
    }

    private static @Nullable Identifier keyOn(MinecraftServer minecraft, BlockPos block)
    {
        var graved = laid(minecraft).gravedOn(new RuneFace(block, Direction.UP));
        return graved == null ? null : graved.complex().nodes().get(graved.node()).key();
    }

    /** The square of faces a node of this span takes from its anchor, in rows as a laid complex keeps them. */
    private static List<RuneFace> square(RuneFace anchor, int span)
    {
        var faces = new ArrayList<RuneFace>();
        for (int row = 0; row < span; row++)
            for (int column = 0; column < span; column++)
                faces.add(anchor.shifted(column, row));
        return faces;
    }

    /** The faces along x between two nodes in a row at {@code z}, ending beside the second. */
    private static List<RuneFace> row(int fromX, int toX, int y, int z, Direction facing)
    {
        var faces = new ArrayList<RuneFace>();
        int step = Integer.signum(toX - fromX);
        for (int x = fromX; ; x += step)
        {
            faces.add(new RuneFace(new BlockPos(x, y, z), facing));
            if (x == toX)
                return faces;
        }
    }

    private static List<RuneFace> up(List<BlockPos> blocks)
    {
        return blocks.stream().map(pos -> new RuneFace(pos, Direction.UP)).toList();
    }

    private static int count(MinecraftServer minecraft, Block block)
    {
        int found = 0;
        for (var pos : BlockPos.betweenClosed(234, Y, -6, 246, Y + 14, 6))
            if (minecraft.overworld().getBlockState(pos).is(block))
                found++;
        return found;
    }

    private static int lyingAroundTree(MinecraftServer minecraft)
    {
        return lying(minecraft, new AABB(233, G, -7, 248, Y + 15, 7));
    }

    private static int lying(MinecraftServer minecraft, AABB box)
    {
        return minecraft.overworld().getEntitiesOfClass(ItemEntity.class, box, ItemEntity::isAlive).stream().mapToInt(item -> item.getItem().getCount()).sum();
    }

    private static int held(MinecraftServer minecraft, BlockPos pos, Item item)
    {
        var container = (Container) minecraft.overworld().getBlockEntity(pos);
        int count = 0;
        for (int slot = 0; slot < container.getContainerSize(); slot++)
            if (container.getItem(slot).is(item))
                count += container.getItem(slot).getCount();
        return count;
    }

    private static String contents(MinecraftServer minecraft, BlockPos pos)
    {
        var container = (Container) minecraft.overworld().getBlockEntity(pos);
        var kinds = new LinkedHashMap<String, Integer>();
        for (int slot = 0; slot < container.getContainerSize(); slot++)
        {
            var stack = container.getItem(slot);
            if (!stack.isEmpty())
                kinds.merge(RuneKeys.of(stack.getItem()).getPath(), stack.getCount(), Integer::sum);
        }
        return kinds.toString();
    }

    private static void reset(TestServerContext server, BlockPos around)
    {
        clearScene(server);
        server.runOnServer(minecraft -> laid(minecraft).lift(minecraft.overworld(), around, 32));
    }

    private static LaidComplexes laid(MinecraftServer minecraft)
    {
        return LaidComplexes.get(minecraft.overworld());
    }
}
