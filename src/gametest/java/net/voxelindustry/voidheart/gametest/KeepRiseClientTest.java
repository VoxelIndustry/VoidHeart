package net.voxelindustry.voidheart.gametest;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.render.keep.RisingPieceRender;
import net.voxelindustry.voidheart.common.content.atelier.AtelierPropBlock;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBlock;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBlocks;
import net.voxelindustry.voidheart.common.invasion.keep.KeepHolding;
import net.voxelindustry.voidheart.common.invasion.keep.KeepPiece;
import net.voxelindustry.voidheart.common.invasion.keep.KeepPlan;
import net.voxelindustry.voidheart.common.invasion.keep.KeepState;
import net.voxelindustry.voidheart.common.invasion.keep.PieceRise;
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
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitForClient;

/**
 * A keep's pieces surfacing on a flat world: the keep itself, then a stretch of the curtain raised out of turn, each captured cracking, mid-rise, just
 * landed and with its lamps lit at night; the keep's blocks set where its plan says, its halls cleared, a chest in its wall left be and its lamps lit
 * once its piece is done. Run it alone with -PgameTest=KeepRise; the captures are keep-rise-*.png in the run's screenshots.
 */
public class KeepRiseClientTest implements FabricClientGameTest
{
    private static final String WALL = "wall_south_right";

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
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode creative @a");
                server.runCommand("voidheart invasion breaking off");
                server.runOnServer(KeepRiseClientTest::clearTaint);
                hideGui(context, true);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

                var node = nearestNode(server);
                int reach = KeepPlan.REACH + 4;
                server.runCommand("forceload add " + (node.x() - reach) + " " + (node.z() - reach) + " " + (node.x() + reach) + " " + (node.z() + reach));
                // Stand off the keep's corner, high enough to see its top chamber rise
                aimFrom(context, server, node.x() + 34.5, FLAT_FEET + 14, node.z() + 34.5, node.x() + 0.5, FLAT_FEET + 14, node.z() + 0.5);
                context.waitTicks(20);

                // A chest where the keep's wall will stand, and a block in its first hall
                var chest = new BlockPos(node.x() + KeepPlan.KEEP_HALF, FLAT_FEET + 2, node.z());
                var clutter = new BlockPos(node.x() + 2, FLAT_FEET + 1, node.z() + 2);
                server.runOnServer(minecraft ->
                {
                    minecraft.overworld().setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
                    minecraft.overworld().setBlockAndUpdate(clutter, Blocks.OAK_LOG.defaultBlockState());
                });

                server.runCommand("execute positioned " + node.x() + " " + FLAT_FEET + " " + node.z() + " run voidheart invasion keep");
                var keepPiece = KeepPlan.of(seed(server, node)).pieces().getFirst();
                capture(context, server, node, keepPiece, "keep");
                checkTheKeepStands(context, server, node, keepPiece, chest, clutter);

                // The keep's worn masonry close up, by day
                freezeTime(server, "noon");
                aimFrom(context, server, node.x() + KeepPlan.KEEP_HALF + 7.5, FLAT_FEET + 5, node.z() + 3.5, node.x() + KeepPlan.KEEP_HALF + 0.5, FLAT_FEET + 4, node.z() + 0.5);
                context.waitTicks(10);
                context.takeScreenshot("keep-rise-keep-masonry");
                checkTheStoneDrops(context, server, node);

                var plan = KeepPlan.of(seed(server, node));
                var wall = plan.pieces().stream().filter(piece -> piece.name().equals(WALL)).findFirst().orElseThrow();
                double[] middle = middle(wall);
                double wallX = node.x() + middle[0];
                double wallZ = node.z() + middle[1];
                double outX = Math.signum(middle[0]) * 18;
                double outZ = Math.signum(middle[1]) * 18;
                aimFrom(context, server, wallX + outX + 0.5, FLAT_FEET + 6, wallZ + outZ + 0.5, wallX + 0.5, FLAT_FEET + 4, wallZ + 0.5);
                context.waitTicks(10);
                server.runCommand("execute positioned " + node.x() + " " + FLAT_FEET + " " + node.z() + " run voidheart invasion keep rise piece " + WALL);
                capture(context, server, node, wall, "wall");

                server.runCommand("execute positioned " + node.x() + " " + FLAT_FEET + " " + node.z() + " run voidheart invasion keep where");
                server.runCommand("execute positioned " + node.x() + " " + FLAT_FEET + " " + node.z() + " run voidheart invasion keep clear");
                server.runCommand("forceload remove all");
                server.runOnServer(KeepRiseClientTest::clearTaint);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** Captures a piece cracking, halfway up, just landed and, at night, with its lamps lit. */
    private static void capture(ClientGameTestContext context, TestServerContext server, LeyNode node, KeepPiece piece, String name)
    {
        var rise = new PieceRise(seed(server, node), piece);
        waitForClient(context, 200, "the client to be told the " + piece.name() + " rises", minecraft -> RisingPieceRender.ticksInto(piece.name()) >= 0);
        waitForClient(context, 200, "the " + piece.name() + " to crack", minecraft -> RisingPieceRender.ticksInto(piece.name()) >= PieceRise.CRACK * 0.7F);
        context.takeScreenshot("keep-rise-" + name + "-cracking");

        float halfway = (PieceRise.CRACK + rise.risenAt()) / 2F;
        waitForClient(context, 1000, "the " + piece.name() + " to rise halfway", minecraft -> RisingPieceRender.ticksInto(piece.name()) >= halfway);
        context.runOnClient(minecraft -> expect(RisingPieceRender.meshQuads() > 0, "The rising " + piece.name() + " should be drawn"));
        context.takeScreenshot("keep-rise-" + name + "-midrise");

        waitForClient(context, 1000, "the " + piece.name() + " to land", minecraft -> RisingPieceRender.ticksInto(piece.name()) >= rise.landsAt() + 6);
        context.takeScreenshot("keep-rise-" + name + "-landed");

        waitFor(context, server, 1000, "the " + piece.name() + "'s lamps to light", minecraft -> allLit(minecraft, node, piece));
        freezeTime(server, "midnight");
        context.waitTicks(10);
        context.takeScreenshot("keep-rise-" + name + "-lit");
    }

