package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.voxelindustry.voidheart.client.render.energy.reactor.PulseArcsRender;
import net.voxelindustry.voidheart.client.render.energy.reactor.StallSparks;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundleBlock;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.energy.furnace.VoidFurnaceContent;
import net.voxelindustry.voidheart.common.energy.grid.VoidGridContent;
import net.voxelindustry.voidheart.common.energy.reactor.ContravoidReactorContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Captures the red arcs a failed reactor's pulse leaves crawling over the blocks it shut down, at the strike, midway and as they thin out, a dark
 * pylon's later bursts, and the sparks spitting off the stalled player, by day and by night.
 */
public class ReactorPulseLookClientTest implements FabricClientGameTest
{
    private static final int F = FLAT_FEET;

    private static final BlockPos       CORE     = new BlockPos(0, F + 1, 0);
    private static final List<BlockPos> PYLONS   = List.of(new BlockPos(-4, F, 4), new BlockPos(4, F, 4), new BlockPos(0, F, 6));
    private static final List<BlockPos> FURNACES = List.of(new BlockPos(-2, F, 3), new BlockPos(-1, F, 3), new BlockPos(2, F, 3), new BlockPos(2, F + 1, 3));

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode creative @a");
            context.waitTicks(10);

            for (var time : List.of("night", "noon"))
            {
                freezeTime(server, time);
                strike(context, server, time);
            }
            freezeTime(server, "night");
            ripple(context, server);
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        }
    }

    /**
     * A field of plain bundles behind the core, fouling outward a block a tick as the ripple reaches them.
     */
    private static void ripple(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(CORE, ContravoidReactorContent.CONTRAVOID_REACTOR_CORE.defaultBlockState());
            for (int x = -12; x <= 12; x += 2)
                for (int z = -2; z >= -26; z -= 2)
                    level.setBlockAndUpdate(new BlockPos(x, F, z), VoidHeartBlocks.SMALL_AZURIUM_BUNDLE.defaultBlockState()
                            .setValue(BlockStateProperties.FACING, Direction.UP).setValue(CrystalBundleBlock.HABIT, CrystalHabit.PLAIN));
        });
        context.getInput().pressKey(InputConstants.KEY_F1);
        aimFrom(context, server, 0.5, F + 8, 8.5, 0.5, F, -12, 3);
        context.waitTicks(10);
        server.runCommand("voidheart energy reactor fail " + CORE.getX() + " " + CORE.getY() + " " + CORE.getZ() + " 100 50 stillness");
        int last = 0;
        for (var moment : List.of(4, 10, 16, 24, 40))
        {
            context.waitTicks(moment - last);
            last = moment;
            context.takeScreenshot("reactor-pulse-ripple-" + moment);
        }
        context.getInput().pressKey(InputConstants.KEY_F1);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            int fouled = 0;
            int total = 0;
            for (int x = -12; x <= 12; x += 2)
                for (int z = -2; z >= -26; z -= 2)
                {
                    total++;
                    if (level.getBlockState(new BlockPos(x, F, z)).getValue(CrystalBundleBlock.HABIT) == CrystalHabit.FOULED)
                        fouled++;
                }
            expect(fouled > 0 && fouled < total, "Some of the " + total + " bundles should foul once the ripple has passed, " + fouled + " did");
        });

        // The seam where its dead zone meets the ground, 32 blocks out, by night and by day
        context.getInput().pressKey(InputConstants.KEY_F1);
        aimFrom(context, server, 6.5, F + 2, -38.5, 0.5, F, -28, 3);
        context.waitTicks(5);
        context.takeScreenshot("reactor-dead-edge-night");
        context.waitTicks(3);
        context.takeScreenshot("reactor-dead-edge-night-flicker");
        freezeTime(server, "noon");
        context.waitTicks(5);
        context.takeScreenshot("reactor-dead-edge-noon");
        aimFrom(context, server, 31.5, F + 1.6, 6.5, 26, F, 0.5, 3);
        context.waitTicks(5);
        context.takeScreenshot("reactor-dead-edge-close");
        context.getInput().pressKey(InputConstants.KEY_F1);
    }

    private static void strike(ClientGameTestContext context, TestServerContext server, String time)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(CORE, ContravoidReactorContent.CONTRAVOID_REACTOR_CORE.defaultBlockState());
            for (var pylon : PYLONS)
            {
                level.setBlockAndUpdate(pylon, VoidGridContent.AZURIUM_PYLON.defaultBlockState());
                level.setBlockAndUpdate(pylon.above(), VoidHeartBlocks.LARGE_AZURIUM_BUNDLE.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
            }
            for (var furnace : FURNACES)
                level.setBlockAndUpdate(furnace, VoidFurnaceContent.VOID_FURNACE.defaultBlockState());
        });
        context.getInput().pressKey(InputConstants.KEY_F1);
        aimFrom(context, server, 0.5, F, 10.5, 0.5, F + 0.8, 3.5, 3);
        context.waitTicks(5);
        server.runCommand("voidheart energy reactor fail " + CORE.getX() + " " + CORE.getY() + " " + CORE.getZ() + " 60 50 stillness");

        waitFor(context, server, 20, "The player's gear should be stalled", minecraft -> player(minecraft).hasEffect(VoidHeartEffects.VOID_STALL));
        waitForClient(context, 20, "The client should be told what the pulse struck", minecraft -> PulseArcsRender.arcing(false) > 0);
        int arcing = context.computeOnClient(minecraft -> PulseArcsRender.arcing(false));
        int pylons = context.computeOnClient(minecraft -> PulseArcsRender.arcing(true));
        expect(pylons == PYLONS.size(), "Every pylon should be told of, " + pylons + " were among " + arcing);
        expect(arcing >= PYLONS.size() + FURNACES.size(), "Every pylon and furnace should arc, " + arcing + " do");

        context.waitTicks(1);
        context.takeScreenshot("reactor-pulse-" + time + "-strike");
        context.waitTicks(29);
        context.takeScreenshot("reactor-pulse-" + time + "-midway");
        context.waitTicks(25);
        context.takeScreenshot("reactor-pulse-" + time + "-thinning");

        // Facing the player in the open, for the sparks
        aimFrom(context, server, 0.5, F, -4.5, 0.5, F + 1.5, -12.5, 3);
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        context.waitTicks(2);
        for (int i = 0; i < 4; i++)
        {
            waitForClient(context, 40, "Sparks should spit off the stalled player", minecraft -> StallSparks.flying(minecraft.player.getUUID()) > 0);
            context.waitTicks(1);
            context.takeScreenshot("reactor-pulse-" + time + "-sparks-" + i);
            context.waitTicks(3);
        }
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        aimFrom(context, server, 0.5, F, 10.5, 0.5, F + 0.8, 3.5, 3);

        // The dark pylons go on bursting while the dead zone covers them
        context.waitTicks(40);
        int stillArcing = context.computeOnClient(minecraft -> PulseArcsRender.arcing(true));
        expect(stillArcing == PYLONS.size(), "The dark pylons should still be kept to arc, " + stillArcing + " are");
        for (int i = 0; i < 6; i++)
        {
            context.waitTicks(17);
            context.takeScreenshot("reactor-pulse-" + time + "-pylons-" + i);
        }
        context.getInput().pressKey(InputConstants.KEY_F1);

        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            net.voxelindustry.voidheart.common.energy.reactor.ReactorScars.get(level).clear(level);
            player(minecraft).removeEffect(VoidHeartEffects.VOID_STALL);
        });
        context.waitTicks(5);
        int afterClear = context.computeOnClient(minecraft -> PulseArcsRender.arcing(true));
        expect(afterClear == 0, "The pylons should stop arcing once their dead zone is gone, " + afterClear + " still do");
    }
}
