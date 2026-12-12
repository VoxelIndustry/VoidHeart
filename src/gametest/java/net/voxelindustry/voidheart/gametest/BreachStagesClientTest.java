package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.voxelindustry.voidheart.client.render.invasion.BreachSkiesClient;
import net.voxelindustry.voidheart.common.invasion.BreachSkies;
import net.voxelindustry.voidheart.common.invasion.BreachState;
import net.voxelindustry.voidheart.common.invasion.HarvestStage;
import net.voxelindustry.voidheart.common.ley.flow.LeyTopology;

import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_FEET;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.freezeTime;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitFor;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitForClient;

/**
 * A breach's stages toward the harvest reach the client: a fresh tear is told as its ribcage, its whole ribcage as the gathering, each later stage as
 * its mass is reached, and a breach taken away as none. Run it alone with -PgameTest=BreachStages.
 */
public class BreachStagesClientTest implements FabricClientGameTest
{
    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");

            var node = server.computeOnServer(minecraft -> LeyTopology.get(minecraft.overworld()).flatMap(topology -> topology.lattice().nearestNode(0, 0)).orElse(null));
            expect(node != null, "Expected a ley lattice in the overworld");
            int x = node.x(), z = node.z();
            server.runCommand("forceload add " + (x - 32) + " " + (z - 32) + " " + (x + 32) + " " + (z + 32));
            server.runCommand("tp @a " + (x + 14.5) + " " + (FLAT_FEET + 4) + " " + (z + 14.5));
            world.getConnection().waitForChunksRender();

            server.runCommand("execute as @a run voidheart invasion break");
            waitFor(context, server, 200, "Expected the breach to form", minecraft ->
            {
                var breach = BreachState.get(minecraft.overworld()).breach(node.id());
                return breach != null && breach.isFormed();
            });
            expectStage(context, node.id(), HarvestStage.RIBCAGE);

            for (var stage : new HarvestStage[] { HarvestStage.GATHERING, HarvestStage.CALL, HarvestStage.DESCENT, HarvestStage.HARVEST })
            {
                server.runCommand("execute as @a at @a run voidheart invasion stage " + stage.name().toLowerCase(java.util.Locale.ROOT));
                expectStage(context, node.id(), stage);
            }
            var held = server.computeOnServer(minecraft -> BreachState.get(minecraft.overworld()).breach(node.id()));
            expect(held != null && held.ribs() == held.siege().maxRibs(), "Expected every rib grown by the harvest");

            server.runCommand("execute as @a at @a run voidheart invasion delete");
            waitForClient(context, 100, "Expected the client to forget the deleted breach", minecraft -> BreachSkiesClient.skies().isEmpty());
        }
    }

    private static void expectStage(ClientGameTestContext context, long node, HarvestStage stage)
    {
        waitForClient(context, 400, "Expected the client to see the breach at " + stage, minecraft ->
        {
            for (BreachSkies.Sky sky : BreachSkiesClient.skies())
                if (sky.node() == node)
                    return sky.stage() == stage;
            return false;
        });
    }
}
