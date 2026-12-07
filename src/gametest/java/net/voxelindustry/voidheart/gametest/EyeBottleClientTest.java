package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.common.content.eyebottle.EyeBottleAct;
import net.voxelindustry.voidheart.common.content.eyebottle.EyeBottleTile;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import java.util.ArrayList;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The eye bottle seen from the pupil's side, from the tick it is placed through a minute of acts. Before the acts, the whole bottle sank into the block under it
 * for most of its loop.
 */
public class EyeBottleClientTest implements FabricClientGameTest
{
    private static final BlockPos STAND = new BlockPos(0, 150, 0);
    private static final BlockPos BOTTLE = STAND.above();

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("time set noon");
            server.runCommand("gamerule advance_time false");
            server.runCommand("gamemode creative @a");
            context.waitTicks(20);
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            context.getInput().pressKey(InputConstants.KEY_F1);

            server.runOnServer(minecraft -> minecraft.overworld().setBlockAndUpdate(STAND, Blocks.STONE.defaultBlockState()));
            aimFrom(context, server, 0.5, BOTTLE.getY() - 1.2, 1.9, 0.5, BOTTLE.getY() + 0.2, 0.5, 10);

            server.runOnServer(minecraft -> minecraft.overworld().setBlockAndUpdate(BOTTLE, VoidHeartBlocks.EYE_BOTTLE.defaultBlockState()));
            context.waitFor(minecraft -> minecraft.level.getBlockState(BOTTLE).is(VoidHeartBlocks.EYE_BOTTLE), 40);
            context.waitFor(minecraft -> bottle(minecraft).getAct() != null, 40);
            context.takeScreenshot(TestScreenshotOptions.of("eye-bottle-placed").withSize(320, 320));

            // Over a minute the eye should go through several acts, never the same one twice running
            var acts = new ArrayList<EyeBottleAct>();
            for (int tick = 0; tick < 1200; tick++)
            {
                var act = context.computeOnClient(minecraft -> bottle(minecraft).getAct());
                if (acts.isEmpty() || acts.getLast() != act)
                {
                    acts.add(act);
                    // A second in, the eye is well into the act
                    context.waitTicks(20);
                    tick += 20;
                    context.takeScreenshot(TestScreenshotOptions.of("eye-bottle-" + acts.size() + "-" + act.name().toLowerCase()).withSize(320, 320));
                }
                context.waitTicks(1);
            }
            System.out.println("Eye bottle acts: " + acts);
            if (acts.size() < 6)
                throw new AssertionError("Expected the eye to move through several acts in a minute, saw " + acts);

            context.getInput().pressKey(InputConstants.KEY_F1);
        }
    }

    private static EyeBottleTile bottle(Minecraft minecraft)
    {
        return (EyeBottleTile) minecraft.level.getBlockEntity(BOTTLE);
    }
}
