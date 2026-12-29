package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/** Captures a runner on its way, its tip and its foot, then the daughter garden it ends in: shut, open, with kinds taken, snapping, peeled whorl by whorl, dried, and at night. */
public class DaughterGardenLookClientTest implements FabricClientGameTest
{
    private static final int G = FLAT_FEET, FAR = 32;

    private static double x, z;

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
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode creative @a");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                resize(context, 1280, 720, 2);
                hideGui(context, true);
                runner(context, server);
                daughter(context, server);
                cut(context, server);
            }
            finally
            {
                hideGui(context, false);
                restoreClient(context, server, saved);
            }
        }
    }

    private static void run(TestServerContext server, String command)
    {
        server.runCommand("execute as @a at @s run voidheart invasion overgrowth " + command);
    }

    private static void shot(ClientGameTestContext context, TestServerContext server, String name, double atX, double atY, double atZ, double toX, double toY, double toZ, int wait)
    {
        aimFrom(context, server, atX, atY, atZ, toX, toY, toZ, wait);
        context.takeScreenshot("daughter-" + name);
    }

    private static void runner(ClientGameTestContext context, TestServerContext server)
    {
        tpFlying(server, 0.5, G, 0.5);
        context.waitTicks(10);
        run(server, "open");
        run(server, "monstrance stage eden");
        run(server, "monstrance at 100");
        BlockPos spot = server.computeOnServer(minecraft -> first(minecraft, InvasionContent.MONSTRANCE).blockPosition());
        x = spot.getX() + 0.5;
        z = spot.getZ() + 0.5;
        // Thrown to the east
        server.runCommand("execute as @a at @s rotated -90 0 run voidheart invasion overgrowth runner throw " + FAR);
        run(server, "runner at 55");
        context.waitTicks(30);
        shot(context, server, "runner-foot", x + 5, G + 3, z + 7, x + 3, G + 0.6, z, 10);
        shot(context, server, "runner-whole", x + 14, G + 5, z + 15, x + 11, G + 0.5, z, 10);
        double[] tip = server.computeOnServer(minecraft ->
        {
            for (var piece : minecraft.overworld().getEntities(InvasionContent.RUNNER, any -> true))
                if (piece.headed())
                    return new double[] { piece.headAt().x, piece.headAt().y, piece.headAt().z };
            throw new AssertionError("No runner has a tip");
        });
        shot(context, server, "runner-tip", tip[0] + 1, tip[1] + 1.2, tip[2] + 2.8, tip[0] - 0.8, tip[1] - 0.2, tip[2], 10);
        shot(context, server, "runner-arch", tip[0] - 4, G + 1.4, tip[2] + 4.5, tip[0] - 5.5, G + 0.8, tip[2], 10);
        run(server, "runner cut");
        context.waitTicks(16);
        shot(context, server, "runner-dries", x + 14, G + 5, z + 15, x + 11, G + 0.5, z, 1);
    }

    private static void daughter(ClientGameTestContext context, TestServerContext server)
    {
        context.waitTicks(40);
        server.runCommand("execute as @a at @s rotated -90 0 run voidheart invasion overgrowth daughter root " + FAR);
        context.waitTicks(20);
        BlockPos spot = server.computeOnServer(minecraft -> first(minecraft, InvasionContent.DAUGHTER_FLOWER).blockPosition());
        x = spot.getX() + 0.5;
        z = spot.getZ() + 0.5;
        // From out of its sight
        shot(context, server, "shut-far", x + 11, G + 4, z + 11.5, x, G + 0.5, z, 40);
        shot(context, server, "shut", x + 9, G + 5, z + 11.5, x, G + 0.8, z, 40);
        context.takeScreenshot(TestScreenshotOptions.of("daughter-shut-near").withSize(2560, 1440));
        shot(context, server, "opening", x + 2.4, G + 2.6, z + 3, x, G + 0.5, z, 12);
        shot(context, server, "open-pale", x + 2.4, G + 2.6, z + 3, x, G + 0.5, z, 60);
        run(server, "daughter kinds");
        context.waitTicks(10);
        shot(context, server, "open-kinds", x + 2.4, G + 2.6, z + 3, x, G + 0.5, z, 60);
        shot(context, server, "open-low", x - 3.4, G + 1.1, z + 1.5, x, G + 0.6, z, 40);
        shot(context, server, "open-above", x + 0.2, G + 5, z + 1, x, G + 0.5, z, 40);
        for (var kind : new String[] { "horse", "wolf", "chicken", "villager", "goat" })
            run(server, "daughter take minecraft:" + kind);
        shot(context, server, "open-many", x - 2.4, G + 2.6, z + 3, x, G + 0.5, z, 40);
        // Told as they happen, each moment on its own
        for (int moment : new int[] { 6, 22, 34 })
        {
            context.waitTicks(70);
            run(server, "daughter snap");
            context.waitTicks(moment);
            context.takeScreenshot("daughter-snap-" + moment);
        }
        context.waitTicks(60);
        run(server, "daughter peel");
        context.waitTicks(7);
        context.takeScreenshot("daughter-peeling");
        context.waitTicks(25);
        peeled(context, 1, 1.9F);
        run(server, "daughter peel");
        context.waitTicks(100);
        peeled(context, 2, 1.4F);
        run(server, "daughter peel");
        context.waitTicks(100);
        peeled(context, 3, 0.9F);
        server.runCommand("time set midnight");
        run(server, "daughter hold");
        context.waitTicks(40);
        context.takeScreenshot("daughter-night");
        server.runCommand("time set noon");
    }

    private static void peeled(ClientGameTestContext context, int whorls, float wide)
    {
        expectClient(context, "it isn't " + wide + " wide with " + whorls + " whorls gone", minecraft ->
        {
            for (var entity : minecraft.level.entitiesForRendering())
                if (entity.getType() == InvasionContent.DAUGHTER_FLOWER)
                    return Math.abs(entity.getBbWidth() - wide) < 0.05F;
            return false;
        });
        context.takeScreenshot("daughter-peeled-" + whorls);
    }

    private static void cut(ClientGameTestContext context, TestServerContext server)
    {
        run(server, "daughter forget");
        context.waitTicks(20);
        server.runCommand("execute as @a at @s rotated -90 0 run voidheart invasion overgrowth daughter root " + FAR);
        run(server, "daughter kinds");
        context.waitTicks(10);
        BlockPos spot = server.computeOnServer(minecraft -> first(minecraft, InvasionContent.DAUGHTER_FLOWER).blockPosition());
        x = spot.getX() + 0.5;
        z = spot.getZ() + 0.5;
        shot(context, server, "whole-with-runner", x - 3, G + 4, z + 7, x - 2.5, G + 0.6, z, 60);
        shot(context, server, "beside", x + 2.4, G + 2.6, z + 3, x, G + 0.5, z, 60);
        run(server, "daughter cut");
        context.waitTicks(35);
        context.takeScreenshot("daughter-drying");
        context.waitTicks(45);
        context.takeScreenshot("daughter-dried");
        context.waitTicks(55);
        context.takeScreenshot("daughter-sinking");
        waitForClient(context, 80, "something is left of a daughter cut down", minecraft ->
        {
            for (var entity : minecraft.level.entitiesForRendering())
                if (entity.getType() == InvasionContent.DAUGHTER_FLOWER || entity.getType() == InvasionContent.RUNNER)
                    return false;
            return true;
        });
    }
}
