package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.render.conquest.WarTables;
import net.voxelindustry.voidheart.common.content.conquest.ConquestContent;
import net.voxelindustry.voidheart.common.content.conquest.lens.ReviewArmy;
import net.voxelindustry.voidheart.common.content.conquest.lens.Wars;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterState;
import net.voxelindustry.voidheart.common.content.conquest.war.War;
import net.voxelindustry.voidheart.common.content.conquest.war.WarBalance;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import net.voxelindustry.voidheart.common.content.oculus.OculusTableStructure;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * What a server full of conquest costs a tick, written to the log a thing at a time: lines at work, squads on the road, many wars at once and a table
 * showing one of them. Only a tick too long for the game's pace fails it.
 */
public class ConquestLoadClientTest implements FabricClientGameTest
{
    private static final int      Y      = FLAT_FEET, SETTLES = 200, TICKS = 400;
    private static final int      LINES  = 6, SQUADS = 6, WARS = 24, WARS_IN = 90;
    private static final BlockPos TABLE  = new BlockPos(0, Y, 0), ANCHOR = TABLE.offset(-1, 0, -1);
    private static final double   MOST   = 25;

    private static final List<Long> TOOK = Collections.synchronizedList(new ArrayList<>());
    private static volatile boolean timing;
    private static          long    started;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        ServerTickEvents.START_SERVER_TICK.register(_ -> started = System.nanoTime());
        ServerTickEvents.END_SERVER_TICK.register(_ ->
        {
            if (timing)
                TOOK.add(System.nanoTime() - started);
        });
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            try
            {
                freezeTime(server, "noon");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode creative @a");
                hideGui(context, true);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                table(server);
                watch(context, server);
                double bare = measure(context, "nothing");
                lines(context, server);
                measure(context, LINES + " lines");
                squads(context, server);
                measure(context, "and " + SQUADS + " squads on the road");
                wars(context, server);
                double all = measure(context, "and " + WARS + " wars, one on a table");
                shot(context, "conquest-load");
                full(context, server);
                measure(context, "leaning in on a grand world with room for no more");
                expect(all - bare < MOST, "All of it should leave a server room to spare, and takes " + (all - bare) + " ms a tick");
            }
            finally
            {
                server.runOnServer(_ -> Wars.clear());
                hideGui(context, false);
                restoreClient(context, server, saved);
            }
        }
    }

    private static void table(TestServerContext server)
    {
        server.runCommand("fill -1 " + Y + " -1 1 " + Y + " 1 voidheart:oculus_table");
        aimCamera(server, 0.5, Y, 4.5, 0.5, Y + 1, 0.5);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            for (int x = -1; x <= 1; x++)
                for (int z = -1; z <= 1; z++)
                    OculusTableStructure.getTile(minecraft.overworld(), TABLE.offset(x, 0, z)).setOwner(Optional.of(player.getUUID()));
            player.getInventory().setItem(0, new ItemStack(ConquestContent.DOMINION_LENS));
            player.getInventory().setSelectedSlot(0);
            useOn(player, TABLE);
        });
    }

    private static void watch(ClientGameTestContext context, TestServerContext server)
    {
        tpFlying(server, 0.5, Y + 9, -11);
        aimCamera(server, 0.5, Y + 9, -11, 0.5, Y, 12);
        context.waitTicks(SETTLES);
    }

    private static void lines(ClientGameTestContext context, TestServerContext server)
    {
        for (int line = 0; line < LINES; line++)
        {
            aimCamera(server, -18.5, Y, 8.5 + line * 9, -18.5, Y + 1.6, 60 + line * 9);
            context.waitTicks(4);
            server.runCommand("execute as @a at @s run voidheart conquest line lay medium flesh claws+horns+legs beast");
        }
        watch(context, server);
        context.waitTicks(SETTLES * 4);
    }

    private static void squads(ClientGameTestContext context, TestServerContext server)
    {
        for (int squad = 0; squad < SQUADS; squad++)
        {
            aimCamera(server, 8.5 + squad * 10, Y, 2.5, 8.5 + squad * 10, Y + 1.6, 60);
            context.waitTicks(4);
            server.runCommand("execute as @a at @s run voidheart conquest muster raise 12 medium flesh claws+horns+legs beast");
            server.runCommand("execute as @a at @s run voidheart conquest muster road 120");
        }
        watch(context, server);
        waitFor(context, server, 2400, "Every squad should be on the road",
                minecraft -> MusterState.of(minecraft.overworld()).squads().stream().filter(squad -> squad.toString().contains("MARCHING")).count() >= SQUADS);
    }

    private static void wars(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var owner = player(minecraft).getUUID();
            for (int war = 0; war < WARS; war++)
            {
                var spec = WorldSpec.of(war + 1, WorldSize.GRAND);
                var waged = war == 0 ? Wars.start(owner, spec, ReviewArmy.strong()) : Wars.startBeside(owner, spec, ReviewArmy.strong());
                Wars.run(minecraft, waged, WARS_IN * 60);
            }
            expect(Wars.allOf(owner).stream().filter(waged -> waged.war().outcome() == War.Outcome.FOUGHT).count() >= WARS / 2, "Most of the wars should still be fought");
        });
        context.waitFor(minecraft -> WarTables.describe(ANCHOR).contains("land shown"), 1200);
        context.waitTicks(SETTLES);
    }

    /** The war on the table fought by as many small bodies as its world has room for, seen from close by. */
    private static void full(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var owner = player(minecraft).getUUID();
            var waged = Wars.start(owner, WorldSpec.of(7, WorldSize.GRAND), ReviewArmy.mixed());
            var small = ReviewArmy.mixed().scores().stream().filter(score -> score.bodies().getFirst().width() == 1).toList().getLast();
            for (int minute = 0; minute < 45; minute++)
            {
                fill(waged.war(), small);
                Wars.run(minecraft, waged, 60);
            }
            fill(waged.war(), small);
            expect(waged.war().room() < small.bodies().size(), "The world should be full, and has room for " + waged.war().room());
        });
        tpFlying(server, 0.5, Y + 1.2, 3);
        aimCamera(server, 0.5, Y + 1.2, 3, 0.5, Y + 1, 0.5);
        context.waitTicks(SETTLES);
        shot(context, "conquest-full");
        tpFlying(server, 2.2, Y + 0.2, 2.2);
        aimCamera(server, 2.2, Y + 0.2, 2.2, 0.5, Y + 1.1, 0.5);
        context.waitTicks(20);
        shot(context, "conquest-full-near");
    }

    private static void fill(War war, ReviewArmy.Score squad)
    {
        for (int landed = 0; landed < WarBalance.room(WorldSize.GRAND) && war.land(squad.bodies(), squad.doctrine(), 0); landed++);
    }

    /** @return the milliseconds a server tick takes at its worst in a hundred */
    private static double measure(ClientGameTestContext context, String what)
    {
        TOOK.clear();
        timing = true;
        long from = System.nanoTime();
        context.waitTicks(TICKS);
        double whole = (System.nanoTime() - from) / 1e6 / TICKS;
        timing = false;
        var sorted = TOOK.stream().sorted().toList();
        double worst = sorted.get(sorted.size() * 99 / 100) / 1e6;
        var line = String.format(Locale.ROOT, "%s: a server tick takes %.2f ms, %.2f at its middle, %.2f at its worst in a hundred; with a frame drawn %.2f", what,
                sorted.stream().mapToLong(Long::longValue).average().orElse(0) / 1e6, sorted.get(sorted.size() / 2) / 1e6, worst, whole);
        context.runOnClient(_ -> org.slf4j.LoggerFactory.getLogger("ConquestLoad").info(line));
        return worst;
    }

    private static void shot(ClientGameTestContext context, String name)
    {
        context.takeScreenshot(TestScreenshotOptions.of(name).withSize(1280, 720));
    }
}
