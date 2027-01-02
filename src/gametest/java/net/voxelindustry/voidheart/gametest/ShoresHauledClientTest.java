package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.voxelindustry.voidheart.client.render.conquest.last.LastStanding;
import net.voxelindustry.voidheart.client.shores.ShoresClient;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.shores.ShoresClocks;
import net.voxelindustry.voidheart.common.world.shores.HauledWorld;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import java.util.Locale;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The world hauled in on the Shores' horizon, its clock shifted by review: every client is sent the shift and draws the same world where the server
 * says it stands, and none once it has faded. Takes pictures from over the strand of it rising out of the haze beside the sun, hanging with its chains
 * slack, close through a narrow field of view, drawn west on them taut, far off and fading where they meet the coast, of each world
 * hanging, and of its viewer's own last one in its place, one for each land.
 */
public class ShoresHauledClientTest implements FabricClientGameTest
{
    private static final int DOMINION            = 2;
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SETTLE_TICKS        = 20;
    private static final int SYNC_WAIT_TICKS     = 100;
    /** How far off the shots look, and how far over the strand they stand to see the horizon west along the coast. */
    private static final int    FAR   = 400;
    private static final int    ABOVE = 10;
    /** How much higher than the world's middle the shots aim, in degrees, so its chains and the haze under it both show. */
    private static final double OVER  = 1.5;
    /** The field of view of the close shot. */
    private static final int    CLOSE_FOV = 30;
    /** How many frames the frozen sweep takes, and how far the camera moves and turns between them, in blocks and degrees. */
    private static final int    SWEEP_STEPS = 6;
    private static final double SWEEP_STEP  = 0.4;
    private static final double SWEEP_TURN  = 0.25;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            server.runCommand("voidheart shores weep calm 600");
            world.getConnection().waitForChunksRender();
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                server.runCommand("execute as @a run voidheart shores enter " + DOMINION);
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                server.runCommand("voidheart shores tide low");
                server.runCommand("gamemode spectator @a");
                server.runCommand("voidheart curse stop @a");
                server.runCommand("voidheart corruption set 0 @a");
                hideGui(context, true);

                var landing = VoidShores.landing(DOMINION);
                double x = landing.getX() + 0.5;
                double y = landing.getY() + ABOVE;
                double z = landing.getZ() + 0.5;

                haul(context, server, 5, 1);
                aimAtWorld(context, world, server, x, y, z, 0);
                context.takeScreenshot("shores-hauled-rising");
                haul(context, server, 16, 1);
                aimAtWorld(context, world, server, x, y, z, 0);
                context.takeScreenshot("shores-hauled-hanging");
                // Closer, through a narrow field of view, as a player would make it out
                int fov = context.computeOnClient(minecraft -> minecraft.options.fov().get());
                context.runOnClient(minecraft -> minecraft.options.fov().set(CLOSE_FOV));
                try
                {
                    aimAtWorld(context, world, server, x, y, z, -4);
                    context.takeScreenshot("shores-hauled-close");
                    // Held still while the camera sweeps across its body, haze and chains, so frames differ only by where it looks from
                    server.runCommand("tick freeze");
                    try
                    {
                        for (int step = 0; step < SWEEP_STEPS; step++)
                        {
                            aimAtWorld(context, world, server, x + step * SWEEP_STEP, y, z + step * SWEEP_STEP * 0.6, -1 + step * SWEEP_TURN);
                            context.takeScreenshot("shores-hauled-sweep-" + step);
                        }
                    }
                    finally
                    {
                        server.runCommand("tick unfreeze");
                    }
                }
                finally
                {
                    context.runOnClient(minecraft -> minecraft.options.fov().set(fov));
                }
                // Looking south, the sun and the far shape east of it
                aim(context, world, server, x, y, z, -8, 3);
                context.takeScreenshot("shores-hauled-sun");
                haul(context, server, 50, 1);
                aimAtWorld(context, world, server, x, y, z, -12);
                context.takeScreenshot("shores-hauled-drawn");
                haul(context, server, 85, 1);
                aimAtWorld(context, world, server, x, y, z, 0);
                context.takeScreenshot("shores-hauled-far");
                haul(context, server, 97, 1);
                aimAtWorld(context, world, server, x, y, z, 0);
                context.takeScreenshot("shores-hauled-fading");
                for (int other : new int[] { 0, 2 })
                {
                    haul(context, server, 16, other);
                    aimAtWorld(context, world, server, x, y, z, 0);
                    context.takeScreenshot("shores-hauled-world-" + other);
                }

