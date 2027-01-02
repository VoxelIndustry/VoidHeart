package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.client.render.conquest.portal.GateDoors;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/** How a conquest portal looks: opening onto a world's day, soldiers going out into it, and that day going out as the world is taken, or the landing falling. */
public class ConquestGateLookClientTest implements FabricClientGameTest
{
    private static final int      Y       = FLAT_FEET;
    private static final int      WIDE    = 1280, HIGH = 720, WAIT = 600;
    /** The middle of an opening 4 by 5 raised six blocks ahead of whoever looks south from the origin. */
    private static final Vec3     MIDDLE  = new Vec3(1, Y + 2.3, 6.5);
    private static final BlockPos CORE    = new BlockPos(3, Y + 2, 6);
    private static final String   SOLDIER = " medium flesh claws biped";
    private static final String   BEAST   = " medium flesh claws+horns beast";

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            try
            {
                world.getConnection().waitForChunksRender();
                freezeTime(server, "midnight");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode creative @a");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                resize(context, WIDE, HIGH, 2);
                hideGui(context, true);
                opening(context, server);
                taking(context, server);
                falling(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void opening(ClientGameTestContext context, TestServerContext server)
    {
        portal(context, server, "build");
        look(context, server, new Vec3(0.6, 0, -6), "gate-dark-ring");
        look(context, server, new Vec3(1.4, 0.4, -1.8), MIDDLE.add(2.5, 0.2, 0), "gate-core");
        look(context, server, new Vec3(0.6, 0, -6), "gate-before");
        portal(context, server, "give verdant feudal");
        portal(context, server, "fill");
        for (int moment = 0; moment < 6; moment++)
        {
            context.takeScreenshot(TestScreenshotOptions.of("gate-opens-" + moment).withSize(WIDE, HIGH));
            context.waitTicks(5);
        }
        waitForClient(context, WAIT, "The land beyond should be raised", minecraft -> GateDoors.describe(CORE).contains("quads"));
        context.waitTicks(30);
        look(context, server, new Vec3(0.6, 0, -6), "gate-first");
        look(context, server, new Vec3(-5, 1.5, -9), "gate-first-aside");
        look(context, server, new Vec3(1, 0, -1.6), MIDDLE.add(0, 0.2, 4), "gate-first-near");
        look(context, server, new Vec3(3, 0, 7), "gate-first-behind");
        freezeTime(server, "noon");
        look(context, server, new Vec3(0.6, 0, -6), "gate-first-noon");
        freezeTime(server, "midnight");
    }

    private static void taking(ClientGameTestContext context, TestServerContext server)
    {
        look(context, server, new Vec3(0.6, 0, -6), "gate-before-crossing");
        portal(context, server, "cross 4" + SOLDIER);
        for (int moment = 0; moment < 4; moment++)
        {
            context.takeScreenshot(TestScreenshotOptions.of("gate-crossing-" + moment).withSize(WIDE, HIGH));
            context.waitTicks(moment < 2 ? 3 : 20);
        }
        portal(context, server, "cross 2" + BEAST);
        portal(context, server, "landing 100");
        context.waitTicks(260);
        look(context, server, new Vec3(0.6, 0, -6), "gate-held");
        look(context, server, new Vec3(1, 0, -1.6), MIDDLE.add(0, -0.4, 4), "gate-held-near");
        double before = frame(context);
        server.runCommand("execute as @a at @s run tp @s ~ ~ ~ facing ~ ~1.6 ~-20");
        VoidHeart.LOGGER.info("COST a portal close up: " + before + " ms a frame, " + frame(context) + " ms with it behind, "
                + context.computeOnClient(minecraft -> GateDoors.describe(CORE)));
        for (int percent : new int[] {40, 70})
        {
            portal(context, server, "steep " + percent);
            context.waitTicks(200);
            look(context, server, new Vec3(0.6, 0, -6), "gate-steeped-" + percent);
        }
        portal(context, server, "steep 100");
        context.waitTicks(260);
        look(context, server, new Vec3(0.6, 0, -6), "gate-steeped");
        look(context, server, new Vec3(-5, 1.5, -9), "gate-steeped-aside");
    }

    /** What a frame costs in real milliseconds. */
    private static double frame(ClientGameTestContext context)
    {
        context.waitTicks(20);
        long start = System.nanoTime();
        context.waitTicks(200);
        return Math.round((System.nanoTime() - start) / 2e6) / 100D;
    }

    private static void falling(ClientGameTestContext context, TestServerContext server)
    {
        portal(context, server, "give volcanic machines");
        waitForClient(context, WAIT, "Another land should be raised", minecraft -> GateDoors.describe(CORE).contains("quads"));
        context.waitTicks(60);
        look(context, server, new Vec3(0.6, 0, -6), "gate-volcanic");
        portal(context, server, "lose");
        for (int moment = 0; moment < 8; moment++)
        {
            context.takeScreenshot(TestScreenshotOptions.of("gate-falls-" + moment).withSize(WIDE, HIGH));
            context.waitTicks(3);
        }
        for (var land : new String[] {"frozen giants", "drowned holy", "highland wilds", "arid feudal"})
        {
            context.waitTicks(80);
            portal(context, server, "give " + land);
            waitForClient(context, WAIT, "The next land should be raised", minecraft -> GateDoors.describe(CORE).contains("quads"));
            context.waitTicks(60);
            look(context, server, new Vec3(0.6, 0, -6), "gate-" + land.replace(' ', '-'));
            portal(context, server, "lose");
        }
    }

    private static void portal(ClientGameTestContext context, TestServerContext server, String what)
    {
        aimCamera(server, 0.5, Y, 0.5, 0.5, Y + 1.6, 10);
        context.waitTicks(3);
        server.runCommand("execute as @a at @s run voidheart conquest portal " + what);
        context.waitTicks(2);
    }

    private static void look(ClientGameTestContext context, TestServerContext server, Vec3 off, String name)
    {
        look(context, server, off, MIDDLE, name);
    }

    /** Pictures a point from off to one side of the opening's middle. */
    private static void look(ClientGameTestContext context, TestServerContext server, Vec3 off, Vec3 at, String name)
    {
        var eye = MIDDLE.add(off);
        aimFrom(context, server, eye.x, eye.y - 1.62, eye.z, at.x, at.y, at.z, 4);
        context.takeScreenshot(TestScreenshotOptions.of(name).withSize(WIDE, HIGH));
    }
}
