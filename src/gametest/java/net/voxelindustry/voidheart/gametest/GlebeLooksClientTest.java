package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.client.scene.ResearchScenes;
import net.voxelindustry.voidheart.client.scene.SceneFrame;
import net.voxelindustry.voidheart.client.screen.ResearchScreen;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCreeperBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeStalkBlock;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Glebe's looks: ripe carpets of every feed and yield side by side, a 10x10 field of one strain to judge its repeats, the other habits ripe, a Spores
 * strain puffing its temper's cloud, Jade on a cell and on the bench, and the four research scenes, each step played through and looked at.
 */
public class GlebeLooksClientTest implements FabricClientGameTest
{
    private static final int GROUND = FLAT_GROUND;
    private static final int CELL   = FLAT_FEET;

    private static final BlockPos GRID   = new BlockPos(-40, CELL, 0);
    private static final BlockPos FIELD  = new BlockPos(-40, CELL, 14);
    private static final BlockPos HABITS = new BlockPos(-20, CELL, 0);
    private static final BlockPos SPORES = new BlockPos(-20, CELL, 14);
    private static final BlockPos BENCH  = new BlockPos(-14, CELL, 14);
    private static final BlockPos LECTERN = new BlockPos(0, CELL, 3);

    private static final List<Identifier> RESEARCHES = List.of(id("first_furrow"), id("grafting"), id("climbing_things"), id("sport"));

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            try
            {
                freezeTime(server, "noon");
                server.runCommand("gamerule random_tick_speed 0");
                server.runCommand("gamemode creative @a");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                cells(context, server);
                undergrowth(context, server);
                spores(context, server);
                jade(context, server);
                scenes(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static BlockState cell(Block block, int stage, Allele feed, Allele yield)
    {
        return block.defaultBlockState().setValue(GlebeCellBlock.STAGE, stage)
                .setValue(GlebeCellBlock.FEED, Allele.of(Locus.FEED).indexOf(feed))
                .setValue(GlebeCellBlock.YIELD, Allele.of(Locus.YIELD).indexOf(yield));
    }

    /** Cell blocks set straight down, no glebe behind them, for their looks alone. */
    private static void cells(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("fill -44 " + GROUND + " -4 -8 " + GROUND + " 28 grass_block");
        server.runCommand("fill -44 " + CELL + " -4 -8 " + (CELL + 8) + " 28 air");
        tp(server, -30, CELL, -6);
        context.waitTicks(10);
        var feeds = Allele.of(Locus.FEED);
        var yields = Allele.of(Locus.YIELD);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            // A row per feed, a column per yield, each ripe
            for (int row = 0; row < feeds.size(); row++)
                for (int column = 0; column < yields.size(); column++)
                    level.setBlock(GRID.offset(column, 0, row), cell(GlebeContent.GLEBE_CARPET, 2, feeds.get(row), yields.get(column)), Block.UPDATE_CLIENTS);
            // One strain over a 10x10 field, ripening outward
            for (int x = 0; x < 10; x++)
                for (int z = 0; z < 10; z++)
                {
                    int distance = Math.abs(x - 4) + Math.abs(z - 4);
                    int stage = distance < 3 ? 2 : distance < 6 ? 1 : 0;
                    level.setBlock(FIELD.offset(x, 0, z), cell(GlebeContent.GLEBE_CARPET, stage, Allele.LEY, Allele.FRUIT), Block.UPDATE_CLIENTS);
                }
            // The other habits ripe: a creeper on a wall, a stalk column with a canopy over it, roots by it
            for (int x = 0; x < 3; x++)
                for (int y = 0; y < 3; y++)
                {
                    level.setBlock(HABITS.offset(x, y, -1), Blocks.COBBLESTONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                    level.setBlock(HABITS.offset(x, y, 0), cell(GlebeContent.GLEBE_CREEPER, 2, Allele.DARK, Allele.SPORES)
                            .setValue(GlebeCreeperBlock.FACES.get(Direction.NORTH), true), Block.UPDATE_CLIENTS);
                }
            for (int y = 0; y < 3; y++)
                level.setBlock(HABITS.offset(5, y, 1), cell(GlebeContent.GLEBE_STALK, y == 2 ? 2 : 1, Allele.WATER, Allele.GLOW)
                        .setValue(GlebeStalkBlock.TOP, y == 2), Block.UPDATE_CLIENTS);
            for (int x = 4; x <= 6; x++)
                for (int z = 0; z <= 2; z++)
                    level.setBlock(HABITS.offset(x, 3, z), cell(GlebeContent.GLEBE_CANOPY, 2, Allele.VOID, Allele.ESSENCE), Block.UPDATE_CLIENTS);
            for (int x = 1; x <= 3; x++)
                for (int z = 2; z <= 3; z++)
                    level.setBlock(HABITS.offset(x, -1, z), cell(GlebeContent.GLEBE_ROOT, x == 2 ? 2 : 1, Allele.SEEP, Allele.SAP), Block.UPDATE_CLIENTS);
        });
        context.waitTicks(20);

        hideGui(context, true);
        aimFrom(context, server, -36.5, CELL + 5, -3.5, -36.5, CELL, 3.5, 10);
        context.takeScreenshot("glebe-looks-grid");
        aimFrom(context, server, -38.5, CELL + 4, 5.5, -38.5, CELL, 2.5, 2);
        context.takeScreenshot("glebe-looks-grid-close");
        aimFrom(context, server, -35, CELL + 9, 12, -35, CELL, 19, 10);
        context.takeScreenshot("glebe-looks-field");
        aimFrom(context, server, -16.5, CELL + 3, 6.5, -17.5, CELL + 1, 0.5, 10);
        context.takeScreenshot("glebe-looks-habits");
        aimFrom(context, server, -15.5, CELL + 1.2, 0.5, -15, CELL + 3.6, 1.5, 2);
        context.takeScreenshot("glebe-looks-canopy-under");
        hideGui(context, false);
    }

    private static final BlockPos BED = new BlockPos(-72, CELL, 0);

    /**
     * Many strains grown together on one bed, as a tended glebe stands once its habits have met: carpets of five strains meeting along ragged edges,
     * roots breaking the soil, clumps of stalks, a creeper over a rock wall and two canopies on their trunks over all of it.
     */
    private static void undergrowth(ClientGameTestContext context, TestServerContext server)
    {
        int x0 = BED.getX(), z0 = BED.getZ();
        server.runCommand("fill " + (x0 - 3) + " " + GROUND + " " + (z0 - 6) + " " + (x0 + 19) + " " + GROUND + " " + (z0 + 19) + " grass_block");
        server.runCommand("fill " + (x0 - 3) + " " + CELL + " " + (z0 - 6) + " " + (x0 + 19) + " " + (CELL + 8) + " " + (z0 + 19) + " air");
        tp(server, x0 + 8, CELL, z0 - 4);
        context.waitTicks(10);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var random = new java.util.Random(7);
            var occupied = new java.util.HashSet<BlockPos>();
            // A rock wall along the back, a creeper of two strains over its face
            for (int x = 0; x < 16; x++)
            {
                int height = 3 + (x * 7 % 5 == 0 ? 1 : 0) + (x % 6 == 2 ? -1 : 0);
                for (int y = 0; y < height; y++)
                {
                    level.setBlock(BED.offset(x, y, 16), (x + y) % 3 == 0 ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : Blocks.STONE.defaultBlockState(),
                            Block.UPDATE_CLIENTS);
                    var feed = x < 8 ? Allele.DARK : Allele.WATER;
                    var yield = x < 8 ? Allele.SPORES : Allele.FRUIT;
                    if (y < height - (x % 4 == 1 ? 1 : 0))
                        level.setBlock(BED.offset(x, y, 15), cell(GlebeContent.GLEBE_CREEPER, y == 0 ? 1 : 2, feed, yield)
                                .setValue(GlebeCreeperBlock.FACES.get(Direction.SOUTH), true), Block.UPDATE_CLIENTS);
                    occupied.add(BED.offset(x, 0, 15));
                }
            }
            // A ledge jutting from the wall, the creeper hung under it
            for (int x = 9; x <= 13; x++)
            {
                for (int z = 14; z <= 15; z++)
                    level.setBlock(BED.offset(x, 3, z), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                level.setBlock(BED.offset(x, 2, 14), cell(GlebeContent.GLEBE_CREEPER, x == 9 ? 1 : 2, Allele.LEY, Allele.GLOW)
                        .setValue(GlebeCreeperBlock.FACES.get(Direction.UP), true), Block.UPDATE_CLIENTS);
                level.setBlock(BED.offset(x, 2, 15), cell(GlebeContent.GLEBE_CREEPER, 2, Allele.WATER, Allele.FRUIT)
                        .setValue(GlebeCreeperBlock.FACES.get(Direction.SOUTH), true).setValue(GlebeCreeperBlock.FACES.get(Direction.UP), true),
                        Block.UPDATE_CLIENTS);
            }
            // Two canopies on their trunks
            canopy(level, occupied, BED.offset(9, 0, 10), 2, Allele.VOID, Allele.ESSENCE);
            canopy(level, occupied, BED.offset(3, 0, 6), 1, Allele.LIGHT, Allele.FRUIT);
            // Clumps of stalks, each column ripe at its top
            int[][] stalks = { { 12, 4, 3 }, { 13, 4, 2 }, { 12, 5, 4 }, { 1, 11, 3 }, { 2, 12, 2 }, { 6, 2, 2 }, { 14, 12, 3 }, { 7, 13, 3 } };
            Allele[][] stalkStrains = { { Allele.WATER, Allele.GLOW }, { Allele.LEY, Allele.SAP }, { Allele.CARRION, Allele.SPORES } };
            for (int i = 0; i < stalks.length; i++)
            {
                var strain = stalkStrains[i % stalkStrains.length];
                for (int y = 0; y < stalks[i][2]; y++)
                    level.setBlock(BED.offset(stalks[i][0], y, stalks[i][1]), cell(GlebeContent.GLEBE_STALK, y == stalks[i][2] - 1 ? 2 : 1, strain[0], strain[1])
                            .setValue(GlebeStalkBlock.TOP, y == stalks[i][2] - 1), Block.UPDATE_CLIENTS);
                occupied.add(BED.offset(stalks[i][0], 0, stalks[i][1]));
            }
            // Patches of roots in the soil, their bulbs breaking it
            int[][] roots = { { 5, 9 }, { 6, 9 }, { 5, 10 }, { 6, 10 }, { 7, 10 }, { 6, 11 }, { 13, 8 }, { 14, 8 }, { 14, 9 }, { 1, 3 }, { 2, 3 } };
            for (var root : roots)
            {
                var at = BED.offset(root[0], 0, root[1]);
                var strain = root[0] > 10 ? Allele.LIGHT : Allele.SEEP;
                level.setBlock(at.below(), cell(GlebeContent.GLEBE_ROOT, (root[0] + root[1]) % 3 == 0 ? 1 : 2, strain, root[0] > 10 ? Allele.FRUIT : Allele.SAP),
                        Block.UPDATE_CLIENTS);
                occupied.add(at);
            }
            // Carpets of five strains over the rest, ripest at each patch's heart, sparse where they meet
            int[][] hearts = { { 3, 2 }, { 11, 2 }, { 2, 13 }, { 9, 9 }, { 14, 13 } };
            Allele[][] carpetStrains = { { Allele.LIGHT, Allele.GLOW }, { Allele.LEY, Allele.NOTHING }, { Allele.DARK, Allele.SHADE },
                    { Allele.WATER, Allele.FRUIT }, { Allele.CARRION, Allele.SPORES } };
            for (int x = 0; x < 16; x++)
                for (int z = 0; z < 15; z++)
                {
                    var at = BED.offset(x, 0, z);
                    if (occupied.contains(at))
                        continue;
                    int nearest = 0;
                    double best = Double.MAX_VALUE;
                    for (int h = 0; h < hearts.length; h++)
                    {
                        double distance = Math.hypot(x - hearts[h][0], z - hearts[h][1]) + random.nextDouble() * 1.5;
                        if (distance < best)
                        {
                            best = distance;
                            nearest = h;
                        }
                    }
                    if (best > 6.5 && random.nextInt(3) == 0)
                        continue;
                    int stage = best < 3 ? 2 : best < 5 ? 1 : 0;
                    level.setBlock(at, cell(GlebeContent.GLEBE_CARPET, stage, carpetStrains[nearest][0], carpetStrains[nearest][1]), Block.UPDATE_CLIENTS);
                }
        });
        context.waitTicks(20);
        // A carpet logs what stands on the ground beside it, as water would, and nothing off the ground
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            java.util.function.Function<BlockPos, Boolean> undergrown = at -> level.getBlockState(at).getValue(GlebeCellBlock.UNDERGROWN);
            expect(undergrown.apply(BED.offset(1, 0, 11)), "a stalk's foot in a carpet isn't undergrown");
            expect(!undergrown.apply(BED.offset(1, 1, 11)), "a stalk's upper segment is undergrown");
            expect(undergrown.apply(BED.offset(9, 0, 10)), "a trunk's foot in a carpet isn't undergrown");
            expect(!undergrown.apply(BED.offset(9, 1, 10)), "a trunk's upper segment is undergrown");
            expect(undergrown.apply(BED.offset(4, 0, 15)), "a creeper on the ground beside a carpet isn't undergrown");
            expect(!undergrown.apply(BED.offset(4, 1, 15)), "a creeper off the ground is undergrown");
        });

        hideGui(context, true);
        double cx = x0 + 8;
        aimFrom(context, server, cx, CELL + 0.3, z0 - 4.5, cx, CELL + 0.8, z0 + 7, 10);
        context.takeScreenshot("glebe-undergrowth-wide");
        aimFrom(context, server, cx - 1, CELL + 5, z0 - 5, cx, CELL, z0 + 7, 5);
        context.takeScreenshot("glebe-undergrowth-high");
        aimFrom(context, server, x0 + 4.5, CELL, z0 + 6.5, x0 + 6, CELL - 0.2, z0 + 10, 5);
        context.takeScreenshot("glebe-undergrowth-roots");
        aimFrom(context, server, x0 + 10.5, CELL, z0 + 1.5, x0 + 12.5, CELL + 1.5, z0 + 4.5, 5);
        context.takeScreenshot("glebe-undergrowth-stalks");
        aimFrom(context, server, x0 + 6.5, CELL, z0 + 7.5, x0 + 9.5, CELL + 2.6, z0 + 11, 5);
        context.takeScreenshot("glebe-undergrowth-under");
        aimFrom(context, server, x0 + 4, CELL, z0 + 11, x0 + 4, CELL + 1.2, z0 + 15, 5);
        context.takeScreenshot("glebe-undergrowth-wall");
        aimFrom(context, server, x0 + 11.5, CELL, z0 + 11, x0 + 11.5, CELL + 2.6, z0 + 14.5, 5);
        context.takeScreenshot("glebe-undergrowth-ceiling");
        // At night, where the Glow strain's lanterns light themselves
        freezeTime(server, "midnight");
        aimFrom(context, server, cx + 3, CELL + 1.5, z0 - 2, cx + 3, CELL, z0 + 5, 10);
        context.takeScreenshot("glebe-undergrowth-night");
        freezeTime(server, "noon");
        hideGui(context, false);
    }

    /** A canopy's trunk standing up from its foot and its roof hung over it, as a strain lays them. */
    private static void canopy(net.minecraft.server.level.ServerLevel level, java.util.Set<BlockPos> occupied, BlockPos foot, int reach, Allele feed, Allele yield)
    {
        for (int y = 0; y < 3; y++)
            level.setBlock(foot.above(y), GlebeContent.GLEBE_TRUNK.defaultBlockState().setValue(GlebeCellBlock.FEED, Allele.of(Locus.FEED).indexOf(feed))
                    .setValue(net.voxelindustry.voidheart.common.content.glebe.GlebeTrunkBlock.TOP, y == 2), Block.UPDATE_CLIENTS);
        occupied.add(foot);
        for (int x = -reach; x <= reach; x++)
            for (int z = -reach; z <= reach; z++)
                if (Math.abs(x) + Math.abs(z) <= reach + 1)
                    level.setBlock(foot.offset(x, 3, z), cell(GlebeContent.GLEBE_CANOPY, Math.abs(x) + Math.abs(z) > reach ? 1 : 2, feed, yield),
                            Block.UPDATE_CLIENTS);
    }

    /** A Spores strain, ripe, puffing its Soporific cloud as it steps. */
    private static void spores(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var knowledge = knowledge(minecraft);
            for (var research : List.of("first_furrow", "lammas", "rogation"))
                knowledge.grant(id(research));
        });
        context.waitTicks(5);
        var genome = Genome.pure(Allele.CARPET, Allele.SESSILE, Allele.LIGHT, Allele.SPORES, Allele.SOPORIFIC, Allele.YIELDS, Allele.FIXED);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            for (int i = 0; i < 6; i++)
            {
                player.setItemInHand(InteractionHand.MAIN_HAND, ScionItem.of(genome));
                useOn(player, SPORES.offset(i % 3 * 2, -1, i / 3 * 2));
            }
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        });
        server.runCommand("voidheart glebe grow 24");
        context.waitTicks(5);
        int ripe = server.computeOnServer(minecraft ->
        {
            int count = 0;
            for (int i = 0; i < 6; i++)
            {
                var state = minecraft.overworld().getBlockState(SPORES.offset(i % 3 * 2, 0, i / 3 * 2));
                if (state.getBlock() instanceof GlebeCellBlock && state.getValue(GlebeCellBlock.STAGE) == 2)
                    count++;
            }
            return count;
        });
        expect(ripe == 6, "only " + ripe + " of six Spores cells ripened");
        hideGui(context, true);
        aimFrom(context, server, -18, CELL + 3, 21, -18, CELL + 0.5, 15, 5);
        server.runCommand("voidheart glebe grow 8");
        context.waitTicks(3);
        context.takeScreenshot("glebe-looks-spores");
        hideGui(context, false);
    }

    /** Jade over a ripe cell and over the bench. */
    private static void jade(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("setblock " + BENCH.getX() + " " + BENCH.getY() + " " + BENCH.getZ() + " voidheart:grafting_bench");
        JadeSeen.shown = null;
        aimFrom(context, server, -38.5, CELL + 2.2, 4.5, -38.5, CELL + 0.05, 2.5, 10);
        waitForJade(context, new BlockPos(-39, CELL, 2));
        context.takeScreenshot("glebe-looks-jade-cell");
        JadeSeen.shown = null;
        aimFrom(context, server, BENCH.getX() + 0.5, CELL + 1.5, BENCH.getZ() + 3.5, BENCH.getX() + 0.5, CELL + 0.6, BENCH.getZ() + 0.5, 10);
        waitForJade(context, BENCH);
        context.takeScreenshot("glebe-looks-jade-bench");
    }

    /** Waits until Jade has drawn the Glebe's line for that block, then a few frames for it to settle on screen. */
    private static void waitForJade(ClientGameTestContext context, BlockPos target)
    {
        context.waitFor(minecraft -> target.equals(JadeSeen.shown), 400);
        context.waitTicks(3);
    }

    /** Every step of the Glebe's scenes has its line and plays through, then each is looked at in the research screen. */
    private static void scenes(ClientGameTestContext context, TestServerContext server)
    {
        var language = net.minecraft.locale.Language.getInstance();
        for (var research : RESEARCHES)
        {
            expect(ResearchScenes.has(research), "no scene for " + research);
            for (var scene : ResearchScenes.all(research))
            {
                expect(language.has(scene.titleKey()), "A scene has no title, " + scene.titleKey());
                for (int step = 0; step < scene.steps().size(); step++)
                    expect(language.has(scene.textKey(step)), "A step has no text, " + scene.textKey(step));
                var timeline = scene.timeline(key -> 0);
                for (int tick = 0; tick <= timeline.total() + 1; tick++)
                    SceneFrame.of(scene, timeline, tick);
            }
        }

        tp(server, 0.5, CELL, 0.5);
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.level().setBlockAndUpdate(LECTERN, Blocks.LECTERN.defaultBlockState());
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.KNOWLEDGE_TABLET));
            useOn(player, LECTERN);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            useOn(player, LECTERN);
            var data = knowledge(minecraft);
            RESEARCHES.forEach(data::grant);
        });
        context.waitFor(client -> client.gui.screen() instanceof ResearchScreen);
        context.waitTicks(30);
        resize(context, 854, 480, 2);
        for (var research : RESEARCHES)
        {
            context.runOnClient(client -> screen(client).showScene(research));
            context.waitTicks(3);
            int steps = context.computeOnClient(client -> screen(client).sceneSteps());
            for (int step = 0; step < steps; step++)
            {
                int held = step;
                context.runOnClient(client -> screen(client).holdScene(held));
                context.waitTicks(2);
                context.takeScreenshot("glebe-scene-" + research.getPath() + "-step" + step);
            }
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(3);
        }
        context.runOnClient(client -> client.player.closeContainer());
        context.waitFor(client -> client.gui.screen() == null);
    }

    private static ResearchScreen screen(Minecraft client)
    {
        return (ResearchScreen) client.gui.screen();
    }
}
