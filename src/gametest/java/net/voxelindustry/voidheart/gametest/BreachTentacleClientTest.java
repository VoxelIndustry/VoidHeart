package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.voxelindustry.voidheart.client.render.invasion.BreachSkiesClient;
import net.voxelindustry.voidheart.client.render.invasion.OvercastClient;
import net.voxelindustry.voidheart.client.render.invasion.SkyTearRender;
import net.voxelindustry.voidheart.client.render.invasion.SkyTentacleRender;
import net.voxelindustry.voidheart.common.invasion.Breach;
import net.voxelindustry.voidheart.common.invasion.BreachShapes;
import net.voxelindustry.voidheart.common.invasion.BreachSpire;
import net.voxelindustry.voidheart.common.invasion.BreachState;
import net.voxelindustry.voidheart.common.invasion.HarvestStage;
import net.voxelindustry.voidheart.common.invasion.InvasionBalance;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.invasion.OvercastReach;
import net.voxelindustry.voidheart.common.invasion.SpirePlan;
import net.voxelindustry.voidheart.common.invasion.TentacleDescent;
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
 * A breach's tentacle on a flat world: at the descent it begins lowering out of the sky tear, the client draws it, and the harvest waits for it however
 * much mass the breach holds; it searches over the crown, docks, and the ribs clamp it in sinew, and only then does the harvest start. Screenshots of
 * each part for review. Run it alone with -PgameTest=BreachTentacle.
 */
