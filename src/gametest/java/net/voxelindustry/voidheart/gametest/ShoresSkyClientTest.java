package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.dimension.DimensionType;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Shores' sky and air: an overworld sky held at a low sun, its wind looping and its gusts, bells and drums all known to the sound manager. Takes
 * pictures of the sun over the southern sea with the shape in the haze beside it, the sky overhead and the sky over the escarpment.
 */
public class ShoresSkyClientTest implements FabricClientGameTest
{
    private static final int DOMINION            = 2;
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SETTLE_TICKS        = 20;
    /** How far off the shots look, and how high over the horizon the southern one aims. */
    private static final int FAR                 = 400;
    private static final int OVER_HORIZON        = 24;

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
                var landing = VoidShores.landing(DOMINION);

                expectClient(context, "The Shores should draw an overworld sky", minecraft -> minecraft.level.dimensionType().skybox() == DimensionType.Skybox.OVERWORLD);
                for (var sound : List.of(VoidHeartSounds.SHORES_WIND, VoidHeartSounds.SHORES_GUST, VoidHeartSounds.SHORES_BELLS, VoidHeartSounds.SHORES_DRUMS))
                    expectClient(context, "The sound " + sound.location() + " should be known", minecraft -> minecraft.getSoundManager().getSoundEvent(sound.location()) != null);
                expectClient(context, "The Shores' air should loop the wind", minecraft -> minecraft.level.environmentAttributes()
                        .getValue(EnvironmentAttributes.AMBIENT_SOUNDS, minecraft.player.position()).loop()
                        .map(loop -> loop.value().location().equals(VoidHeartSounds.SHORES_WIND.location())).orElse(false));

                hideGui(context, true);
                double x = landing.getX() + 0.5;
                double y = landing.getY() + 1;
                double z = landing.getZ() + 0.5;
                // Out over the southern sea at the sun, the shape in the haze beside it
                shoot(context, world, server, "shores-sky-south", x, y, z, x + FAR * 0.12, y + OVER_HORIZON, z + FAR);
                // Overhead, where the few stars show
                shoot(context, world, server, "shores-sky-up", x, y, z, x + 10, y + FAR, z + 40);
                // North over the strand to the escarpment, the sky away from the sun
                shoot(context, world, server, "shores-sky-north", x, y + 6, z, x, y + OVER_HORIZON, z - FAR);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void shoot(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, String name,
                              double feetX, double feetY, double feetZ, double x, double y, double z)
    {
        server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a " + aimedPose(feetX, feetY, feetZ, x, y, z));
        context.waitTicks(SETTLE_TICKS);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        context.takeScreenshot(name);
    }
}
