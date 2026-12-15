package net.voxelindustry.voidheart.gametest;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.RavenousCollectorTile;
import net.voxelindustry.voidheart.common.content.essence.RavenousRelayTile;
import net.voxelindustry.voidheart.common.invasion.BreachState;
import net.voxelindustry.voidheart.common.invasion.InvasionBalance;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBalance;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBreach;
import net.voxelindustry.voidheart.common.invasion.keep.KeepGround;
import net.voxelindustry.voidheart.common.invasion.keep.KeepHolding;
import net.voxelindustry.voidheart.common.invasion.keep.KeepPlan;
import net.voxelindustry.voidheart.common.invasion.keep.KeepState;
import net.voxelindustry.voidheart.common.invasion.keep.KeepTearTile;
import net.voxelindustry.voidheart.common.invasion.keep.Keeps;
import net.voxelindustry.voidheart.common.ley.LeyNode;
import net.voxelindustry.voidheart.common.ley.flow.LeyTopology;
import net.voxelindustry.voidheart.common.ley.taint.LeyTaint;
import net.voxelindustry.voidheart.common.ley.taint.LeyTaintState;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import static net.voxelindustry.voidheart.gametest.GameTestKit.ClientSettings;
import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_FEET;
import static net.voxelindustry.voidheart.gametest.GameTestKit.aimFrom;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.freezeTime;
import static net.voxelindustry.voidheart.gametest.GameTestKit.hideGui;
import static net.voxelindustry.voidheart.gametest.GameTestKit.restoreClient;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitFor;

/**
 * Holding a keep's top on a flat world. The keep risen, its tear hangs in the top chamber held open by its turning bands. A relay standing by pours
 * nothing until bound by hand, and nothing while nobody holds the chamber; with a player in it, it pours no faster than the suture's intake, and a wave
 * comes up the tower to the chamber. Left empty, the suture unwinds and the wave falls back. Held again and paid, the keep closes: the bands stop, the
 * slit draws shut and the bands fall; then its army crumbles, the chamber's roof cracks open, its masonry stays, and its node is scarred. Captures the
 * tear held open, half stitched, a wave come up, each beat of the closing and the ruin. Run it alone with -PgameTest=KeepClosing; the captures are
 * keep-closing-*.png.
 */
public class KeepClosingClientTest implements FabricClientGameTest
{
    private static final int REACH = 72;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("difficulty normal");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("voidheart invasion breaking off");
                server.runOnServer(KeepClosingClientTest::clearTaint);
                hideGui(context, true);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

                var node = nearestNode(server);
                server.runCommand("forceload add " + (node.x() - REACH) + " " + (node.z() - REACH) + " " + (node.x() + REACH) + " " + (node.z() + REACH));
                String at = "execute positioned " + node.x() + " " + FLAT_FEET + " " + node.z() + " run voidheart invasion keep";
                server.runCommand(at);
                server.runCommand(at + " stage curtain");
                server.runCommand(at + " rise all");
                server.runCommand("effect give @a minecraft:resistance 100000 4 true");
                server.runCommand("effect give @a minecraft:saturation 100000 0 true");

                var keep = keep(server, node);
                var tear = KeepHolding.tearPos(keep);
                waitFor(context, server, 200, "The keep's tear should hang in its top chamber",
                        minecraft -> minecraft.overworld().getBlockEntity(tear) instanceof KeepTearTile tile && tile.node() == node.id());

                heldOpen(context, server, world, keep, tear);
                var relay = pours(context, server, world, node, keep, tear);
                waveClimbs(context, server, world, node, keep, tear);
                unwinds(context, server, node, keep);
                closes(context, server, world, node, keep, tear, relay);

                server.runCommand("gamemode creative @a");
                server.runCommand("forceload remove all");
                server.runOnServer(KeepClosingClientTest::clearTaint);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** The tear in its chamber, its bands turning round it, seen from a corner of the chamber. */
    private static void heldOpen(ClientGameTestContext context, TestServerContext server, TestSingleplayerContext world, KeepBreach keep, BlockPos tear)
    {
        server.runCommand("gamemode creative @a");
        server.runCommand("kill @e[type=!player]");
        corner(context, server, keep, tear, 1);
        world.getConnection().waitForChunksRender();
        context.waitTicks(10);
        context.takeScreenshot("keep-closing-held-open");
        context.waitTicks(15);
        context.takeScreenshot("keep-closing-held-open-turned");
    }

