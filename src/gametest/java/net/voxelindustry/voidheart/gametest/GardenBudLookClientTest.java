package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/** Captures a garden's bud at each moment of its time held still, by day and at night, from two sides, swelling, parting and cut down. */
public class GardenBudLookClientTest implements FabricClientGameTest
{
    private static final int   CELL = FLAT_FEET;
    private static final int[] MOMENTS = { 3, 8, 20, 35, 50, 65, 80, 95, 100 };

    private static BlockPos spot;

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
                stand(context, server);
                for (int moment : MOMENTS)
                {
                    hold(context, server, moment);
                    view(context, server, "bud-" + moment);
                }
                night(context, server);
                swelling(context, server);
                cut(context, server);
            }
            finally
            {
                hideGui(context, false);
                restoreClient(context, server, saved);
            }
        }
    }

    /** A garden of three lineages round where it comes up, as it would have. */
    private static void stand(ClientGameTestContext context, TestServerContext server)
    {
        tpFlying(server, 0.5, CELL, 0.5);
        context.waitTicks(20);
        server.runCommand("execute as @a at @s run voidheart invasion overgrowth garden 3");
        context.waitTicks(100);
        server.runCommand("execute as @a at @s run voidheart invasion overgrowth garden lean 4");
        plant(context, server, " mixed");
        context.waitTicks(40);
    }

    private static void plant(ClientGameTestContext context, TestServerContext server, String of)
    {
        server.runCommand("execute as @a at @s run voidheart invasion overgrowth bud" + of);
        server.runCommand("execute as @a at @s run voidheart invasion overgrowth bud at 0");
        context.waitTicks(20);
        spot = server.computeOnServer(minecraft -> first(minecraft, InvasionContent.GARDEN_BUD).blockPosition());
        // Its heading is drawn at random: turned one way, every run's pictures compare
        server.runOnServer(minecraft -> first(minecraft, InvasionContent.GARDEN_BUD).setYRot(0));
    }

    private static void hold(ClientGameTestContext context, TestServerContext server, int percent)
    {
        server.runCommand("execute as @a at @s run voidheart invasion overgrowth bud at " + percent);
        context.waitTicks(10);
    }

    /** From across the way it bows, from before it and from close by. */
    private static void view(ClientGameTestContext context, TestServerContext server, String name)
    {
        double x = spot.getX() + 0.5, z = spot.getZ() + 0.5;
        aimFrom(context, server, x - 8.5, CELL + 0.2, z + 1.5, x, CELL + 2.5, z + 0.8, 10);
        context.takeScreenshot(name + "-side");
        aimFrom(context, server, x + 3, CELL, z + 9.5, x, CELL + 2.6, z + 0.5, 10);
        // Long enough for one that faces somebody to have turned
        context.waitTicks(50);
        context.takeScreenshot(name + "-front");
    }

    private static void night(ClientGameTestContext context, TestServerContext server)
    {
        freezeTime(server, "midnight");
        for (int moment : new int[] { 50, 80, 100 })
        {
            hold(context, server, moment);
            view(context, server, "bud-night-" + moment);
        }
        freezeTime(server, "noon");
    }

    private static void swelling(ClientGameTestContext context, TestServerContext server)
    {
        hold(context, server, 60);
        double x = spot.getX() + 0.5, z = spot.getZ() + 0.5;
        aimFrom(context, server, x - 3.5, CELL + 0.6, z + 2, x, CELL + 2, z + 1.2, 10);
        for (int frame = 0; frame < 10; frame++)
        {
            context.takeScreenshot("bud-swelling-" + frame);
            context.waitTicks(5);
        }
        // Close round it, for its lumps' edges
        server.runCommand("tick freeze");
        for (int frame = 0; frame < 6; frame++)
        {
            aimFrom(context, server, x - 3.2 + frame * 0.05, CELL + 0.6, z + 2 + frame * 0.05, x, CELL + 2, z + 1.2, 2);
            context.takeScreenshot("bud-sweep-" + frame);
        }
        server.runCommand("tick unfreeze");
    }

    private static void cut(ClientGameTestContext context, TestServerContext server)
    {
        // Of the garden's own strains, which all feed on light
        server.runCommand("execute as @a at @s run voidheart invasion overgrowth bud forget");
        plant(context, server, "");
        hold(context, server, 50);
        view(context, server, "bud-one-feed");
        hold(context, server, 80);
        double x = spot.getX() + 0.5, z = spot.getZ() + 0.5;
        aimFrom(context, server, x - 8.5, CELL + 0.2, z + 1.5, x, CELL + 2.3, z + 0.8, 20);
        server.runCommand("execute as @a at @s run voidheart invasion overgrowth bud cut");
        for (int frame = 0; frame < 9; frame++)
        {
            context.takeScreenshot("bud-cut-" + frame);
            context.waitTicks(frame < 4 ? 3 : 10);
        }
        context.waitTicks(40);
        context.takeScreenshot("bud-gone");
        aimFrom(context, server, x - 4.5, CELL + 0.2, z + 2.2, x - 1.5, CELL + 0.3, z + 2.2, 20);
        context.takeScreenshot("bud-seed");
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getEntities(InvasionContent.GARDEN_BUD, any -> true).isEmpty()), "a cut bud still stands");
    }
}
