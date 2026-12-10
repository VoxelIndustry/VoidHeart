package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.voxelindustry.voidheart.client.curse.CurseHooks;
import net.voxelindustry.voidheart.client.curse.RequiemCurse;
import net.voxelindustry.voidheart.common.curse.CurseKind;
import net.voxelindustry.voidheart.common.curse.CurseTimings;
import net.voxelindustry.voidheart.common.curse.Curses;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The health bar drains though nothing strikes, shows nothing for a while whatever happens, then fills back, the player's real health untouched by it.
 */
public class RequiemClientTest implements FabricClientGameTest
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
            server.runCommand("gamemode survival @a");
            server.runCommand("effect give @a saturation infinite 0 true");
            clearArea(server, 0);
            server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 180 10");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            hideGui(context, false);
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
        server.runCommand("voidheart curse trigger requiem @a");
        context.waitTicks(3);
        expectRunning(server, CurseKind.REQUIEM, "the heart curse");

        waitAge(context, RequiemCurse.HEART_EVERY * 3 + 2);
        expect(shown(context) == 14, "Expected three hearts gone from the bar, it shows " + shown(context));
        expect(server.computeOnServer(minecraft -> player(minecraft).getHealth()) == 20, "Expected the real health untouched");
        context.takeScreenshot("requiem-01-draining");

        waitAge(context, RequiemCurse.HEART_EVERY * 10 + 20);
        expect(shown(context) == 0, "Expected the bar empty, it shows " + shown(context));
        context.takeScreenshot("requiem-02-empty");

        server.runOnServer(minecraft -> player(minecraft).hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().generic(), 5));
        context.waitTicks(5);
        float real = context.computeOnClient(minecraft -> minecraft.player.getHealth());
        expect(real == 15, "Expected the real blow to land, the player holds " + real);
        expect(shown(context) == 0, "Expected the blow to show nothing on the emptied bar, it shows " + shown(context));
        context.takeScreenshot("requiem-03-blow-unseen");

        waitAge(context, RequiemCurse.REFILL_AT + 8);
        // Read together, so the curse can't move on between them
        float[] refill = context.computeOnClient(minecraft -> new float[] { curse(minecraft).age(), minecraft.player.getHealth(),
                CurseHooks.shownHealth(minecraft.player.getHealth()) });
        float expected = Math.min(refill[1], refill[0] - RequiemCurse.REFILL_AT);
        expect(refill[2] == expected, "Expected the bar refilling to " + expected + " at age " + refill[0] + ", it shows " + refill[2]);
        context.takeScreenshot("requiem-04-refilling");
        context.waitFor(minecraft -> curse(minecraft) == null, CurseTimings.REQUIEM_TICKS);
        float after = context.computeOnClient(minecraft -> minecraft.player.getHealth());
        expect(shown(context) == after, "Expected the bar back to the real health of " + after + ", it shows " + shown(context));
        context.takeScreenshot("requiem-05-back");
        waitFor(context, server, 40, "Expected the server to let go of the heart curse", minecraft -> Curses.running(player(minecraft)) == null);
        server.runOnServer(GameTestKit::heal);
    }

    private static float shown(ClientGameTestContext context)
    {
        return context.computeOnClient(minecraft -> CurseHooks.shownHealth(minecraft.player.getHealth()));
    }

    private static void waitAge(ClientGameTestContext context, int age)
    {
        context.waitFor(minecraft -> curse(minecraft) != null && curse(minecraft).age() >= age, age + 40);
    }

    private static @Nullable RequiemCurse curse(Minecraft minecraft)
    {
        return CurseViews.curse(minecraft, RequiemCurse.class);
    }
}
