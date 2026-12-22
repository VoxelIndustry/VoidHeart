package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.content.shores.CoursedBlock;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.world.shores.ShoresCitadel;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A dominion's processional way and citadel as the generator writes them: the way's terraces and gates, the stair up the escarpment, the gatehouse, the
 * throne hall and the throne. Checks a few written blocks against {@link ShoresCitadel} and takes a picture of each part.
 */
public class ShoresCitadelClientTest implements FabricClientGameTest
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

                server.runCommand("execute as @a run voidheart shores throne " + DOMINION);
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                long seed = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getSeed());
                var citadel = ShoresPlan.of(seed).citadel(DOMINION);
                server.runOnServer(minecraft -> checkThrone(minecraft, citadel));

                int axis = citadel.axis();
                int level = citadel.level();
                int forecourt = citadel.forecourt();
                int start = ShoresCitadel.WAY_START;
                int gate = citadel.gates().get(Math.min(1, citadel.gates().size() - 1));

                // Up the way from a gate, over its terraces toward the escarpment
                shoot(context, world, server, "shores-citadel-way", axis + 0.5, citadel.floorAt(gate) + 3, -(gate - 6),
                        axis + 0.5, citadel.floorAt(gate + 40) + 6, -(gate + 40));
                // From beside the way, a gate and its stelae
                shoot(context, world, server, "shores-citadel-gate", axis - 14.5, citadel.floorAt(gate) + 5, -(gate - 8),
                        axis + 0.5, citadel.floorAt(gate) + 6, -(gate + 1));
                // The stair up the escarpment from its foot
                int climb = forecourt - 46;
                shoot(context, world, server, "shores-citadel-climb", axis + 0.5, citadel.floorAt(climb) + 2, -climb,
                        axis + 0.5, level + 8, -(forecourt + 6));
                // The gatehouse and its towers from the forecourt
                shoot(context, world, server, "shores-citadel-gatehouse", axis + 0.5, level + 1, -(forecourt + 1),
                        axis + 0.5, level + 16, -(forecourt + 16));
                // The citadel from off its west side, high
                shoot(context, world, server, "shores-citadel-side", axis - 70.5, level + 30, -(forecourt + 30),
                        axis + 0.5, level + 20, -(forecourt + 52));
                // The hall from inside its gate, down to the throne
                shoot(context, world, server, "shores-citadel-hall", axis + 0.5, level, -(forecourt + 25),
                        axis + 0.5, level + 8, -(forecourt + ShoresCitadel.THRONE_V));
                // A lancet from the floor under it, and from outside
                shoot(context, world, server, "shores-citadel-lancet", axis - 6.5, level + 6, -(forecourt + 34),
                        axis + 12, level + 16, -(forecourt + 38));
                shoot(context, world, server, "shores-citadel-lancet-outside", axis + 24.5, level + 14, -(forecourt + 34),
                        axis + 12, level + 16, -(forecourt + 40));
                // The dais and the throne from the hall's floor before them
                shoot(context, world, server, "shores-citadel-throne", axis + 0.5, level + 2, -(forecourt + ShoresCitadel.THRONE_V - 18),
                        axis + 0.5, level + 10, -(forecourt + ShoresCitadel.THRONE_V + 2));
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /**
     * The throne stands on its dais up three stairs, the floor before it is flagstone, and the walls are ashlar laid in the course their height asks.
     */
    private static void checkThrone(MinecraftServer minecraft, ShoresCitadel citadel)
    {
        var level = VoidShores.level(minecraft);
        var before = citadel.beforeThrone();
        var feet = new BlockPos(before[0], before[1], before[2]);
        expect(level.getBlockState(feet).isAir(), "The player should stand in the open before the throne");
        expect(level.getBlockState(feet.below()).is(ShoresContent.CITADEL_FLAGSTONE), "The dais should be citadel flagstone, not " + level.getBlockState(feet.below()));
        var player = player(minecraft);
        expect(player.blockPosition().equals(feet), "The throne command should stand the player at " + feet + ", not " + player.blockPosition());

        int firstStep = -(citadel.forecourt() + 70);
        var step = level.getBlockState(new BlockPos(citadel.axis(), citadel.level(), firstStep));
        expect(step.is(ShoresContent.CITADEL_ASHLAR_STAIRS) && step.getValue(StairBlock.FACING) == Direction.NORTH,
                "The dais should be climbed by stairs facing inland, not " + step);

        int checked = 0;
        for (int h = 2; h < 12; h++)
        {
            var wall = new BlockPos(citadel.axis() + 12, citadel.level() + h, -(citadel.forecourt() + 28));
            var state = level.getBlockState(wall);
            if (state.is(ShoresContent.CITADEL_ASHLAR))
            {
                expect(state.getValue(CoursedBlock.COURSE) == (wall.getY() & 1), "Ashlar at " + wall + " should be laid in course " + (wall.getY() & 1));
                expect(state.getDestroySpeed(level, wall) < 0, "The hall's wall at " + wall + " should not break");
                checked++;
            }
        }
        expect(checked > 4, "The hall's east wall should be citadel ashlar, " + checked + " blocks were");

        // A lancet between two pilasters is glazed with glass that doesn't break
        for (int side = -1; side <= 1; side += 2)
        {
            var pane = new BlockPos(citadel.axis() + side * 12, citadel.level() + 18, -(citadel.forecourt() + 30));
            var paneState = level.getBlockState(pane);
            expect(paneState.is(ShoresContent.CITADEL_GLASS) && paneState.getDestroySpeed(level, pane) < 0, "The hall's lancet should be citadel glass, not " + paneState);
        }

        // The way's stone can be quarried: a gate's pier is plain pale ashlar
        int gate = citadel.gates().getFirst();
        var pier = new BlockPos(citadel.axis() + ShoresCitadel.KERB + 1, citadel.floorAt(gate) + 8, -gate);
        var pierState = level.getBlockState(pier);
        expect(pierState.is(ShoresContent.PALE_ASHLAR) && pierState.getDestroySpeed(level, pier) > 0, "A gate's pier should be pale ashlar that breaks, not " + pierState);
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