public class BreachTentacleClientTest implements FabricClientGameTest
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
            server.runCommand("forceload add " + (x - 32) + " " + (z - 32) + " " + (x + 32) + " " + (z + 32));
            server.runCommand("tp @a " + (x + 0.5) + " " + (FLAT_FEET + 2) + " " + (z + 40.5));
            world.getConnection().waitForChunksRender();
            server.runCommand("execute as @a run voidheart invasion break");
            waitFor(context, server, 200, "Expected the breach to form", minecraft -> breach(minecraft, node) != null && breach(minecraft, node).isFormed());

            // The descent begins, and the spire stands whole to dock in
            server.runCommand("execute as @a at @a run voidheart invasion stage descent");
            waitFor(context, server, BreachSpire.GROW_TICKS + 600, "Expected the spire whole and the descent begun", minecraft ->
            {
                var breach = breach(minecraft, node);
                return BreachSpire.whole(breach) && breach.descentFrom() != Long.MIN_VALUE;
            });
            waitForClient(context, 200, "Expected the client to draw the tentacle", minecraft ->
                    BreachSkiesClient.skies().stream().anyMatch(sky -> sky.descentFrom() != Long.MIN_VALUE) && SkyTentacleRender.drawn() == 1);

            // However much mass it holds, the harvest waits for the docking
            server.runCommand("execute as @a at @a run voidheart invasion mass " + InvasionBalance.HARVEST_MASS);
            expect(server.computeOnServer(minecraft -> breach(minecraft, node).stage()) == HarvestStage.DESCENT,
                    "Expected the harvest to wait for the tentacle to dock");

            int dockY = server.computeOnServer(minecraft ->
            {
                var breach = breach(minecraft, node);
                return breach.core().getY() + SpirePlan.crownTop(BreachShapes.spire(breach)) + 1;
            });
            hideGui(context, true);
            skip(context, server, 60);
            view(context, server, x, z, dockY, "breach-tentacle-lowering");
            skip(context, server, TentacleDescent.LOWER_TICKS / 20 - 60 + 5);
            view(context, server, x, z, dockY, "breach-tentacle-searching");
            aimFrom(context, server, x + 0.5, FLAT_FEET + 4, z + 30.5, x + 0.5, dockY + 10, z + 0.5, 5);
            context.takeScreenshot("breach-tentacle-searching-near");
            // Midway through its search its fingers spread widest, seen from under and level with it
            long into = server.computeOnServer(minecraft -> minecraft.overworld().getGameTime() - breach(minecraft, node).descentFrom()) - TentacleDescent.LOWER_TICKS;
            skip(context, server, (int) Math.max(0, (TentacleDescent.SEARCH_TICKS / 2 - into) / 20));
            aimFrom(context, server, x + 0.5, dockY - 4, z + 18.5, x + 0.5, dockY + 9, z + 0.5, 5);
            context.takeScreenshot("breach-tentacle-fingers");
            aimFrom(context, server, x + 14.5, dockY + 14, z + 10.5, x + 0.5, dockY + 16, z + 0.5, 5);
            context.takeScreenshot("breach-tentacle-close");

            skip(context, server, TentacleDescent.SEARCH_TICKS / 20 + TentacleDescent.DOCK_TICKS / 20 + 1);
            waitFor(context, server, 100, "Expected the tentacle to dock", minecraft -> breach(minecraft, node).isDocked());
            expect(server.computeOnServer(minecraft -> breach(minecraft, node).stage()) == HarvestStage.HARVEST, "Expected the harvest to start on docking");
            var clamp = server.computeOnServer(minecraft ->
            {
                var breach = breach(minecraft, node);
                var first = SpirePlan.clamp(BreachShapes.spire(breach)).getFirst();
                return breach.core().offset(first.dx(), first.dy(), first.dz());
            });
            expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(clamp).is(InvasionContent.RIB_SINEW)),
                    "Expected the ribs to clamp the docked tip in sinew");
            waitForClient(context, 100, "Expected the client to see it docked", minecraft -> BreachSkiesClient.skies().stream().anyMatch(BreachSkiesBits::docked));
            view(context, server, x, z, dockY, "breach-tentacle-docked");
            aimFrom(context, server, x + 0.5, FLAT_FEET + 4, z + 30.5, x + 0.5, dockY + 10, z + 0.5, 5);
            context.takeScreenshot("breach-tentacle-docked-near");
            context.waitTicks(TentacleDescent.SWALLOW_RISE / 2);
            context.takeScreenshot("breach-tentacle-swallow");
            aimFrom(context, server, x + 0.5, dockY - 4, z + 22.5, x + 0.5, dockY + 2, z + 0.5, 5);
            context.takeScreenshot("breach-tentacle-dock-close");

            // Under the overcast once it has closed in and the tear has opened whole, the tentacle hanging out of the tear down to the spire
            int under = InvasionBalance.OVERCAST_RADIUS - (int) OvercastReach.FADE;
            server.runCommand("tp @a " + (x + 0.5) + " " + (FLAT_FEET + 2) + " " + (z + under + 0.5));
            context.waitTicks(SkyTearRender.OPEN_TICKS);
            waitForClient(context, OvercastReach.CLOSE_TICKS + 200, "Expected the overcast closed in", minecraft -> OvercastClient.thickness(0) >= 0.999F);
            expect(context.computeOnClient(minecraft -> SkyTearRender.drawn()) == 1, "Expected the tear drawn in the sky");
            double middle = FLAT_FEET + under * Math.tan(Math.toRadians(40));
            aimFrom(context, server, x + 0.5, FLAT_FEET, z + under + 0.5, x + 0.5, middle, z + 0.5, 20);
            context.takeScreenshot("breach-tentacle-overcast-wide");
            aimFrom(context, server, x + 0.5, FLAT_FEET, z + under + 0.5, x + 0.5, SkyTearRender.HEIGHT, z + 0.5, 20);
            context.takeScreenshot("breach-tentacle-tear-top");
            aimFrom(context, server, x + 0.5, FLAT_FEET, z + 24.5, x + 0.5, SkyTearRender.HEIGHT, z + 0.5, 20);
            context.takeScreenshot("breach-tentacle-tear-under");
        }
        finally
        {
            hideGui(context, hidden);
        }
    }

    private interface BreachSkiesBits
    {
        static boolean docked(net.voxelindustry.voidheart.common.invasion.BreachSkies.Sky sky)
        {
            return sky.docked();
        }
    }

    private static Breach breach(net.minecraft.server.MinecraftServer minecraft, LeyNode node)
    {
        return BreachState.get(minecraft.overworld()).breach(node.id());
    }

    private static void skip(ClientGameTestContext context, TestServerContext server, int seconds)
    {
        server.runCommand("execute as @a at @a run voidheart invasion descent skip " + seconds);
        context.waitTicks(5);
    }

    /**
     * From far enough off to see the whole tentacle from the tear to the spire.
     */
    private static void view(ClientGameTestContext context, TestServerContext server, int x, int z, int dockY, String name)
    {
        double middle = (SkyTearRender.HEIGHT + dockY) / 2;
        aimFrom(context, server, x + 0.5, FLAT_FEET + 2, z + 240.5, x + 0.5, middle, z + 0.5, 20);
        context.takeScreenshot(name);
    }
}
