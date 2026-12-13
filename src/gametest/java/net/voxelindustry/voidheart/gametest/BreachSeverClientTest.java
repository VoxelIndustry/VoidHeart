package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.voxelindustry.voidheart.client.render.invasion.BreachSkiesClient;
import net.voxelindustry.voidheart.common.invasion.Breach;
import net.voxelindustry.voidheart.common.invasion.BreachShapes;
import net.voxelindustry.voidheart.common.invasion.BreachState;
import net.voxelindustry.voidheart.common.invasion.HarvestStage;
import net.voxelindustry.voidheart.common.invasion.InvasionBalance;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.invasion.SpirePlan;
import net.voxelindustry.voidheart.common.invasion.TentacleValve;
import net.voxelindustry.voidheart.common.invasion.TentacleValves;
import net.voxelindustry.voidheart.common.ley.LeyNode;
import net.voxelindustry.voidheart.common.ley.flow.LeyTopology;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_FEET;
import static net.voxelindustry.voidheart.gametest.GameTestKit.aimFrom;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.freezeTime;
import static net.voxelindustry.voidheart.gametest.GameTestKit.hideGui;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitFor;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitForClient;

/**
 * Severing a harvesting breach's tentacle on a flat world: its valves hang on its lowest reach; a player's blows burst them one by one while the harvest
 * goes on; the last bursts and the tentacle tears loose, its lowest reach falling by the spire, and the harvest halts; left long enough, a new tentacle
 * starts to lower. Run it alone with -PgameTest=BreachSever.
 */