                ownWorlds(context, world, server, x, y, z);

                server.runCommand("voidheart shores haul stop");
                waitForClient(context, SYNC_WAIT_TICKS, "No world should be hauled once stopped",
                        minecraft -> ShoresClient.times().hauled(minecraft.level.getGameTime()) == null);
                expect(server.computeOnServer(minecraft -> ShoresClocks.get(minecraft).times(minecraft).hauled(VoidShores.level(minecraft).getGameTime())) == null,
                        "The server should see no world hauled once stopped");
            }
            finally
            {
                server.runCommand("voidheart shores haul stop");
                restoreClient(context, server, saved);
            }
        }
    }

    /** Whoever hauled a world in themselves sees the last of them there instead, by its land. */
    private static void ownWorlds(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, double x, double y, double z)
    {
        int fov = context.computeOnClient(minecraft -> minecraft.options.fov().get());
        context.runOnClient(minecraft -> minecraft.options.fov().set(CLOSE_FOV));
        try
        {
            for (var land : Land.values())
            {
                String named = land.name().toLowerCase(Locale.ROOT);
                server.runCommand("execute as @a run voidheart conquest last haul " + named);
                waitForClient(context, SYNC_WAIT_TICKS, "The client should be told of its own " + named + " world", minecraft -> LastStanding.get().last().orElse(null) == land);
                haul(context, server, 16, 1);
                aimAtWorld(context, world, server, x, y, z, -4);
                context.takeScreenshot("shores-hauled-own-" + named);
            }
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.fov().set(fov));
            server.runCommand("execute as @a run voidheart conquest last forget");
        }
    }

    /** Shifts the clock so a world is a share of the way through its haul, and waits until the client draws the world the server says. */
    private static void haul(ClientGameTestContext context, TestServerContext server, int percent, int which)
    {
        server.runCommand("voidheart shores haul " + percent + " " + which);
        long shift = server.computeOnServer(minecraft -> ShoresClocks.get(minecraft).times(minecraft).haulShift());
        waitForClient(context, SYNC_WAIT_TICKS, "The client should be sent the hauled world's shift", minecraft -> ShoresClient.times().haulShift() == shift);
        var pose = context.computeOnClient(minecraft -> ShoresClient.times().hauled(minecraft.level.getGameTime()));
        expect(pose != null, "A world should be hauled " + percent + "% of the way");
        expect(pose.world() == which, "World " + which + " should be hauled, not " + pose.world());
        double age = HauledWorld.LENGTH * percent / 100.0;
        expect(Math.abs(HauledWorld.age(context.computeOnClient(minecraft -> minecraft.level.getGameTime()), shift) - age) < SYNC_WAIT_TICKS,
                "The client's world should stand " + percent + "% of the way");
    }

    /** Aims at the world now hauled, a little over its middle, turned by a bearing. */
    private static void aimAtWorld(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, double x, double y, double z,
                                   double turn)
    {
        var pose = context.computeOnClient(minecraft -> ShoresClient.times().hauled(minecraft.level.getGameTime()));
        aim(context, world, server, x, y, z, pose.bearing() + turn, pose.foot() + pose.height() / 2 + OVER);
    }

    /** Stands the player over the strand looking at a bearing east of due south and an elevation, in degrees. */
    private static void aim(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, double x, double y, double z,
                            double bearing, double elevation)
    {
        double b = Math.toRadians(bearing);
        double tx = x + FAR * Math.sin(b);
        double tz = z + FAR * Math.cos(b);
        double ty = y + FAR * Math.tan(Math.toRadians(elevation));
        server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a " + aimedPose(x, y, z, tx, ty, tz));
        context.waitTicks(SETTLE_TICKS);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
    }
}
