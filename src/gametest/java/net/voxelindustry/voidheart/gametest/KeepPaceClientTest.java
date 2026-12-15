package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.invasion.keep.KeepStage;
import net.voxelindustry.voidheart.common.invasion.keep.KeepState;
import net.voxelindustry.voidheart.common.invasion.keep.Keeps;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepEngine;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepTroop;
import net.voxelindustry.voidheart.common.invasion.keep.wyvern.KeepWyverns;
import net.voxelindustry.voidheart.common.invasion.keep.wyvern.Wyvern;
import net.voxelindustry.voidheart.common.invasion.keep.wyvern.WyvernBays;
import net.voxelindustry.voidheart.common.ley.LeyNode;
import net.voxelindustry.voidheart.common.ley.flow.LeyTopology;

import java.util.Locale;
import java.util.concurrent.atomic.AtomicLong;

import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.freezeTime;

/**
 * Measures how a keep grows on generated land, from the break on, a line a game minute: its clock and stage, the pieces risen of those its stage has
 * reached, its troops, engines and sorties, its outposts planted, risen and quickening its clock, its Wyverns flying and building. Only runs with
 * KEEP_PACE=true, as it sprints hours of game time; the lines start with PACE in the log.
 * <p>
 * KEEP_PACE_SEED and KEEP_PACE_MINUTES pick the world and how long to run. KEEP_PACE_AWAY=from-to has the player leave the keep's ground unloaded
 * between those minutes and come back after, to see its clock run slow and its fortress catch up on return.
 */
public class KeepPaceClientTest implements FabricClientGameTest
{
    private static final int MINUTE = 1200;
    /** How high over the tear the watching player hovers, clear of the keep's roof, and how far off they go while away. */
    private static final int WATCH_HEIGHT = 48;
    private static final int AWAY         = 4000;
    /** Round the tear, how far troops, engines and Wyverns are counted: past the outposts and the Wyverns' patrols. */
    private static final int COUNTED      = 220;

    private static volatile long node = Long.MIN_VALUE;
    private static volatile long start;
    private static volatile long sampled;
    private static volatile int  awayFrom = -1;
    private static volatile int  awayTo   = -1;
    private static volatile double watchX, watchY, watchZ;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        if (!"true".equals(System.getenv("KEEP_PACE")))
            return;
        String seed = System.getenv().getOrDefault("KEEP_PACE_SEED", "keep");
        int minutes = Integer.parseInt(System.getenv().getOrDefault("KEEP_PACE_MINUTES", "270"));
        String away = System.getenv().getOrDefault("KEEP_PACE_AWAY", "");
        if (!away.isEmpty())
        {
            var span = away.split("-");
            expect(span.length == 2, "KEEP_PACE_AWAY should be from-to in minutes, was " + away);
            awayFrom = Integer.parseInt(span[0].trim());
            awayTo = Integer.parseInt(span[1].trim());
            // The player leaves on a minute's sample, the first of which is minute 1, after the keep has found its ground
            expect(awayFrom >= 1 && awayTo > awayFrom, "KEEP_PACE_AWAY should start at minute 1 or later and end after it starts, was " + away);
        }
        else
        {
            awayFrom = -1;
            awayTo = -1;
        }
        // Outposts stand up to 144 blocks out, so the world must tick that far round the player watching the keep
        int view = context.computeOnClient(minecraft -> minecraft.options.renderDistance().get());
        int simulation = context.computeOnClient(minecraft -> minecraft.options.simulationDistance().get());
        try (var world = context.worldBuilder()
                .setUseConsistentSettings(false)
                .adjustSettings(settings -> settings.setSeed(seed))
                .create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            context.runOnClient(minecraft ->
            {
                minecraft.options.renderDistance().set(12);
                minecraft.options.simulationDistance().set(12);
                minecraft.options.broadcastOptions();
            });
            freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");
            server.runCommand("difficulty normal");
            server.runCommand("voidheart invasion breaking off");

            var spawn = server.computeOnServer(minecraft -> GameTestKit.player(minecraft).blockPosition());
            var found = server.computeOnServer(minecraft -> landNode(minecraft.overworld(), spawn));
            expect(found != null, "Expected a ley node on open land near the spawn");
            int x = found.x(), z = found.z();
            server.runCommand("tp @a " + (x + 0.5) + " 200 " + (z + 0.5));
            context.waitTicks(40);
            int ground = server.computeOnServer(minecraft -> minecraft.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z));
            watchX = x + 0.5;
            watchY = ground + WATCH_HEIGHT;
            watchZ = z + 0.5;
            server.runOnServer(minecraft -> watch(GameTestKit.player(minecraft)));
            context.waitTicks(40);
            String biome = server.computeOnServer(minecraft -> minecraft.overworld().getBiome(new BlockPos(x, ground, z)).getRegisteredName());

