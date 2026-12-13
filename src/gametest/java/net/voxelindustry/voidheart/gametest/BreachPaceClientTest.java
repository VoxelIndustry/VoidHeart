package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.invasion.BreachCocoon;
import net.voxelindustry.voidheart.common.invasion.BreachState;
import net.voxelindustry.voidheart.common.invasion.Gorger;
import net.voxelindustry.voidheart.common.invasion.InfestationState;
import net.voxelindustry.voidheart.common.invasion.Spreader;
import net.voxelindustry.voidheart.common.ley.flow.LeyTopology;

import java.util.concurrent.atomic.AtomicLong;

import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.freezeTime;

/**
 * Measures how fast a breach grows on generated land with a player nearby keeping it loaded, from the break on, a line a game minute: its mass and
 * ribs and its stage toward the harvest, its gorgers, cocoons and spreaders, and the infestations it seeds. Only runs with BREACH_PACE=true, as it sprints hours of game time; the
 * lines start with PACE in the log. BREACH_PACE_SEED and BREACH_PACE_MINUTES pick the world and how long to run, BREACH_PACE_GROUND whether the
 * breach stands on land (the default), over open sea or in the sea off a coast.
 */
public class BreachPaceClientTest implements FabricClientGameTest
{
    private static final int MINUTE = 1200;

