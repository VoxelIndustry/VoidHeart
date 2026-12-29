package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.world.entity.EntityTypes;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Monstrance;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/** Captures a Monstrance's eye sinking away, its filaments knitting over the hole by day and by night, light climbing to them, the knot, its petals and stem going, and its Verdure turning. */
public class OvergrowthClosingLookClientTest implements FabricClientGameTest
{
    private static final int   G     = FLAT_FEET;
    private static final int[] KNITS = { 0, 12, 30, 50, 75, 95 };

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
                opens(context, server);
                knits(context, server);
                turns(context, server);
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

    private static void near(ClientGameTestContext context, TestServerContext server, int ticks)
    {
        aimFrom(context, server, x + 0.6, up - 1.9, z + 5.0, x, up - 0.1, z, ticks);
    }

    private static void whole(ClientGameTestContext context, TestServerContext server, int ticks)
    {
        aimFrom(context, server, x + 5, G + 1, z + 9, x, up - 1.5, z, ticks);
    }

    private static void sutured(ClientGameTestContext context, TestServerContext server, int percent)
    {
        run(server, "graft sutured " + percent);
        context.waitFor(minecraft ->
        {
            for (var entity : minecraft.level.entitiesForRendering())
                if (entity instanceof Monstrance flower)
                    return Math.abs(flower.knit(1) - percent / 100F) < 0.01F && flower.open(1) >= 1;
            return false;
        }, 1200);
    }

    private static void opens(ClientGameTestContext context, TestServerContext server)
    {
        tpFlying(server, x + 4, G, z - 2.5);
        run(server, "graft set");
        run(server, "graft at 99");
        near(context, server, 1200);
        context.takeScreenshot("closing-eye-before");
        run(server, "graft sutured 0");
        for (int moment = 0; moment < 5; moment++)
        {
            context.waitTicks(9);
            context.takeScreenshot("closing-eye-sinks-" + moment);
        }
    }

    private static void knits(ClientGameTestContext context, TestServerContext server)
    {
        for (int percent : KNITS)
        {
            sutured(context, server, percent);
            context.takeScreenshot("closing-knit-" + percent);
        }
        sutured(context, server, 50);
        aimFrom(context, server, x + 3.6, up - 1.2, z + 3.2, x, up - 0.1, z, 20);
        context.takeScreenshot("closing-knit-side");
        aimFrom(context, server, x - 5, up - 1, z - 4, x, up - 1, z, 20);
        context.takeScreenshot("closing-behind");
        aimFrom(context, server, x + 2.5, G + 1.5, z + 4.5, x, G + 2.5, z, 20);
        for (int i = 0; i < 12; i++)
        {
            run(server, "graft pay 1");
            context.waitTicks(3);
        }
        context.takeScreenshot("closing-climbs");
        server.runCommand("tick freeze");
        for (int step = 0; step < 5; step++)
        {
            aimFrom(context, server, x + 0.6 + step * 0.06, up - 1.9, z + 5.0 - step * 0.05, x, up - 0.1, z, 2);
            context.takeScreenshot("closing-sweep-" + step);
        }
        server.runCommand("tick unfreeze");
        freezeTime(server, "midnight");
        near(context, server, 40);
        for (int percent : new int[] { 0, 50 })
        {
            sutured(context, server, percent);
            context.takeScreenshot("closing-night-" + percent);
        }
        whole(context, server, 20);
        context.takeScreenshot("closing-night-whole");
        freezeTime(server, "noon");
        sutured(context, server, 99);
        near(context, server, 40);
    }

    private static void turns(ClientGameTestContext context, TestServerContext server)
    {
        run(server, "verdure cover 26");
        // None in its way
        server.runCommand("fill " + (int) (x - 3) + " " + G + " " + (int) (z + 2) + " " + (int) (x + 5) + " " + (G + 9) + " " + (int) (z + 9) + " air");
        server.runOnServer(minecraft ->
        {
            spawn(minecraft, EntityTypes.COW, x + 7, G, z + 3).setNoAi(true);
        });
        run(server, "graft shut");
        for (int i = 0; i < 3; i++)
        {
            context.waitTicks(17);
            context.takeScreenshot("closing-shuts-" + i);
        }
        context.waitTicks(20);
        run(server, "autumn at 0");
        whole(context, server, 4);
        // How far out its front is held, in blocks: a tenth of how many ticks it has withered
        for (int out : new int[] { 0, 4, 8, 12, 14, 17, 20, 22, 24, 27 })
        {
            run(server, "autumn at " + out);
            whole(context, server, 45);
            context.takeScreenshot("closing-withers-" + out);
            aimFrom(context, server, x + 20, G + 9, z + 20, x + 2, G, z + 2, 5);
            context.takeScreenshot("closing-turns-" + out);
            if (out == 8 || out == 12 || out == 17 || out == 24)
            {
                aimFrom(context, server, x + 6, G + 9, z + 9, x, G, z + 0.5, 5);
                context.takeScreenshot("closing-petals-" + out);
            }
        }
        aimFrom(context, server, x + 13, G + 0.4, z + 7, x + 5, G + 0.2, z + 3, 60);
        context.takeScreenshot("closing-turns-close");
        aimFrom(context, server, x + 5, G + 0.4, z + 4, x + 1, G, z + 1, 20);
        context.takeScreenshot("closing-litter");
        run(server, "autumn at 90");
        aimFrom(context, server, x + 20, G + 9, z + 20, x + 2, G, z + 2, 80);
        context.takeScreenshot("closing-turns-over");
    }
}
