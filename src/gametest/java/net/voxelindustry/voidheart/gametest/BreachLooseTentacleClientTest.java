package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.locale.Language;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.invasion.BreachSkiesClient;
import net.voxelindustry.voidheart.common.invasion.Breach;
import net.voxelindustry.voidheart.common.invasion.BreachCoreTile;
import net.voxelindustry.voidheart.common.invasion.BreachShapes;
import net.voxelindustry.voidheart.common.invasion.BreachState;
import net.voxelindustry.voidheart.common.invasion.BreachWarnings;
import net.voxelindustry.voidheart.common.invasion.HarvestStage;
import net.voxelindustry.voidheart.common.invasion.InvasionBalance;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.invasion.SpirePlan;
import net.voxelindustry.voidheart.common.invasion.TentacleGrip;
import net.voxelindustry.voidheart.common.invasion.TentacleSlump;
import net.voxelindustry.voidheart.common.invasion.TentacleValve;
import net.voxelindustry.voidheart.common.invasion.TentacleValves;
import net.voxelindustry.voidheart.common.ley.LeyNode;
import net.voxelindustry.voidheart.common.ley.flow.LeyTopology;
import net.voxelindustry.voidheart.compat.jade.BreachProvider;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_FEET;
import static net.voxelindustry.voidheart.gametest.GameTestKit.aimFrom;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.freezeTime;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitFor;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitForClient;

/**
 * A docked tentacle whose ribs are broken, on a flat world: it swings loose, its valves with it, and is caught again once the ribs have regrown. And what
 * tells a player the sky tear holds the breach open: as they come near, as the last rib falls, as the suture is paid in full, and Jade all along. Run it
 * alone with -PgameTest=BreachLooseTentacle.
 */
public class BreachLooseTentacleClientTest implements FabricClientGameTest
{
    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");
            server.runCommand("gamerule spawn_mobs false");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

            var node = server.computeOnServer(minecraft -> LeyTopology.get(minecraft.overworld()).flatMap(topology -> topology.lattice().nearestNode(0, 0)).orElse(null));
            expect(node != null, "Expected a ley lattice in the overworld");
            int x = node.x(), z = node.z();
            server.runCommand("forceload add " + (x - 32) + " " + (z - 32) + " " + (x + 32) + " " + (z + 32));
            server.runCommand("tp @a " + (x + 0.5) + " " + (FLAT_FEET + 2) + " " + (z + 30.5));
            world.getConnection().waitForChunksRender();
            server.runCommand("execute as @a run voidheart invasion break");
            waitFor(context, server, 200, "Expected the breach to form", minecraft -> breach(minecraft, node) != null && breach(minecraft, node).isFormed());
            var at = "execute positioned " + (x + 0.5) + " " + FLAT_FEET + " " + (z + 0.5) + " run voidheart invasion ";
            expect(jade(server, node).stream().noneMatch(line -> line.contains("sky")), "Expected no word of a sky tear before it opens");

            server.runCommand(at + "stage harvest");
            heard(context, BreachWarnings.SKY_KEY, "Near a breach whose sky has just torn");
            waitFor(context, server, 1200, "Expected the breach docked, held and its valves hung", minecraft -> breach(minecraft, node).stage() == HarvestStage.HARVEST
                    && valves(minecraft, node).size() == TentacleValves.HEIGHTS.length && breach(minecraft, node).grip().looseness(minecraft.overworld().getGameTime()) == 0);
            double held = swing(context, server, node);

