package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.glebe.Glebe;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;
import net.voxelindustry.voidheart.common.content.glebe.WildStock;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A scion planted on grass founds a glebe that spreads over the land's own ground, stops at salt and at planks, takes the planks once its planter sets a
 * Trellis by them, ripens on the server's own clock, forgets a cell whose ground is broken, and gives scions to the sickle from its cells and from weeds.
 */
public class GlebeClientTest implements FabricClientGameTest
{
    private static final int GROUND = FLAT_GROUND;
    private static final int CELL   = FLAT_FEET;
    private static final int SALT_X = 8;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("gamemode creative @a");
                server.runCommand("fill -24 " + GROUND + " -24 24 " + GROUND + " 24 grass_block");
                server.runCommand("fill -24 " + CELL + " -24 24 " + (CELL + 8) + " 24 air");
                // A salt line east of the planting, and a plank floor west of it
                server.runCommand("fill " + SALT_X + " " + CELL + " -24 " + SALT_X + " " + CELL + " 24 voidheart:salt_ward");
                server.runCommand("fill -12 " + GROUND + " -4 -8 " + GROUND + " 4 oak_planks");
                tpFlying(server, 0.5, CELL + 20, -14.5);
                context.waitTicks(10);

                var seed = new BlockPos(0, GROUND, 0);
                server.runOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    player.setItemInHand(InteractionHand.MAIN_HAND, ScionItem.of(WildStock.PLAIN));
                    useOn(player, seed);
                });
                context.waitTicks(2);
                expect(server.computeOnServer(minecraft -> GlebeContent.isCell(minecraft.overworld().getBlockState(seed.above()))), "the scion planted no cell");
                expect(server.computeOnServer(minecraft -> GlebeState.get(minecraft.overworld()).glebe().plantings().size()) == 1, "the scion founded no planting");

                server.runCommand("voidheart glebe grow 600");
                context.waitTicks(5);
                int grown = cells(server);
                expect(grown > 60, "the glebe grew only " + grown + " cells in 600 steps");
                expect(server.computeOnServer(minecraft -> scan(minecraft, (pos, isCell) -> isCell && pos.getX() >= SALT_X)) == 0, "the glebe crossed the salt line");
                expect(server.computeOnServer(GlebeClientTest::onPlanks) == 0, "the glebe grew over planks with no Trellis");
                expect(server.computeOnServer(minecraft -> scan(minecraft, (pos, isCell) -> isCell
                        && !GlebeContent.isCell(minecraft.overworld().getBlockState(pos)))) == 0, "a cell's block and the glebe disagree");

                hideGui(context, true);
                aimFrom(context, server, 0.5, CELL + 22, -16.5, 0.5, CELL, 2.5);
                context.takeScreenshot("glebe-grown");

                // A Trellis lets its setter's glebe onto planks: the first glebe is full by now, so a second is planted beside another floor
                server.runCommand("fill -22 " + GROUND + " -22 -18 " + GROUND + " -16 oak_planks");
                var trellisGround = new BlockPos(-20, GROUND, -16);
                var beside = new BlockPos(-17, GROUND, -19);
                server.runOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(GlebeContent.TRELLIS));
                    useOn(player, trellisGround);
                    player.setItemInHand(InteractionHand.MAIN_HAND, ScionItem.of(WildStock.PLAIN));
                    useOn(player, beside);
                });
                context.waitTicks(2);
                expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(trellisGround.above()).is(GlebeContent.TRELLIS)), "no Trellis was set");
                expect(server.computeOnServer(minecraft -> GlebeState.get(minecraft.overworld()).glebe().plantings().size()) == 2, "the second scion founded no planting");
                server.runCommand("voidheart glebe grow 450");
                context.waitTicks(5);
                int onPlanks = server.computeOnServer(GlebeClientTest::onPlanks);
                expect(onPlanks > 0, "the glebe never took the planks by its planter's Trellis");
                aimFrom(context, server, -14.5, CELL + 10, -11.5, -20.5, CELL, -19.5);
                context.takeScreenshot("glebe-trellis");

                // Broken ground takes its cell, and the glebe forgets it
                var cell = server.computeOnServer(GlebeClientTest::anyCell);
                server.runCommand("setblock " + cell.getX() + " " + GROUND + " " + cell.getZ() + " air");
                context.waitTicks(2);
                expect(server.computeOnServer(minecraft -> GlebeState.get(minecraft.overworld()).glebe().cell(cell.asLong()) == null
                        && !GlebeContent.isCell(minecraft.overworld().getBlockState(cell))), "a cell outlived its ground");

                // The sickle leaves a sprout be
                var sprout = new BlockPos(20, CELL, -16);
                server.runCommand("setblock 20 " + GROUND + " -16 grass_block");
                server.runOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    player.setItemInHand(InteractionHand.MAIN_HAND, ScionItem.of(WildStock.PLAIN));
                    useOn(player, sprout.below());
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(GlebeContent.SICKLE));
                    useOn(player, sprout);
                });
                context.waitTicks(2);
                expect(server.computeOnServer(minecraft -> GlebeState.get(minecraft.overworld()).glebe().cell(sprout.asLong()) != null), "the sickle took a sprout");
                expect(server.computeOnServer(minecraft -> scions(minecraft, sprout)) == 0, "the sickle gave a scion from a sprout");
                server.runCommand("setblock 20 " + GROUND + " -16 air");

                // It cuts a scion from a ripe cell and from a weed
                var cut = server.computeOnServer(GlebeClientTest::anyCell);
                var weed = new BlockPos(4, CELL, -12);
                server.runCommand("setblock " + weed.getX() + " " + weed.getY() + " " + weed.getZ() + " voidheart:void_weed");
                server.runOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(GlebeContent.SICKLE));
                    useOn(player, cut);
                    useOn(player, weed);
                });
                context.waitTicks(2);
                expect(server.computeOnServer(minecraft -> GlebeState.get(minecraft.overworld()).glebe().cell(cut.asLong()) == null), "the sickle left its cell");
                expect(server.computeOnServer(minecraft -> scions(minecraft, cut)) == 1, "the sickle gave no scion from the cell");
                expect(server.computeOnServer(minecraft -> scions(minecraft, weed)) == 1, "the sickle gave no scion from the weed");
                expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(weed).isAir()), "the sickle left the weed");

                // On its own clock, with nobody calling it, a fresh planting ripens
                var fresh = new BlockPos(16, GROUND, -16);
                server.runCommand("fill 12 " + GROUND + " -20 20 " + GROUND + " -12 grass_block");
                server.runOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    player.setItemInHand(InteractionHand.MAIN_HAND, ScionItem.of(WildStock.PLAIN));
                    useOn(player, fresh);
                });
                waitFor(context, server, 2400, "a fresh planting never ripened on the server's clock", minecraft ->
                        minecraft.overworld().getBlockState(fresh.above()).getOptionalValue(GlebeCellBlock.STAGE).orElse(0) >= 1);

                hideGui(context, false);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private interface CellCheck
    {
        boolean count(BlockPos pos, boolean isCell);
    }

    private static int scan(MinecraftServer minecraft, CellCheck check)
    {
        var glebe = GlebeState.get(minecraft.overworld()).glebe();
        int count = 0;
        for (var pos : BlockPos.betweenClosed(-24, CELL, -24, 24, CELL, 24))
        {
            if (check.count(pos.immutable(), glebe.cell(pos.asLong()) != null))
                count++;
        }
        return count;
    }

    private static int cells(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> scan(minecraft, (pos, isCell) -> isCell));
    }

    private static int onPlanks(MinecraftServer minecraft)
    {
        var level = minecraft.overworld();
        return scan(minecraft, (pos, isCell) -> isCell && level.getBlockState(pos.below()).is(net.minecraft.world.level.block.Blocks.OAK_PLANKS));
    }

    private static BlockPos anyCell(MinecraftServer minecraft)
    {
        var glebe = GlebeState.get(minecraft.overworld()).glebe();
        for (var planting : glebe.plantings())
        {
            for (long cell : planting.cells())
            {
                var pos = BlockPos.of(cell);
                if (pos.getX() > 0 && glebe.cell(cell).stage() == Glebe.Stage.RIPE)
                    return pos;
            }
        }
        throw new AssertionError("no ripe cell east of the seed");
    }

    private static int scions(MinecraftServer minecraft, BlockPos pos)
    {
        return minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(1.5),
                item -> item.getItem().is(GlebeContent.SCION)).size();
    }
}
