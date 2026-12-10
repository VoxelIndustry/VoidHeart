package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.Items;
import net.voxelindustry.voidheart.client.curse.AlmsCurse;
import net.voxelindustry.voidheart.common.curse.CurseKind;
import net.voxelindustry.voidheart.common.curse.Curses;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Carrying dirt, an iron sword and a diamond sword, the player finds a copy of the diamond sword lying ahead; walking up to it, a hand bursts out of
 * the ground and drags it under, and the curse ends on both sides.
 */
public class AlmsClientTest implements FabricClientGameTest
{
    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        boolean hudHidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");
            clearArea(server, 0);
            server.runCommand("clear @a");
            server.runCommand("give @a dirt 64");
            server.runCommand("give @a iron_sword");
            server.runCommand("give @a diamond_sword");
            server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 180 20");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            hideGui(context, true);
            context.waitTicks(20);

            testPlaysOut(context, server);
            server.runCommand("clear @a");
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            hideGui(context, hudHidden);
            context.waitTicks(2);
        }
    }

    private void testPlaysOut(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("voidheart curse trigger alms @a");
        context.waitTicks(3);
        expectRunning(server, CurseKind.ALMS, "the bait curse");
        context.waitFor(minecraft -> curse(minecraft) != null && curse(minecraft).spot() != null, 20);
        expect(context.computeOnClient(minecraft -> curse(minecraft).bait().is(Items.DIAMOND_SWORD)), "Expected the diamond sword copied as the bait");
        var spot = context.computeOnClient(minecraft -> curse(minecraft).spot());
        expect(spot.centerZ() < 0, "Expected the bait ahead of the player, it lies at " + spot);
        int carried = context.computeOnClient(minecraft -> minecraft.player.getInventory().countItem(Items.DIAMOND_SWORD));
        expect(carried == 1, "Expected the player's own sword untouched");
        context.takeScreenshot("alms-01-bait");
        double baitY = context.computeOnClient(minecraft -> curse(minecraft).baitY(0));
        CurseViews.view(context, server, spot.centerX() + 1.2, baitY + 0.9, spot.centerZ() + 1.4, spot.centerX(), baitY, spot.centerZ(), "alms-02-bait-close");

        // Walk up to it
        server.runCommand("execute anchored eyes run tp @a 0.5 " + FLAT_FEET + " 0.5 facing " + spot.centerX() + " " + spot.y() + " " + spot.centerZ());
        context.waitTicks(2);
        context.getInput().holdKey(options -> options.keyUp);
        context.waitFor(minecraft -> curse(minecraft).grabbed(), 100);
        context.getInput().releaseKey(options -> options.keyUp);
        context.waitFor(minecraft -> curse(minecraft).sinceGrabbed() >= 2, 10);
        server.runCommand("tick freeze");
        context.waitTicks(2);
        CurseViews.view(context, server, spot.centerX() + 1.1, spot.y() + 0.9, spot.centerZ() + 1.3, spot.centerX(), spot.y() + 0.35, spot.centerZ(),
                "alms-03-rising-close");
        server.runCommand("tick unfreeze");
        context.waitFor(minecraft -> curse(minecraft).age() >= grabbedAge(minecraft) + AlmsCurse.RISE_TICKS + 1, 10);
        server.runCommand("tick freeze");
        context.waitTicks(2);
        server.runCommand("execute as @a at @s anchored eyes run tp @s ~ ~ ~ facing " + spot.centerX() + " " + (spot.y() + 0.6) + " " + spot.centerZ());
        context.waitTicks(2);
        context.takeScreenshot("alms-03-caught");
        int drawn = context.computeOnClient(minecraft -> curse(minecraft).handsDrawn());
        expect(drawn > 0, "Expected the hand drawn once it came up");
        CurseViews.view(context, server, spot.centerX() + 1.1, spot.y() + 0.9, spot.centerZ() + 1.3, spot.centerX(), spot.y() + 0.35, spot.centerZ(),
                "alms-03-caught-close");
        server.runCommand("tick unfreeze");
        context.waitFor(minecraft -> curse(minecraft).age() >= grabbedAge(minecraft) + AlmsCurse.RISE_TICKS + AlmsCurse.CLOSE_TICKS + 3, 10);
        server.runCommand("tick freeze");
        context.waitTicks(2);
        context.takeScreenshot("alms-04-dragged");
        server.runCommand("tick unfreeze");

        context.waitFor(minecraft -> curse(minecraft) == null, 60);
        carried = context.computeOnClient(minecraft -> minecraft.player.getInventory().countItem(Items.DIAMOND_SWORD));
        expect(carried == 1, "Expected the player's own sword still carried after the hand took the copy");
        waitFor(context, server, 20, "Expected the client's word to end the bait curse on the server", minecraft -> Curses.running(player(minecraft)) == null);
    }

    private static int grabbedAge(Minecraft minecraft)
    {
        // Grabbed on the tick the player came within reach, which the test waited for a tick or so before
        return curse(minecraft).age() - curse(minecraft).sinceGrabbed();
    }

    private static @Nullable AlmsCurse curse(Minecraft minecraft)
    {
        return CurseViews.curse(minecraft, AlmsCurse.class);
    }
}
