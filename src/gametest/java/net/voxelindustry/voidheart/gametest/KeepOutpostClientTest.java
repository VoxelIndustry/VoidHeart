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
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBalance;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBreach;
import net.voxelindustry.voidheart.common.invasion.keep.KeepGround;
import net.voxelindustry.voidheart.common.invasion.keep.KeepHolding;
import net.voxelindustry.voidheart.common.invasion.keep.KeepOutposts;
import net.voxelindustry.voidheart.common.invasion.keep.KeepPlan;
import net.voxelindustry.voidheart.common.invasion.keep.KeepStage;
import net.voxelindustry.voidheart.common.invasion.keep.KeepState;
import net.voxelindustry.voidheart.common.invasion.keep.Keeps;
import net.voxelindustry.voidheart.common.invasion.keep.OutpostBeaconTile;
import net.voxelindustry.voidheart.common.ley.LeyNode;
import net.voxelindustry.voidheart.common.ley.flow.LeyTopology;
import net.voxelindustry.voidheart.common.ley.taint.LeyTaint;
import net.voxelindustry.voidheart.common.ley.taint.LeyTaintState;

import static net.voxelindustry.voidheart.gametest.GameTestKit.ClientSettings;
import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_FEET;
import static net.voxelindustry.voidheart.gametest.GameTestKit.aimFrom;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.freezeTime;
import static net.voxelindustry.voidheart.gametest.GameTestKit.hideGui;
import static net.voxelindustry.voidheart.gametest.GameTestKit.restoreClient;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitFor;

/**
 * A keep's outposts on a flat world. Planted, an outpost rises a ring's walk out, its gate facing the keep, its beacon lit on its tower's roof feeding the
 * keep's top along an amber beam, and its garrison stands. Standing, it quickens the keep's clock; from the hangar on the clock plants more. Its beacon
 * broken by a player, it falls: its troops crumble, its masonry stays and the quickening stops. Closing the keep fells the rest. Captures the outpost,
 * its beacon, the beam toward the keep and the ruin. Run it alone with -PgameTest=KeepOutpost; the captures are keep-outpost-*.png.
 */
public class KeepOutpostClientTest implements FabricClientGameTest
{
    private static final int KEEP_REACH    = 40;
    private static final int OUTPOST_REACH = 24;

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
                server.runOnServer(KeepOutpostClientTest::clearTaint);
                server.runCommand("effect give @a minecraft:resistance 100000 4 true");
                server.runCommand("effect give @a minecraft:saturation 100000 0 true");
                hideGui(context, true);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

                var node = nearestNode(server);
                forceload(server, node.x(), node.z(), KEEP_REACH);
                server.runCommand(at(node));
                server.runCommand(at(node) + " rise all");
                waitFor(context, server, 200, "The keep should have risen", minecraft -> live(minecraft, node).raised() > 0);

                var outpost = rises(context, server, world, node);
                beam(context, server, world, node, outpost);
                quickens(context, server, node, outpost);
                falls(context, server, world, node, outpost);
                fellWithTheKeep(context, server, node);

