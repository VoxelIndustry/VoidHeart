package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.invasion.overgrowth.BarrenGraft;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/** Captures a Monstrance losing its colour to a graft moment by moment, the graft close by, whole and beaten, all of it at night, and the colour coming back. */
public class BarrenGraftLookClientTest implements FabricClientGameTest
{
    private static final int   G       = FLAT_FEET;
    /** In percent of how long it takes. */
    private static final int[] MOMENTS = { 0, 15, 30, 45, 55, 65, 75, 85, 92, 100 };

    private static double x, z, up;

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
                tpFlying(server, 0.5, G, 0.5);
                context.waitTicks(20);
                run(server, "bud mixed");
                context.waitTicks(5);
                run(server, "open");
                run(server, "monstrance stage orchard");
                for (var kind : new String[] { "bee", "fox", "villager" })
                    run(server, "monstrance take minecraft:" + kind);
                context.waitTicks(500);
                var at = server.computeOnServer(minecraft -> first(minecraft, InvasionContent.MONSTRANCE).position());
                x = at.x;
                z = at.z;
                up = server.computeOnServer(minecraft -> first(minecraft, InvasionContent.MONSTRANCE).headAt().y);
                goes(context, server);
                close(context, server);
                night(context, server);
                back(context, server);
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

    private static BarrenGraft graft(MinecraftServer minecraft)
    {
        return first(minecraft, InvasionContent.BARREN_GRAFT);
    }

    private static void at(ClientGameTestContext context, TestServerContext server, int percent)
    {
        run(server, "graft at " + percent);
        // Its colour goes no faster than it would, so give it its time to
        context.waitFor(minecraft ->
        {
            for (var entity : minecraft.level.entitiesForRendering())
                if (entity instanceof net.voxelindustry.voidheart.common.invasion.overgrowth.Monstrance flower)
                    return Math.abs(flower.dull(1) - percent / 100F) < 0.01F;
            return false;
        }, 1200);
    }

    private static void goes(ClientGameTestContext context, TestServerContext server)
    {
        // Set from beside it, so its shoot shows beside the stem
        aimFrom(context, server, x + 5, G + 1, z + 9, x, up - 1.5, z, 200);
        context.takeScreenshot("graft-before");
        tpFlying(server, x + 4, G, z - 2.5);
        run(server, "graft set");
        aimFrom(context, server, x + 5, G + 1, z + 9, x, up - 1.5, z, 200);
        for (int moment : MOMENTS)
        {
            at(context, server, moment);
            context.takeScreenshot("graft-goes-" + moment);
            if (moment == 100)
            {
                aimFrom(context, server, x + 0.6, up - 1.6, z + 5.4, x, up, z, 60);
                context.takeScreenshot("graft-eye-100");
                aimFrom(context, server, x + 5, G + 1, z + 9, x, up - 1.5, z, 60);
            }
        }
    }

    private static void close(ClientGameTestContext context, TestServerContext server)
    {
        run(server, "graft lose");
        context.waitTicks(100);
        aimFrom(context, server, x + 1.8, G + 0.2, z + 1.8, x, G + 1.35, z, 60);
        run(server, "graft set");
        for (int moment : new int[] { 0, 20, 100 })
        {
            at(context, server, moment);
            aimFrom(context, server, x + 1.8, G + 0.2, z + 1.8, x, G + 1.35, z, 10);
            context.takeScreenshot("graft-close-" + moment);
        }
        at(context, server, 40);
        for (int health : new int[] { 50, 20 })
        {
            server.runOnServer(minecraft -> graft(minecraft).setHealth(health));
            context.waitTicks(5);
            context.takeScreenshot("graft-beaten-" + health);
        }
        aimFrom(context, server, x - 2.2, G + 0.6, z + 1.4, x, G + 1.35, z, 10);
        context.takeScreenshot("graft-side");
        server.runCommand("tick freeze");
        for (int step = 0; step < 6; step++)
        {
            aimFrom(context, server, x + 1.8 + step * 0.04, G + 0.2, z + 1.8 - step * 0.05, x, G + 1.35, z, 2);
            context.takeScreenshot("graft-sweep-" + step);
        }
        server.runCommand("tick unfreeze");
    }

    private static void night(ClientGameTestContext context, TestServerContext server)
    {
        freezeTime(server, "midnight");
        aimFrom(context, server, x + 5, G + 1, z + 9, x, up - 1.5, z, 60);
        for (int moment : new int[] { 50, 100 })
        {
            at(context, server, moment);
            context.takeScreenshot("graft-night-" + moment);
        }
        freezeTime(server, "noon");
    }

    private static void back(ClientGameTestContext context, TestServerContext server)
    {
        context.waitTicks(20);
        run(server, "graft lose");
        for (int frame = 0; frame < 6; frame++)
        {
            context.takeScreenshot("graft-back-" + frame);
            context.waitTicks(9);
        }
    }
}
