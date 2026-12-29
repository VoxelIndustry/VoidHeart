package net.voxelindustry.voidheart.gametest;

import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Bower;
import net.voxelindustry.voidheart.common.content.glebe.BowerGarden;
import net.voxelindustry.voidheart.common.content.glebe.CellTempers;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCreeperBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeStalkBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.GlebeTrunkBlock;
import net.voxelindustry.voidheart.common.content.glebe.Leaning;
import net.voxelindustry.voidheart.common.content.glebe.LeaningPatches;
import net.voxelindustry.voidheart.common.content.glebe.Lids;
import net.voxelindustry.voidheart.common.content.glebe.Locus;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * What a large ripe glebe of every habit costs to draw: a 48 by 48 field of carpets, roots, stalk columns, canopies on their trunks and a creeper wall,
 * every yield among them, set straight down with no glebe behind it. The chunks round it are rebuilt and frames drawn over it, then the same over the
 * bare ground, and both written to the log, so a change to the cells' models can be weighed. Beside it four unsteady strains grow on ground that shapes
 * their sports, and what their steps cost the server once settled is written too, as are those of a garden whose strains lend each other their feeds, and
 * what a server tick costs over nine gardens each standing as a bower and over the same nine once their Trellises are gone.
 */
public class GlebePerformanceClientTest implements FabricClientGameTest
{
    private static final int SIZE   = 48;
    private static final int FRAMES = 200;
    private static final int X0     = 200;
    private static final int Z0     = -SIZE / 2;

    private static final int LAYERED       = 34;
    private static final int LAYERED_STEPS = 6000;

    private static final int STOREYED_STEPS = 6000;

    private static final int BOWERS_ACROSS  = 3;
    private static final int BOWERS_SPACING = 20;
    /** Ten whole steps of every planting and Trellis. */
    private static final int BOWER_TICKS    = 1600;

    private static final List<Long> TICKS = Collections.synchronizedList(new ArrayList<>());
    private static volatile boolean timing;
    private static          long    tickStarted;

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
                bow(server);
                context.waitTicks(20);
                var bowed = measure(context, world);
                context.takeScreenshot("glebe-performance-bowed");
                log(context, "ripe glebe bowing to its middle: " + bowed);
                layered(context, server);
                storeyed(context, server);
                bowers(context, server);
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

