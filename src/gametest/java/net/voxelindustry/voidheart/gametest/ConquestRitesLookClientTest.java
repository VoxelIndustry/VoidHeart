package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.client.render.conquest.WarTables;
import net.voxelindustry.voidheart.common.content.conquest.ConquestContent;
import net.voxelindustry.voidheart.common.content.conquest.lens.Wars;
import net.voxelindustry.voidheart.common.content.conquest.war.Aid;
import net.voxelindustry.voidheart.common.content.conquest.war.WarSight;
import net.voxelindustry.voidheart.common.content.conquest.world.Site;
import net.voxelindustry.voidheart.common.content.oculus.OculusTableStructure;

import java.util.Locale;
import java.util.Optional;
import java.util.stream.IntStream;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/** Takes pictures of each rite poured on a land being fought over: falling, spreading, whole from near and across the room, waning, and what it leaves. */
public class ConquestRitesLookClientTest implements FabricClientGameTest
{
    private static final int      Y          = FLAT_FEET;
    private static final BlockPos TABLE      = new BlockPos(0, Y, 0);
    private static final BlockPos ANCHOR     = TABLE.offset(-1, 0, -1);
    private static final double   TOP        = Y + 0.6;
    private static final int      SHOWN_WAIT = 1200;
    private static final int      WIDE       = 1280;
    private static final int      HIGH       = 720;
    private static final int      TIMED      = 100;
    private static final int      SEED       = 2;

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
                freezeTime(server, "midnight");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode creative @a");
                server.runCommand("fill -9 " + FLAT_GROUND + " -9 9 " + FLAT_GROUND + " 9 voidheart:voidstone_bricks");
                server.runCommand("fill -1 " + Y + " -1 1 " + Y + " 1 voidheart:oculus_table");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);
                server.runOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    for (int x = -1; x <= 1; x++)
                        for (int z = -1; z <= 1; z++)
                            OculusTableStructure.getTile(minecraft.overworld(), TABLE.offset(x, 0, z)).setOwner(Optional.of(player.getUUID()));
                    player.getInventory().setItem(0, new ItemStack(ConquestContent.DOMINION_LENS));
                    player.getInventory().setSelectedSlot(0);
                    useOn(player, TABLE);
                    player.getInventory().setItem(0, ItemStack.EMPTY);
                });
                for (var aid : Aid.values())
                    rite(context, server, aid);
                together(context, server);
            }
            finally
            {
                server.runOnServer(minecraft -> Wars.clear());
                restoreClient(context, server, saved);
            }
        }
    }

    /** The same war each time, up to a fight over a village on dry land in the near half of the table. */
    private static int fight(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("execute as @a run voidheart conquest war start middling " + SEED + " verdant feudal strong");
        int fought = server.computeOnServer(ConquestRitesLookClientTest::village);
        waitForClient(context, SHOWN_WAIT, "The war should be shown", minecraft -> WarTables.describe(ANCHOR).contains("land shown") && WarTables.second(ANCHOR) >= 30 * 60);
        context.waitTicks(80);
        return fought;
    }

    private static int village(MinecraftServer minecraft)
    {
        var player = player(minecraft).getUUID();
        var waged = Wars.of(player);
        var plan = waged.war().plan();
        Wars.run(minecraft, waged, 30 * 60);
        for (int turn = 0; turn < 200; turn++)
        {
            var fields = WarSight.of(waged.war()).fields();
            int at = IntStream.range(0, fields.size()).filter(territory -> fields.get(territory).fought() && plan.territory(territory).site() == Site.SETTLEMENT
                    && !plan.territory(territory).ground().wet() && plan.territory(territory).z() > plan.span() / 2).findFirst().orElse(-1);
            if (at >= 0)
                return at;
            Wars.run(minecraft, waged, 5);
        }
        throw new AssertionError("Nobody fights over a village in that war: another seed is needed");
    }

    private static void rite(ClientGameTestContext context, TestServerContext server, Aid aid)
    {
        int on = fight(context, server);
        String name = aid.name().toLowerCase(Locale.ROOT);
        lean(context, server, on);
        shot(context, name + "-0-before");
        server.runCommand("execute as @a run voidheart conquest rite cast " + name + " " + on);
        waitForClient(context, SHOWN_WAIT, "The table should hear of " + name, minecraft -> WarTables.poured(ANCHOR, on) == aid);
        context.waitTicks(4);
        shot(context, name + "-1-falls");
        context.waitTicks(14);
        shot(context, name + "-2-spreads");
        context.waitTicks(10);
        shot(context, name + "-3-spreading");
        context.waitTicks(100);
        shot(context, name + "-4-whole");
        aimFrom(context, server, 0.5, Y + 0.2, 2.8, 0.5, TOP, 0.5, 6);
        shot(context, name + "-5-beside");
        aimFrom(context, server, 0.5, Y, 5.5, 0.5, TOP, 0.5, 6);
        shot(context, name + "-6-across");
        lean(context, server, on);
        left(server, on, 3);
        context.waitTicks(24);
        shot(context, name + "-7-wanes");
        left(server, on, 0);
        context.waitTicks(40);
        shot(context, name + "-8-scar");
    }

    /** Lets a rite run until it works for so many seconds more. */
    private static void left(TestServerContext server, int territory, int seconds)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft).getUUID();
            var waged = Wars.of(player);
            WarSight.of(waged.war()).fields().get(territory).rite().ifPresent(rite -> Wars.run(minecraft, waged, Math.max(0, rite.left() - seconds)));
        });
    }

    /** Every rite at once, a shroud and a burning wood among them, and what they cost a frame. */
    private static void together(ClientGameTestContext context, TestServerContext server)
    {
        fight(context, server);
        aimFrom(context, server, 0.5, Y + 0.75, 2.2, 0.5, TOP, 0.6, 6);
        long bare = timed(context);
        for (var aid : Aid.values())
            server.runCommand("execute as @a run voidheart conquest rite cast " + aid.name().toLowerCase(Locale.ROOT));
        context.waitTicks(80);
        shot(context, "together");
        long poured = timed(context);
        VoidHeart.LOGGER.info("CONQUEST a frame with six rites took " + poured + " us, one without " + bare + " us");
        server.runCommand("tick freeze");
        for (int step = 0; step < 6; step++)
        {
            aimFrom(context, server, 0.7 + step * 0.03, Y - 0.3, 1.8 - step * 0.02, 0.4, TOP, 0.4, 3);
            shot(context, "sweep-" + step);
        }
        server.runCommand("tick unfreeze");
        freezeTime(server, "noon");
        aimFrom(context, server, 0.5, Y + 0.2, 2.8, 0.5, TOP, 0.5, 6);
        shot(context, "together-day");
        freezeTime(server, "midnight");
    }

    private static long timed(ClientGameTestContext context)
    {
        long from = System.nanoTime();
        context.waitTicks(TIMED);
        return (System.nanoTime() - from) / 1000 / TIMED;
    }

    private static void lean(ClientGameTestContext context, TestServerContext server, int territory)
    {
        var at = context.computeOnClient(minecraft -> WarTables.standing(ANCHOR, territory));
        aimFrom(context, server, at.x + 0.12, at.y + 0.5 - 1.62, at.z + 0.42, at.x, at.y + 0.06, at.z, 6);
    }

    private static void shot(ClientGameTestContext context, String name)
    {
        context.takeScreenshot(TestScreenshotOptions.of("conquest-rites-" + name).withSize(WIDE, HIGH));
    }
}
