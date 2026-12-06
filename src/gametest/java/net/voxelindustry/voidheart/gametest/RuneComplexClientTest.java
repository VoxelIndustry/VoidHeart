package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplexes;

import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.aimCamera;
import static net.voxelindustry.voidheart.gametest.GameTestKit.hideGui;

/**
 * Rune complexes laid with the review command: a chain filling the floor of a pit and wrapping its walls, a star on open ground, each cut into the stone with
 * its lines between, by day and by night, and the star firing from its middle rune; then a complex too big for the pit, refused and shown as a red ghost
 * of what fit.
 */
public class RuneComplexClientTest implements FabricClientGameTest
{
    @Override
    public void runTest(ClientGameTestContext context)
    {
        // Shot from the player's eyes, and the camera handed back to the tests after this one however it ends
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        boolean hudWasHidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            server.runCommand("time set noon");
            server.runCommand("gamerule advance_time false");
            server.runCommand("fill -8 -63 -8 8 -60 8 stone");
            server.runCommand("fill -1 -62 -1 1 -60 1 air");
            server.runCommand("fill 3 -60 -6 7 -60 -2 smooth_stone");
            server.runCommand("gamemode spectator @a");
            hideGui(context, true);

            server.runCommand("tp @a 0.5 -57 0.5 0 90");
            context.waitTicks(10);
            server.runCommand("execute as @p run voidheart rune complex lay LLLLLLLLL");
            server.runCommand("tp @a 5.5 -55 -3.5 0 90");
            context.waitTicks(10);
            server.runCommand("execute as @p run voidheart rune complex lay GLLGL star");
            context.waitTicks(10);
            server.runOnServer(minecraft -> expect(LaidComplexes.get(minecraft.overworld()).complexes().size() == 2,
                    "Both complexes should be laid, got " + LaidComplexes.get(minecraft.overworld()).complexes().size()));

            server.runCommand("tp @a 3.5 -56.5 3.5 135 45");
            context.waitTicks(20);
            context.takeScreenshot("rune-complex-pit-day");
            server.runCommand("tp @a 0.9 -61.2 0.9 135 35");
            context.waitTicks(10);
            context.takeScreenshot("rune-complex-pit-close");
            server.runCommand("tp @a 5.5 -57 1.5 180 50");
            context.waitTicks(10);
            context.takeScreenshot("rune-complex-ground-day");
            server.runCommand("tp @a 5.5 -58.4 -2.5 180 70");
            context.waitTicks(10);
            context.takeScreenshot("rune-complex-ground-close");
            // Frozen, the star's middle rune and its tracks hold still: only the camera creeps between frames, so anything popping between them flickers
            server.runCommand("tick freeze");
            try
            {
                for (int step = 0; step < 8; step++)
                {
                    aimCamera(server, 5.0 + step * 0.05, -58.0, -0.5 + step * 0.08, 5.5, -60, -3.5);
                    context.waitTicks(2);
                    context.takeScreenshot(TestScreenshotOptions.of("rune-complex-ground-sweep-" + step).withSize(1280, 720));
                }
            }
            finally
            {
                server.runCommand("tick unfreeze");
            }

            // The star fires from its middle rune: glyph by glyph, then a message down each edge to the next rune
            server.runCommand("tp @a 5.5 -57.6 -1.5 180 62");
            context.waitTicks(5);
            server.runCommand("execute as @p run voidheart rune complex fire");
            int[] frames = { 2, 8, 16, 26, 40 };
            int waited = 0;
            for (int frame : frames)
            {
                context.waitTicks(frame - waited);
                waited = frame;
                context.takeScreenshot("rune-complex-fire-" + frame);
            }
            context.waitTicks(80);

            server.runCommand("time set midnight");
            server.runCommand("tp @a 3.5 -56.5 3.5 135 45");
            context.waitTicks(20);
            context.takeScreenshot("rune-complex-pit-night");
            server.runCommand("tp @a 5.5 -57 1.5 180 50");
            context.waitTicks(10);
            context.takeScreenshot("rune-complex-ground-night");

            server.runCommand("execute as @p run voidheart rune complex clear");
            server.runCommand("time set noon");
            server.runCommand("tp @a 0.5 -57 0.5 0 90");
            context.waitTicks(10);
            server.runCommand("execute as @p run voidheart rune complex lay GGGGGGGG");
            server.runCommand("tp @a 3.5 -56.5 3.5 135 45");
            context.waitTicks(20);
            context.takeScreenshot("rune-complex-refused-ghost");
            server.runOnServer(minecraft -> expect(LaidComplexes.get(minecraft.overworld()).complexes().isEmpty(), "A refused complex should not be laid"));
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            hideGui(context, hudWasHidden);
        }
    }
}
