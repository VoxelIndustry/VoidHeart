package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.voxelindustry.voidheart.client.render.invasion.BreachSkiesClient;
import net.voxelindustry.voidheart.client.render.invasion.OvercastClient;
import net.voxelindustry.voidheart.client.render.invasion.SporeRainClient;
import net.voxelindustry.voidheart.common.invasion.BreachState;
import net.voxelindustry.voidheart.common.invasion.HarvestStage;
import net.voxelindustry.voidheart.common.invasion.InfestationState;
import net.voxelindustry.voidheart.common.invasion.InvasionBalance;
import net.voxelindustry.voidheart.common.invasion.OvercastReach;
import net.voxelindustry.voidheart.common.ley.flow.LeyTopology;

import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_FEET;
import static net.voxelindustry.voidheart.gametest.GameTestKit.aimFrom;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.freezeTime;
import static net.voxelindustry.voidheart.gametest.GameTestKit.hideGui;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitFor;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitForClient;

/**
 * A calling breach's spore rain on a flat world: spores drift down round a player under its overcast, a clump dropped on purpose falls and bursts into a
 * nexus where it lands, and left alone the breach drops one of its own within its beat. Screenshots of the rain and a falling clump for review. Run it
 * alone with -PgameTest=BreachSpores.
 */
public class BreachSporesClientTest implements FabricClientGameTest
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
            int reach = InvasionBalance.OVERCAST_RADIUS;
            // The whole overcast loaded and ticking, so spores find untainted land anywhere under it
            server.runCommand("forceload add " + (x - reach) + " " + (z - reach) + " " + x + " " + (z + reach));
            server.runCommand("forceload add " + (x + 1) + " " + (z - reach) + " " + (x + reach) + " " + (z + reach));
            server.runCommand("tp @a " + (x + 0.5) + " " + (FLAT_FEET + 2) + " " + (z + 70.5));
            world.getConnection().waitForChunksRender();

            server.runCommand("execute as @a run voidheart invasion break");
            waitFor(context, server, 200, "Expected the breach to form", minecraft ->
            {
                var breach = BreachState.get(minecraft.overworld()).breach(node.id());
                return breach != null && breach.isFormed();
            });
            server.runCommand("execute as @a at @a run voidheart invasion stage call");
            waitForClient(context, 400, "Expected the client to hear of the call", minecraft ->
                    BreachSkiesClient.skies().stream().anyMatch(sky -> sky.stage() == HarvestStage.CALL));
            long called = server.computeOnServer(minecraft -> minecraft.overworld().getGameTime());

            // The rain falls round whoever stands under the overcast
            waitForClient(context, OvercastReach.CLOSE_TICKS + 100, "Expected the overcast to close in", minecraft -> OvercastClient.thickness(0) >= 0.999F);
            waitForClient(context, 200, "Expected spores drifting down round the player", minecraft -> SporeRainClient.alive() >= 10);
            System.out.println("[Spores] " + context.computeOnClient(minecraft -> SporeRainClient.alive()) + " spores alive under the overcast");
            hideGui(context, true);
            aimFrom(context, server, x + 0.5, FLAT_FEET + 2, z + 70.5, x + 0.5, FLAT_FEET + 8, z + 50.5, 20);
            context.takeScreenshot("breach-spores-rain");

            // A clump dropped on the land ahead falls, then bursts into a nexus there
            int landX = x + 12, landZ = z + 80;
            server.runCommand("execute positioned " + (landX + 0.5) + " " + FLAT_FEET + " " + (landZ + 0.5) + " run voidheart invasion spore");
            var ground = new BlockPos(landX, FLAT_FEET - 1, landZ);
            context.waitTicks(InvasionBalance.SPORE_FALL_TICKS / 2);
            aimFrom(context, server, x + 0.5, FLAT_FEET + 2, z + 70.5, landX + 0.5, FLAT_FEET + InvasionBalance.SPORE_FALL_HEIGHT * 0.6, landZ + 0.5, 1);
            context.takeScreenshot("breach-spores-clump");
            waitFor(context, server, InvasionBalance.SPORE_FALL_TICKS + 40, "Expected the clump to burst into a nexus where it landed", minecraft ->
                    InfestationState.get(minecraft.overworld()).at(ground) != null);
            hideGui(context, false);

            // Left alone, the breach drops its own within its beat
            int planted = server.computeOnServer(minecraft -> InfestationState.get(minecraft.overworld()).all().size());
            long waited = server.computeOnServer(minecraft -> minecraft.overworld().getGameTime()) - called;
            waitFor(context, server, (int) Math.max(0, InvasionBalance.SPORE_CLUMP_TICKS - waited) + InvasionBalance.SPORE_CLUMP_TICKS
                    + InvasionBalance.SPORE_FALL_TICKS + 40, "Expected the breach to sow a nexus of its own", minecraft ->
                    InfestationState.get(minecraft.overworld()).all().size() > planted);
        }
        finally
        {
            hideGui(context, hidden);
        }
    }
}
