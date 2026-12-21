package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.levelgen.Heightmap;
import net.voxelindustry.voidheart.client.render.shores.FretRender;
import net.voxelindustry.voidheart.client.shores.ShoresClient;
import net.voxelindustry.voidheart.common.content.shores.ShoresClocks;
import net.voxelindustry.voidheart.common.content.shores.ThroneWatch;
import net.voxelindustry.voidheart.common.content.shores.army.Taken;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.world.shores.ShoresFret;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.ShoresTerrain;
import net.voxelindustry.voidheart.common.world.shores.ThroneSight;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The sea-fret over a dominion's strand: a player standing deep in it is passed over by the throne's light, which catches them on the same spot once it
 * has lifted; a Taken can't make them out from 20 blocks in it but can from 8; and the client closes its fog and loses the spire's eye inside it. Takes
 * pictures of the bank coming in off the sea, rolling inland, from inside, from up the way and lifting.
 */
public class ShoresFretClientTest implements FabricClientGameTest
{
    private static final int DOMINION            = 2;
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SETTLE_TICKS        = 20;
    /** How far through its course the bank is set to lie over all the land, as a percent. */
    private static final int HELD_PERCENT        = 65;
    /** How far round the landing a spot deep in the bank is looked for, and how long it must stay hidden. */
    private static final int SEARCH              = 40;
    private static final int HIDDEN_FOR          = ThroneSight.SWEEP + 160;
    /** How far a Taken stands from the player when it can't see them, and when it can. */
    private static final int FAR                 = 20;
    private static final int NEAR                = 8;
    private static final int LOOK_TICKS          = 60;
    /** How far east of the landing the pictures stand, on open land clear of the camp. */
    private static final int OPEN_LAND           = 150;
    /** How many frames the frozen sweep takes, and how far the camera moves between them. */
    private static final int    SWEEP_STEPS      = 6;
    private static final double SWEEP_STEP       = 0.15;
    /** A share of the way through the light's sweep, a little short of where it falls on the player. */
    private static final double LEAD             = 0.04;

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
                var landing = VoidShores.landing(DOMINION);
                var eye = server.computeOnServer(minecraft -> ShoresClocks.get(minecraft).times(minecraft).eye(DOMINION));
                expect(eye != null, "Dominion " + DOMINION + "'s throne should keep watch");
                server.runCommand("voidheart shores tide low");
                server.runCommand("voidheart curse stop @a");
                server.runCommand("voidheart corruption set 0 @a");

                // Deep in the bank, the light passes over them
                setFret(context, server, HELD_PERCENT);
                var spot = server.computeOnServer(minecraft -> hiddenSpot(minecraft, landing));
                expect(spot != null, "Some spot by the landing should lie deep in the bank");
                server.runCommand("gamemode survival @a");
                stand(context, world, server, spot[0], spot[1], spot[2], eye.getX() + 0.5, eye.getY(), eye.getZ() + 0.5);
                expectClient(context, "The client should close its fog round a player deep in the bank",
                        minecraft -> FretRender.veil(minecraft.level, minecraft.gameRenderer.mainCamera().position()) >= 1);
                int percent = towardPlayer(spot, eye);
                long hidden = setSight(server, percent);
                context.waitTicks(ThroneSight.SWEEP);
                expect(!server.computeOnServer(minecraft -> seenSince(hidden)), "The light should pass over a player deep in the sea-fret");

                // A Taken can't make them out from afar in it, but can from near
                var far = summonTaken(server, spot, FAR);
                context.waitTicks(LOOK_TICKS);
                expect(server.computeOnServer(minecraft -> far.getTarget() == null), "A Taken " + FAR + " blocks off should not see a player in the sea-fret");
                server.runCommand("kill @e[type=voidheart:taken]");
                var near = summonTaken(server, spot, NEAR);
                waitFor(context, server, LOOK_TICKS, "A Taken " + NEAR + " blocks off should see a player in the sea-fret",
                        minecraft -> near.getTarget() == player(minecraft));
                server.runCommand("kill @e[type=voidheart:taken]");

                // Once it has lifted, the light catches them on the same spot
                server.runCommand("execute as @a run voidheart shores fret stop");
                context.waitTicks(ShoresFret.FADE + SETTLE_TICKS);
                long clear = setSight(server, percent);
                waitFor(context, server, ThroneSight.SWEEP, () -> "The light should catch the player on the same spot once the sea-fret lifts",
                        minecraft -> seenSince(clear));

