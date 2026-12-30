package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Captures the fields azurium pylons show: a small and a large one alone by day and at night, from outside and from inside, over stepped ground, a row of
 * overlapping ones, and frozen sweeps for flicker.
 */
@SuppressWarnings("UnstableApiUsage")
public class PylonFieldLookClientTest implements FabricClientGameTest
{
    private static final int Y = FLAT_FEET;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode creative @a");
            context.waitTicks(10);
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            hideGui(context, true);
            server.runCommand("item replace entity @a weapon.offhand with voidheart:azurium_pylon");

            pylon(server, 0, 0, "small");
            aimFrom(context, server, 0.5, Y + 5, 16, 0.5, Y + 1, 0.5, 20);
            context.takeScreenshot("pylon-field-small-day");
            aimFrom(context, server, 0.5, Y, 3, 0.5, Y + 1.5, -6, 10);
            context.takeScreenshot("pylon-field-small-inside");
            aimFrom(context, server, 0.5, Y, 8, 3, Y + 0.5, 5, 10);
            context.takeScreenshot("pylon-field-strand-close");

            // Terraces and a wall under a large one
            server.runCommand("fill 60 " + Y + " -20 80 " + Y + " 20 grass_block");
            server.runCommand("fill 66 " + (Y + 1) + " -20 80 " + (Y + 2) + " 20 grass_block");
            server.runCommand("fill 40 " + Y + " 10 44 " + (Y + 5) + " 11 stone_bricks");
            pylon(server, 54, 0, "large");
            aimFrom(context, server, 54.5, Y + 12, 34, 54.5, Y + 2, 0.5, 20);
            context.takeScreenshot("pylon-field-large-day");
            aimFrom(context, server, 54.5, Y, 6, 66, Y + 3, -6, 10);
            context.takeScreenshot("pylon-field-large-inside");
            server.runCommand("time set midnight");
            aimFrom(context, server, 54.5, Y + 12, 34, 54.5, Y + 2, 0.5, 20);
            context.takeScreenshot("pylon-field-large-night");
            server.runCommand("tick freeze");
            for (int step = 0; step < 6; step++)
            {
                aimFrom(context, server, 46 + step * 0.08, Y + 4, 22 + step * 0.1, 54.5, Y + 3, 0.5, 2);
                context.takeScreenshot("pylon-field-sweep-" + step);
            }
            server.runCommand("tick unfreeze");
            server.runCommand("time set noon");

            // A row whose fields overlap
            pylon(server, 0, -60, "small");
            pylon(server, 10, -60, "medium");
            pylon(server, 22, -62, "small");
            aimFrom(context, server, 11, Y + 14, -36, 11, Y, -58, 20);
            context.takeScreenshot("pylon-field-row");
            aimFrom(context, server, 10.5, Y, -57, 10.5, Y + 0.5, -59.5, 15);
            context.takeScreenshot("pylon-field-row-looked-at");

            // Improved Transparency draws all of it through pipelines of its own
            boolean improved = context.computeOnClient(minecraft -> minecraft.options.improvedTransparency().get());
            context.runOnClient(minecraft -> minecraft.options.improvedTransparency().set(true));
            aimFrom(context, server, 11, Y + 14, -36, 11, Y, -58, 20);
            context.takeScreenshot("pylon-field-row-improved-transparency");
            context.runOnClient(minecraft -> minecraft.options.improvedTransparency().set(improved));
            server.runCommand("item replace entity @a weapon.offhand with air");
            hideGui(context, false);
        }
    }

    private static void pylon(TestServerContext server, int x, int z, String bundle)
    {
        server.runCommand("setblock " + x + " " + Y + " " + z + " voidheart:azurium_pylon");
        server.runCommand("setblock " + x + " " + (Y + 1) + " " + z + " voidheart:" + bundle + "_azurium_bundle[facing=up]");
    }
}
