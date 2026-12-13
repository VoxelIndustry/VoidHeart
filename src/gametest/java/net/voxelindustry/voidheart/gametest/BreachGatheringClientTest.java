package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.voxelindustry.voidheart.client.render.invasion.ArteryPulseRender;
import net.voxelindustry.voidheart.client.render.invasion.BreachSkiesClient;
import net.voxelindustry.voidheart.common.invasion.Arteries;
import net.voxelindustry.voidheart.common.invasion.BreachAcidFluid;
import net.voxelindustry.voidheart.common.invasion.BreachState;
import net.voxelindustry.voidheart.common.invasion.Gorger;
import net.voxelindustry.voidheart.common.invasion.HarvestStage;
import net.voxelindustry.voidheart.common.invasion.InfestationState;
import net.voxelindustry.voidheart.common.invasion.Infestations;
import net.voxelindustry.voidheart.common.invasion.InvasionBalance;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.invasion.Tentacle;
import net.voxelindustry.voidheart.common.ley.LeyNode;
import net.voxelindustry.voidheart.common.ley.flow.LeyTopology;

import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_FEET;
import static net.voxelindustry.voidheart.gametest.GameTestKit.aimFrom;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.freezeTime;
import static net.voxelindustry.voidheart.gametest.GameTestKit.hideGui;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitFor;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitForClient;

/**
 * A gathering breach on a real node of a flat world: an infestation planted past its flesh runs an artery home, laid unbroken over the ground and followed
 * by the client the whole way; its mass reaches the breach while the cord is whole, stops when it is cut and flows again once it grows back. A full gorger
 * makes for a pool rather than the tear, sinks into it and is digested there for more than it held, and the client churns the pools. Run it alone with
 * -PgameTest=BreachGathering.
 */
public class BreachGatheringClientTest implements FabricClientGameTest
{
    private static final int NEXUS_OUT = 90;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        boolean hidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        try (var world = context.worldBuilder().create())
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");
            server.runCommand("difficulty normal");

            var node = server.computeOnServer(minecraft -> LeyTopology.get(minecraft.overworld()).flatMap(topology -> topology.lattice().nearestNode(0, 0)).orElse(null));
            expect(node != null, "Expected a ley lattice in the overworld");
            int x = node.x(), z = node.z();
            server.runCommand("forceload add " + (x - 64) + " " + (z - 64) + " " + (x + NEXUS_OUT + 16) + " " + (z + 64));
            server.runCommand("tp @a " + (x + 14.5) + " " + (FLAT_FEET + 4) + " " + (z + 14.5));
            keepFlying(server);
            world.getConnection().waitForChunksRender();

            server.runCommand("execute as @a run voidheart invasion break");
            waitFor(context, server, 200, "Expected the breach to form", minecraft -> breach(minecraft.overworld(), node) != null && breach(minecraft.overworld(), node).isFormed());
            server.runCommand("execute as @a at @a run voidheart invasion stage gathering");
            waitFor(context, server, 1200, "Expected every rib to stand and every pool to fill", minecraft ->
            {
                var breach = breach(minecraft.overworld(), node);
                if (breach.ribs() < InvasionBalance.RIBS)
                    return false;
                minecraft.getCommands().performPrefixedCommand(minecraft.createCommandSourceStack().withPosition(
                        net.minecraft.world.phys.Vec3.atCenterOf(breach.core())), "voidheart invasion grow");
                return breach.stage() == HarvestStage.GATHERING && breach.tentacles().size() == InvasionBalance.RIBS
                        && breach.tentacles().stream().allMatch(tentacle -> tentacle.stage() == Tentacle.Stage.DONE);
            });

