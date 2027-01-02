package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.voxelindustry.voidheart.client.render.conquest.LastDescent;
import net.voxelindustry.voidheart.client.render.conquest.WarTables;
import net.voxelindustry.voidheart.client.render.conquest.last.LastWay;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;
import static net.voxelindustry.voidheart.gametest.LastSceneKit.*;

/** Captures the last scene, from the speck under a table to the way back up, held at each of its moments, and with {@code LAST_SCENE_FILM=true} every other tick. */
public class LastSceneLookClientTest implements FabricClientGameTest
{
    private static final int   WIDE = 1600, HIGH = 900, FILM_WIDE = 1280, FILM_HIGH = 720;
    private static final int[] HELD = { -84, -74, -64, -56, -51, -48, -36, -24, -12, 0, 12, 30, 90, 150, 240, 300, 410, 425, 480, 545, 575, 590, 610 };
    private static final int   DIMS = 40;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            var saved = saveClient(context);
            try
            {
                world.getConnection().waitForChunksRender();
                build(context, server);
                resize(context, WIDE, HIGH, 3);
                hideGui(context, true);
                context.waitTicks(200);
                nears(context, server);
                goesDark(context, server);
                if (Boolean.parseBoolean(System.getenv("LAST_SCENE_FILM")))
                    film(context);
                else
                {
                    held(context);
                    everyWorld(context, server);
                }
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void nears(ClientGameTestContext context, TestServerContext server)
    {
        aimFrom(context, server, STANDS.x, STANDS.y, STANDS.z, -0.4, Y + 0.7, 1.7, 8);
        for (int hauls = 2; hauls <= 6; hauls += hauls == 3 ? 2 : 1)
        {
            last(server, "hauls " + hauls);
            context.waitTicks(160);
            context.takeScreenshot("speck-" + hauls);
        }
        stand(context, server);
    }

    private static void goesDark(ClientGameTestContext context, TestServerContext server)
    {
        last(server, "call");
        waitForClient(context, 100, "The table should begin to go dark", minecraft -> WarTables.dark(ANCHOR) > 0);
        for (int tick = 0; tick <= DIMS; tick += 8)
        {
            context.takeScreenshot("dims-" + tick);
            context.waitTicks(5);
        }
        waitUntilDark(context);
        context.takeScreenshot("dark-stands");
        from(context, server, "dark-corner", 3.2, 2.9, 0.5);
        from(context, server, "dark-other-side", 0.5, -2.1, 0.5);
        from(context, server, "dark-near", 0.5, 2.35, 0.6);
        freezeTime(server, "noon");
        from(context, server, "dark-by-day", 0.5, 3.1, 0.5);
        freezeTime(server, "midnight");
        stand(context, server);
    }

    private static void from(ClientGameTestContext context, TestServerContext server, String name, double x, double z, double lookZ)
    {
        aimFrom(context, server, x, Y, z, 0.5, Y + 0.7, lookZ, 8);
        context.takeScreenshot(name);
    }

    private static void begin(ClientGameTestContext context)
    {
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(2);
        long from = System.nanoTime();
        context.waitFor(minecraft -> screen(minecraft).ready(), 20 * 600);
        System.out.println("LAST laid in " + (System.nanoTime() - from) / 1_000_000 + " ms");
    }

    private static void held(ClientGameTestContext context)
    {
        begin(context);
        for (int at : HELD)
        {
            context.runOnClient(minecraft -> screen(minecraft).holdAt(at, false));
            context.waitTicks(2);
            context.takeScreenshot("last-" + (at - LastWay.FROM));
        }
        context.runOnClient(minecraft -> screen(minecraft).holdAt(LastWay.ENDS - 4, true));
        waitForClient(context, 20, "It should end by itself", minecraft -> minecraft.gui.screen() == null);
        for (int rises = 0; LastDescent.leaning() && rises < LastWay.RISES; rises += 6)
        {
            context.takeScreenshot("rises-" + rises);
            context.waitTicks(4);
        }
        context.waitTicks(60);
        context.takeScreenshot("lit-again");
    }

    /** The seat with a globe everywhere one can be set. */
    private static void everyWorld(ClientGameTestContext context, TestServerContext server)
    {
        last(server, "hauls 9 true");
        last(server, "call");
        waitUntilDark(context);
        begin(context);
        context.runOnClient(minecraft -> screen(minecraft).holdAt(LastWay.SAYS - 1, false));
        context.waitTicks(2);
        context.takeScreenshot("nine-worlds");
        context.runOnClient(minecraft -> minecraft.gui.screen().onClose());
    }

    private static void film(ClientGameTestContext context)
    {
        resize(context, FILM_WIDE, FILM_HIGH, 1);
        context.waitTicks(20);
        begin(context);
        for (int tick = LastWay.FROM; tick < LastWay.ENDS; tick += 2)
        {
            int at = tick;
            context.runOnClient(minecraft -> screen(minecraft).holdAt(at, false));
            context.waitTick();
            context.takeScreenshot("film-" + (at - LastWay.FROM));
        }
        context.runOnClient(minecraft -> screen(minecraft).holdAt(LastWay.ENDS - 1, true));
        for (int tick = 0; tick < LastWay.RISES + 16; tick += 2)
        {
            context.waitTick();
            context.takeScreenshot("film-" + (LastWay.ENDS - LastWay.FROM + tick));
        }
    }
}