public class BreachSeverClientTest implements FabricClientGameTest
{
    @Override
    public void runTest(ClientGameTestContext context)
    {
        boolean hidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");

            var node = server.computeOnServer(minecraft -> LeyTopology.get(minecraft.overworld()).flatMap(topology -> topology.lattice().nearestNode(0, 0)).orElse(null));
            expect(node != null, "Expected a ley lattice in the overworld");
            int x = node.x(), z = node.z();
            server.runCommand("forceload add " + (x - 64) + " " + (z - 64) + " " + (x + 64) + " " + (z + 64));
            server.runCommand("tp @a " + (x + 0.5) + " " + (FLAT_FEET + 2) + " " + (z + 30.5));
            world.getConnection().waitForChunksRender();
            server.runCommand("execute as @a run voidheart invasion break");
            waitFor(context, server, 200, "Expected the breach to form", minecraft -> breach(minecraft, node) != null && breach(minecraft, node).isFormed());
            server.runCommand("execute positioned " + (x + 0.5) + " " + FLAT_FEET + " " + (z + 0.5) + " run voidheart invasion stage harvest");
            waitFor(context, server, 1200, "Expected the breach harvesting with its valves hung", minecraft ->
                    breach(minecraft, node).stage() == HarvestStage.HARVEST && valves(minecraft, node).size() == TentacleValves.HEIGHTS.length);

            int dockY = server.computeOnServer(minecraft ->
            {
                var breach = breach(minecraft, node);
                return breach.core().getY() + SpirePlan.crownTop(BreachShapes.spire(breach)) + 1;
            });
            hideGui(context, true);
            aimFrom(context, server, x + 0.5, dockY + 8, z + 22.5, x + 0.5, dockY + 14, z + 0.5, 20);
            context.takeScreenshot("breach-sever-valves");

            server.runCommand("item replace entity @a weapon.mainhand with netherite_sword");
            server.runCommand("effect give @a strength 600 4 true");
            // Each valve takes a player's blows and bursts; the harvest goes on until the last
            for (int burst = 1; burst < TentacleValves.HEIGHTS.length; burst++)
            {
                strike(context, server, node, burst);
                int expected = burst;
                waitFor(context, server, 40, () -> "Expected " + expected + " valves burst", minecraft -> Integer.bitCount(breach(minecraft, node).valvesBurst()) == expected);
                expect(server.computeOnServer(minecraft -> breach(minecraft, node).stage()) == HarvestStage.HARVEST, "Expected the harvest on while a valve holds");
            }
            long fleshBefore = flesh(server, x, z, dockY);

            // The last bursts, and the tentacle tears loose
            strike(context, server, node, TentacleValves.HEIGHTS.length);
            waitFor(context, server, 40, "Expected the tentacle torn loose", minecraft -> breach(minecraft, node).isSevered());
            expect(server.computeOnServer(minecraft -> breach(minecraft, node).stage()) == HarvestStage.DESCENT, "Expected the harvest halted");
            // Where the front stands, its ring and how far round it, to see it go no further
            int[] front = server.computeOnServer(minecraft -> new int[] { breach(minecraft, node).harvestRadius(), breach(minecraft, node).harvestIndex() });
            expect(server.computeOnServer(minecraft -> valves(minecraft, node).isEmpty()), "Expected no valve left hanging");
            waitForClient(context, 100, "Expected the client to see it torn loose", minecraft ->
                    BreachSkiesClient.skies().stream().anyMatch(sky -> sky.severedAt() != Long.MIN_VALUE));
            context.waitTicks(40);
            aimFrom(context, server, x + 0.5, FLAT_FEET + 4, z + 30.5, x + 0.5, dockY + 30, z + 0.5, 1);
            context.takeScreenshot("breach-sever-torn");
            context.waitTicks(200);
            int[] frontAfter = server.computeOnServer(minecraft -> new int[] { breach(minecraft, node).harvestRadius(), breach(minecraft, node).harvestIndex() });
            expect(java.util.Arrays.equals(front, frontAfter), "Expected the harvest's front halted, it went from " + java.util.Arrays.toString(front) + " to "
                                                              + java.util.Arrays.toString(frontAfter));
            long fleshAfter = flesh(server, x, z, dockY);
            expect(fleshAfter > fleshBefore + 3, "Expected its lowest reach fallen by the spire, flesh went from " + fleshBefore + " to " + fleshAfter);
            aimFrom(context, server, x + 0.5, FLAT_FEET + 6, z + 18.5, x + 0.5, FLAT_FEET + 4, z + 0.5, 5);
            context.takeScreenshot("breach-sever-fallen");

            // Left long enough, a new one lowers
            server.runCommand("execute positioned " + (x + 0.5) + " " + FLAT_FEET + " " + (z + 0.5) + " run voidheart invasion descent skip "
                    + (InvasionBalance.REDESCENT_TICKS / 20 + 1));
            waitFor(context, server, 100, "Expected a new tentacle lowering", minecraft ->
            {
                var breach = breach(minecraft, node);
                return !breach.isSevered() && breach.descentFrom() != Long.MIN_VALUE && breach.valvesBurst() == 0;
            });
        }
        finally
        {
            hideGui(context, hidden);
        }
    }

    private static Breach breach(MinecraftServer minecraft, LeyNode node)
    {
        return BreachState.get(minecraft.overworld()).breach(node.id());
    }

    /**
     * How many blocks of flesh stand round the spire, over the ground and under its crown.
     */
    private static long flesh(net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server, int x, int z, int dockY)
    {
        return server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var around = new AABB(x - 10, FLAT_FEET, z - 10, x + 11, dockY + 4, z + 11);
            return net.minecraft.core.BlockPos.betweenClosedStream(around).filter(pos -> level.getBlockState(pos).is(InvasionContent.BREACH_FLESH)
                    || level.getBlockState(pos).is(InvasionContent.SEVERED_TISSUE)).count();
        });
    }

    /**
     * Strikes the nearest valve by hand, aiming at it and pressing attack between swings, until as many valves have burst as asked.
     */
    private static void strike(ClientGameTestContext context, net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server, LeyNode node,
            int burst)
    {
        for (int swing = 0; swing < STRIKE_SWINGS; swing++)
        {
            if (server.computeOnServer(minecraft -> Integer.bitCount(breach(minecraft, node).valvesBurst()) >= burst))
                return;
            var at = server.computeOnServer(minecraft -> valves(minecraft, node).getFirst().getBoundingBox().getCenter());
            aimFrom(context, server, at.x, at.y - 1.6, at.z + 3.2, at.x, at.y, at.z, 2);
            expect(context.computeOnClient(minecraft -> minecraft.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof TentacleValve),
                    "Expected the crosshair on a valve");
            context.getInput().pressKey(options -> options.keyAttack);
            context.waitTicks(STRIKE_COOLDOWN);
        }
        expect(false, "Expected " + burst + " valves burst by hand within " + STRIKE_SWINGS + " swings");
    }

    // How many swings a valve may take at most, and how long a swing waits for the sword to come back up
    private static final int STRIKE_SWINGS   = 40;
    private static final int STRIKE_COOLDOWN = 14;

    private static List<TentacleValve> valves(MinecraftServer minecraft, LeyNode node)
    {
        return List.copyOf(minecraft.overworld().getEntities(InvasionContent.TENTACLE_VALVE, valve -> valve.isAlive() && valve.node() == node.id()));
    }
}