            // A plateau three blocks high and a bump one high across the cord's way, so it has to climb and come down
            server.runCommand("fill " + (x + 80) + " " + FLAT_FEET + " " + (z - 20) + " " + (x + 84) + " " + (FLAT_FEET + 2) + " " + (z + 20) + " stone");
            server.runCommand("fill " + (x + 72) + " " + FLAT_FEET + " " + (z - 20) + " " + (x + 74) + " " + FLAT_FEET + " " + (z + 20) + " stone");
            var nexus = checkArtery(context, server, node, x, z);
            checkSteps(context, server, node, nexus, x, z);
            checkCut(context, server, node, nexus);
            checkDigestion(context, server, node);
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            hideGui(context, hidden);
        }
    }

    /**
     * Keeps the player flying where they were just put in the air, or they fall during the waits.
     */
    private static void keepFlying(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = GameTestKit.player(minecraft);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        });
    }

    private static net.voxelindustry.voidheart.common.invasion.Breach breach(net.minecraft.server.level.ServerLevel level, LeyNode node)
    {
        return BreachState.get(level).breach(node.id());
    }

    private static InfestationState.Infestation infestation(net.minecraft.server.MinecraftServer minecraft, BlockPos nexus)
    {
        return InfestationState.get(minecraft.overworld()).at(nexus);
    }

    /**
     * An infestation planted past the flesh runs its artery whole to the flesh's edge, every column of it a length of cord on the ground, and the client
     * follows it the whole way.
     */
    private static BlockPos checkArtery(ClientGameTestContext context, TestServerContext server, LeyNode node, int x, int z)
    {
        server.runCommand("tp @a " + (x + NEXUS_OUT + 0.5) + " " + FLAT_FEET + " " + (z + 0.5));
        context.waitTicks(5);
        server.runCommand("execute as @a at @a run voidheart invasion nexus");
        var nexus = new BlockPos(x + NEXUS_OUT, FLAT_FEET - 1, z);
        waitFor(context, server, 100, "Expected the nexus to take root", minecraft -> infestation(minecraft, nexus) != null);
        server.runCommand("execute as @a at @a run voidheart invasion artery grow");

        int[] counts = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var path = Arteries.path(breach(level, node), infestation(minecraft, nexus));
            int lying = 0;
            for (var column : path)
            {
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.x(), column.z());
                if (level.getBlockState(new BlockPos(column.x(), top, column.z())).is(InvasionContent.BREACH_ARTERY))
                    lying++;
            }
            return new int[] { path.size(), lying, infestation(minecraft, nexus).artery() };
        });
        System.out.println("[Gathering] artery of " + counts[0] + " columns, " + counts[1] + " lying, " + counts[2] + " laid");
        expect(counts[0] >= NEXUS_OUT - InvasionBalance.REACH_LAST - 2, "Expected the artery to run from the nexus to the flesh, runs " + counts[0]);
        expect(counts[2] == counts[0], "Expected the whole artery laid, laid " + counts[2] + " of " + counts[0]);
        expect(counts[1] == counts[0], "Expected a length of cord on every column of flat ground, found " + counts[1] + " of " + counts[0]);

        int length = counts[0];
        waitForClient(context, 100, "Expected the client to follow the whole cord from its nexus", minecraft ->
                BreachSkiesClient.arteries().contains(nexus) && ArteryPulseRender.follow(minecraft.level, nexus).size() == length);

        hideGui(context, true);
        aimFrom(context, server, x + NEXUS_OUT - 6.5, FLAT_FEET + 5, z + 7.5, x + NEXUS_OUT - 20, FLAT_FEET, z, 40);
        context.takeScreenshot("breach-gathering-artery");
        hideGui(context, false);
        return nexus;
    }

    /**
     * Where the land steps, the lower length's arm climbs the face and drapes hang down the rest of a step taller than a block, so the cord never breaks
     * over the plateau and the bump.
     */
    private static void checkSteps(ClientGameTestContext context, TestServerContext server, LeyNode node, BlockPos nexus, int x, int z)
    {
        int[] counts = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var path = Arteries.path(breach(level, node), infestation(minecraft, nexus));
            int climbs = 0, drapes = 0, steps = 0;
            for (int i = 0; i < path.size(); i++)
            {
                var column = path.get(i);
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.x(), column.z());
                var state = level.getBlockState(new BlockPos(column.x(), top, column.z()));
                if (state.is(InvasionContent.BREACH_ARTERY)
                    && (state.getValue(net.voxelindustry.voidheart.common.invasion.BreachArteryBlock.CLIMBS_FROM)
                        || state.getValue(net.voxelindustry.voidheart.common.invasion.BreachArteryBlock.CLIMBS_FLOW)))
                    climbs++;
                for (int y = top + 1; y < top + 4; y++)
                    if (level.getBlockState(new BlockPos(column.x(), y, column.z())).is(InvasionContent.BREACH_ARTERY_DRAPE))
                        drapes++;
                if (i > 0)
                {
                    var before = path.get(i - 1);
                    if (level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, before.x(), before.z()) != top)
                        steps++;
                }
            }
            return new int[] { steps, climbs, drapes };
        });
        System.out.println("[Gathering] " + counts[0] + " steps, " + counts[1] + " climbing lengths, " + counts[2] + " drapes");
        expect(counts[0] == 4, "Expected the cord to cross four steps, crossed " + counts[0]);
        expect(counts[1] == 4, "Expected a climbing arm at each step, found " + counts[1]);
        expect(counts[2] == 4, "Expected two drapes down each side of the plateau, found " + counts[2]);

        hideGui(context, true);
        aimFrom(context, server, x + 86.5, FLAT_FEET + 3, z + 6.5, x + 82, FLAT_FEET + 1, z, 40);
        context.takeScreenshot("breach-gathering-artery-plateau");
        aimFrom(context, server, x + 76.5, FLAT_FEET + 2, z + 4.5, x + 73, FLAT_FEET, z, 40);
        context.takeScreenshot("breach-gathering-artery-bump");
        aimFrom(context, server, x + 78.5, FLAT_FEET + 8, z + 2.5, x + 82, FLAT_FEET + 2, z, 40);
        context.takeScreenshot("breach-gathering-artery-above");
        // Close over a flat stretch, where the knot and arms once fought over one top
        var flat = server.computeOnServer(minecraft -> Arteries.path(breach(minecraft.overworld(), node), infestation(minecraft, nexus)).get(28));
        aimFrom(context, server, flat.x() + 2.5, FLAT_FEET + 1.2, flat.z() + 2.5, flat.x() + 0.5, FLAT_FEET, flat.z() + 0.5, 40);
        context.takeScreenshot("breach-gathering-artery-close");
        hideGui(context, false);
    }

    /**
     * Mass reaches the breach while the cord is whole, nothing does once it is cut, and it flows again when the cord has grown back; the client's cord ends
     * at the cut meanwhile.
     */
    private static void checkCut(ClientGameTestContext context, TestServerContext server, LeyNode node, BlockPos nexus)
    {
        expect(fed(server, node, nexus) > 9.9, "Expected a whole artery to carry its infestation's mass home");

        server.runCommand("tp @a " + (nexus.getX() - 10.5) + " " + (nexus.getY() + 1) + " " + (nexus.getZ() + 0.5));
        context.waitTicks(5);
        server.runCommand("execute as @a at @a run voidheart invasion artery cut");
        expect(server.computeOnServer(minecraft -> infestation(minecraft, nexus).isCut()), "Expected cutting the cord to cut the infestation off");
        expect(fed(server, node, nexus) == 0, "Expected nothing to reach the breach through a cut artery");
        int full = server.computeOnServer(minecraft -> Arteries.path(breach(minecraft.overworld(), node), infestation(minecraft, nexus)).size());
        waitForClient(context, 100, "Expected the client's cord to end at the cut", minecraft ->
        {
            int followed = ArteryPulseRender.follow(minecraft.level, nexus).size();
            return followed > 0 && followed < 15;
        });

        server.runCommand("execute as @a at @a run voidheart invasion artery grow");
        expect(!server.computeOnServer(minecraft -> infestation(minecraft, nexus).isCut()), "Expected the cord grown back to heal the cut");
        expect(fed(server, node, nexus) > 9.9, "Expected mass to flow again once the cord grew back");
        waitForClient(context, 100, "Expected the client to follow the whole cord again", minecraft -> ArteryPulseRender.follow(minecraft.level, nexus).size() == full);
    }

    /**
     * What ten mass fed by the infestation adds to its breach.
     */
    private static double fed(TestServerContext server, LeyNode node, BlockPos nexus)
    {
        return server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            double before = breach(level, node).mass();
            Infestations.feedFrom(level, infestation(minecraft, nexus), 10);
            return breach(level, node).mass() - before;
        });
    }

    /**
     * A full gorger near a pool makes for it rather than the tear, sinks into it, and is digested there for a share more than it held; the client churns
     * the pools.
     */
    private static void checkDigestion(ClientGameTestContext context, TestServerContext server, LeyNode node)
    {
        var core = server.computeOnServer(minecraft -> breach(minecraft.overworld(), node).core());
        server.runCommand("tp @a " + (core.getX() + 0.5) + " " + (core.getY() + 12) + " " + (core.getZ() + 0.5));
        keepFlying(server);
        context.waitTicks(10);
        server.runCommand("kill @e[type=voidheart:gorger]");
        double before = server.computeOnServer(minecraft -> breach(minecraft.overworld(), node).mass());
        server.runCommand("execute as @a at @a run voidheart invasion gorger full");
        // Out past the ribcage a few blocks from a pool, so it isn't left to find its own way out round the ribs
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var breach = breach(level, node);
            var gorger = level.getEntitiesOfClass(Gorger.class, new net.minecraft.world.phys.AABB(core).inflate(16)).getFirst();
            BlockPos nearest = null;
            for (var tentacle : breach.tentacles())
                for (var acid : tentacle.fill())
                    if (nearest == null || acid.distSqr(core) > nearest.distSqr(core))
                        nearest = acid;
            double dx = nearest.getX() - core.getX(), dz = nearest.getZ() - core.getZ(), length = Math.sqrt(dx * dx + dz * dz);
            int x = (int) Math.round(nearest.getX() + dx / length * 4), z = (int) Math.round(nearest.getZ() + dz / length * 4);
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            gorger.teleportTo(x + 0.5, y, z + 0.5);
            // A third of full gorgers spin a cocoon once every rib stands; this one goes home
            gorger.goHomeWhenFull();
        });
        waitFor(context, server, 900, "Expected the full gorger to sink into a pool", minecraft ->
                !minecraft.overworld().getEntitiesOfClass(Gorger.class, new net.minecraft.world.phys.AABB(core).inflate(80), Gorger::isDigesting).isEmpty());
        var pool = server.computeOnServer(minecraft ->
        {
            var gorger = minecraft.overworld().getEntitiesOfClass(Gorger.class, new net.minecraft.world.phys.AABB(core).inflate(80), Gorger::isDigesting).getFirst();
            return gorger.blockPosition();
        });
        double fromTear = Math.sqrt(pool.distToCenterSqr(core.getX() + 0.5, pool.getY() + 0.5, core.getZ() + 0.5));
        expect(fromTear > InvasionBalance.GORGER_BURST_RANGE + 2, "Expected the gorger to sink in a pool, not at the tear, " + fromTear + " blocks from it");
        waitFor(context, server, 200, "Expected the gorger to be digested", minecraft ->
                minecraft.overworld().getEntitiesOfClass(Gorger.class, new net.minecraft.world.phys.AABB(core).inflate(80), Gorger::isDigesting).isEmpty());
        double gained = server.computeOnServer(minecraft -> breach(minecraft.overworld(), node).mass()) - before;
        System.out.println("[Gathering] digested " + fromTear + " blocks from the tear for " + gained + " mass");
        expect(gained >= InvasionBalance.GORGER_CAPACITY * InvasionBalance.DIGEST_MASS_SHARE - 0.01,
                "Expected digestion to give a share more than the gorger held, gave " + gained);

        var acid = server.computeOnServer(minecraft -> breach(minecraft.overworld(), node).tentacles().getFirst().fill().getLast());
        expect(context.computeOnClient(minecraft -> BreachAcidFluid.CHURNING.test(acid)), "Expected the client to churn a gathering breach's pools");
        hideGui(context, true);
        aimFrom(context, server, pool.getX() + 5.5, pool.getY() + 4, pool.getZ() + 5.5, pool.getX() + 0.5, pool.getY(), pool.getZ() + 0.5, 20);
        context.takeScreenshot("breach-gathering-pool");
        hideGui(context, false);
    }
}
