package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.voxelindustry.voidheart.common.invasion.overgrowth.OvergrowthReading;

import java.util.Locale;
import java.util.concurrent.atomic.AtomicLong;

import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;

/**
 * Measures how an overgrowth nobody hinders grows on generated land, from its opening on, a line a game minute: its stage, the kinds it has taken, how far
 * its Verdure lies and what serves it. Days and nights go by and creatures spawn as in play. Only runs with OVERGROWTH_PACE=true, as it sprints hours of
 * game time; the lines start with PACE in the log.
 * <p>
 * OVERGROWTH_PACE_SEED, OVERGROWTH_PACE_BIOME, a part of the biome's name, and OVERGROWTH_PACE_MINUTES pick the land and how long to run.
 * OVERGROWTH_PACE_AWAY=from-to has the player leave its ground unloaded between those minutes.
 */
public class OvergrowthPaceClientTest implements FabricClientGameTest
{
    private static final int MINUTE = 1200;
    /** How high over the flower the watching player hovers, near enough for monsters to spawn on the ground round it, and how far off they go while away. */
    private static final int WATCH_HEIGHT = 40;
    private static final int AWAY         = 4000;
    /** How far apart places are looked at for land, in blocks, and how many rings of them. */
    private static final int LOOKS = 48, RINGS = 24;

    private static volatile BlockPos spot;
    private static volatile long     start;
    private static volatile long     sampled;
    private static volatile int      awayFrom = -1, awayTo = -1;
    private static boolean           installed;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        if (!"true".equals(System.getenv("OVERGROWTH_PACE")))
            return;
        String seed = System.getenv().getOrDefault("OVERGROWTH_PACE_SEED", "garden"), biome = System.getenv().getOrDefault("OVERGROWTH_PACE_BIOME", "plains");
        int minutes = Integer.parseInt(System.getenv().getOrDefault("OVERGROWTH_PACE_MINUTES", "270"));
        String away = System.getenv().getOrDefault("OVERGROWTH_PACE_AWAY", "");
        awayFrom = awayTo = -1;
        if (!away.isEmpty())
        {
            var span = away.split("-");
            expect(span.length == 2, "OVERGROWTH_PACE_AWAY should be from-to in minutes, was " + away);
            awayFrom = Integer.parseInt(span[0].trim());
            awayTo = Integer.parseInt(span[1].trim());
            expect(awayFrom >= 1 && awayTo > awayFrom, "OVERGROWTH_PACE_AWAY should start at minute 1 or later and end after it starts, was " + away);
        }
        // Its Suitors go 160 blocks out at Eden, so the world must tick that far round
        int view = context.computeOnClient(minecraft -> minecraft.options.renderDistance().get());
        int simulation = context.computeOnClient(minecraft -> minecraft.options.simulationDistance().get());
        try (var world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> settings.setSeed(seed)).create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            context.runOnClient(minecraft ->
            {
                minecraft.options.renderDistance().set(12);
                minecraft.options.simulationDistance().set(12);
                minecraft.options.broadcastOptions();
            });
            server.runCommand("gamemode creative @a");
            server.runCommand("difficulty normal");
            server.runCommand("gamerule advance_weather false");

            var land = server.computeOnServer(minecraft -> land(minecraft.overworld(), GameTestKit.player(minecraft).blockPosition(), biome));
            expect(land != null, "no land of " + biome + " near the spawn");
            server.runCommand("tp @a " + land.getX() + " 200 " + land.getZ());
            server.runOnServer(minecraft -> fly(GameTestKit.player(minecraft)));
            world.getConnection().waitForChunksRender();
            server.runOnServer(minecraft -> land(minecraft.overworld(), GameTestKit.player(minecraft)));
            context.waitTicks(20);
            server.runCommand("execute as @a at @s run voidheart invasion overgrowth open");
            context.waitTicks(20);
            expect(server.computeOnServer(minecraft -> OvergrowthReading.of(minecraft.overworld(), land) != null), "nothing opened on that land");
            spot = server.computeOnServer(minecraft -> GameTestKit.player(minecraft).blockPosition());
            server.runOnServer(minecraft -> watch(GameTestKit.player(minecraft)));
            System.out.println("PACE,seed," + seed + ",spot," + spot.toShortString() + ",biome,"
                    + server.computeOnServer(minecraft -> minecraft.overworld().getBiome(spot).getRegisteredName()) + ",away," + away);
            System.out.println("PACE,minute,here,stage,kinds,spread,suitors,pods,changelings,espaliers,nuncio,runners,daughters,taken");

