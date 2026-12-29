package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.voxelindustry.voidheart.common.invasion.overgrowth.VerdureBlock;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Verdures;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * What the Verdure of an overgrowth at its Orchard costs: the chunks in sight rebuilt and frames drawn over bare ground and then over it, grown ripe out to
 * its edge, and what a server tick costs with it there, and how fast it comes
 * on by itself at the game's own pace. All of it is written to the log, so that a change to its look or its creeping can be weighed.
 */
public class VerdurePerformanceClientTest implements FabricClientGameTest
{
    private static final int REACH = 72, SEES = 8, FRAMES = 200, TICKS = 400;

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
        int distance = 0;
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            try
            {
                freezeTime(server, "noon");
                server.runCommand("gamerule random_tick_speed 0");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode spectator @a");
                hideGui(context, true);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                // As far as a player sees, so that all of it is drawn
                distance = context.computeOnClient(minecraft -> minecraft.options.renderDistance().get());
                sees(context, SEES);
                tp(server, 0.5, FLAT_FEET + 20, -40);
                context.waitTicks(200);
                aimCamera(server, 0.5, FLAT_FEET + 14, -44, 0.5, FLAT_FEET, 10);
                run(server, "bud");
                run(server, "open");
                run(server, "monstrance stage orchard");
                // Held, so that none of it creeps over the ground measured bare
                run(server, "monstrance at 100");
                run(server, "verdure reach 0");
                context.waitTicks(250);
                run(server, "verdure clear");
                context.waitTicks(20);
                log(context, "bare ground: " + drawn(context, world));
                server.runCommand("gamerule random_tick_speed 3");
                log(context, "bare ground: " + ticked(context));
                server.runCommand("gamerule random_tick_speed 0");
                run(server, "verdure cover " + REACH);
                context.waitTicks(20);
                covered(server, true);
                log(context, "covered " + REACH + " blocks out: " + drawn(context, world));
                context.takeScreenshot("verdure-performance");
                server.runCommand("gamerule random_tick_speed 3");
                log(context, "covered, all ripe: " + ticked(context));
                run(server, "verdure cover " + REACH + " 0");
                context.waitTicks(20);
                covered(server, false);
                log(context, "covered, still ripening: " + ticked(context));
                run(server, "verdure clear");
                run(server, "verdure reach 0");
                run(server, "monstrance free");
                for (int minutes = 5; minutes <= 20; minutes += 5)
                {
                    long until = server.computeOnServer(minecraft -> minecraft.overworld().getGameTime()) + 6000;
                    server.runCommand("tick sprint 6000");
                    waitFor(context, server, 6100, "five minutes never passed", minecraft -> minecraft.overworld().getGameTime() >= until);
                    log(context, "left to itself " + minutes + " minutes: " + server.computeOnServer(VerdurePerformanceClientTest::lies));
                }
                // Its autumn, once the front is halfway out over all of it
                run(server, "verdure cover " + REACH);
                run(server, "autumn");
                context.waitTicks(REACH * 5);
                long start = System.nanoTime();
                String ticked = ticked(context);
                log(context, String.format(Locale.ROOT, "turning: %.2f ms a tick for the server and the client together, %s", (System.nanoTime() - start) / 1e6 / TICKS, ticked));
                context.takeScreenshot("verdure-performance-turning");
            }
            finally
            {
                hideGui(context, false);
                if (distance > 0)
                    sees(context, distance);
                restoreClient(context, server, saved);
            }
        }
    }

    private static void run(TestServerContext server, String command)
    {
        server.runCommand("execute positioned 0 " + FLAT_FEET + " 0 run voidheart invasion overgrowth " + command);
    }

    /** Whether nearly all of the ground out to its reach is under it, ripe or freshly come up, so that no bare ground is measured for it. */
    private static void covered(TestServerContext server, boolean ripe)
    {
        server.runOnServer(minecraft ->
        {
            int all = 0, lies = 0;
            for (int x = -REACH; x <= REACH; x += 4)
                for (int z = -REACH; z <= REACH; z += 4)
                {
                    if (x * x + z * z >= (REACH - 4) * (REACH - 4))
                        continue;
                    all++;
                    var state = minecraft.overworld().getBlockState(new BlockPos(x, FLAT_FEET, z));
                    if (state.is(Verdures.VERDURE) && state.getValue(VerdureBlock.STAGE) == (ripe ? VerdureBlock.RIPE : 0))
                        lies++;
                }
            expect(lies > all * 0.9, "it covers " + lies + " of " + all + " places as it should");
        });
    }

    /** How much of the ground in each ring of 8 blocks it lies on. */
    private static String lies(MinecraftServer minecraft)
    {
        int[] lies = new int[6], all = new int[6];
        for (int x = -47; x <= 47; x++)
            for (int z = -47; z <= 47; z++)
            {
                int ring = (int) Math.sqrt(x * x + z * z) / 8;
                if (ring >= lies.length)
                    continue;
                all[ring]++;
                if (minecraft.overworld().getBlockState(new BlockPos(x, FLAT_FEET, z)).is(Verdures.VERDURE))
                    lies[ring]++;
            }
        var told = new StringBuilder();
        for (int ring = 0; ring < lies.length; ring++)
            told.append(lies[ring] * 100 / all[ring]).append("% to ").append(ring * 8 + 8).append(", ");
        return told.toString();
    }

    private static void sees(ClientGameTestContext context, int chunks)
    {
        context.runOnClient(minecraft ->
        {
            minecraft.options.renderDistance().set(chunks);
            minecraft.options.broadcastOptions();
        });
    }

    private static void log(ClientGameTestContext context, String line)
    {
        context.runOnClient(_ -> org.slf4j.LoggerFactory.getLogger("VerdurePerformance").info(line));
    }

    /** Every chunk in sight rebuilt, then a run of frames, in real time, since it is their cost it weighs. */
    private static String drawn(ClientGameTestContext context, TestSingleplayerContext world)
    {
        long start = System.nanoTime();
        context.runOnClient(minecraft -> minecraft.levelExtractor.allChanged());
        context.waitTicks(2);
        world.getConnection().waitForChunksRender(false, 1200);
        double rebuild = (System.nanoTime() - start) / 1e6;
        context.waitTicks(20);
        start = System.nanoTime();
        context.waitTicks(FRAMES);
        return String.format(Locale.ROOT, "chunks rebuilt in %.0f ms, %.2f ms a tick, a frame on the tests' own clock", rebuild, (System.nanoTime() - start) / 1e6 / FRAMES);
    }

    private static String ticked(ClientGameTestContext context)
    {
        TOOK.clear();
        timing = true;
        context.waitTicks(TICKS);
        timing = false;
        var sorted = TOOK.stream().sorted().toList();
        return String.format(Locale.ROOT, "a server tick takes %.2f ms, %.2f at its middle and %.2f at its worst in a hundred",
                sorted.stream().mapToLong(Long::longValue).average().orElse(0) / 1e6, sorted.get(sorted.size() / 2) / 1e6, sorted.get(sorted.size() * 99 / 100) / 1e6);
    }
}
