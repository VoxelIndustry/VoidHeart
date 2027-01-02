package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.client.render.conquest.WarTables;
import net.voxelindustry.voidheart.common.content.conquest.ConquestContent;
import net.voxelindustry.voidheart.common.content.conquest.lens.Wars;
import net.voxelindustry.voidheart.common.content.conquest.war.WarSight;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import net.voxelindustry.voidheart.common.content.oculus.OculusTableStructure;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * An Oculus Table takes a Dominion Lens by hand, and a war started by command is shown on it as a living land: its client is told of the war, raises the
 * same land and follows it as it goes. Takes pictures of the land from beside, near and above as it is being taken, by night and by day.
 */
public class ConquestWarClientTest implements FabricClientGameTest
{
    private static final int      Y          = FLAT_FEET;
    private static final BlockPos TABLE      = new BlockPos(0, Y, 0);
    private static final double   MIDDLE     = 0.5;
    private static final double   TOP        = Y + 0.6;
    private static final int      SHOWN_WAIT = 1200;
    private static final int      WIDE       = 1280;
    private static final int      HIGH       = 720;
    private static final int      TIMED      = 200;
    /** Minutes into the war pictures of the whole land are taken at. */
    private static final int[]    COURSE     = { 5, 20, 60 };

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
                server.runCommand("gamemode survival @a");
                server.runCommand("fill -9 " + FLAT_GROUND + " -9 9 " + FLAT_GROUND + " 9 voidheart:voidstone_bricks");
                server.runCommand("fill -1 " + Y + " -1 1 " + Y + " 1 voidheart:oculus_table");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);

                lens(context, server);
                hears(context, server);
                war(context, server);
            }
            finally
            {
                server.runOnServer(minecraft -> Wars.clear());
                restoreClient(context, server, saved);
            }
        }
    }

    private static void lens(ClientGameTestContext context, TestServerContext server)
    {
        tp(server, MIDDLE, Y, 3.5);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            for (int x = -1; x <= 1; x++)
                for (int z = -1; z <= 1; z++)
                    OculusTableStructure.getTile(minecraft.overworld(), TABLE.offset(x, 0, z)).setOwner(Optional.of(player.getUUID()));
            player.getInventory().setItem(0, new ItemStack(ConquestContent.DOMINION_LENS));
            player.getInventory().setSelectedSlot(0);
            useOn(player, TABLE);
            expect(OculusTableStructure.getTile(minecraft.overworld(), TABLE).getView().dominion(), "The lens should be set in the table");
            expect(player.getMainHandItem().isEmpty(), "Setting it should spend it");
        });
        server.runCommand("gamemode creative @a");
        context.waitTicks(60);
        shot(context, server, "floor-beside", 0.5, 0.3, 3.1, MIDDLE, TOP, MIDDLE);
    }

    /** What a war does is heard over its table as it goes on, but not what went on meanwhile when it is next looked at. */
    private static void hears(ClientGameTestContext context, TestServerContext server)
    {
        var sounds = List.of(VoidHeartSounds.CONQUEST_TAKEN, VoidHeartSounds.CONQUEST_LOST, VoidHeartSounds.CONQUEST_FALLEN);
        try (var heard = HeardSounds.listen(context, sounds))
        {
            server.runCommand("execute as @a run voidheart conquest war start middling 1 verdant feudal strong");
            shown(context);
            heard.forget();
            server.runCommand("execute as @a run voidheart conquest war skip 10");
            follows(context, server);
            expect(heard.pitches(VoidHeartSounds.CONQUEST_TAKEN).isEmpty(), "Land taken while nobody followed the war should not be heard after");
            server.runCommand("execute as @a run voidheart conquest war pace 20");
            heard.waitFor(VoidHeartSounds.CONQUEST_TAKEN, 1500, "Land was taken unheard");
            server.runCommand("execute as @a run voidheart conquest war storm");
            heard.waitFor(VoidHeartSounds.CONQUEST_FALLEN, 1500, "A squad fell unheard");
            heard.waitFor(VoidHeartSounds.CONQUEST_LOST, 1500, "Land was lost unheard");
        }
        server.runCommand("execute as @a run voidheart conquest war stop");
        context.waitFor(minecraft -> WarTables.describe(anchor()).startsWith("no war"), SHOWN_WAIT);
    }

    private static void war(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("execute as @a run voidheart conquest war start middling 1 verdant feudal strong");
        server.runCommand("execute as @a run voidheart conquest war skip 5");
        shown(context);
        int minute = 5;
        for (int at : COURSE)
        {
            if (at > minute)
                server.runCommand("execute as @a run voidheart conquest war skip " + (at - minute));
            minute = at;
            follows(context, server);
            context.waitTicks(160);
            shot(context, server, "course-" + at, 0.5, 0.75, 2.2, MIDDLE, TOP, MIDDLE + 0.1);
        }
        sweep(context, server);
        shot(context, server, "hour-beside", 0.5, 0, 3.1, MIDDLE, TOP, MIDDLE);
        shot(context, server, "hour-corner", 2.9, 0.2, 2.6, MIDDLE, TOP, MIDDLE);
        shot(context, server, "hour-over", 0.5, 1.2, 2.2, MIDDLE, TOP, MIDDLE + 0.1);
        shot(context, server, "hour-top", 0.5, 1.6, 0.9, MIDDLE, TOP, MIDDLE);
        shot(context, server, "hour-near", 0.9, -0.3, 1.7, 0.4, TOP, 0.5);
        closeUps(context, server);
        freezeTime(server, "noon");
        shot(context, server, "hour-day", 0.5, 0.2, 3.1, MIDDLE, TOP, MIDDLE);
        worlds(context, server);
    }

    /** A war in each of the other lands, the last over the largest world there is, which is timed. */
    private static void worlds(ClientGameTestContext context, TestServerContext server)
    {
        freezeTime(server, "midnight");
        for (var world : List.of("middling 5 arid machines", "small 6 frozen wilds", "middling 7 volcanic giants", "middling 8 drowned holy",
                "grand 9 highland feudal"))
        {
            server.runCommand("execute as @a run voidheart conquest war start " + world);
            server.runCommand("execute as @a run voidheart conquest war skip 60");
            context.waitTicks(20);
            shown(context);
            String name = world.replace(' ', '-');
            shot(context, server, name + "-over", 0.5, 0.75, 2.2, MIDDLE, TOP, MIDDLE + 0.1);
            shot(context, server, name + "-near", 0.7, -0.3, 1.9, 0.4, TOP, 0.4);
        }
        long shown = timed(context);
        server.runCommand("execute as @a run voidheart conquest war stop");
        context.waitFor(minecraft -> WarTables.describe(anchor()).startsWith("no war"), SHOWN_WAIT);
        long bare = timed(context);
        takenBack(server);
        VoidHeart.LOGGER.info("CONQUEST a frame of the largest war took " + shown + " us, one without it " + bare + " us");
    }

    private static void takenBack(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setGameMode(GameType.SURVIVAL);
            player.setShiftKeyDown(true);
            useOn(player, TABLE);
            player.setShiftKeyDown(false);
            expect(!OculusTableStructure.getTile(minecraft.overworld(), TABLE).getView().dominion(), "Sneaking with an empty hand should take the lens back");
            expect(player.getInventory().contains(new ItemStack(ConquestContent.DOMINION_LENS)), "The lens should be given back");
        });
    }

    private static long timed(ClientGameTestContext context)
    {
        long from = System.nanoTime();
        context.waitTicks(TIMED);
        return (System.nanoTime() - from) / 1000 / TIMED;
    }

    /** The nearest thing to a fight, to a column on the road and to the landing, from as close as a player can lean. */
    private static void closeUps(ClientGameTestContext context, TestServerContext server)
    {
        var sight = server.computeOnServer(minecraft -> WarSight.of(Wars.of(player(minecraft).getUUID()).war()));
        int landing = WorldPlan.of(sight.spec()).landing();
        int fight = IntStream.range(0, sight.fields().size()).filter(index -> sight.fields().get(index).fought()).findFirst().orElse(landing);
        int column = sight.hosts().stream().filter(WarSight.Host::marching).mapToInt(WarSight.Host::at).findFirst().orElse(landing);
        lean(context, server, "close-landing", landing);
        lean(context, server, "close-fight", fight);
        lean(context, server, "close-column", column);
    }

    private static void lean(ClientGameTestContext context, TestServerContext server, String name, int territory)
    {
        var at = context.computeOnClient(minecraft -> WarTables.standing(anchor(), territory));
        shot(context, server, name, at.x + 0.15, at.y - Y + 0.42 - 1.62, at.z + 0.55, at.x, at.y, at.z);
    }

    /** The table's land has heard of the war as it stands on the server. */
    private static void follows(ClientGameTestContext context, TestServerContext server)
    {
        int second = server.computeOnServer(minecraft -> Wars.of(player(minecraft).getUUID()).war().second());
        waitForClient(context, SHOWN_WAIT, "The table should hear of the war at second " + second, minecraft -> WarTables.second(anchor()) >= second);
    }

    private static void sweep(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("tick freeze");
        for (int step = 0; step < 6; step++)
            shot(context, server, "sweep-" + step, 0.7 + step * 0.03, -0.3, 1.8 - step * 0.02, 0.4, TOP, 0.4);
        server.runCommand("tick unfreeze");
    }

    private static void shown(ClientGameTestContext context)
    {
        try
        {
            context.waitFor(minecraft -> WarTables.describe(anchor()).contains("land shown"), SHOWN_WAIT);
        }
        catch (AssertionError missing)
        {
            throw new AssertionError("The war's land should be shown, found " + context.computeOnClient(minecraft -> WarTables.describe(anchor())), missing);
        }
        context.waitTicks(60);
    }

    private static BlockPos anchor()
    {
        return TABLE.offset(-1, 0, -1);
    }

    private static void shot(ClientGameTestContext context, TestServerContext server, String name, double x, double up, double z, double atX, double atY,
            double atZ)
    {
        aimFrom(context, server, x, Y + up, z, atX, atY, atZ, 6);
        context.takeScreenshot(TestScreenshotOptions.of("conquest-" + name).withSize(WIDE, HIGH));
    }
}