    /**
     * A relay of Contravoid in the chamber pours nothing until bound by hand, nothing while nobody holds the chamber, then no faster than the intake.
     */
    private static BlockPos pours(ClientGameTestContext context, TestServerContext server, TestSingleplayerContext world, LeyNode node, KeepBreach keep, BlockPos tear)
    {
        var floor = keep.base() + KeepPlan.CHAMBER_FEET;
        var relay = new BlockPos(keep.x() - 3, floor, keep.z() + 3);
        var collectorPos = new BlockPos(keep.x() - 3, floor, keep.z() - 3);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(collectorPos, VoidHeartBlocks.RAVENOUS_COLLECTOR.defaultBlockState());
            if (!(level.getBlockEntity(collectorPos) instanceof RavenousCollectorTile collector))
                throw new AssertionError("No collector");
            collector.storage().attune(EssenceRegistry.CONTRAVOID);
            collector.storage().fill(EssenceRegistry.CONTRAVOID, KeepBalance.SUTURE_COST + 2000);
            level.setBlockAndUpdate(relay, VoidHeartBlocks.RAVENOUS_RELAY.defaultBlockState());
        });
        context.waitTicks(50);
        expect(paid(server, node) == 0, "A relay not bound to the tear paid its suture");
        server.runOnServer(minecraft -> expect(((RavenousRelayTile) minecraft.overworld().getBlockEntity(relay)).toggleBound() == 1,
                "The relay should bind to the keep's tear it sees"));
        context.waitTicks(60);
        expect(paid(server, node) == 0, "The suture should take nothing while nobody holds the chamber, it holds " + paid(server, node));

        server.runCommand("gamemode survival @a");
        corner(context, server, keep, tear, 1);
        expect(server.computeOnServer(minecraft -> Keeps.groundUnder(minecraft.overworld(), player(minecraft))) == KeepGround.CHAMBER,
                "Standing in the top chamber should count as the keep's chamber for corruption");
        long from = server.computeOnServer(minecraft -> minecraft.overworld().getGameTime());
        context.waitTicks(200);
        int paid = paid(server, node);
        long ticks = server.computeOnServer(minecraft -> minecraft.overworld().getGameTime()) - from;
        System.out.println("[Keep] Suture paid " + paid + " in " + ticks + " ticks held");
        expect(paid > 0, "The suture should pour while the chamber is held");
        expect(paid <= KeepBalance.SUTURE_BURST + ticks * KeepBalance.SUTURE_INTAKE + 1, "The suture should pour no faster than its intake, it took " + paid + " in " + ticks);
        return relay;
    }

    /** A wave stands before the keep's door and climbs the tower to the chamber. */
    private static void waveClimbs(ClientGameTestContext context, TestServerContext server, TestSingleplayerContext world, LeyNode node, KeepBreach keep, BlockPos tear)
    {
        waitFor(context, server, KeepBalance.WAVE_LEAD + 200, "A wave should set out once the suture pours",
                minecraft -> !KeepHolding.wave(minecraft.overworld(), live(minecraft, node)).isEmpty());
        waitFor(context, server, 20 * 90, () -> "The wave should climb to the top chamber; it stands at " + waveAt(server, node),
                minecraft -> KeepHolding.wave(minecraft.overworld(), live(minecraft, node)).stream()
                        .anyMatch(mob -> KeepPlan.inChamber(mob.getX() - (keep.x() + 0.5), mob.getY() - keep.base(), mob.getZ() - (keep.z() + 0.5))));
        corner(context, server, keep, tear, 1);
        world.getConnection().waitForChunksRender();
        context.takeScreenshot("keep-closing-wave");
    }

    /** Left empty, the suture unwinds after its grace and its waves fall back. */
    private static void unwinds(ClientGameTestContext context, TestServerContext server, LeyNode node, KeepBreach keep)
    {
        server.runCommand("gamemode creative @a");
        expect(paid(server, node) > 0, "The suture should hold what it was paid");
        context.waitTicks(KeepBalance.EMPTY_GRACE - 40);
        expect(paid(server, node) > 0, "The suture should wait out its grace before it unwinds");
        waitFor(context, server, KeepBalance.UNWIND_TICKS + 200, () -> "The suture should unwind with the chamber empty, it holds " + paid(server, node),
                minecraft -> live(minecraft, node).hold().paid() == 0);
        context.waitTicks(5);
        expect(server.computeOnServer(minecraft -> KeepHolding.wave(minecraft.overworld(), live(minecraft, node)).isEmpty()),
                "The wave should fall back once the suture has unwound");
    }

    /**
     * Held again and paid, the keep closes: its bands stop, the slit draws shut and the bands fall, then its army crumbles, its chamber cracks open and
     * its node is scarred, its masonry left standing.
     */
    private static void closes(ClientGameTestContext context, TestServerContext server, TestSingleplayerContext world, LeyNode node, KeepBreach keep, BlockPos tear,
                               BlockPos relay)
    {
        server.runCommand("kill @e[type=!player]");
        server.runCommand("gamemode survival @a");
        corner(context, server, keep, tear, 1);
        String at = "execute positioned " + node.x() + " " + FLAT_FEET + " " + node.z() + " run voidheart invasion keep";
        // Its garrison stands again, so there is an army to crumble
        server.runCommand(at + " garrison man");
        server.runCommand(at + " suture pay " + KeepBalance.SUTURE_COST / 2);
        context.waitTicks(10);
        server.runCommand("gamemode creative @a");
        corner(context, server, keep, tear, 1);
        context.waitTicks(5);
        context.takeScreenshot("keep-closing-half-stitched");

        server.runCommand("gamemode survival @a");
        corner(context, server, keep, tear, 1);
        // Paid to within a little of the whole from what it holds now, as the relay may have poured meanwhile, leaving the relay the last of it
        int left = server.computeOnServer(minecraft ->
        {
            var hold = live(minecraft, node).hold();
            hold.force(Math.max(0, KeepBalance.SUTURE_COST - hold.paid() - 60));
            return KeepBalance.SUTURE_COST - hold.paid();
        });
        expect(left > 0, "Some of the suture should be left for the relay to pay, but " + left + " was");
        waitFor(context, server, 200, "The relay should pay the last of the suture and the keep start to close",
                minecraft -> live(minecraft, node).hold().isClosing());
        server.runCommand("gamemode creative @a");
        corner(context, server, keep, tear, 1);
        int army = server.computeOnServer(minecraft -> army(minecraft, node, keep));
        System.out.println("[Keep] Army standing as it closes: " + army);
        expect(army > 0, "The keep's garrison should stand as it starts to close");

        captureAt(context, server, node, 20, "keep-closing-slowing");
        captureAt(context, server, node, 58, "keep-closing-shutting");
        captureAt(context, server, node, 76, "keep-closing-falling");
        waitFor(context, server, KeepBalance.CLOSE_TICKS + 40, "The keep should close once its closing is done",
                minecraft -> KeepState.get(minecraft.overworld()).get(node.id()) == null);
        context.waitTicks(20);
        world.getConnection().waitForChunksRender();
        context.takeScreenshot("keep-closing-fallen");
        aimFrom(context, server, keep.x() + 0.5, keep.base() + KeepPlan.KEEP_ROOF + 8, keep.z() + 12.5, keep.x() + 0.5, keep.base() + KeepPlan.KEEP_ROOF, keep.z() + 0.5);
        world.getConnection().waitForChunksRender();
        context.takeScreenshot("keep-closing-ruin");

        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            expect(army(minecraft, node, keep) == 0, "The keep's army should crumble as it closes");
            expect(level.getBlockEntity(tear) instanceof KeepTearTile tile && tile.isClosed(), "The tear should stay fallen in the ruin");
            expect(!(level.getBlockEntity(tear) instanceof KeepTearTile tile) || !tile.linkable(), "A fallen tear should take no relay");
            int opened = 0;
            for (int dx = -KeepPlan.KEEP_HALF + 1; dx < KeepPlan.KEEP_HALF; dx++)
            {
                for (int dz = -KeepPlan.KEEP_HALF + 1; dz < KeepPlan.KEEP_HALF; dz++)
                {
                    if (level.getBlockState(new BlockPos(keep.x() + dx, keep.base() + KeepPlan.KEEP_ROOF, keep.z() + dz)).isAir())
                        opened++;
                }
            }
            expect(opened > 3, "The chamber's roof should crack open, " + opened + " of it is open");
            expect(!level.getBlockState(new BlockPos(keep.x() + KeepPlan.KEEP_HALF, keep.base() + 3, keep.z() + KeepPlan.KEEP_HALF)).isAir(), "The keep's masonry should stay");
            expect(BreachState.get(level).scar(node.id()) != null, "The keep's node should be scarred");
            expect(LeyTaintState.get(level).taint(node.id()) <= InvasionBalance.SCAR_TAINT_FLOOR + 0.5F, "The scarred node should sink to its scar's taint");
            expect(level.getBlockState(tear).is(InvasionContent.KEEP_TEAR), "The fallen tear's block should stay");
        });
    }

    private static void captureAt(ClientGameTestContext context, TestServerContext server, LeyNode node, int since, String name)
    {
        waitFor(context, server, KeepBalance.CLOSE_TICKS, "The closing should reach tick " + since, minecraft ->
        {
            var keep = KeepState.get(minecraft.overworld()).get(node.id());
            return keep == null || minecraft.overworld().getGameTime() - keep.hold().closingSince() >= since;
        });
        context.takeScreenshot(name);
    }

    /** In a corner of the chamber, away from its windows, looking at the tear. */
    private static void corner(ClientGameTestContext context, TestServerContext server, KeepBreach keep, BlockPos tear, int settle)
    {
        var chamber = KeepPlan.of(keep.seed());
        int[] out = KeepPlan.turned(4, 4, chamber.turns());
        aimFrom(context, server, keep.x() + out[0] + 0.5, keep.base() + KeepPlan.CHAMBER_FEET, keep.z() + out[1] + 0.5,
                tear.getX() + 0.5, tear.getY() + 0.3, tear.getZ() + 0.5, settle);
    }

    private static int army(MinecraftServer minecraft, LeyNode node, KeepBreach keep)
    {
        var area = new AABB(keep.x(), minecraft.overworld().getMinY(), keep.z(), keep.x() + 1, minecraft.overworld().getMaxY(), keep.z() + 1).inflate(REACH, 0, REACH);
        return minecraft.overworld().getEntitiesOfClass(Mob.class, area, mob -> mob.isAlive() && Long.valueOf(node.id()).equals(KeepHolding.keepOf(mob))).size();
    }

    private static String waveAt(TestServerContext server, LeyNode node)
    {
        return server.computeOnServer(minecraft ->
        {
            var keep = live(minecraft, node);
            var where = new StringBuilder();
            for (var mob : KeepHolding.wave(minecraft.overworld(), keep))
                where.append(String.format(" (%.1f, %.1f, %.1f)", mob.getX() - keep.x(), mob.getY() - keep.base(), mob.getZ() - keep.z()));
            return where.toString();
        });
    }

    private static int paid(TestServerContext server, LeyNode node)
    {
        return server.computeOnServer(minecraft -> live(minecraft, node).hold().paid());
    }

    private static KeepBreach live(MinecraftServer minecraft, LeyNode node)
    {
        return KeepState.get(minecraft.overworld()).get(node.id());
    }

    private static KeepBreach keep(TestServerContext server, LeyNode node)
    {
        var keep = server.computeOnServer(minecraft -> live(minecraft, node));
        expect(keep != null && keep.base() != KeepBreach.NO_BASE, "Expected a risen keep at the node");
        return keep;
    }

    private static net.minecraft.server.level.ServerPlayer player(MinecraftServer minecraft)
    {
        return minecraft.getPlayerList().getPlayers().getFirst();
    }

    private static LeyNode nearestNode(TestServerContext server)
    {
        var found = server.computeOnServer(minecraft ->
        {
            var topology = LeyTopology.get(minecraft.overworld()).orElseThrow();
            LeyNode best = null;
            for (var region : topology.lattice().regionsAround(0, 0, 1024, true))
            {
                for (var candidate : region.nodes())
                {
                    if (best == null || (long) candidate.x() * candidate.x() + (long) candidate.z() * candidate.z() < (long) best.x() * best.x() + (long) best.z() * best.z())
                        best = candidate;
                }
            }
            return best;
        });
        expect(found != null, "Expected a ley node near the spawn");
        return found;
    }

    private static void clearTaint(MinecraftServer minecraft)
    {
        var state = LeyTaintState.get(minecraft.overworld());
        for (long tainted : new LongArrayList(state.tainted()))
            state.set(tainted, 0);
        LeyTaint.clear();
    }
}