    /** Lays the field: mostly ripe carpet, with root patches, stalk columns, canopies and a creeper wall along its far side, its strains of every temper. */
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
            mark(level);
        });
    }

    /** Has the whole field bow as far as a garden does, which every chunk of it is drawn anew for. */
    private static void bow(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var patch = new LeaningPatches.Patch(Leaning.STEPS, BlockPos.asLong(X0 + SIZE / 2, FLAT_FEET, Z0 + SIZE / 2));
            for (int x = X0 >> 4; x <= X0 + SIZE >> 4; x++)
                for (int z = Z0 >> 4; z <= Z0 + SIZE >> 4; z++)
                    minecraft.overworld().getChunk(x, z).setAttached(LeaningPatches.Attached.SHOWN, new LeaningPatches(List.of(patch, patch, patch, patch)));
        });
    }

    /** Tells the clients a temper for every cell laid, in patches, since no planting stands behind these to tell theirs. */
    private static void mark(ServerLevel level)
    {
        var tempers = Allele.of(Locus.TEMPER);
        var shown = new HashMap<ChunkPos, Int2IntOpenHashMap>();
        for (var at : BlockPos.betweenClosed(X0, FLAT_GROUND, Z0, X0 + SIZE + 1, FLAT_FEET + 5, Z0 + SIZE))
        {
            var temper = tempers.get(((at.getX() - X0) / 5 + (at.getZ() - Z0) / 5) % tempers.size());
            if (level.getBlockState(at).hasProperty(GlebeCellBlock.FEED) && temper != Allele.INERT)
                shown.computeIfAbsent(ChunkPos.containing(at), _ -> new Int2IntOpenHashMap())
                        .put(CellTempers.key(at.getX(), at.getY(), at.getZ()), CellTempers.pack(temper, Lids.NONE));
        }
        shown.forEach((chunk, cells) -> level.getChunk(chunk.x(), chunk.z()).setAttached(CellTempers.Attached.SHOWN, new CellTempers(cells)));
    }

    /**
     * Grows four unsteady strains side by side on ground that shapes them, crossed by channels and low walls, until they have long settled into layers, and
     * times what their steps still cost the server: a sport springing wakes its kin, which must come to rest again.
     */
    private static void layered(ClientGameTestContext context, TestServerContext server)
    {
        int x0 = X0 + 80;
        tp(server, x0 + LAYERED / 2.0, FLAT_FEET + 14, Z0 - 6);
        context.waitTicks(20);
        server.runCommand("execute as @a run voidheart research grant voidheart:climbing_things");
        server.runCommand("execute as @a run voidheart research grant voidheart:sport");
        var alone = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (int x = 0; x < LAYERED; x++)
                for (int z = 0; z < LAYERED; z++)
                {
                    var at = new BlockPos(x0 + x, FLAT_GROUND, Z0 + z);
                    if (x % 11 == 5)
                        level.setBlock(at, Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
                    else if (z % 11 == 5 && x % 11 < 4)
                        level.setBlock(at.above(), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            var glebe = GlebeState.get(level);
            for (int corner = 0; corner < 4; corner++)
                glebe.plant(level, Genome.pure(Allele.HOLDS, Allele.WILD),
                        new BlockPos(x0 + LAYERED / 4 + corner % 2 * LAYERED / 2, FLAT_FEET, Z0 + LAYERED / 4 + corner / 2 * LAYERED / 2),
                        player(minecraft).getUUID());
            return steps(glebe, level);
        });
        log(context, "a young glebe: " + alone);
        var settled = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var glebe = GlebeState.get(level);
            glebe.grow(level, LAYERED_STEPS);
            return steps(glebe, level);
        });
        log(context, "a glebe settled into layers: " + settled);
        context.waitTicks(40);
        aimCamera(server, x0 + LAYERED / 2.0, FLAT_FEET + 12, Z0 - 8, x0 + LAYERED / 2.0, FLAT_FEET, Z0 + LAYERED / 2.0);
        context.waitTicks(10);
        context.takeScreenshot("glebe-performance-layered");
    }

    /**
     * Grows a garden in storeys: water roots running out from channels under water carpets and canopies, stalks and creepers over them, whose steps ask what
     * carries a feed for every cell the place doesn't feed, and times it young and settled.
     */
    private static void storeyed(ClientGameTestContext context, TestServerContext server)
    {
        int x0 = X0 + 160;
        tp(server, x0 + LAYERED / 2.0, FLAT_FEET + 14, Z0 - 6);
        context.waitTicks(20);
        var young = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var glebe = GlebeState.get(level);
            // Only the garden's own steps are weighed
            for (var planting : List.copyOf(glebe.glebe().plantings()))
                for (long cell : planting.cells())
                    level.setBlock(BlockPos.of(cell), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            for (int x = 0; x < LAYERED; x += LAYERED - 1)
                for (int z = 0; z < LAYERED; z++)
                    level.setBlock(new BlockPos(x0 + x, FLAT_GROUND, Z0 + z), Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
            var owner = player(minecraft).getUUID();
            for (int side = 0; side < 2; side++)
                for (int row = 0; row < 2; row++)
                {
                    int x = x0 + (side == 0 ? 3 : LAYERED - 4);
                    int z = Z0 + LAYERED / 4 + row * LAYERED / 2;
                    glebe.plant(level, storey(Allele.ROOT, Allele.WATER), new BlockPos(x, FLAT_GROUND, z), owner);
                    glebe.plant(level, storey(Allele.CARPET, Allele.WATER), new BlockPos(x, FLAT_FEET, z), owner);
                    glebe.plant(level, storey(Allele.CANOPY, Allele.WATER), new BlockPos(x, FLAT_FEET + 2, z + 1), owner);
                    glebe.plant(level, storey(Allele.CARPET, Allele.DARK), new BlockPos(x, FLAT_FEET, z + 2), owner);
                    glebe.plant(level, storey(Allele.STALK, Allele.LIGHT), new BlockPos(x, FLAT_FEET, z - 3), owner);
                }
            return steps(glebe, level);
        });
        log(context, "a young garden in storeys: " + young);
        var settled = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var glebe = GlebeState.get(level);
            glebe.grow(level, STOREYED_STEPS);
            return steps(glebe, level);
        });
        log(context, "a garden settled in storeys: " + settled);
        context.waitTicks(40);
        aimCamera(server, x0 + LAYERED / 2.0, FLAT_FEET + 12, Z0 - 8, x0 + LAYERED / 2.0, FLAT_FEET, Z0 + LAYERED / 2.0);
        context.waitTicks(10);
        context.takeScreenshot("glebe-performance-storeyed");
    }

    /** Raises nine bowers side by side and times the server's ticks over them, awake and gathering dew, then with their Trellises broken. */
    private static void bowers(ClientGameTestContext context, TestServerContext server)
    {
        int x0 = X0 + 240;
        int across = BOWERS_ACROSS * BOWERS_SPACING;
        ServerTickEvents.START_SERVER_TICK.register(_ -> tickStarted = System.nanoTime());
        ServerTickEvents.END_SERVER_TICK.register(_ ->
        {
            if (timing)
                TICKS.add(System.nanoTime() - tickStarted);
        });
        tp(server, x0 + across / 2.0, FLAT_FEET + 20, Z0 + across / 2.0);
        context.waitTicks(20);
        server.runCommand("execute as @a run voidheart research grant voidheart:the_bower");
        int stood = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var glebe = GlebeState.get(level);
            // Only the bowers' gardens are weighed
            for (var planting : List.copyOf(glebe.glebe().plantings()))
                for (long cell : planting.cells())
                    level.setBlock(BlockPos.of(cell), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            int raised = 0;
            for (var trellis : trellises(x0))
                if (BowerGarden.raise(level, player(minecraft).getUUID(), trellis, Bower.LONG_STEEPING, Bower.SHARP_STEEPING, Allele.DARK))
                    raised++;
            return raised;
        });
        expect(stood == BOWERS_ACROSS * BOWERS_ACROSS, "only " + stood + " bowers stand of " + BOWERS_ACROSS * BOWERS_ACROSS);
        context.waitTicks(200);
        var idle = server.computeOnServer(minecraft ->
        {
            var bowers = GlebeState.get(minecraft.overworld()).bowers();
            return trellises(x0).stream().filter(trellis -> bowers.told(trellis).does().isEmpty() || !bowers.told(trellis).awake()).toList();
        });
        expect(idle.isEmpty(), "no bower stands awake at " + idle);
        aimCamera(server, x0 + across / 2.0, FLAT_FEET + 22, Z0 - 14, x0 + across / 2.0, FLAT_FEET, Z0 + across / 2.0);
        context.waitTicks(10);
        context.takeScreenshot("glebe-performance-bowers");
        log(context, "over them: " + ticks(context, server));
        server.runOnServer(minecraft ->
        {
            for (var trellis : trellises(x0))
                minecraft.overworld().setBlock(trellis, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        });
        context.waitTicks(200);
        log(context, "over the same gardens with no Trellis: " + ticks(context, server));
    }

    private static List<BlockPos> trellises(int x0)
    {
        var trellises = new ArrayList<BlockPos>();
        for (int i = 0; i < BOWERS_ACROSS * BOWERS_ACROSS; i++)
            trellises.add(new BlockPos(x0 + BOWERS_SPACING / 2 + i % BOWERS_ACROSS * BOWERS_SPACING, FLAT_FEET, Z0 + BOWERS_SPACING / 2 + i / BOWERS_ACROSS * BOWERS_SPACING));
        return trellises;
    }

    /** What the server's next ticks cost in real time, which its own count of them isn't on the tests' clock: at their middle, their mean and their slowest in a hundred. */
    private static String ticks(ClientGameTestContext context, TestServerContext server)
    {
        TICKS.clear();
        timing = true;
        context.waitTicks(BOWER_TICKS);
        timing = false;
        var taken = server.computeOnServer(minecraft -> TICKS.stream().sorted().toList());
        return String.format(java.util.Locale.ROOT, "%.3f ms a tick at the middle, %.3f on average, %.3f for one in a hundred, over %d", taken.get(taken.size() / 2) / 1e6,
                taken.stream().mapToLong(Long::longValue).average().orElse(0) / 1e6, taken.get(taken.size() * 99 / 100) / 1e6, taken.size());
    }

    private static Genome storey(Allele habit, Allele feed)
    {
        return Genome.pure(habit, Allele.RUNNER, feed, Allele.NOTHING, Allele.INERT, Allele.YIELDS, Allele.FIXED);
    }

    /** What a hundred steps cost, and how much of the glebe still asks for one. */
    private static String steps(GlebeState glebe, ServerLevel level)
    {
        long start = System.nanoTime();
        glebe.grow(level, 100);
        double each = (System.nanoTime() - start) / 1e6 / 100;
        var plantings = glebe.glebe().plantings();
        return String.format(java.util.Locale.ROOT, "%.2f ms a step, %d cells in %d strains, %d of them awake", each,
                plantings.stream().mapToInt(planting -> planting.size()).sum(), plantings.size(), plantings.stream().mapToInt(planting -> planting.cost()).sum());
    }

    private static void log(ClientGameTestContext context, String line)
    {
        context.runOnClient(minecraft -> System.out.println("[Glebe performance] " + line));
    }
}