            int dockY = server.computeOnServer(minecraft -> breach(minecraft, node).core().getY() + SpirePlan.crownTop(BreachShapes.spire(breach(minecraft, node))) + 1);
            aimFrom(context, server, x + 0.5, FLAT_FEET + 4, z + 40.5, x + 0.5, dockY - 4, z + 0.5, 5);
            server.runCommand(at + "ribs break all");
            waitForClient(context, 100, "Expected the client to see it loose", minecraft -> BreachSkiesClient.skies().stream().anyMatch(sky -> sky.docked() && sky.grip().loose()));
            context.takeScreenshot("breach-loose-fall-start");
            context.waitTicks(TentacleGrip.LOOSEN_TICKS / 2);
            context.takeScreenshot("breach-loose-fall-middle");
            heard(context, BreachWarnings.BARED_SKY_KEY, "The last rib falling under a torn sky");
            context.waitTicks(TentacleGrip.LOOSEN_TICKS / 2);
            context.takeScreenshot("breach-loose-fall-end");
            context.takeScreenshot("breach-loose-0");
            double loose = swing(context, server, node);
            context.takeScreenshot("breach-loose-1");
            expect(loose > held + 3, "Expected its lowest valve to swing with it once loose, it swung " + loose + " blocks against " + held + " held");
            aimFrom(context, server, x + 0.5, FLAT_FEET + 34, z + 34.5, x + 0.5, FLAT_FEET, z + 0.5, 5);
            context.takeScreenshot("breach-loose-above");
            // From beside the way it lies out
            double heading = server.computeOnServer(minecraft -> TentacleSlump.heading(minecraft.overworld().getGameTime(), Breach.seedOf(node.id())));
            double midX = x + 0.5 + Math.cos(heading) * 14, midZ = z + 0.5 + Math.sin(heading) * 14;
            aimFrom(context, server, midX - Math.sin(heading) * 22, FLAT_FEET + 5, midZ + Math.cos(heading) * 22, midX, FLAT_FEET + 3, midZ, 5);
            context.takeScreenshot("breach-loose-side");
            strikeEach(context, server, node);

            // Paid in full, it says why it stays open, and Jade does too
            server.runCommand(at + "suture");
            heard(context, BreachWarnings.HELD_KEY, "A suture paid in full under a torn sky");
            context.waitTicks(40);
            expect(server.computeOnServer(minecraft -> !breach(minecraft, node).siege().isClosing()), "Expected the breach held open by its sky tear");
            var lines = jade(server, node);
            expect(lines.contains("voidheart.jade.breach.sky") && lines.contains("voidheart.jade.breach.tentacle") && lines.contains("voidheart.jade.breach.suture"),
                    "Expected Jade to tell of the sky tear, its tentacle and the suture, told " + lines);
            aimFrom(context, server, x + 0.5, FLAT_FEET + 1, z + 3.5, x + 0.5, FLAT_FEET + 0.1, z + 0.5, 20);
            context.takeScreenshot("breach-loose-jade");

            // Left alone, its ribs and spire stand again and catch it
            aimFrom(context, server, x + 0.5, FLAT_FEET + 4, z + 40.5, x + 0.5, dockY - 4, z + 0.5, 5);
            waitFor(context, server, 12000, "Expected the regrown spire to take hold of it", minecraft -> !breach(minecraft, node).grip().loose());
            context.takeScreenshot("breach-loose-caught-start");
            context.waitTicks(TentacleGrip.LOOSEN_TICKS / 2);
            context.takeScreenshot("breach-loose-caught-middle");
            waitFor(context, server, TentacleGrip.LOOSEN_TICKS * 2, "Expected the regrown spire to catch it", minecraft ->
                    breach(minecraft, node).grip().looseness(minecraft.overworld().getGameTime()) == 0);
            context.takeScreenshot("breach-loose-caught-end");
            expect(swing(context, server, node) < held + 1.5, "Expected its valves steady once caught again");

