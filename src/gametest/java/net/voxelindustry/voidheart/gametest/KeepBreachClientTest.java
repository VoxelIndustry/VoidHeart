package net.voxelindustry.voidheart.gametest;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.voxelindustry.voidheart.common.content.research.DiscoveryPlaces;
import net.voxelindustry.voidheart.common.content.research.KnowledgeState;
import net.voxelindustry.voidheart.common.energy.FoundationBalance;
import net.voxelindustry.voidheart.common.invasion.Breaches;
import net.voxelindustry.voidheart.common.invasion.keep.KeepStage;
import net.voxelindustry.voidheart.common.invasion.keep.KeepState;
import net.voxelindustry.voidheart.common.invasion.keep.KeepTrigger;
import net.voxelindustry.voidheart.common.invasion.keep.Keeps;
import net.voxelindustry.voidheart.common.ley.Ley;
import net.voxelindustry.voidheart.common.ley.LeyNode;
import net.voxelindustry.voidheart.common.ley.flow.LeyTopology;
import net.voxelindustry.voidheart.common.ley.taint.LeyTaint;
import net.voxelindustry.voidheart.common.ley.taint.LeyTaintState;

import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_FEET;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.freezeTime;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitFor;

/**
 * The taint ledger and keep breaches on a real node of a flat world: taint from two named players and from nobody, each named in proportion on the node
 * and on its downstream neighbour through real taint windows; the share held by a player who has entered the Underway qualifying the node; breaking it
 * as a keep, which a flesh breach then can't take, its lines carrying nothing and its taint held full; its clock running while loaded and set to a stage
 * by command; and the keep and the names kept through a reload. Run it alone with -PgameTest=KeepBreach.
 */
public class KeepBreachClientTest implements FabricClientGameTest
{
    // One entered the Underway, the other never did
    private static final UUID   DELVER   = new UUID(0x4B45_4550L, 1);
    private static final UUID   STAYER   = new UUID(0x4B45_4550L, 2);
    private static final int    TAINTING = 40;
    private static final double SHARE_SLACK = 0.03;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        TestWorldSave save;
        LeyNode node;
        long downstream;
        try (var world = context.worldBuilder().create())
        {
            save = world.getWorldSave();
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode creative @a");
            server.runCommand("voidheart invasion breaking off");
            server.runOnServer(KeepBreachClientTest::clearTaint);

            node = findNodeWithDownstream(server);
            downstream = server.computeOnServer(minecraft -> LeyTopology.get(minecraft.overworld()).orElseThrow().downstream(node.id())[0]);
            server.runCommand("forceload add " + (node.x() - 24) + " " + (node.z() - 24) + " " + (node.x() + 24) + " " + (node.z() + 24));
            server.runOnServer(minecraft -> KnowledgeState.get(minecraft).of(DELVER).discover(DiscoveryPlaces.UNDERWAY));

            taintFromThree(context, server, node);
            checkSharesOnTheNode(server, node);
            checkNamesTravelDownstream(server, downstream);
            checkTheNodeQualifies(server, node);

            breakAsKeep(context, server, node);
            checkTheClockRuns(context, server, node);
        }