            var keep = server.computeOnServer(minecraft -> Keeps.breakNode(minecraft.overworld(), found.id()));
            expect(keep != null, "The node should break as a keep");
            System.out.println("PACE,seed," + seed + ",node," + x + "," + z + ",ground," + ground + ",biome," + biome + ",away," + away);
            var pieces = new StringBuilder("PACE,pieces");
            for (var stage : KeepStage.values())
                pieces.append(',').append(stage.getSerializedName()).append(',')
                        .append(keep.plan().pieces().stream().filter(piece -> piece.stage() == stage).count());
            System.out.println(pieces);
            System.out.println("PACE,minute,here,progress,stage,risen,due,base,troops,sortie,engines,outposts,outposts_risen,quickening,wyverns,bays_building");

            sampled = 0;
            start = server.computeOnServer(minecraft -> minecraft.overworld().getGameTime());
            node = found.id();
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
                node = Long.MIN_VALUE;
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

    /** The node nearest the spawn standing on open land, plains, meadow, savanna or woods, where a keep levels the most it would in play. */
    private static LeyNode landNode(ServerLevel level, BlockPos spawn)
    {
        var lattice = LeyTopology.get(level).map(topology -> topology.lattice()).orElse(null);
        if (lattice == null)
            return null;
        for (int ring = 0; ring <= 12; ring++)
            for (int dx = -ring; dx <= ring; dx++)
                for (int dz = -ring; dz <= ring; dz++)
                {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring)
                        continue;
                    var candidate = lattice.nearestNode(spawn.getX() + dx * 64, spawn.getZ() + dz * 64).orElse(null);
                    if (candidate == null)
                        continue;
                    String name = level.getBiome(new BlockPos(candidate.x(), 64, candidate.z())).getRegisteredName();
                    if (name.matches(".*(plains|forest|meadow|savanna|birch|taiga).*"))
                        return candidate;
                }
        return null;
    }

    private static void watch(net.minecraft.server.level.ServerPlayer player)
    {
        player.teleportTo(watchX, watchY, watchZ);
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
    }

    private static boolean installed;

    private static void install()
    {
        if (installed)
            return;
        installed = true;
        ServerTickEvents.END_SERVER_TICK.register(KeepPaceClientTest::sample);
    }

    private static void sample(MinecraftServer minecraft)
    {
        long watched = node;
        if (watched == Long.MIN_VALUE)
            return;
        var level = minecraft.overworld();
        long elapsed = level.getGameTime() - start;
        if (elapsed <= 0 || elapsed % MINUTE != 0)
            return;
        long minute = elapsed / MINUTE;
        var player = GameTestKit.player(minecraft);
        if (minute == awayFrom)
        {
            player.teleportTo(watchX + AWAY, 200, watchZ);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        }
        else if (minute == awayTo)
            watch(player);
        boolean here = awayFrom < 0 || minute < awayFrom || minute >= awayTo;

        var keeps = KeepState.get(level);
        var keep = keeps.get(watched);
        if (keep == null)
            return;
        var stage = keep.stage();
        int due = (int) keep.plan().pieces().stream().filter(piece -> piece.stage().ordinal() <= stage.ordinal()).count();
        var around = new AABB(keep.x(), level.getMinY(), keep.z(), keep.x() + 1, level.getMaxY(), keep.z() + 1).inflate(COUNTED, 0, COUNTED);
        var troops = level.getEntitiesOfClass(KeepTroop.class, around, troop -> troop.isAlive() && !troop.isIllusion());
        long sortie = troops.stream().filter(troop -> troop.orders() != null).count();
        int engines = level.getEntitiesOfClass(KeepEngine.class, around).size();
        var outposts = keeps.outposts(watched);
        long outpostsRisen = outposts.stream().filter(outpost -> outpost.raised() >= outpost.plan().pieces().size()).count();
        int wyverns = (int) KeepWyverns.all(level, keep).stream().filter(wyvern -> !wyvern.isDowned() && wyvern.phase() != Wyvern.Phase.ASSEMBLING).count();
        int building = 0;
        for (int bay = 0; bay < 4; bay++)
            if (WyvernBays.isBuilding(keep.wyvern(bay)))
                building++;
        System.out.printf(Locale.ROOT, "PACE,%d,%b,%.2f,%s,%d,%d,%d,%d,%d,%d,%d,%d,%.1f,%d,%d%n", minute, here, keep.progress(), stage.getSerializedName(),
                keep.raised(), due, keep.base(), troops.size(), sortie, engines, outposts.size(), outpostsRisen, keep.outposts() * 10.0, wyverns, building);
        sampled = minute;
    }
}
