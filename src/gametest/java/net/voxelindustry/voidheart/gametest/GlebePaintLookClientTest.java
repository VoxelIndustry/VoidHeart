package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.Locus;

import java.util.Locale;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * How each feed's plants are painted: a ripe bed of carpet for every feed with grass between them, close by and from afar, by day and at night, and one
 * strain at its three ages.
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
        return GlebeContent.GLEBE_CARPET.defaultBlockState().setValue(GlebeCellBlock.STAGE, stage)
                .setValue(GlebeCellBlock.FEED, Allele.of(Locus.FEED).indexOf(feed))
                .setValue(GlebeCellBlock.YIELD, GlebeCellBlock.yieldValue(Allele.NOTHING));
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
}
