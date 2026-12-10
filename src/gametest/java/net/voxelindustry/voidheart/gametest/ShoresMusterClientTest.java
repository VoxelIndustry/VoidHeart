package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.StairBlock;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.world.shores.ShoresCitadel;
import net.voxelindustry.voidheart.common.world.shores.ShoresMuster;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A dominion's muster as the generator writes it: the road up from the tide, the camp's gatehouse and walls, its terraces, barracks, pens and kilns, and
 * the drill yard before the processional way. Checks a few written blocks against {@link ShoresMuster} and takes a picture of each part.
 */
public class ShoresMusterClientTest implements FabricClientGameTest
{
    private static final int DOMINION            = 2;
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SETTLE_TICKS        = 20;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            // The Weeping's clock would bring rain and fog into the pictures on the sped-up clock
            server.runCommand("voidheart shores weep calm 600");
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode spectator @a");
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);

                server.runCommand("execute as @a run voidheart shores muster " + DOMINION);
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                long seed = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getSeed());
                var muster = ShoresPlan.of(seed).muster(DOMINION);
                server.runOnServer(minecraft -> checkGate(minecraft, muster));

                int axis = muster.axis();
                var gate = muster.beforeGate();
                int first = muster.terraces().getFirst().level();
                var yard = muster.terraces().getLast();

                // Up the road from the tide's edge toward the camp's gate
                shoot(context, world, server, "shores-muster-road", axis + 0.5, muster.floorAt(ShoresMuster.ROAD_START + 4) + 1, -(ShoresMuster.ROAD_START + 4),
                        axis + 0.5, first + 4, -ShoresMuster.CAMP_START);
                // The gatehouse from the road before it
                shoot(context, world, server, "shores-muster-gate", axis + 6.5, gate[1] + 2, gate[2] + 6,
                        axis + 0.5, first + 5, -ShoresMuster.CAMP_START);
                // Over the camp from high above its gate, its terraces stepping up toward the way
                shoot(context, world, server, "shores-muster-camp", axis + 0.5, first + 36, -(ShoresMuster.CAMP_START - 24),
                        axis + 0.5, first, -(ShoresMuster.CAMP_START + 70));
                // Up the road through the camp from its second terrace's flight
                var second = muster.terraces().get(1);
                shoot(context, world, server, "shores-muster-terraces", axis + 0.5, muster.floorAt(second.south() - 6) + 1, -(second.south() - 6),
                        axis + 0.5, second.level() + 3, -(second.south() + 20));

                // Past the first terrace, so the gatehouse is out of the way
                var barrack = muster.barracks().stream().filter(place -> -place[2] > ShoresMuster.CAMP_START + 40).findFirst().orElseThrow();
                int side = Integer.signum(barrack[0] - axis);
                // A barrack from the street beside it, and down the hall inside
                shoot(context, world, server, "shores-muster-barracks", axis - side * 2 + 0.5, barrack[1] + 5, barrack[2] + 8.5,
                        axis + side * (ShoresMuster.KERB + 10) + 0.5, barrack[1] + 2, barrack[2] + 0.5);
                shoot(context, world, server, "shores-muster-barrack-hall", axis + side * (ShoresMuster.KERB + 7) + 0.5, barrack[1], barrack[2] + 0.5,
                        barrack[0] + side * 20 + 0.5, barrack[1] + 2, barrack[2] + 0.5);

                var pit = muster.pits().getFirst();
                // Over a row of pens
                int pitSide = Integer.signum(pit[0] - axis);
                shoot(context, world, server, "shores-muster-pens", pit[0] + 0.5, pit[1] + 18, pit[2] + 6.5,
                        pit[0] + pitSide * 10 + 0.5, pit[1] + 2, pit[2] - 8.5);

                // A kiln and its yard from over the street, and up its chimney from its hearth
                var before = muster.beforeKiln(0);
                var kiln = muster.kilns().getFirst();
                shoot(context, world, server, "shores-muster-kiln", axis + before[3] * (ShoresMuster.KERB + 2) + 0.5, kiln[1] + 9, kiln[2] + 16.5,
                        kiln[0] + 0.5, kiln[1] + 6, kiln[2] + 0.5);
                shoot(context, world, server, "shores-muster-kiln-inside", kiln[0] - before[3] * 2 + 0.5, kiln[1], kiln[2] + 0.5,
                        kiln[0] + 0.5, kiln[1] + 9, kiln[2] + 0.2);

                // The drill yard from its south edge, toward the way's first gate
                shoot(context, world, server, "shores-muster-yard", axis + 0.5, yard.level() + 2, -(yard.south() + 3),
                        axis + 0.5, yard.level() + 6, -(ShoresCitadel.WAY_START + 2));
                // The camp's west wall from outside it
                int along = (second.south() + second.north()) / 2;
                shoot(context, world, server, "shores-muster-wall", axis - ShoresMuster.CAMP_HALF - 16.5, second.level() + 6, -(along - 10),
                        axis - ShoresMuster.CAMP_HALF + 0.5, second.level() + 2, -(along + 6));
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /**
     * The muster command stands the player on the road before the gate. The road climbs by stairs facing inland, the pens are climbed out of by stairs
     * facing the sea, a kiln's hearth is bare rock under its open dome, and the camp's stone can be quarried.
     */
    private static void checkGate(MinecraftServer minecraft, ShoresMuster muster)
    {
        var level = VoidShores.level(minecraft);
        var gate = muster.beforeGate();
        var feet = new BlockPos(gate[0], gate[1], gate[2]);
        var player = player(minecraft);
        expect(player.blockPosition().equals(feet), "The muster command should stand the player at " + feet + ", not " + player.blockPosition());
        expect(level.getBlockState(feet).isAir(), "The road before the gate should be open");

        int flight = muster.terraces().get(1).south();
        var step = level.getBlockState(new BlockPos(muster.axis(), muster.floorAt(flight) - 1, -flight));
        if (muster.rises(flight))
            expect(step.is(ShoresContent.PALE_ASHLAR_STAIRS) && step.getValue(StairBlock.FACING) == Direction.NORTH,
                    "The road should climb onto a terrace by stairs facing inland, not " + step);

        var pit = muster.pits().getFirst();
        int side = Integer.signum(pit[0] - muster.axis());
        int stairX = pit[0] - side * 3;
        int stairInland = -pit[2] - 3;
        var pitStep = level.getBlockState(new BlockPos(stairX, pit[1] + ShoresMuster.PIT_DEEP - 1, -stairInland));
        expect(pitStep.is(ShoresContent.PALE_ASHLAR_STAIRS) && pitStep.getValue(StairBlock.FACING) == Direction.SOUTH,
                "A pen should be climbed out of by stairs facing the sea, not " + pitStep + " at " + stairX + "," + -stairInland);

        var kiln = muster.kilns().getFirst();
        var hearth = new BlockPos(kiln[0], kiln[1], kiln[2]);
        expect(level.getBlockState(hearth.below()).is(ShoresContent.SHORE_ROCK), "A kiln's hearth should be bare rock, not " + level.getBlockState(hearth.below()));
        expect(level.getBlockState(hearth).is(ShoresContent.KILN_CRUCIBLE), "A kiln's hearth should hold its crucible, not " + level.getBlockState(hearth));
        for (int up = 1; up < ShoresMuster.KILN_HEIGHT + 2; up++)
            expect(level.getBlockState(hearth.above(up)).isAir(), "A kiln should be open over its crucible up its chimney, not at " + hearth.above(up));

        var wall = new BlockPos(muster.axis() + ShoresMuster.CAMP_HALF, muster.levelAt(200) + 1, -200);
        var stone = level.getBlockState(wall);
        expect(stone.is(ShoresContent.PALE_ASHLAR) && stone.getDestroySpeed(level, wall) > 0, "The camp's wall should be pale ashlar that breaks, not " + stone);
    }

    private static void shoot(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, String name,
                              double feetX, double feetY, double feetZ, double x, double y, double z)
    {
        server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a " + aimedPose(feetX, feetY, feetZ, x, y, z));
        context.waitTicks(SETTLE_TICKS);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        context.waitTicks(SETTLE_TICKS);
        context.takeScreenshot(name);
    }
}
