package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.voxelindustry.voidheart.client.shores.ShoresClient;
import net.voxelindustry.voidheart.common.content.shores.ShoresClocks;
import net.voxelindustry.voidheart.common.content.shores.ThroneWatch;
import net.voxelindustry.voidheart.common.world.shores.ShoresTerrain;
import net.voxelindustry.voidheart.common.world.shores.ThroneSight;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Throne sight over a dominion's strand: its light sweeping from the citadel's spire catches a player standing in the open and halts on them, misses one
 * under a roof, and sees one in the air even between sweeps. Takes pictures of the light from the strand, of its band lying on the land and of a player
 * it has caught.
 */
public class ShoresSightClientTest implements FabricClientGameTest
{
    private static final int DOMINION            = 2;
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SETTLE_TICKS        = 20;
    /** How far short of the player the light is set to start, as a share of its sweep. */
    private static final double LEAD             = 0.04;
    /** How high over the strand a player is set to be in the air, and the share of the period set dark between sweeps. */
    private static final int    AIR_LIFT         = 12;
    private static final int    DARK_PERCENT     = 200;
    /** A few ticks into the flare on a caught player, while the light still halts on them. */
    private static final int    FLARE_SETTLE     = 4;
    /** Where the wide shot stands off the eye, beside, over and behind it, where it looks ahead of it, and how far through its sweep the light is set. */
    private static final int    SWEEP_SIDE       = 30;
    private static final int    SWEEP_LIFT       = 14;
    private static final int    SWEEP_BACK       = 12;
    private static final int    SWEEP_AHEAD      = 300;
    private static final int    SWEEP_PERCENT    = 64;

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
                server.runCommand("gamemode survival @a");
                server.runCommand("voidheart curse stop @a");
                server.runCommand("voidheart corruption set 0 @a");
                stand(context, world, server, landing.getX() + 0.5, landing.getY(), landing.getZ() + 0.5, eye);

                // Swept toward from a little way off, the light catches them and halts
                int percent = towardPlayer(landing, eye);
                long set = setSight(server, percent);
                waitFor(context, server, ThroneSight.SWEEP, () -> "The light should catch a player standing in the open on the strand",
                        minecraft -> seenSince(set));
                expect(server.computeOnServer(minecraft -> ShoresClocks.get(minecraft).times(minecraft).sightHalted(DOMINION, VoidShores.level(minecraft).getGameTime())),
                        "The light should halt on the first it catches");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
                hideGui(context, true);
                context.waitTicks(FLARE_SETTLE);
                context.takeScreenshot("shores-sight-caught");
                hideGui(context, false);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

                // Under a roof it passes them by
                server.runCommand("execute at @a run fill ~-1 ~3 ~-1 ~1 ~3 ~1 voidheart:pale_ashlar");
                long roofed = setSight(server, percent);
                context.waitTicks(ThroneSight.SWEEP);
                expect(!server.computeOnServer(minecraft -> seenSince(roofed)), "The light should not catch a player under a roof");
                server.runCommand("execute at @a run fill ~-1 ~3 ~-1 ~1 ~3 ~1 air");

                // In the air they are seen even while it lies dark
                setSight(server, DARK_PERCENT);
                server.runCommand("effect give @a slow_falling 30 0 true");
                long lifted = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getGameTime());
                server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a " + landing.getX() + ".5 " + (landing.getY() + AIR_LIFT) + " "
                                  + landing.getZ() + ".5");
                waitFor(context, server, SETTLE_TICKS * 2, () -> "A player in the air should be seen between sweeps", minecraft -> seenSince(lifted));

                server.runCommand("gamemode spectator @a");
                server.runCommand("effect clear @a");
                hideGui(context, true);
                // From the strand up toward the spire, the light halfway through its sweep
                shoot(context, world, server, "shores-sight-beam", landing.getX() + 0.5, landing.getY() + 1, landing.getZ() + 0.5,
                        eye.getX() + 0.5, eye.getY() - 20, eye.getZ() + 0.5, 45);
                // From over the strand down onto the light's band lying across it
                shoot(context, world, server, "shores-sight-band", landing.getX() - 24.5, landing.getY() + 18, landing.getZ() - 30.5,
                        landing.getX() + 0.5, landing.getY(), landing.getZ() + 0.5, percent + (int) Math.round(LEAD * 100));
                // From over the spire's shoulder, the light sweeping out across the land below toward the sea
                shoot(context, world, server, "shores-sight-sweep", eye.getX() + SWEEP_SIDE + 0.5, eye.getY() + SWEEP_LIFT, eye.getZ() - SWEEP_BACK + 0.5,
                        eye.getX() + 0.5, landing.getY(), eye.getZ() + SWEEP_AHEAD + 0.5, SWEEP_PERCENT);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** Stands the player at a place in survival, facing the eye. */
    private static void stand(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, double x, double y, double z,
                              BlockPos eye)
    {
        server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a " + aimedPose(x, y, z, eye.getX() + 0.5, eye.getY(), eye.getZ() + 0.5));
        context.waitTicks(SETTLE_TICKS);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
    }

    /** The share of an eastward sweep, in percent, a little short of where the light falls on a place. */
    private static int towardPlayer(BlockPos at, BlockPos eye)
    {
        double target = ThroneSight.bearingTo(eye.getX() + 0.5, eye.getZ() + 0.5, at.getX() + 0.5, at.getZ() + 0.5);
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

    /** Sets the sight a share through an eastward sweep now, and returns the game time it was set at. */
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

    private static void shoot(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, String name,
                              double feetX, double feetY, double feetZ, double x, double y, double z, int percent)
    {
        server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a " + aimedPose(feetX, feetY, feetZ, x, y, z));
        context.waitTicks(SETTLE_TICKS);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        server.runCommand("execute as @a run voidheart shores sight " + percent);
        long[] set = server.computeOnServer(minecraft ->
        {
            int dominion = ShoresTerrain.dominionNear(player(minecraft).getBlockX());
            var times = ShoresClocks.get(minecraft).times(minecraft);
            return new long[] { dominion, times.sightShift(dominion), times.sightHeld().get(dominion) };
        });
        int dominion = (int) set[0];
        waitForClient(context, SETTLE_TICKS, "The client should hold the sight the command set", minecraft ->
        {
            var times = ShoresClient.times();
            return times.sightShift(dominion) == set[1] && times.sightHeld().get(dominion) == set[2];
        });
        context.takeScreenshot(name);
    }
}