                server.runCommand("gamemode spectator @a");
                hideGui(context, true);
                var plan = server.computeOnServer(minecraft -> ShoresPlan.of(VoidShores.level(minecraft).getSeed()));
                // Open land east of the camp, clear of its walls
                int x = landing.getX() + OPEN_LAND;
                // Coming in off the sea, seen from the strand
                shoot(context, world, server, "shores-fret-coming", 10, x, 30, 3, x, -40, 3, plan);
                // Rolling inland in tongues, seen from ahead of its front
                shoot(context, world, server, "shores-fret-rolling", 30, x, 250, 6, x, 160, 2, plan);
                // From inside, looking toward the spire, whose eye is lost
                setFret(context, server, HELD_PERCENT);
                stand(context, world, server, spot[0], spot[1], spot[2], eye.getX() + 0.5, eye.getY(), eye.getZ() + 0.5);
                context.takeScreenshot("shores-fret-inside");
                // From the way's terraces, the bank's top lying over the land below
                shoot(context, world, server, "shores-fret-from-way", 45, x, 420, 25, x, 300, 0, plan);
                // A sweep along its front, frozen, to show the puffs hold steady as the camera moves
                shoot(context, world, server, "shores-fret-front", 30, x, 215, 2, x, 150, 2, plan);
                server.runCommand("tick freeze");
                for (int step = 0; step < SWEEP_STEPS; step++)
                {
                    double feet = ground(plan, x, 215) + 2;
                    stand(context, world, server, x + 0.5 + step * SWEEP_STEP, feet, -215 + 0.5 + step * SWEEP_STEP * 0.6, x + 0.5, feet, -150 + 0.5);
                    context.takeScreenshot("shores-fret-sweep-" + step);
                }
                server.runCommand("tick unfreeze");
                // Lifting off the land, the strand last
                shoot(context, world, server, "shores-fret-lifting", 88, x, 230, 8, x, 100, 0, plan);
            }
            finally
            {
                server.runCommand("execute as @a run voidheart shores fret stop");
                restoreClient(context, server, saved);
            }
        }
    }

    /** Calls a fret over the player's dominion a share of the way through its course, and waits for the client to hold it. */
    private static void setFret(ClientGameTestContext context, TestServerContext server, int percent)
    {
        server.runCommand("execute as @a run voidheart shores fret " + percent);
        long from = server.computeOnServer(minecraft -> ShoresClocks.get(minecraft).times(minecraft).fretFrom().get(DOMINION));
        waitForClient(context, SETTLE_TICKS, "The client should hold the sea-fret the command set",
                minecraft -> ShoresClient.times().fretFrom().get(DOMINION) == from);
    }

    /** A spot on open ground near the landing whose eyes stay deep in the bank long enough for a sweep, as feet x, y and z. */
    private static double @Nullable [] hiddenSpot(MinecraftServer minecraft, BlockPos landing)
    {
        var level = VoidShores.level(minecraft);
        var times = ShoresClocks.get(minecraft).times(minecraft);
        long now = level.getGameTime();
        for (int reach = 0; reach <= SEARCH; reach += 2)
            for (int dx = -reach; dx <= reach; dx += 2)
                for (int dz = -reach; dz <= reach; dz += 2)
                {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != reach)
                        continue;
                    int x = landing.getX() + dx, z = landing.getZ() + dz;
                    if (-z < ShoresTerrain.TIDE || !level.hasChunk(x >> 4, z >> 4))
                        continue;
                    int feet = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                    boolean stays = true;
                    for (int ahead = 0; ahead <= HIDDEN_FOR && stays; ahead += 10)
                        stays = times.fret(now + ahead).hides(x + 0.5, feet + 1.62, z + 0.5);
                    if (stays)
                        return new double[] { x + 0.5, feet, z + 0.5 };
                }
        return null;
    }

    private static Taken summonTaken(TestServerContext server, double[] spot, int off)
    {
        return server.computeOnServer(minecraft ->
        {
            var level = VoidShores.level(minecraft);
            int x = (int) Math.floor(spot[0]) + off, z = (int) Math.floor(spot[2]);
            var taken = VoidHeartEntities.TAKEN.create(level, EntitySpawnReason.COMMAND);
            taken.snapTo(x + 0.5, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z), z + 0.5, 90, 0);
            level.addFreshEntity(taken);
            return taken;
        });
    }

    /** The share of an eastward sweep, in percent, a little short of where the light falls on a place. */
    private static int towardPlayer(double[] at, BlockPos eye)
    {
        double target = ThroneSight.bearingTo(eye.getX() + 0.5, eye.getZ() + 0.5, at[0], at[2]);
        double low = 0, high = 1;
        for (int i = 0; i < 40; i++)
        {
            double mid = (low + high) / 2;
            if (ThroneSight.bearing(mid * ThroneSight.SWEEP) < target)
                low = mid;
            else
                high = mid;
        }
        return (int) Math.max(0, Math.floor((low - LEAD) * 100));
    }

    private static long setSight(TestServerContext server, int percent)
    {
        server.runCommand("execute as @a run voidheart shores sight " + percent);
        return server.computeOnServer(minecraft -> VoidShores.level(minecraft).getGameTime());
    }

    private static boolean seenSince(long time)
    {
        var sighting = ThroneWatch.lastSighting(DOMINION);
        return sighting != null && sighting.time() >= time;
    }

    private static void stand(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, double feetX, double feetY,
                              double feetZ, double x, double y, double z)
    {
        server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a " + aimedPose(feetX, feetY, feetZ, x, y, z));
        context.waitTicks(SETTLE_TICKS);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
    }

    /** Lays the fret a share through its course, stands the camera over the land at one depth inland and looks toward another, and shoots. */
    private static void shoot(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, String name, int percent,
                              int x, int inland, int over, int lookX, int lookInland, int lookOver, ShoresPlan plan)
    {
        double feet = ground(plan, x, inland) + over;
        double look = ground(plan, lookX, lookInland) + lookOver;
        stand(context, world, server, x + 0.5, feet, -inland + 0.5, lookX + 0.5, look, -lookInland + 0.5);
        setFret(context, server, percent);
        context.waitTicks(SETTLE_TICKS);
        context.takeScreenshot(name);
    }

    /** The height just over a column's written top, or over the strand's level out over the sea. */
    private static double ground(ShoresPlan plan, int x, int inland)
    {
        int top = ShoresTerrain.writtenTop(plan, x, -inland);
        return (top == ShoresTerrain.NONE ? VoidShores.STRAND_Y - 1 : top) + 1;
    }
}
