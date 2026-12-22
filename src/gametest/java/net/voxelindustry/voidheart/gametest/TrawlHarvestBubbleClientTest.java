package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.content.trawler.TrawlBalance;
import net.voxelindustry.voidheart.common.content.trawler.TrawlHauls;
import net.voxelindustry.voidheart.common.content.trawler.TrawlerCrownTile;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;
import static net.voxelindustry.voidheart.gametest.TrawlVisitKit.*;

/**
 * A harvest shows the hauled dungeon in small inside its bubble, breaking up as the harvest runs: the client is sent the dungeon once and counts the ticks
 * itself, and each theme and moment is captured for review, with the trawler's legs from the ground.
 */
public class TrawlHarvestBubbleClientTest implements FabricClientGameTest
{
    private static final String[] THEMES  = { "cathedral", "forest", "salt_pits", "monastery", "theatre", "mycosis" };
    /** The first theme is watched through its whole harvest, at these shares of it. */
    private static final int[]    MOMENTS = { 8, 20, 45, 70, 90, 97 };
    /** Close enough to read the rooms from between two legs. */
    private static final int      ZOOMED_FOV = 32;
    private static final int      SWEEP_STEPS = 6;
    /** How far the client's count may stray from the server's, in ticks. */
    private static final int      DRIFT   = 5;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            try
            {
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("gamerule show_advancement_messages false");
                server.runCommand("difficulty peaceful");
                server.runCommand("gamemode creative @a");
                context.waitTicks(20);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                server.runOnServer(TrawlVisitKit::buildTrawler);
                waitFor(context, server, 200, "the trawler should form over its armillary", minecraft -> crown(minecraft).isFormed());
                hideGui(context, true);

                aimFrom(context, server, CORE.getX() + 6.5, CORE.getY(), CORE.getZ() + 8.5, CORE.getX() + 0.5, CORE.getY() + 3, CORE.getZ() + 0.5, 20);
                shot(context, "trawler-legs");
                aimFrom(context, server, CORE.getX() + 0.5, CORE.getY(), CORE.getZ() + 9.5, CORE.getX() + 0.5, CORE.getY() + 3, CORE.getZ() + 0.5, 5);
                shot(context, "trawler-legs-front");
                aimFrom(context, server, CORE.getX() + 5.5, CORE.getY() + 2.6, CORE.getZ() + 5.5, CORE.getX() + 1.5, CORE.getY() + 3.6, CORE.getZ() + 1.5, 5);
                shot(context, "trawler-leg-head");

                int fov = context.computeOnClient(minecraft -> minecraft.options.fov().get());
                context.runOnClient(minecraft -> minecraft.options.fov().set(ZOOMED_FOV));
                try
                {
                    for (int i = 0; i < THEMES.length; i++)
                        watch(context, server, THEMES[i], i == 0);
                }
                finally
                {
                    context.runOnClient(minecraft -> minecraft.options.fov().set(fov));
                }
                hideGui(context, false);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void watch(ClientGameTestContext context, TestServerContext server, String theme, boolean whole)
    {
        // Between two legs
        aimFrom(context, server, CORE.getX() + 0.5, CORE.getY() + 1.3, CORE.getZ() + 3.3, CORE.getX() + 0.5, CORE.getY() + 2.5, CORE.getZ() + 0.5, 5);
        server.runCommand("execute as @p at @p run voidheart trawler harvest 1 " + theme);
        waitForClient(context, 60, "the client should be sent the hauled dungeon", minecraft -> clientCrown(minecraft).globeMiniature() != null);
        if (whole)
        {
            // The skin is translucent, so it is watched from a moving camera with all else still
            context.waitTicks(40);
            server.runCommand("tick freeze");
            for (int step = 0; step < SWEEP_STEPS; step++)
            {
                aimFrom(context, server, CORE.getX() + 0.5 + step * 0.06, CORE.getY() + 1.3, CORE.getZ() + 3.3, CORE.getX() + 0.5, CORE.getY() + 2.5, CORE.getZ() + 0.5, 2);
                shot(context, "trawl-harvest-sweep-" + step);
            }
            server.runCommand("tick unfreeze");
            for (int moment : MOMENTS)
            {
                waitForClient(context, TrawlBalance.HARVEST_TICKS, "the harvest should run on", minecraft ->
                        clientCrown(minecraft).globeDone() >= TrawlBalance.HARVEST_TICKS * moment / 100);
                int shown = context.computeOnClient(minecraft -> clientCrown(minecraft).globeDone());
                int done = server.computeOnServer(minecraft -> crown(minecraft).globeDone());
                expect(Math.abs(shown - done) <= DRIFT, "the client should count the harvest as the server does, shows " + shown + " of " + done);
                shot(context, "trawl-harvest-" + theme + "-" + moment);
            }
        }
        else
        {
            context.waitTicks(20);
            shot(context, "trawl-harvest-" + theme);
            context.waitTicks(TrawlBalance.HARVEST_TICKS / 3);
            shot(context, "trawl-harvest-" + theme + "-breaking");
        }
        server.runCommand("execute as @p at @p run voidheart trawler harvest finish");
        waitFor(context, server, 60, "the harvest should end", minecraft ->
        {
            crown(minecraft).clearContent();
            return TrawlHauls.get(minecraft).harvestAt(GlobalPos.of(Level.OVERWORLD, CROWN)) == null;
        });
        waitForClient(context, 60, "the bubble should be gone", minecraft -> clientCrown(minecraft).globeTheme() < 0 && clientCrown(minecraft).globeMiniature() == null);
    }

    private static TrawlerCrownTile crown(MinecraftServer minecraft)
    {
        return (TrawlerCrownTile) minecraft.overworld().getBlockEntity(CROWN);
    }

    private static TrawlerCrownTile clientCrown(Minecraft minecraft)
    {
        return (TrawlerCrownTile) minecraft.level.getBlockEntity(CROWN);
    }

    private static void shot(ClientGameTestContext context, String name)
    {
        context.takeScreenshot(TestScreenshotOptions.of(name).withSize(1280, 720));
    }
}