            // Severed, Jade points at the cannon
            server.runCommand(at + "valve burst all");
            waitFor(context, server, 100, "Expected the tentacle torn loose", minecraft -> breach(minecraft, node).isSevered());
            expect(jade(server, node).contains("voidheart.jade.breach.cannon"), "Expected Jade to name the cannon once nothing hangs from the sky tear");
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
        }
    }

    /**
     * How far across its lowest valve comes over ten seconds, in blocks.
     */
    private static double swing(ClientGameTestContext context, TestServerContext server, LeyNode node)
    {
        var from = lowest(server, node);
        double widest = 0;
        for (int step = 0; step < 40; step++)
        {
            context.waitTicks(5);
            var now = lowest(server, node);
            widest = Math.max(widest, Math.hypot(now.x - from.x, now.z - from.z));
        }
        return widest;
    }

    /**
     * Strikes every valve once by hand, standing on the ground beside it, which only one slumped to the ground lets a player do.
     */
    private static void strikeEach(ClientGameTestContext context, TestServerContext server, LeyNode node)
    {
        server.runCommand("item replace entity @a weapon.mainhand with netherite_sword");
        for (int index = 0; index < TentacleValves.HEIGHTS.length; index++)
        {
            int struck = index;
            for (int swing = 0; swing < 10 && health(server, node, struck) >= InvasionBalance.VALVE_HEALTH; swing++)
            {
                double[] from = server.computeOnServer(minecraft ->
                {
                    var valve = valve(minecraft, node, struck);
                    var away = valve.side().getOpposite();
                    var middle = valve.getBoundingBox().getCenter();
                    double out = valve.getBbWidth() / 2 + 1.2;
                    return new double[] { middle.x + away.getStepX() * out, middle.z + away.getStepZ() * out, middle.x, Math.min(middle.y, valve.getBoundingBox().minY + 0.5),
                            middle.z };
                });
                aimFrom(context, server, from[0], FLAT_FEET, from[1], from[2], from[3], from[4], 2);
                context.getInput().pressKey(options -> options.keyAttack);
                context.waitTicks(14);
            }
            expect(health(server, node, struck) < InvasionBalance.VALVE_HEALTH, "Expected valve " + struck + " struck by hand from the ground");
            if (struck == 0)
                context.takeScreenshot("breach-loose-valve");
        }
    }

    private static TentacleValve valve(MinecraftServer minecraft, LeyNode node, int index)
    {
        return valves(minecraft, node).stream().filter(valve -> valve.valve() == index).findFirst().orElseThrow();
    }

    private static float health(TestServerContext server, LeyNode node, int index)
    {
        return server.computeOnServer(minecraft -> valve(minecraft, node, index).getHealth());
    }

    private static Vec3 lowest(TestServerContext server, LeyNode node)
    {
        return server.computeOnServer(minecraft -> valves(minecraft, node).stream().filter(valve -> valve.valve() == 0).findFirst().orElseThrow().position());
    }

    private static List<String> jade(TestServerContext server, LeyNode node)
    {
        return server.computeOnServer(minecraft ->
        {
            var data = new CompoundTag();
            BreachProvider.write(data, (BreachCoreTile) minecraft.overworld().getBlockEntity(breach(minecraft, node).core()));
            return BreachProvider.Client.lines(data).stream()
                    .map(line -> ((net.minecraft.network.chat.contents.TranslatableContents) line.getContents()).getKey()).toList();
        });
    }

    private static void heard(ClientGameTestContext context, String key, String when)
    {
        var expected = context.computeOnClient(minecraft -> Language.getInstance().getOrDefault(key));
        expect(!expected.equals(key), "The line " + key + " should be translated");
        // Long enough for a message holding the void's lines back, such as the cannon's blueprint learned, to be read first
        waitForClient(context, 140, when + " should whisper \"" + expected + "\"", minecraft -> GameTestKit.overlay(minecraft).equals(expected));
    }

    private static List<TentacleValve> valves(MinecraftServer minecraft, LeyNode node)
    {
        return List.copyOf(minecraft.overworld().getEntities(InvasionContent.TENTACLE_VALVE, valve -> valve.isAlive() && valve.node() == node.id()));
    }

    private static Breach breach(MinecraftServer minecraft, LeyNode node)
    {
        return BreachState.get(minecraft.overworld()).breach(node.id());
    }
}
