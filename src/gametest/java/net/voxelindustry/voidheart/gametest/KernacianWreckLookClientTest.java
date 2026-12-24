package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.voxelindustry.voidheart.common.content.palatine.PalatineContent;
import net.voxelindustry.voidheart.common.content.palatine.wreck.DisruptionPylonTile;
import net.voxelindustry.voidheart.common.content.palatine.wreck.DisruptionSpike;
import net.voxelindustry.voidheart.common.content.palatine.wreck.WreckBlock;
import net.voxelindustry.voidheart.common.content.palatine.wreck.WreckContent;
import net.voxelindustry.voidheart.common.world.palatine.RamHull;
import net.voxelindustry.voidheart.common.world.palatine.Wreck;

import java.util.function.Predicate;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Pictures of the Kernacian machines left in the palatine halls, stood on a floor under a plain sky so their shapes are seen whole: each Dragoon, the three
 * builds of Mess, the tank from its quarters and from its cabin, a disruption pylon running, winding down and out, a spike standing, and the strongbox.
 */
public class KernacianWreckLookClientTest implements FabricClientGameTest
{
    private static final int SHOT_WIDTH = 1280, SHOT_HEIGHT = 720;
    private static final int X = 200, Y = 100;
    private static final int SWEEP_STEPS = 4, SWEEP_DEGREES = 3;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode spectator @a");
            freezeTime(server, "noon");
            var saved = saveClient(context);
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);
                tpFlying(server, X, Y + 4, 0);
                context.waitTicks(20);
                server.runOnServer(minecraft ->
                {
                    var level = minecraft.overworld();
                    for (var pos : BlockPos.betweenClosed(X - 24, Y - 1, -24, X + 24, Y - 1, 24))
                        level.setBlock(pos, PalatineContent.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                });
                world.getConnection().waitForChunksRender();
                int across = -20;
                for (var kind : Wreck.Kind.values())
                {
                    if (kind.dragoon())
                    {
                        stand(server, kind, across, 14, 0);
                        across += 5;
                    }
                }
                across = -18;
                for (var kind : Wreck.Kind.values())
                {
                    if (kind.mess())
                    {
                        stand(server, kind, across, 0, 0);
                        across += 10;
                    }
                }
                stand(server, Wreck.Kind.RAM, 14, -12, 0);
                context.waitTicks(10);
                look(context, server, -10, 19.5, 3.2, -10, 13.5, 0.4, "dragoons-front");
                look(context, server, -13, 9, 4, -13, 14, 0.4, "dragoons-behind");
                for (int mess = 0; mess < 3; mess++)
                {
                    var name = Wreck.Kind.values()[Wreck.Kind.BULWARK.ordinal() + mess].getSerializedName();
                    int x = -18 + mess * 10;
                    look(context, server, x + 4, 6, 3.4, x, 0.3, 1.2, name + "-front");
                    look(context, server, x - 5, -4, 3.6, x, 0, 1.2, name + "-behind");
                }
                look(context, server, 24, 1, 5, 14, -11, 3.5, "tank-front");
                look(context, server, 1, -4, 9, 14, -12, 3, "tank-right");
                look(context, server, 23, -25, 7, 14, -13, 3, "tank-behind");
                look(context, server, 14, -12 + RamHull.BACK - 4, 2.6, 14, -11, 2.4, "tank-hatch");
                look(context, server, 14.4, -17, 2.6, 14, -8, 2.2, "tank-cabin");

                var pylon = new BlockPos(X - 8, Y, -16);
                server.runOnServer(minecraft -> minecraft.overworld().setBlock(pylon, WreckContent.PYLON.defaultBlockState(), Block.UPDATE_ALL));
                context.waitTicks(30);
                turning(server, pylon, "running", tile -> tile.isRunning() && tile.speed(0) == 1);
                look(context, server, 4, -10, 7, -8, -16, 6, "pylon");
                look(context, server, -11, -10, 1.8, -8, -16, 7, "pylon-foot");
                look(context, server, -8, -10.5, 8, -8, -16, 7.4, "pylon-core");
                sweep(context, server, -8, -16, 7.4, 5.5, "pylon-core");
                server.runOnServer(minecraft ->
                {
                    var tile = (DisruptionPylonTile) minecraft.overworld().getBlockEntity(pylon);
                    tile.shutDown(minecraft.overworld(), player(minecraft));
                });
                context.waitTicks(50);
                turning(server, pylon, "winding down", tile -> tile.isRunning() && tile.speed(0) > 0 && tile.speed(0) < 1);
                look(context, server, 4, -10, 7, -8, -16, 6, "pylon-winding");
                context.waitTicks(DisruptionPylonTile.WIND_TICKS);
                turning(server, pylon, "out", tile -> !tile.isRunning() && tile.speed(0) == 0);
                look(context, server, 4, -10, 7, -8, -16, 6, "pylon-out");

                server.runOnServer(minecraft ->
                {
                    var level = minecraft.overworld();
                    level.addFreshEntity(new DisruptionSpike(level, X + 0.5, Y + 2, -20, new ItemStack(WreckContent.DISRUPTION_SPIKE)));
                    level.setBlock(new BlockPos(X + 2, Y, -20), WreckContent.CASKET.defaultBlockState(), Block.UPDATE_ALL);
                });
                context.waitTicks(30);
                expect(server.computeOnServer(minecraft -> minecraft.overworld().getEntities(WreckContent.SPIKE_ENTITY, DisruptionSpike::isPlanted).size()) == 1, "The spike should stand planted");
                look(context, server, 1.2, -22.6, 1.4, 1.2, -20, 0.5, "spike-casket");
                sweep(context, server, 0, -20, 0.6, 2, "spike");
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void stand(TestServerContext server, Wreck.Kind kind, int x, int z, int facing)
    {
        server.runOnServer(minecraft ->
                minecraft.overworld().setBlock(new BlockPos(X + x, Y, z), WreckBlock.of(new Wreck(kind, X + x, Y, z, facing)), Block.UPDATE_ALL));
    }

    private static void turning(TestServerContext server, BlockPos pylon, String how, Predicate<DisruptionPylonTile> is)
    {
        expect(server.computeOnServer(minecraft -> is.test((DisruptionPylonTile) minecraft.overworld().getBlockEntity(pylon))), "The pylon should be " + how);
    }

    /** Small steps round a light from in front of it and from behind, everything else held still, so that anything flickering as the view moves shows. */
    private static void sweep(ClientGameTestContext context, TestServerContext server, double x, double z, double up, double off, String name)
    {
        server.runCommand("tick freeze");
        try
        {
            for (int side = 0; side < 2; side++)
            {
                for (int step = 0; step < SWEEP_STEPS; step++)
                {
                    double angle = Math.toRadians(70 + side * 180 + step * SWEEP_DEGREES);
                    look(context, server, x + Math.cos(angle) * off, z + Math.sin(angle) * off, up + 0.3, x, z, up, name + "-sweep-" + (side * SWEEP_STEPS + step));
                }
            }
        }
        finally
        {
            server.runCommand("tick unfreeze");
        }
    }

    /** From an eye's place at a place, their heights over the floor. */
    private static void look(ClientGameTestContext context, TestServerContext server, double x, double z, double up, double atX, double atZ, double atUp, String name)
    {
        double eye = 1.62;
        server.runCommand("tp @a " + aimedPose(X + 0.5 + x, Y + up - eye, 0.5 + z, X + 0.5 + atX, Y + atUp, 0.5 + atZ));
        context.waitTicks(6);
        context.takeScreenshot(TestScreenshotOptions.of("kernacian-wreck-" + name).withSize(SHOT_WIDTH, SHOT_HEIGHT));
    }
}