        try (var world = save.open())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runOnServer(minecraft ->
            {
                var keep = KeepState.get(minecraft.overworld()).get(node.id());
                expect(keep != null, "The keep should still stand after a reload");
                expect(keep.stage() == KeepStage.CITY, "The keep should keep its clock through a reload, stands at " + keep.stage());
                double named = LeyTaintState.get(minecraft.overworld()).ledger().shares(downstream).getDouble(DELVER);
                expect(named > 0, "The downstream node should keep its names through a reload");
            });
            server.runCommand("execute positioned " + node.x() + " " + FLAT_FEET + " " + node.z() + " run voidheart invasion keep clear");
            server.runOnServer(KeepBreachClientTest::clearTaint);
        }
    }

    private static LeyNode findNodeWithDownstream(TestServerContext server)
    {
        var found = server.computeOnServer(minecraft ->
        {
            var topology = LeyTopology.get(minecraft.overworld()).orElseThrow();
            LeyNode best = null;
            for (var region : topology.lattice().regionsAround(0, 0, 1024, true))
            {
                for (var candidate : region.nodes())
                {
                    if (topology.downstream(candidate.id()).length == 0)
                        continue;
                    if (best == null || (long) candidate.x() * candidate.x() + (long) candidate.z() * candidate.z() < (long) best.x() * best.x() + (long) best.z() * best.z())
                        best = candidate;
                }
            }
            return best;
        });
        expect(found != null, "Expected a ley node with a downstream neighbour");
        return found;
    }

    /**
     * Each tick, half of a point of taint from the delver, a quarter from the stayer and a quarter from nobody.
     */
    private static void taintFromThree(ClientGameTestContext context, TestServerContext server, LeyNode node)
    {
        for (int tick = 0; tick < TAINTING; tick++)
        {
            server.runOnServer(minecraft ->
            {
                var level = minecraft.overworld();
                Ley.addTaint(level, node.id(), 0.5F, DELVER);
                Ley.addTaint(level, node.id(), 0.25F, STAYER);
                Ley.addTaint(level, node.id(), 0.25F, null);
            });
            context.waitTick();
        }
        // Past a window or two, so the gains pass downstream and heal with the names
        context.waitTicks(45);
    }

    private static void checkSharesOnTheNode(TestServerContext server, LeyNode node)
    {
        server.runOnServer(minecraft ->
        {
            var state = LeyTaintState.get(minecraft.overworld());
            float taint = state.taint(node.id());
            expect(taint > TAINTING * 0.9F, "The node should hold about " + TAINTING + " taint, holds " + taint);
            double delver = state.ledger().shares(node.id()).getDouble(DELVER) / taint;
            double stayer = state.ledger().shares(node.id()).getDouble(STAYER) / taint;
            expect(Math.abs(delver - 0.5) < SHARE_SLACK, "The delver should hold half the node's taint, holds " + delver);
            expect(Math.abs(stayer - 0.25) < SHARE_SLACK, "The stayer should hold a quarter of the node's taint, holds " + stayer);
        });
    }

    private static void checkNamesTravelDownstream(TestServerContext server, long downstream)
    {
        server.runOnServer(minecraft ->
        {
            var state = LeyTaintState.get(minecraft.overworld());
            float taint = state.taint(downstream);
            expect(taint > 1, "The downstream neighbour should take a share of the gains, holds " + taint);
            double delver = state.ledger().shares(downstream).getDouble(DELVER);
            double stayer = state.ledger().shares(downstream).getDouble(STAYER);
            expect(stayer > 0 && Math.abs(delver / stayer - 2) < 0.1, "Names should pass downstream in proportion, delver " + delver + " to stayer " + stayer);
            expect(Math.abs(delver / taint - 0.5) < SHARE_SLACK, "The delver should hold half of what passed downstream, holds " + delver / taint);
        });
    }

    private static void checkTheNodeQualifies(TestServerContext server, LeyNode node)
    {
        server.runCommand("execute positioned " + node.x() + " " + FLAT_FEET + " " + node.z() + " run voidheart ley taint tainters");
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            double underway = Keeps.underwayShare(level, node.id());
            expect(Math.abs(underway - 0.5) < SHARE_SLACK, "Only the delver's half should count as the Underway's, counted " + underway);
            expect(KeepTrigger.qualifies(underway), "Half the taint held from the Underway should qualify the node");
            var stayerOnly = LeyTaintState.get(level).ledger().shareOf(node.id(), LeyTaintState.get(level).taint(node.id()), STAYER::equals);
            expect(!KeepTrigger.qualifies(stayerOnly - 0.01), "The stayer's quarter alone, less a hair, should not");
        });
    }

    private static void breakAsKeep(ClientGameTestContext context, TestServerContext server, LeyNode node)
    {
        server.runCommand("execute positioned " + node.x() + " " + FLAT_FEET + " " + node.z() + " run voidheart invasion keep");
        context.waitTicks(25);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            expect(KeepState.get(level).isBroken(node.id()), "The node should have broken as a keep");
            expect(Breaches.isBroken(level, node.id()), "A keep's node should count as broken");
            expect(Breaches.breakNode(level, node.id()) == null, "A flesh breach should not take a keep's node");
            expect(Ley.lineFlowAt(level, new BlockPos(node.x(), FLAT_FEET, node.z())) == 0, "A keep's node should carry nothing");
            expect(LeyTaintState.get(level).taint(node.id()) == FoundationBalance.MAX_TAINT, "A keep's node should be held at full taint");
        });
    }

    private static void checkTheClockRuns(ClientGameTestContext context, TestServerContext server, LeyNode node)
    {
        double before = server.computeOnServer(minecraft -> KeepState.get(minecraft.overworld()).get(node.id()).progress());
        waitFor(context, server, 200, "the keep's clock to run while its ground is loaded",
                minecraft -> KeepState.get(minecraft.overworld()).get(node.id()).progress() > before + 0.05);

        server.runCommand("execute positioned " + node.x() + " " + FLAT_FEET + " " + node.z() + " run voidheart invasion keep stage city");
        server.runCommand("execute positioned " + node.x() + " " + FLAT_FEET + " " + node.z() + " run voidheart invasion keep where");
        server.runOnServer(minecraft ->
        {
            var keep = KeepState.get(minecraft.overworld()).get(node.id());
            expect(keep.stage() == KeepStage.CITY, "The stage command should set the keep at the city, stands at " + keep.stage());
        });
    }

    private static void clearTaint(MinecraftServer minecraft)
    {
        var state = LeyTaintState.get(minecraft.overworld());
        for (long tainted : new LongArrayList(state.tainted()))
            state.set(tainted, 0);
        LeyTaint.clear();
    }
}
