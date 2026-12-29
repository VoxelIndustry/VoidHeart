package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/** Captures a Monstrance opening moment by moment, then at each stage from before, beside and behind it, by day and at night, a petal unrolling and a blow. */
public class MonstranceLookClientTest implements FabricClientGameTest
{
    private static final int      CELL    = FLAT_FEET;
    /** In percent of its opening. */
    private static final int[]    MOMENTS = { 0, 18, 22, 28, 36, 44, 54, 70, 77, 100 };
    private static final String[] STAGES  = { "nursery", "orchard", "choir", "eden" };
    /** How far off each stage is seen whole from, in blocks. */
    private static final int[]    AWAY    = { 8, 10, 12, 14 };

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
                opening(context, server);
                night(context, server, "bloom", 7);
                for (int stage = 0; stage < STAGES.length; stage++)
                    stage(context, server, STAGES[stage], AWAY[stage]);
                night(context, server, "eden", 14);
                close(context, server);
                struck(context, server);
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

    private static void opening(ClientGameTestContext context, TestServerContext server)
    {
        tpFlying(server, 0.5, CELL, 0.5);
        context.waitTicks(20);
        run(server, "bud mixed");
        run(server, "bud at 100");
        context.waitTicks(10);
        BlockPos spot = server.computeOnServer(minecraft -> first(minecraft, InvasionContent.GARDEN_BUD).blockPosition());
        x = spot.getX() + 0.5;
        z = spot.getZ() + 0.5;
        server.runOnServer(minecraft -> first(minecraft, InvasionContent.GARDEN_BUD).setYRot(0));
        aimFrom(context, server, x + 2.2, CELL + 1.6, z + 6.5, x, CELL + 4.8, z + 1, 80);
        context.takeScreenshot("monstrance-bud");
        run(server, "open");
        for (int moment : MOMENTS)
        {
            run(server, "monstrance at " + moment);
            context.waitTicks(8);
            context.takeScreenshot("monstrance-opening-" + moment);
        }
        aimFrom(context, server, x - 6.5, CELL + 2, z + 2, x, CELL + 4, z + 0.8, 4);
        for (int moment : new int[] { 28, 54, 100 })
        {
            run(server, "monstrance at " + moment);
            context.waitTicks(8);
            context.takeScreenshot("monstrance-opening-side-" + moment);
        }
        run(server, "monstrance free");
        views(context, server, "bloom", 7);
    }

    /** From before it once it has turned, then from beside and behind quicker than it turns. */
    private static void views(ClientGameTestContext context, TestServerContext server, String name, double away)
    {
        double up = heart(server);
        aimFrom(context, server, x + 1, CELL + 1, z + away, x, up, z, 10);
        context.waitTicks(200);
        context.takeScreenshot("monstrance-" + name + "-front");
        server.runCommand("tick freeze");
        aimFrom(context, server, x - away * 0.95, CELL + 1, z + away * 0.3, x, up, z, 4);
        context.takeScreenshot("monstrance-" + name + "-side");
        aimFrom(context, server, x + away * 0.35, CELL + 1, z - away * 0.85, x, up, z, 4);
        context.takeScreenshot("monstrance-" + name + "-behind");
        server.runCommand("tick unfreeze");
    }

    private static double heart(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> first(minecraft, InvasionContent.MONSTRANCE).headAt().y);
    }

    private static void night(ClientGameTestContext context, TestServerContext server, String name, double away)
    {
        freezeTime(server, "midnight");
        aimFrom(context, server, x + 1, CELL + 1, z + away, x, heart(server), z, 10);
        context.waitTicks(200);
        context.takeScreenshot("monstrance-night-" + name);
        freezeTime(server, "noon");
    }

    private static void stage(ClientGameTestContext context, TestServerContext server, String stage, double away)
    {
        if (stage.equals("nursery"))
        {
            // The first petal as it comes, close by
            aimFrom(context, server, x + 1, CELL + 2, z + 6.5, x, CELL + 5.6, z, 100);
            run(server, "monstrance take minecraft:cow");
            for (int frame = 0; frame < 8; frame++)
            {
                context.waitTicks(frame == 0 ? 6 : 11);
                context.takeScreenshot("monstrance-unrolls-" + frame);
            }
        }
        run(server, "monstrance stage " + stage);
        context.waitTicks(230);
        views(context, server, stage, away);
    }

    private static void close(ClientGameTestContext context, TestServerContext server)
    {
        double up = heart(server);
        aimFrom(context, server, x + 0.5, up - 2, z + 7, x, up, z, 200);
        context.takeScreenshot("monstrance-close");
        server.runCommand("tick freeze");
        for (int step = 0; step < 6; step++)
        {
            aimFrom(context, server, x + 0.5 + step * 0.05, up - 2, z + 7 - step * 0.04, x, up, z, 2);
            context.takeScreenshot("monstrance-sweep-" + step);
        }
        server.runCommand("tick unfreeze");
        aimFrom(context, server, x + 2.5, CELL, z - 3, x, CELL + 3.5, z, 4);
        context.takeScreenshot("monstrance-foot");
    }

    private static void struck(ClientGameTestContext context, TestServerContext server)
    {
        aimFrom(context, server, x + 1, CELL + 2, z + 14, x, heart(server), z, 200);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            first(minecraft, InvasionContent.MONSTRANCE).hurtServer(level, level.damageSources().playerAttack(player(minecraft)), 1);
        });
        for (int frame = 0; frame < 8; frame++)
        {
            context.takeScreenshot("monstrance-struck-" + frame);
            context.waitTicks(frame < 2 ? 2 : 7);
        }
    }
}