                server.runCommand("gamemode creative @a");
                server.runCommand("forceload remove all");
                server.runOnServer(KeepOutpostClientTest::clearTaint);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** Planted, an outpost rises piece by piece where its ground is loaded, its beacon lit on its roof and its garrison standing. */
    private static KeepBreach rises(ClientGameTestContext context, TestServerContext server, TestSingleplayerContext world, LeyNode node)
    {
        server.runCommand(at(node) + " outpost plant");
        var planted = server.computeOnServer(minecraft -> KeepState.get(minecraft.overworld()).outposts(node.id()).getFirst());
        double distance = Math.hypot(planted.x() - node.x(), planted.z() - node.z());
        System.out.println("[Keep] Outpost planted " + Math.round(distance) + " blocks out at " + planted.x() + ", " + planted.z());
        expect(distance >= KeepBalance.OUTPOST_NEAR - 1 && distance <= KeepBalance.OUTPOST_FAR + 1, "The outpost should stand a ring's walk out, it stands " + distance);
        forceload(server, planted.x(), planted.z(), OUTPOST_REACH);
        server.runCommand("gamemode creative @a");
        aimFrom(context, server, planted.x() + 0.5, FLAT_FEET + 30, planted.z() + 30.5, planted.x() + 0.5, FLAT_FEET, planted.z() + 0.5);

        int pieces = planted.plan().pieces().size();
        waitFor(context, server, 20 * 120, () -> "The outpost should rise whole, " + outpost(server, planted).raised() + " of " + pieces + " risen",
                minecraft -> outpost(minecraft, planted).raised() >= pieces);
        var outpost = server.computeOnServer(minecraft -> outpost(minecraft, planted));
        var beacon = KeepOutposts.beaconPos(outpost);
        waitFor(context, server, 100, "The outpost's beacon should feed its keep",
                minecraft -> minecraft.overworld().getBlockEntity(beacon) instanceof OutpostBeaconTile tile && tile.feeding());
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var keep = live(minecraft, node);
            var tile = (OutpostBeaconTile) level.getBlockEntity(beacon);
            expect(tile.target().equals(new BlockPos(keep.x(), keep.base() + KeepPlan.KEEP_ROOF + 1, keep.z())), "The beam should land on the keep's roof, not " + tile.target());
            // Its gate faces the keep
            int[] gate = outpost.plan().outpostGate();
            expect(gate[0] * (keep.x() - outpost.x()) + gate[2] * (keep.z() - outpost.z()) > 0, "The outpost's gate should face its keep");
        });
        waitFor(context, server, 200, () -> "The outpost's garrison should stand, " + troops(server, outpost) + " do",
                minecraft -> troops(minecraft, outpost) >= outpost.plan().posts().size() - 1);
        server.runCommand("gamemode survival @a");
        aimFrom(context, server, outpost.x() + 0.5, outpost.base() + 1, outpost.z() + KeepPlan.OUTPOST_RING - 3.5, outpost.x() + 0.5, outpost.base() + 2, outpost.z() + 0.5);
        expect(server.computeOnServer(minecraft -> Keeps.groundUnder(minecraft.overworld(), minecraft.getPlayerList().getPlayers().getFirst())) == KeepGround.WARD,
                "Inside an outpost's ring should count as a keep's ward for corruption");
        server.runCommand("gamemode creative @a");

        int[] out = KeepPlan.turned(0, 1, outpost.plan().turns());
        aimFrom(context, server, outpost.x() + out[0] * 26 + 8.5, outpost.base() + 14, outpost.z() + out[1] * 26 + 8.5, outpost.x() + 0.5, outpost.base() + 5, outpost.z() + 0.5);
        world.getConnection().waitForChunksRender();
        context.waitTicks(5);
        context.takeScreenshot("keep-outpost-standing");
        return outpost;
    }

    /** The beacon on the roof, and the beam from it arcing to the keep's top. */
    private static void beam(ClientGameTestContext context, TestServerContext server, TestSingleplayerContext world, LeyNode node, KeepBreach outpost)
    {
        var beacon = KeepOutposts.beaconPos(outpost);
        var keep = server.computeOnServer(minecraft -> live(minecraft, node));
        double toX = keep.x() - outpost.x(), toZ = keep.z() - outpost.z();
        double length = Math.hypot(toX, toZ);
        double awayX = -toX / length, awayZ = -toZ / length;
        aimFrom(context, server, beacon.getX() + 0.5 + awayX * 3 + awayZ * 2, beacon.getY(), beacon.getZ() + 0.5 + awayZ * 3 - awayX * 2,
                beacon.getX() + 0.5, beacon.getY() + 0.6, beacon.getZ() + 0.5);
        world.getConnection().waitForChunksRender();
        context.waitTicks(5);
        context.takeScreenshot("keep-outpost-beacon");

        // From behind the beacon, along the beam to the keep
        aimFrom(context, server, beacon.getX() + 0.5 + awayX * 6, beacon.getY() + 2, beacon.getZ() + 0.5 + awayZ * 6,
                keep.x() + 0.5, keep.base() + KeepPlan.KEEP_ROOF + 6, keep.z() + 0.5);
        context.waitTicks(5);
        context.takeScreenshot("keep-outpost-beam");
        context.waitTicks(20);
        context.takeScreenshot("keep-outpost-beam-later");

        // From the side, the whole arc over the land
        double midX = (keep.x() + outpost.x()) / 2.0, midZ = (keep.z() + outpost.z()) / 2.0;
        aimFrom(context, server, midX - awayZ * 70, FLAT_FEET + 12, midZ + awayX * 70, midX, keep.base() + 22, midZ);
        world.getConnection().waitForChunksRender();
        context.waitTicks(5);
        context.takeScreenshot("keep-outpost-arc");
    }

    /** A standing outpost quickens its keep's clock, and from the hangar on the clock plants another. */
    private static void quickens(ClientGameTestContext context, TestServerContext server, LeyNode node, KeepBreach outpost)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var keep = live(minecraft, node);
            keep.setProgress(0);
            Keeps.tick(level, 1);
            expect(keep.outposts() == 1, "The keep should count its standing outpost, it counts " + keep.outposts());
            expect(Math.abs(keep.progress() - (1 + KeepBalance.OUTPOST_QUICKENING)) < 1.0E-6, "One outpost should quicken the clock, it ran to " + keep.progress());

            // At the hangar the clock plants one, then waits its while before the next; set back before the rest of the city rises
            keep.setProgress(KeepStage.HANGAR.fromMinutes());
            keep.setNextOutpost(0);
            Keeps.tick(level, 0.01);
            int held = KeepState.get(level).outposts(node.id()).size();
            expect(held == 2, "The keep's clock should plant an outpost at the hangar, it holds " + held);
            Keeps.tick(level, 0.01);
            expect(KeepState.get(level).outposts(node.id()).size() == 2, "The keep should wait before planting the next");
            expect(keep.nextOutpost() > keep.progress(), "The next outpost should wait on the clock");
            keep.setProgress(0);
        });
    }

    /** Its beacon broken by a player, the outpost falls: its troops crumble, its masonry stays, and it quickens the clock no more. */
    private static void falls(ClientGameTestContext context, TestServerContext server, TestSingleplayerContext world, LeyNode node, KeepBreach outpost)
    {
        server.runCommand("gamemode survival @a");
        waitFor(context, server, 100, "The outpost's garrison should stand before its beacon breaks", minecraft -> troops(minecraft, outpost) > 0);
        var beacon = KeepOutposts.beaconPos(outpost);
        aimFrom(context, server, beacon.getX() - 1.5, beacon.getY(), beacon.getZ() + 0.5, beacon.getX() + 0.5, beacon.getY() + 0.5, beacon.getZ() + 0.5);
        server.runOnServer(minecraft -> expect(minecraft.getPlayerList().getPlayers().getFirst().gameMode.destroyBlock(beacon), "The player should break the beacon"));
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var keep = live(minecraft, node);
            expect(KeepState.get(level).get(outpost.node()) == null, "Its beacon broken, the outpost should fall");
            expect(troops(minecraft, outpost) == 0, "The fallen outpost's troops should crumble, " + troops(minecraft, outpost) + " stand");
            expect(!level.getBlockState(new BlockPos(outpost.x() + KeepPlan.OUTPOST_HALF, outpost.base() + 3, outpost.z() + KeepPlan.OUTPOST_HALF)).isAir(),
                    "The outpost's masonry should stay");
            expect(!level.getBlockState(new BlockPos(outpost.x() + KeepPlan.OUTPOST_RING, outpost.base(), outpost.z() + KeepPlan.OUTPOST_RING)).isAir(),
                    "The outpost's ring wall should stay");
            expect(keep.outposts() == 0, "The keep should count no fallen outpost");
            expect(keep.nextOutpost() >= keep.progress() + KeepBalance.OUTPOST_EVERY - 1.0E-6, "The keep should wait before planting again");
            keep.setProgress(0);
            Keeps.tick(level, 1);
            expect(Math.abs(keep.progress() - 1) < 1.0E-6, "With its outpost fallen, the clock should run at its own pace, it ran to " + keep.progress());
        });
        server.runCommand("gamemode creative @a");
        int[] out = KeepPlan.turned(0, 1, outpost.plan().turns());
        aimFrom(context, server, outpost.x() + out[0] * 26 + 8.5, outpost.base() + 14, outpost.z() + out[1] * 26 + 8.5, outpost.x() + 0.5, outpost.base() + 5, outpost.z() + 0.5);
        world.getConnection().waitForChunksRender();
        context.waitTicks(10);
        context.takeScreenshot("keep-outpost-fallen");
    }

    /** Closing the keep fells every outpost it holds, risen or not. */
    private static void fellWithTheKeep(ClientGameTestContext context, TestServerContext server, LeyNode node)
    {
        server.runCommand(at(node) + " outpost plant risen");
        var risen = server.computeOnServer(minecraft -> KeepState.get(minecraft.overworld()).outposts(node.id()).stream()
                .filter(each -> each.raised() > 0).findFirst().orElse(null));
        expect(risen != null, "A risen outpost should stand");
        forceload(server, risen.x(), risen.z(), OUTPOST_REACH);
        var beacon = KeepOutposts.beaconPos(risen);
        waitFor(context, server, 200, () -> "The risen outpost's garrison should stand, " + troops(server, risen) + " do", minecraft -> troops(minecraft, risen) > 0);
        expect(server.computeOnServer(minecraft -> KeepState.get(minecraft.overworld()).outposts(node.id()).size()) == 2, "The keep should hold two outposts as it closes");

        server.runCommand(at(node) + " suture close");
        waitFor(context, server, KeepBalance.CLOSE_TICKS + 100, "The keep should close", minecraft -> KeepState.get(minecraft.overworld()).get(node.id()) == null);
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            expect(KeepState.get(level).outposts(node.id()).isEmpty(), "Closing the keep should fell its outposts");
            expect(KeepState.get(level).get(risen.node()) == null, "The risen outpost should be forgotten");
            expect(!level.getBlockState(beacon).is(InvasionContent.OUTPOST_BEACON), "The risen outpost's beacon should go out");
            expect(troops(minecraft, risen) == 0, "The risen outpost's troops should crumble");
        });
    }

    private static void forceload(TestServerContext server, int x, int z, int reach)
    {
        server.runCommand("forceload add " + (x - reach) + " " + (z - reach) + " " + (x + reach) + " " + (z + reach));
    }

    private static String at(LeyNode node)
    {
        return "execute positioned " + node.x() + " " + FLAT_FEET + " " + node.z() + " run voidheart invasion keep";
    }

    private static int troops(TestServerContext server, KeepBreach outpost)
    {
        return server.computeOnServer(minecraft -> troops(minecraft, outpost));
    }

    private static int troops(MinecraftServer minecraft, KeepBreach outpost)
    {
        var level = minecraft.overworld();
        var area = new AABB(outpost.x(), level.getMinY(), outpost.z(), outpost.x() + 1, level.getMaxY(), outpost.z() + 1).inflate(OUTPOST_REACH, 0, OUTPOST_REACH);
        return level.getEntitiesOfClass(Mob.class, area, mob -> mob.isAlive() && Long.valueOf(outpost.node()).equals(KeepHolding.keepOf(mob))).size();
    }

    private static KeepBreach outpost(TestServerContext server, KeepBreach planted)
    {
        return server.computeOnServer(minecraft -> outpost(minecraft, planted));
    }

    private static KeepBreach outpost(MinecraftServer minecraft, KeepBreach planted)
    {
        var outpost = KeepState.get(minecraft.overworld()).get(planted.node());
        expect(outpost != null, "The planted outpost should stand");
        return outpost;
    }

    private static KeepBreach live(MinecraftServer minecraft, LeyNode node)
    {
        return KeepState.get(minecraft.overworld()).get(node.id());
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