            sampled = 0;
            start = server.computeOnServer(minecraft -> minecraft.overworld().getGameTime());
            try
            {
                install();
                server.runCommand("tick sprint " + (long) minutes * MINUTE);
                long end = start + (long) (minutes + 1) * MINUTE;
                var now = new AtomicLong();
                while (sampled < minutes && now.get() < end)
                {
                    context.waitTicks(20);
                    now.set(server.computeOnServer(minecraft -> minecraft.overworld().getGameTime()));
                }
            }
            finally
            {
                spot = null;
            }
            server.runCommand("tick sprint stop");
        }
        finally
        {
            context.runOnClient(minecraft ->
            {
                minecraft.options.renderDistance().set(view);
                minecraft.options.simulationDistance().set(simulation);
                minecraft.options.broadcastOptions();
            });
        }
    }

    /** The place nearest the spawn on dry land of a biome. */
    private static BlockPos land(ServerLevel level, BlockPos spawn, String biome)
    {
        for (int ring = 0; ring <= RINGS; ring++)
            for (int dx = -ring; dx <= ring; dx++)
                for (int dz = -ring; dz <= ring; dz++)
                {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring)
                        continue;
                    int x = spawn.getX() + dx * LOOKS, z = spawn.getZ() + dz * LOOKS;
                    if (!level.getBiome(new BlockPos(x, 64, z)).getRegisteredName().contains(biome))
                        continue;
                    int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                    var at = new BlockPos(x, y, z);
                    if (level.getFluidState(at.below()).isEmpty())
                        return at;
                }
        return null;
    }

    private static void land(ServerLevel level, ServerPlayer player)
    {
        int x = player.getBlockX(), z = player.getBlockZ();
        player.teleportTo(x + 0.5, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z + 0.5);
    }

    private static void fly(ServerPlayer player)
    {
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
    }

    private static void watch(ServerPlayer player)
    {
        player.teleportTo(spot.getX() + 0.5, spot.getY() + WATCH_HEIGHT, spot.getZ() + 0.5);
        fly(player);
    }

    private static void install()
    {
        if (installed)
            return;
        installed = true;
        ServerTickEvents.END_SERVER_TICK.register(OvergrowthPaceClientTest::sample);
    }

    private static void sample(MinecraftServer minecraft)
    {
        var watched = spot;
        if (watched == null)
            return;
        var level = minecraft.overworld();
        long elapsed = level.getGameTime() - start;
        if (elapsed <= 0 || elapsed % MINUTE != 0)
            return;
        long minute = elapsed / MINUTE;
        var player = GameTestKit.player(minecraft);
        if (minute == awayFrom)
        {
            player.teleportTo(watched.getX() + AWAY, 200, watched.getZ());
            fly(player);
        }
        else if (minute == awayTo)
            watch(player);
        boolean here = awayFrom < 0 || minute < awayFrom || minute >= awayTo;
        var reads = OvergrowthReading.of(level, watched);
        if (reads != null)
            System.out.printf(Locale.ROOT, "PACE,%d,%b,%s,%d,%.0f,%d,%d,%d,%d,%b,%d,%d,%s%n", minute, here, reads.stage().key(), reads.kinds(), reads.spread(), reads.suitors(),
                    reads.pods(), reads.changelings(), reads.espaliers(), reads.nuncio(), reads.runners(), reads.daughters(),
                    String.join(" ", reads.taken()).replace("minecraft:", ""));
        sampled = minute;
    }
}
