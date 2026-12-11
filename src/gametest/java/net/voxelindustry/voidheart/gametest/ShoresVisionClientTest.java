package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.voxelindustry.voidheart.client.shores.ShoresClient;
import net.voxelindustry.voidheart.common.content.shores.ShoresClocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.shores.ThroneVision;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The vision over the Shores' sea, opened by review as the Precentor's fall opens it: every client is sent when it began, it is seen for its length
 * and then gone, and its sounds are known. Takes pictures from the strand of the faint shape before it, the haze parting, the throne looming and
 * standing close beside the sun, seen looking straight south too, the haze closing, and the faint shape back after.
 */
public class ShoresVisionClientTest implements FabricClientGameTest
{
    private static final int DOMINION            = 2;
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SETTLE_TICKS        = 20;
    private static final int SYNC_WAIT_TICKS     = 100;
    /** How far off the shots look, and how far east and high they aim to take in the throne at its closest. */
    private static final int    FAR          = 400;
    private static final double EAST         = 0.42;
    private static final double OVER_HORIZON = 0.26;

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
                for (var sound : List.of(VoidHeartSounds.SHORES_VISION, VoidHeartSounds.SHORES_VISION_CLOSE))
                    expectClient(context, "The sound " + sound.location() + " should be known", minecraft -> minecraft.getSoundManager().getSoundEvent(sound.location()) != null);

                var landing = VoidShores.landing(DOMINION);
                double x = landing.getX() + 0.5;
                double y = landing.getY() + 1;
                double z = landing.getZ() + 0.5;
                hideGui(context, true);
                aim(context, world, server, x, y, z, EAST);
                context.takeScreenshot("shores-vision-before");

                server.runCommand("voidheart shores vision");
                long from = server.computeOnServer(minecraft -> ShoresClocks.get(minecraft).times(minecraft).visionFrom());
                expect(from != ThroneVision.NONE, "The vision should open");
                waitForClient(context, SYNC_WAIT_TICKS, "The client should be sent when the vision opened", minecraft -> ShoresClient.times().visionFrom() == from);

                at(context, from, 30);
                context.takeScreenshot("shores-vision-parting");
                at(context, from, 75);
                context.takeScreenshot("shores-vision-looming");
                at(context, from, 180);
                expectClient(context, "The vision should be seen while it stands", minecraft -> ThroneVision.showing(from, minecraft.level.getGameTime()));
                context.takeScreenshot("shores-vision-close");
                // Looking straight south, the sun beside its west edge
                aim(context, world, server, x, y, z, 0.12);
                at(context, from, 240);
                context.takeScreenshot("shores-vision-sun");
                aim(context, world, server, x, y, z, EAST);
                at(context, from, ThroneVision.LENGTH - ThroneVision.CLOSE / 2);
                context.takeScreenshot("shores-vision-closing");
                at(context, from, ThroneVision.LENGTH + ThroneVision.RETURN + 5);
                expectClient(context, "The vision should be gone once its length is over", minecraft -> !ThroneVision.showing(from, minecraft.level.getGameTime()));
                context.takeScreenshot("shores-vision-after");

                // Closed by review before its time, it is gone at once
                server.runCommand("voidheart shores vision");
                waitForClient(context, SYNC_WAIT_TICKS, "The vision should open again", minecraft -> ShoresClient.times().visionFrom() != from);
                server.runCommand("voidheart shores vision stop");
                waitForClient(context, SYNC_WAIT_TICKS, "The vision should close when stopped", minecraft -> ShoresClient.times().visionFrom() == ThroneVision.NONE);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** Stands the player on the strand looking out over the sea, turned east by a share of the distance and up to where the throne stands. */
    private static void aim(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, double x, double y, double z, double east)
    {
        server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a " + aimedPose(x, y, z, x + FAR * east, y + FAR * OVER_HORIZON, z + FAR));
        context.waitTicks(SETTLE_TICKS);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
    }

    /** Waits until the client's clock reads a time since the vision opened. */
    private static void at(ClientGameTestContext context, long from, int age)
    {
        waitForClient(context, ThroneVision.LENGTH * 2, "The client's clock should reach " + age + " ticks into the vision",
                minecraft -> minecraft.level.getGameTime() >= from + age);
    }
}