    private static volatile long node = Long.MIN_VALUE;
    private static volatile long start;
    // The last minute sampled, so the run waits for the final line
    private static volatile long sampled;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        if (!"true".equals(System.getenv("BREACH_PACE")))
            return;
        String seed = System.getenv().getOrDefault("BREACH_PACE_SEED", "breach");
        int minutes = Integer.parseInt(System.getenv().getOrDefault("BREACH_PACE_MINUTES", "240"));
        // Spreaders seek land past a hundred blocks out, so the world must tick that far round the player watching the breach
        int view = context.computeOnClient(minecraft -> minecraft.options.renderDistance().get());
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
                minecraft.options.broadcastOptions();
            });
            freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");
            server.runCommand("difficulty normal");

            var spawn = server.computeOnServer(minecraft -> GameTestKit.player(minecraft).blockPosition());
            String kind = System.getenv().getOrDefault("BREACH_PACE_GROUND", "land");
            expect(kind.equals("land") || kind.equals("sea") || kind.equals("coast"), "BREACH_PACE_GROUND should be land, sea or coast, was " + kind);
            // The node nearest the spawn standing in grassland or woods, where a breach finds the most to graze; or over open sea, or in the sea off a
            // coast its gorgers raid, as BREACH_PACE_GROUND asks
            var found = server.computeOnServer(minecraft ->
            {
                var level = minecraft.overworld();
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
                            if (!kind.equals("land"))
                            {
                                if (seaNode(level, candidate, kind.equals("coast")))
                                    return candidate;
                                continue;
                            }
                            String name = level.getBiome(new net.minecraft.core.BlockPos(candidate.x(), 64, candidate.z())).getRegisteredName();
                            if (name.matches(".*(plains|forest|meadow|savanna|birch|taiga).*"))
                                return candidate;
                        }
                return null;
            });
            expect(found != null, "Expected a ley node of the " + kind + " asked for near the spawn");
            int x = found.x(), z = found.z();
            server.runCommand("tp @a " + (x + 0.5) + " 200 " + (z + 0.5));
            context.waitTicks(40);
            int ground = server.computeOnServer(minecraft -> minecraft.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z));
            server.runOnServer(minecraft ->
            {
                var player = GameTestKit.player(minecraft);
                player.teleportTo(x + 0.5, ground + 24, z + 0.5);
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
            });
            context.waitTicks(40);
            String biome = server.computeOnServer(minecraft -> minecraft.overworld().getBiome(new net.minecraft.core.BlockPos(x, ground, z)).getRegisteredName());
            float wet = server.computeOnServer(minecraft -> net.voxelindustry.voidheart.common.invasion.Breaches.wetShare(minecraft.overworld(), x, z));
            System.out.println("PACE,seed," + seed + ",node," + x + "," + z + ",ground," + ground + ",kind," + kind
                    + ",wet," + wet + ",biome," + biome);
            System.out.println("PACE,minute,stage,mass,ribs,front,gorgers,cocoons,spreaders,infestations,infested_columns,shoggoths,lampreys,raft");

            server.runCommand("execute as @a at @a run voidheart invasion break");
            sampled = 0;
            start = server.computeOnServer(minecraft -> minecraft.overworld().getGameTime());
            node = found.id();
            // Disarmed before the world closes, however the run ends, so no later world's breach at the same node is sampled
            try
            {
                install();
                server.runCommand("tick sprint " + (long) minutes * MINUTE);
                // Until the final minute's line is out, or a minute past it if the breach was gone and nothing more is written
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
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.renderDistance().set(view));
        }
    }

    /**
     * Whether a node stands in water at least 8 deep: over open sea, nearly all its land wet, or off a coast with between a third and nine tenths wet.
     */
    private static boolean seaNode(net.minecraft.server.level.ServerLevel level, net.voxelindustry.voidheart.common.ley.LeyNode node, boolean coast)
    {
        var generator = level.getChunkSource().getGenerator();
        var random = level.getChunkSource().randomState();
        int depth = generator.getBaseHeight(node.x(), node.z(), Heightmap.Types.WORLD_SURFACE_WG, level, random)
                - generator.getBaseHeight(node.x(), node.z(), Heightmap.Types.OCEAN_FLOOR_WG, level, random);
        if (depth < 8)
            return false;
        float wet = net.voxelindustry.voidheart.common.invasion.Breaches.wetShare(level, node.x(), node.z());
        return coast ? wet >= 0.35F && wet <= 0.9F : wet >= 0.98F;
    }

    private static boolean installed;

    private static void install()
    {
        if (installed)
            return;
        installed = true;
        ServerTickEvents.END_SERVER_TICK.register(BreachPaceClientTest::sample);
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
        var breach = BreachState.get(level).breach(watched);
        if (breach == null)
            return;
        var around = new AABB(breach.x(), level.getMinY(), breach.z(), breach.x() + 1, level.getMaxY(), breach.z() + 1).inflate(200, 0, 200);
        int gorgers = level.getEntitiesOfClass(Gorger.class, around).size();
        int cocoons = level.getEntitiesOfClass(BreachCocoon.class, around).size();
        int shoggoths = level.getEntitiesOfClass(net.voxelindustry.voidheart.common.content.sanctum.LesserShoggoth.class, around).size();
        int spreaders = level.getEntitiesOfClass(Spreader.class, around.inflate(200, 0, 200)).size();
        var infestations = InfestationState.get(level).all();
        int columns = infestations.stream().mapToInt(infestation -> infestation.front()).sum();
        if (elapsed / MINUTE % 10 == 0)
            for (var gorger : level.getEntitiesOfClass(Gorger.class, around))
                System.out.printf(java.util.Locale.ROOT, "PACE_GORGER,%d,mass,%.1f,full,%b,spinner,%b,burst,%d,home_dist,%.1f,ground,%s,y,%.1f%n", elapsed / MINUTE,
                        gorger.mass(), gorger.isFull(), gorger.willSpin(), gorger.burstAge(),
                        gorger.home() == null ? -1 : Math.sqrt(gorger.home().distToCenterSqr(gorger.position())),
                        level.getBlockState(gorger.getOnPos()).getBlock().getDescriptionId(), gorger.getY());
        if (elapsed / MINUTE % 10 == 0)
            for (var spreader : level.getEntitiesOfClass(Spreader.class, around.inflate(200, 0, 200)))
                System.out.printf(java.util.Locale.ROOT, "PACE_SPREADER,%d,dist,%.1f,y,%.1f,above_ground,%d,ticking,%b,age,%d%n", elapsed / MINUTE,
                        Math.sqrt(spreader.distanceToSqr(breach.x() + 0.5, spreader.getY(), breach.z() + 0.5)), spreader.getY(),
                        (int) spreader.getY() - level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spreader.getBlockX(), spreader.getBlockZ()),
                        level.isPositionEntityTicking(spreader.blockPosition()), spreader.tickCount);
        int lampreys = level.getEntitiesOfClass(net.voxelindustry.voidheart.common.invasion.Lamprey.class, around).size();
        float raft = breach.isFormed() && level.getBlockEntity(breach.core()) instanceof net.voxelindustry.voidheart.common.invasion.BreachCoreTile core
                ? core.raftBlocks(breach) : 0;
        System.out.printf(java.util.Locale.ROOT, "PACE,%d,%s,%.1f,%d,%d,%d,%d,%d,%d,%d,%d,%d,%.0f%n", elapsed / MINUTE, breach.stage().name().toLowerCase(java.util.Locale.ROOT), breach.mass(), breach.ribs(), breach.front(), gorgers,
                cocoons, spreaders, infestations.size(), columns, shoggoths, lampreys, raft);
        // Only once its row is out, so the run waits on the row and not just the minute
        sampled = elapsed / MINUTE;
    }
}