    private static void checkTheKeepStands(ClientGameTestContext context, TestServerContext server, LeyNode node, KeepPiece keep, BlockPos chest, BlockPos clutter)
    {
        waitFor(context, server, 400, "the keep to count as risen", minecraft -> KeepState.get(minecraft.overworld()).get(node.id()).raised() >= 1);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var state = KeepState.get(level).get(node.id());
            expect(state.base() == FLAT_FEET, "The keep should stand on the flat ground, at " + state.base());
            int checked = 0;
            for (int at = 0; at < keep.size(); at++)
            {
                var block = KeepBlock.of(keep.codes()[at]);
                var pos = new BlockPos(node.x() + keep.x(at), state.base() + keep.y(at), node.z() + keep.z(at));
                // The tear is hung in the top chamber by its holding, not by the plan
                if (pos.equals(chest) || block == KeepBlock.LAMP || level.isOutsideBuildHeight(pos) || pos.equals(KeepHolding.tearPos(state)))
                    continue;
                var expected = KeepBlocks.state(keep.codes()[at]);
                expect(level.getBlockState(pos).getBlock() == expected.getBlock(), "The keep should have set " + expected + " at " + pos + ", found " + level.getBlockState(pos));
                checked++;
            }
            expect(checked > 2000, "The keep should set its blocks, checked " + checked);
            expect(level.getBlockState(chest).is(Blocks.CHEST), "The keep should leave a chest in its wall be");
            expect(level.getBlockState(clutter).isAir(), "The keep should clear its first hall");
            int[] tear = KeepPlan.of(state.seed()).tear();
            var hung = level.getBlockState(new BlockPos(node.x() + tear[0], state.base() + tear[1], node.z() + tear[2]));
            expect(hung.isAir() || hung.is(net.voxelindustry.voidheart.common.invasion.InvasionContent.KEEP_TEAR), "The tear's place should stand open for the tear, found " + hung);
        });
    }

    /** Keep masonry and paving broken drop themselves. */
    private static void checkTheStoneDrops(ClientGameTestContext context, TestServerContext server, LeyNode node)
    {
        var masonry = new BlockPos(node.x() - KeepPlan.REACH - 2, FLAT_FEET, node.z());
        var paving = masonry.east(2);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(masonry, InvasionContent.KEEP_MASONRY.defaultBlockState());
            level.setBlockAndUpdate(paving, InvasionContent.KEEP_PAVING.defaultBlockState());
            level.destroyBlock(masonry, true);
            level.destroyBlock(paving, true);
        });
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(masonry).inflate(4));
            expect(dropped.stream().anyMatch(item -> item.getItem().is(InvasionContent.KEEP_MASONRY.asItem())), "Broken keep masonry should drop itself, found " + dropped);
            expect(dropped.stream().anyMatch(item -> item.getItem().is(InvasionContent.KEEP_PAVING.asItem())), "Broken keep paving should drop itself, found " + dropped);
            dropped.forEach(ItemEntity::discard);
        });
    }

    private static boolean allLit(MinecraftServer minecraft, LeyNode node, KeepPiece piece)
    {
        var level = minecraft.overworld();
        var state = KeepState.get(level).get(node.id());
        if (state == null || state.base() == Integer.MIN_VALUE)
            return false;
        for (int lamp : piece.lamps())
        {
            var block = level.getBlockState(new BlockPos(node.x() + KeepPlan.x(lamp), state.base() + KeepPlan.y(lamp), node.z() + KeepPlan.z(lamp)));
            if (!block.hasProperty(AtelierPropBlock.LIT) || !block.getValue(AtelierPropBlock.LIT))
                return false;
        }
        return true;
    }

    private static double[] middle(KeepPiece piece)
    {
        double x = 0, z = 0;
        int count = 0;
        for (int at = 0; at < piece.size(); at++)
        {
            if (piece.codes()[at] == KeepBlock.AIR.code())
                continue;
            x += piece.x(at);
            z += piece.z(at);
            count++;
        }
        return new double[] { x / count, z / count };
    }

    private static long seed(TestServerContext server, LeyNode node)
    {
        return server.computeOnServer(minecraft -> KeepState.get(minecraft.overworld()).get(node.id()).seed());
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
