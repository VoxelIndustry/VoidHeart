package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.LidBlockEntity;
import net.voxelindustry.voidheart.client.curse.CurseHooks;
import net.voxelindustry.voidheart.client.curse.TabernacleCurse;
import net.voxelindustry.voidheart.common.curse.CurseKind;
import net.voxelindustry.voidheart.common.curse.Curses;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Two chests either side of the player's view: one cracks its lid with eyes in the gap and snaps shut when looked at, then the other does, a chest
 * opened meanwhile shows teeth over its slots, and the curse ends on both sides after its last peek.
 */
public class TabernacleClientTest implements FabricClientGameTest
{
    private static final BlockPos LEFT  = new BlockPos(-4, FLAT_FEET, -4);
    private static final BlockPos RIGHT = new BlockPos(4, FLAT_FEET, -4);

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
            server.runCommand("setblock " + LEFT.getX() + " " + LEFT.getY() + " " + LEFT.getZ() + " chest[facing=south]");
            server.runCommand("setblock " + RIGHT.getX() + " " + RIGHT.getY() + " " + RIGHT.getZ() + " chest[facing=south]");
            for (var chest : new BlockPos[] { LEFT, RIGHT })
                server.runCommand("item replace block " + chest.getX() + " " + chest.getY() + " " + chest.getZ() + " container.4 with bread 3");
            lookNorth(server);
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            hideGui(context, true);
            context.waitTicks(20);

            testPlaysOut(context, server);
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
        server.runCommand("voidheart curse trigger tabernacle @a");
        context.waitTicks(3);
        expectRunning(server, CurseKind.TABERNACLE, "the chest curse");

        context.waitFor(minecraft -> curse(minecraft) != null && curse(minecraft).peeking() != null, TabernacleCurse.FIRST_PEEK + 60);
        var first = context.computeOnClient(minecraft -> curse(minecraft).peeking());
        context.waitTicks(TabernacleCurse.RISE_TICKS + 4);
        float lid = context.computeOnClient(minecraft -> CurseHooks.chestLid(first, 0));
        expect(lid > 0, "Expected the peeking chest's lid raised for this client");
        float real = context.computeOnClient(minecraft -> ((LidBlockEntity) minecraft.level.getBlockEntity(first)).getOpenNess(1));
        expect(real == 0, "Expected the chest itself still shut, it stands open " + real);
        context.takeScreenshot("tabernacle-01-edge-of-view");
        var eyes = context.computeOnClient(minecraft -> curse(minecraft).eyes());
        CurseViews.view(context, server, eyes.x, eyes.y + 0.35, eyes.z + 1.3, eyes.x, eyes.y, eyes.z, "tabernacle-02-gap");
        CurseViews.view(context, server, eyes.x + 1.6, eyes.y + 1.1, eyes.z + 2.4, eyes.x, eyes.y, eyes.z, "tabernacle-03-gap-above");

        expect(context.computeOnClient(minecraft -> curse(minecraft).snaps()) == 0, "Expected the close views to leave the lid raised");
        // Looked at, it snaps shut
        server.runCommand("execute anchored eyes run tp @a 0.5 " + FLAT_FEET + " 0.5 facing " + eyes.x + " " + eyes.y + " " + eyes.z);
        context.waitFor(minecraft -> curse(minecraft).snaps() == 1, 20);
        context.waitTicks(4);
        float shut = context.computeOnClient(minecraft -> CurseHooks.chestLid(first, 0));
        expect(shut == 0, "Expected the lid shut after the stare, it stands at " + shut);

        // Then another chest peeks
        lookNorth(server);
        context.waitFor(minecraft -> curse(minecraft).peeking() != null, 260);
        var second = context.computeOnClient(minecraft -> curse(minecraft).peeking());
        expect(!second.equals(first), "Expected the other chest to peek next, " + first + " peeked twice");

        // Opening a chest shows teeth over its slots
        server.runCommand("execute anchored eyes run tp @a " + (second.getX() + 0.5) + " " + FLAT_FEET + " " + (second.getZ() + 2.5) + " facing "
                + (second.getX() + 0.5) + " " + (second.getY() + 0.5) + " " + (second.getZ() + 0.5));
        context.waitFor(minecraft -> curse(minecraft).snaps() == 2, 20);
        context.runOnClient(minecraft -> curse(minecraft).holdTeeth(true));
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitFor(minecraft -> minecraft.gui.screen() instanceof ContainerScreen, 20);
        int flashes = context.computeOnClient(minecraft -> curse(minecraft).flashes());
        expect(flashes == 1, "Expected teeth shown once on opening the chest, shown " + flashes);
        context.waitTicks(2);
        context.takeScreenshot("tabernacle-04-teeth");
        context.runOnClient(minecraft -> curse(minecraft).holdTeeth(false));
        context.waitTicks(2);
        context.takeScreenshot("tabernacle-05-slots-again");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitFor(minecraft -> minecraft.gui.screen() == null, 20);

        // The last peek, then the curse lets go on both sides
        lookNorth(server);
        context.waitFor(minecraft -> curse(minecraft) == null || curse(minecraft).peeks() == TabernacleCurse.PEEKS && curse(minecraft).peeking() != null,
                300);
        var third = context.computeOnClient(minecraft -> curse(minecraft) == null ? null : curse(minecraft).eyes());
        expect(third != null, "Expected a third peek");
        server.runCommand("execute anchored eyes run tp @a 0.5 " + FLAT_FEET + " 0.5 facing " + third.x + " " + third.y + " " + third.z);
        context.waitFor(minecraft -> curse(minecraft) == null, 120);
        waitFor(context, server, 20, "Expected the client's word to end the chest curse on the server", minecraft -> Curses.running(player(minecraft)) == null);
    }

    private static void lookNorth(TestServerContext server)
    {
        server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 180 15");
    }

    private static @Nullable TabernacleCurse curse(Minecraft minecraft)
    {
        return CurseViews.curse(minecraft, TabernacleCurse.class);
    }
}
