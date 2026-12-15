package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCreeperBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeStalkBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeTrunkBlock;
import net.voxelindustry.voidheart.common.content.glebe.Locus;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * What a large ripe glebe of every habit costs to draw: a 48 by 48 field of carpets, roots, stalk columns, canopies on their trunks and a creeper wall,
 * every yield among them, set straight down with no glebe behind it. The chunks round it are rebuilt and frames drawn over it, then the same over the
 * bare ground, and both written to the log, so a change to the cells' models can be weighed.
 */
public class GlebePerformanceClientTest implements FabricClientGameTest
{
    private static final int SIZE   = 48;
    private static final int FRAMES = 200;
    private static final int X0     = 200;
    private static final int Z0     = -SIZE / 2;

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
                server.runCommand("gamemode spectator @a");
                hideGui(context, true);
                tp(server, X0 + SIZE / 2.0, FLAT_FEET + 20, Z0 - 8);
                context.waitTicks(20);
                world.getConnection().waitForChunksRender();
                aimCamera(server, X0 + SIZE / 2.0, FLAT_FEET + 14, Z0 - 10, X0 + SIZE / 2.0, FLAT_FEET, Z0 + SIZE / 2.0);
                context.waitTicks(10);

                var bare = measure(context, world);
                context.takeScreenshot("glebe-performance-bare");
                plant(server);
                context.waitTicks(20);
                var grown = measure(context, world);
                context.takeScreenshot("glebe-performance-grown");
                log(context, "bare ground: " + bare);
                log(context, "ripe glebe: " + grown);
            }
            finally
            {
                hideGui(context, false);
                restoreClient(context, server, saved);
            }
        }
    }

    private record Cost(double rebuildMs, double frameMs)
    {
        @Override
        public String toString()
        {
            return String.format(java.util.Locale.ROOT, "chunks rebuilt in %.0f ms, %.2f ms a frame over %d frames", rebuildMs, frameMs, FRAMES);
        }
    }

    /** Rebuilds every chunk in sight and times it, then times a run of frames once they are built, in real time, since it is their cost it weighs. */
    private static Cost measure(ClientGameTestContext context, TestSingleplayerContext world)
    {
        long start = System.nanoTime();
        context.runOnClient(minecraft -> minecraft.levelExtractor.allChanged());
        // The rebuild is only queued until the next frames look for what to compile
        context.waitTicks(2);
        world.getConnection().waitForChunksRender();
        double rebuild = (System.nanoTime() - start) / 1e6;
        context.waitTicks(20);
        start = System.nanoTime();
        context.waitTicks(FRAMES);
        double frame = (System.nanoTime() - start) / 1e6 / FRAMES;
        return new Cost(rebuild, frame);
    }

    private static BlockState cell(Block block, int stage, Allele feed, Allele yield)
    {
        return block.defaultBlockState().setValue(GlebeCellBlock.STAGE, stage)
                .setValue(GlebeCellBlock.FEED, Allele.of(Locus.FEED).indexOf(feed))
                .setValue(GlebeCellBlock.YIELD, Allele.of(Locus.YIELD).indexOf(yield));
    }

    /** Lays the field: mostly ripe carpet, with root patches, stalk columns, canopies and a creeper wall along its far side. */
    private static void plant(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var feeds = Allele.of(Locus.FEED);
            var yields = Allele.of(Locus.YIELD);
            var random = new java.util.Random(11);
            for (int x = 0; x < SIZE; x++)
                for (int z = 0; z < SIZE; z++)
                {
                    var at = new BlockPos(X0 + x, FLAT_FEET, Z0 + z);
                    var feed = feeds.get((x / 8 + z / 8) % feeds.size());
                    var yield = yields.get((x / 6 * 3 + z / 6) % yields.size());
                    if (z == SIZE - 1)
                    {
                        // The wall, the creeper over its face
                        for (int y = 0; y < 3; y++)
                        {
                            level.setBlock(at.above(y).south(), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                            level.setBlock(at.above(y), cell(GlebeContent.GLEBE_CREEPER, 2, feed, yield)
                                    .setValue(GlebeCreeperBlock.FACES.get(Direction.SOUTH), true), Block.UPDATE_CLIENTS);
                        }
                    }
                    else if (x % 12 < 3 && z % 12 < 2)
                        level.setBlock(at.below(), cell(GlebeContent.GLEBE_ROOT, 2, feed, yield), Block.UPDATE_CLIENTS);
                    else if (x % 7 == 3 && z % 7 == 3)
                    {
                        int height = 2 + random.nextInt(3);
                        for (int y = 0; y < height; y++)
                            level.setBlock(at.above(y), cell(GlebeContent.GLEBE_STALK, 2, feed, yield).setValue(GlebeStalkBlock.TOP, y == height - 1),
                                    Block.UPDATE_CLIENTS);
                    }
                    else if (x % 16 == 8 && z % 16 == 8)
                    {
                        for (int y = 0; y < 3; y++)
                            level.setBlock(at.above(y), GlebeContent.GLEBE_TRUNK.defaultBlockState().setValue(GlebeCellBlock.FEED, feeds.indexOf(feed))
                                    .setValue(GlebeTrunkBlock.TOP, y == 2), Block.UPDATE_CLIENTS);
                        for (int dx = -2; dx <= 2; dx++)
                            for (int dz = -2; dz <= 2; dz++)
                                level.setBlock(at.offset(dx, 3, dz), cell(GlebeContent.GLEBE_CANOPY, 2, feed, yield), Block.UPDATE_CLIENTS);
                    }
                    else
                        level.setBlock(at, cell(GlebeContent.GLEBE_CARPET, 2, feed, yield), Block.UPDATE_CLIENTS);
                }
        });
    }

    private static void log(ClientGameTestContext context, String line)
    {
        context.runOnClient(minecraft -> System.out.println("[Glebe performance] " + line));
    }
}
