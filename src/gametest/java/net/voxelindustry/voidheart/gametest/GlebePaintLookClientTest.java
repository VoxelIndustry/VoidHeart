package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCreeperBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeStalkBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.GlebeTrunkBlock;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.VoidWeedBlock;

import java.util.Locale;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * How each feed's plants are painted: a ripe bed of carpet for every feed with grass between them, close by and from afar, by day and at night, one
 * strain at its three ages, every other habit of each feed side by side, with a thistle, then every temper's marks and every yield on them all, and
 * the weeds in grass.
 */
public class GlebePaintLookClientTest implements FabricClientGameTest
{
    private static final int GROUND = FLAT_GROUND;
    private static final int CELL   = FLAT_FEET;

    /** How wide a bed is, and the grass kept between two. */
    private static final int BED  = 5;
    private static final int STEP = BED + 2;

    private static final BlockPos BEDS = new BlockPos(-40, CELL, 0);
    private static final BlockPos AGES = new BlockPos(-40, CELL, 20);

    /** Where each feed's other habits stand, and how far apart. */
    private static final BlockPos PLANTS      = new BlockPos(0, CELL, 0);
    private static final int      PLANTS_STEP = 10;
    /** And each temper's and each yield's. */
    private static final BlockPos TEMPERS     = new BlockPos(0, CELL, 24);
    private static final BlockPos YIELDS      = new BlockPos(0, CELL, 48);
    private static final BlockPos WEEDS       = new BlockPos(0, CELL, 72);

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
                hideGui(context, true);
                beds(context, server);
                ages(context, server);
                plants(context, server);
                tempers(context, server);
                yields(context, server);
                weeds(context, server);
            }
            finally
            {
                hideGui(context, false);
                restoreClient(context, server, saved);
            }
        }
    }

    private static BlockState carpet(int stage, Allele feed)
    {
        return cell(GlebeContent.GLEBE_CARPET, stage, feed, Allele.NOTHING);
    }

    private static BlockState cell(Block habit, int stage, Allele feed, Allele yield)
    {
        return habit.defaultBlockState().setValue(GlebeCellBlock.STAGE, stage).setValue(GlebeCellBlock.FEED, Allele.of(Locus.FEED).indexOf(feed))
                .setValue(GlebeCellBlock.YIELD, GlebeCellBlock.yieldValue(yield));
    }

    private static BlockPos bed(int feed)
    {
        return BEDS.offset(feed % 4 * STEP, 0, feed / 4 * STEP);
    }

    private static void beds(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("fill -46 " + GROUND + " -10 -8 " + GROUND + " 32 grass_block");
        server.runCommand("fill -46 " + CELL + " -10 -8 " + (CELL + 6) + " 32 air");
        tp(server, -27, CELL, -6);
        context.waitTicks(10);
        var feeds = Allele.of(Locus.FEED);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (int feed = 0; feed < feeds.size(); feed++)
                for (int x = 0; x < BED; x++)
                    for (int z = 0; z < BED; z++)
                        level.setBlock(bed(feed).offset(x, 0, z), carpet(2, feeds.get(feed)), Block.UPDATE_CLIENTS);
        });
        context.waitTicks(20);
        double middle = BEDS.getX() + 2 * STEP - 1;
        aimFrom(context, server, middle, CELL + 7, -7, middle, CELL, 6, 10);
        context.takeScreenshot("glebe-paint-beds");
        for (int feed = 0; feed < feeds.size(); feed++)
        {
            var bed = bed(feed);
            // From standing height at its edge, the grass before it in sight
            aimFrom(context, server, bed.getX() + 2.5, CELL + 0.4, bed.getZ() - 1.2, bed.getX() + 2.5, CELL, bed.getZ() + 1.6, 3);
            context.takeScreenshot("glebe-paint-" + feeds.get(feed).name().toLowerCase(Locale.ROOT));
        }
        freezeTime(server, "midnight");
        aimFrom(context, server, middle, CELL + 5, -5, middle, CELL, 5, 10);
        context.takeScreenshot("glebe-paint-beds-night");
        freezeTime(server, "noon");
    }

    private static void ages(ClientGameTestContext context, TestServerContext server)
    {
        var shown = new Allele[] { Allele.LIGHT, Allele.WATER, Allele.SEEP, Allele.BLOOD };
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (int strain = 0; strain < shown.length; strain++)
                for (int x = 0; x < 9; x++)
                    for (int z = 0; z < 2; z++)
                        level.setBlock(AGES.offset(x, 0, strain * 2 + z), carpet(x / 3, shown[strain]), Block.UPDATE_CLIENTS);
        });
        context.waitTicks(10);
        aimFrom(context, server, AGES.getX() + 4.5, CELL + 4.5, AGES.getZ() - 2.5, AGES.getX() + 4.5, CELL, AGES.getZ() + 3.5, 10);
        context.takeScreenshot("glebe-paint-ages");
    }

    private static void plants(ClientGameTestContext context, TestServerContext server)
    {
        var feeds = Allele.of(Locus.FEED);
        clear(context, server, PLANTS, feeds.size());
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (int i = 0; i < feeds.size(); i++)
            {
                var at = PLANTS.offset(i * PLANTS_STEP, 0, 0);
                vignette(level, at, feeds.get(i), Allele.NOTHING, Allele.INERT);
                level.setBlock(at, cell(GlebeContent.GLEBE_CARPET, 2, feeds.get(i), Allele.ARMED), Block.UPDATE_CLIENTS);
            }
        });
        context.waitTicks(20);
        for (int i = 0; i < feeds.size(); i++)
            picture(context, server, PLANTS, i, "glebe-paint-plants-" + name(feeds.get(i)));
        aimFrom(context, server, PLANTS.getX() + 7.5, CELL + 6, -2, PLANTS.getX() + 7.5, CELL + 2.5, 3, 4);
        context.takeScreenshot("glebe-paint-canopy-over");
        freezeTime(server, "midnight");
        picture(context, server, PLANTS, feeds.indexOf(Allele.LEY), "glebe-paint-plants-night");
        freezeTime(server, "noon");
    }

    /** Every temper's marks on every habit, each planted as a strain so that its chunk tells them, on a feed they have to stand out from. */
    private static void tempers(ClientGameTestContext context, TestServerContext server)
    {
        var tempers = Allele.of(Locus.TEMPER).stream().filter(temper -> temper != Allele.INERT).toList();
        var feeds = new Allele[] { Allele.WATER, Allele.LIGHT, Allele.DARK, Allele.SEEP, Allele.LIGHT, Allele.WATER };
        clear(context, server, TEMPERS, tempers.size());
        server.runOnServer(minecraft ->
        {
            for (int i = 0; i < tempers.size(); i++)
                vignette(minecraft.overworld(), TEMPERS.offset(i * PLANTS_STEP, 0, 0), feeds[i % feeds.length], Allele.NOTHING, tempers.get(i));
        });
        context.waitTicks(20);
        for (int i = 0; i < tempers.size(); i++)
        {
            var name = name(tempers.get(i));
            picture(context, server, TEMPERS, i, "glebe-paint-temper-" + name);
            double x = TEMPERS.getX() + i * PLANTS_STEP + 1.3, z = TEMPERS.getZ();
            aimFrom(context, server, x, CELL + 0.2, z - 1.6, x, CELL + 0.3, z + 2, 4);
            context.takeScreenshot("glebe-paint-temper-" + name + "-close");
        }
        freezeTime(server, "midnight");
        for (int i = 0; i < tempers.size(); i++)
            picture(context, server, TEMPERS, i, "glebe-paint-temper-" + name(tempers.get(i)) + "-night");
        freezeTime(server, "noon");
    }

    /** What every yield looks like on every habit. */
    private static void yields(ClientGameTestContext context, TestServerContext server)
    {
        var yields = Allele.of(Locus.YIELD).stream().filter(yield -> yield != Allele.NOTHING && yield != Allele.ARMED).toList();
        clear(context, server, YIELDS, yields.size());
        server.runOnServer(minecraft ->
        {
            for (int i = 0; i < yields.size(); i++)
                vignette(minecraft.overworld(), YIELDS.offset(i * PLANTS_STEP, 0, 0), i % 2 == 0 ? Allele.WATER : Allele.LIGHT, yields.get(i), Allele.INERT);
        });
        context.waitTicks(20);
        for (int i = 0; i < yields.size(); i++)
            picture(context, server, YIELDS, i, "glebe-paint-yield-" + name(yields.get(i)));
    }

    /** The wild weed and its charged kind among short grass, which they have to be found in. */
    private static void weeds(ClientGameTestContext context, TestServerContext server)
    {
        clear(context, server, WEEDS, 1);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (int x = 0; x < 9; x++)
                for (int z = 0; z < 5; z++)
                {
                    int spot = (x * 5 + z * 3) % 7;
                    var weed = GlebeContent.VOID_WEED.defaultBlockState().setValue(VoidWeedBlock.CHARGED, x > 4);
                    if (spot < 4)
                        level.setBlock(WEEDS.offset(x, 0, z), spot == 0 ? weed : Blocks.SHORT_GRASS.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
        });
        context.waitTicks(10);
        picture(context, server, WEEDS, 0, "glebe-paint-weeds");
    }

    private static String name(Allele gene)
    {
        return gene.name().toLowerCase(Locale.ROOT).replaceAll("[^a-z_]", "_");
    }

    private static void clear(ClientGameTestContext context, TestServerContext server, BlockPos row, int count)
    {
        int end = row.getX() + PLANTS_STEP * count, z = row.getZ();
        tp(server, end / 2.0, CELL, z - 6);
        context.waitTicks(10);
        server.runCommand("fill -2 " + GROUND + " " + (z - 8) + " " + end + " " + GROUND + " " + (z + 8) + " grass_block");
        server.runCommand("fill -2 " + CELL + " " + (z - 8) + " " + end + " " + (CELL + 7) + " " + (z + 8) + " air");
    }

    /** From standing height, the whole of one strain's plants in sight. */
    private static void picture(ClientGameTestContext context, TestServerContext server, BlockPos row, int place, String name)
    {
        double x = row.getX() + place * PLANTS_STEP + 4.2;
        aimFrom(context, server, x, CELL + 0.6, row.getZ() - 3.6, x, CELL + 1.5, row.getZ() + 3, 4);
        context.takeScreenshot(name);
    }

    /** One strain in every habit, side by side: a bed, two roots, stalks, a creeper on a wall and a canopy on its trunk, some only grown. */
    private static void vignette(ServerLevel level, BlockPos at, Allele feed, Allele yield, Allele temper)
    {
        for (int x = 0; x < 3; x++)
            for (int z = 0; z < 2; z++)
                stand(level, at.offset(x, 0, z), cell(GlebeContent.GLEBE_CARPET, x == 2 ? 1 : 2, feed, yield), Allele.CARPET, temper);
        for (int x = 4; x < 6; x++)
            stand(level, at.offset(x, -1, 0), cell(GlebeContent.GLEBE_ROOT, 6 - x, feed, yield), Allele.ROOT, temper);
        int[] heights = { 3, 2, 1 };
        for (int x = 0; x < heights.length; x++)
            for (int y = 0; y < heights[x]; y++)
                stand(level, at.offset(x, y, 2 + x % 2), cell(GlebeContent.GLEBE_STALK, x == 2 ? 1 : 2, feed, yield)
                        .setValue(GlebeStalkBlock.TOP, y == heights[x] - 1), Allele.STALK, temper);
        for (int x = 3; x < 6; x++)
            for (int y = 0; y < 3; y++)
            {
                level.setBlock(at.offset(x, y, 5), Blocks.STONE_BRICKS.defaultBlockState(), Block.UPDATE_CLIENTS);
                stand(level, at.offset(x, y, 4), cell(GlebeContent.GLEBE_CREEPER, y == 2 && x == 5 ? 1 : 2, feed, yield)
                        .setValue(GlebeCreeperBlock.FACES.get(Direction.SOUTH), true), Allele.CREEPER, temper);
            }
        for (int x = 6; x < 9; x++)
            for (int z = 1; z < 4; z++)
                stand(level, at.offset(x, 3, z), cell(GlebeContent.GLEBE_CANOPY, 2, feed, yield), Allele.CANOPY, temper);
        // A canopy planted stands a trunk of its own under every cell
        for (int x = 6; x < 9; x++)
            for (int y = 0; y < 3; y++)
                for (int z = 1; z < 4; z++)
                    level.setBlock(at.offset(x, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        for (int y = 0; y < 3; y++)
            level.setBlock(at.offset(7, y, 2), GlebeContent.GLEBE_TRUNK.defaultBlockState().setValue(GlebeCellBlock.FEED, Allele.of(Locus.FEED).indexOf(feed))
                    .setValue(GlebeTrunkBlock.TOP, y == 2), Block.UPDATE_CLIENTS);
    }

    /** Stands a cell, planted first when its strain has a temper to show, though its glebe then takes it for a sprout. */
    private static void stand(ServerLevel level, BlockPos pos, BlockState cell, Allele habit, Allele temper)
    {
        if (temper != Allele.INERT)
        {
            var feed = Allele.of(Locus.FEED).get(cell.getValue(GlebeCellBlock.FEED));
            GlebeState.get(level).plant(level, Genome.pure(habit, Allele.SESSILE, feed, Allele.NOTHING, temper, Allele.YIELDS, Allele.FIXED), pos, null);
        }
        level.setBlock(pos, cell, Block.UPDATE_CLIENTS);
    }
}
