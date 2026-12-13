package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.minecraft.client.CameraType;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.voxelindustry.voidheart.client.render.invasion.BreachSkiesClient;
import net.voxelindustry.voidheart.client.render.invasion.OvercastClient;
import net.voxelindustry.voidheart.client.render.invasion.SkyTearRender;
import net.voxelindustry.voidheart.common.invasion.BreachShapes;
import net.voxelindustry.voidheart.common.invasion.BreachSpire;
import net.voxelindustry.voidheart.common.invasion.BreachState;
import net.voxelindustry.voidheart.common.invasion.HarvestStage;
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
 * What a breach does to the sky over its region: from the gathering a bruised overcast closes in over whoever comes under it, thinning toward its edge
 * and clearing from whoever leaves; from the call the ribcage closes into a spire and a rift opens in the sky over the breach, from a dark spot to whole,
 * showing from far off, and a rib broken brings the spire down.
 * Screenshots at each step for review. Run it alone with -PgameTest=BreachSky.
 */
public class BreachSkyClientTest implements FabricClientGameTest
{
    @Override
    public void runTest(ClientGameTestContext context)
    {
        boolean hidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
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
            waitFor(context, server, 200, "Expected the breach to form", minecraft ->
            {
                var breach = BreachState.get(minecraft.overworld()).breach(node.id());
                return breach != null && breach.isFormed();
            });

            hideGui(context, true);
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            aimFrom(context, server, x + 0.5, FLAT_FEET + 2, z + 40.5, x + 0.5, FLAT_FEET + 30, z - 60, 20);
            context.takeScreenshot("breach-sky-clear");

            // The gathering: the overcast closes in over a minute
            server.runCommand("execute as @a at @a run voidheart invasion stage gathering");
            waitForClient(context, 400, "Expected the client to hear of the gathering", minecraft ->
                    BreachSkiesClient.skies().stream().anyMatch(sky -> sky.stage() == HarvestStage.GATHERING));
            context.waitTicks(OvercastReach.CLOSE_TICKS / 2);
            float half = context.computeOnClient(minecraft -> OvercastClient.thickness(0));
            expect(half > 0.3F && half < 0.7F, "Expected the overcast half closed in after half a minute, is " + half);
            waitForClient(context, OvercastReach.CLOSE_TICKS, "Expected the overcast closed in", minecraft -> OvercastClient.thickness(0) >= 0.999F);
            aimFrom(context, server, x + 0.5, FLAT_FEET + 2, z + 40.5, x + 0.5, FLAT_FEET + 30, z - 60, 5);
            context.takeScreenshot("breach-sky-overcast");

            // Toward its edge it thins, and it clears from whoever leaves
            int edge = InvasionBalance.OVERCAST_RADIUS + 8;
            server.runCommand("tp @a " + (x + 0.5) + " " + (FLAT_FEET + 2) + " " + (z + edge + 0.5));
            waitForClient(context, OvercastReach.CLEAR_TICKS, "Expected the overcast to thin toward its edge", minecraft ->
                    Math.abs(OvercastClient.thickness(0) - OvercastReach.at(edge)) < 0.01F);
            int out = InvasionBalance.OVERCAST_RADIUS + (int) OvercastReach.FADE + 16;
            server.runCommand("tp @a " + (x + 0.5) + " " + (FLAT_FEET + 2) + " " + (z + out + 0.5));
            waitForClient(context, OvercastReach.CLEAR_TICKS, "Expected the overcast to clear past its edge", minecraft -> OvercastClient.thickness(0) <= 0);

            // The call: the rift opens over the breach from a dark spot, seen from under it and from far off
            server.runCommand("tp @a " + (x + 0.5) + " " + (FLAT_FEET + 2) + " " + (z + 40.5));
            context.waitTicks(5);
            server.runCommand("execute as @a at @a run voidheart invasion stage call");
            waitForClient(context, 400, "Expected the client to hear of the call", minecraft ->
                    BreachSkiesClient.skies().stream().anyMatch(sky -> sky.stage() == HarvestStage.CALL));
            // The ribcage closes into its spire over half a minute
            waitFor(context, server, BreachSpire.GROW_TICKS + 400, "Expected the spire to grow whole", minecraft ->
            {
                var breach = BreachState.get(minecraft.overworld()).breach(node.id());
                return breach.spire() > 0 && breach.spire() == BreachShapes.spire(breach).size();
            });
            int top = server.computeOnServer(minecraft ->
            {
                var breach = BreachState.get(minecraft.overworld()).breach(node.id());
                return breach.core().getY() + BreachShapes.spire(breach).stream().mapToInt(block -> block.dy()).max().orElseThrow();
            });
            aimFrom(context, server, x + 0.5, FLAT_FEET + 6, z + 34.5, x + 0.5, (top + FLAT_FEET) / 2D, z + 0.5, 5);
            context.takeScreenshot("breach-sky-spire");

            aimFrom(context, server, x + 0.5, FLAT_FEET + 2, z + 40.5, x + 0.5, SkyTearRender.HEIGHT, z + 0.5, 5);
            context.takeScreenshot("breach-sky-tear-opening");
            context.waitTicks(2400);
            aimFrom(context, server, x + 0.5, FLAT_FEET + 2, z + 40.5, x + 0.5, SkyTearRender.HEIGHT, z + 0.5, 5);
            context.takeScreenshot("breach-sky-tear-open");
            expect(context.computeOnClient(minecraft -> SkyTearRender.drawn()) == 1, "Expected the calling breach's tear drawn in the sky");
            aimFrom(context, server, x + 0.5, FLAT_FEET + 2, z + 8.5, x + 0.5, SkyTearRender.HEIGHT, z + 4.5, 5);
            context.takeScreenshot("breach-sky-tear-under");
            int far = 220;
            server.runCommand("forceload add " + (x - 8) + " " + (z + far - 8) + " " + (x + 8) + " " + (z + far + 8));
            aimFrom(context, server, x + 0.5, FLAT_FEET + 2, z + far + 0.5, x + 0.5, SkyTearRender.HEIGHT, z + 0.5, 40);
            context.takeScreenshot("breach-sky-tear-far");

            // A rib broken brings the spire down
            var crown = server.computeOnServer(minecraft ->
            {
                var breach = BreachState.get(minecraft.overworld()).breach(node.id());
                return breach.core().above(net.voxelindustry.voidheart.common.invasion.SpirePlan.crownTop(BreachShapes.spire(breach)));
            });
            expect(server.computeOnServer(minecraft -> !minecraft.overworld().getBlockState(crown).isAir()), "Expected the spire's crown standing at " + crown);
            server.runCommand("tp @a " + (x + 0.5) + " " + (FLAT_FEET + 2) + " " + (z + 12.5));
            context.waitTicks(5);
            server.runCommand("execute as @a at @a run voidheart invasion ribs break");
            waitFor(context, server, 100, "Expected the spire to fall with a rib", minecraft ->
                    BreachState.get(minecraft.overworld()).breach(node.id()).spire() == 0);
            expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(crown).isAir()), "Expected the spire's crown gone");
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            hideGui(context, hidden);
        }
    }
}
