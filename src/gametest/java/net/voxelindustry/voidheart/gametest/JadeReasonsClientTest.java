package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Machines that stand idle say why in Jade, one short line each: an altar with no pillars, a relay linking nothing, an unclaimed repository, an
 * Oculus Table under redstone and a portal core with no frame. Captured for review, since the tooltip is only drawn.
 */
public class JadeReasonsClientTest implements FabricClientGameTest
{
    private static final int      GROUND     = -60;
    private static final BlockPos ALTAR      = new BlockPos(0, GROUND, 0);
    private static final BlockPos RELAY      = new BlockPos(6, GROUND, 0);
    private static final BlockPos REPOSITORY = new BlockPos(12, GROUND, 0);
    private static final BlockPos OCULUS     = new BlockPos(18, GROUND, 0);
    private static final BlockPos CORE       = new BlockPos(24, GROUND, 0);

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
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

            server.runOnServer(minecraft ->
            {
                var level = player(minecraft).level();
                level.setBlockAndUpdate(ALTAR, block("void_altar"));
                level.setBlockAndUpdate(RELAY, block("ravenous_relay"));
                level.setBlockAndUpdate(REPOSITORY, block("knowledge_repository"));
                level.setBlockAndUpdate(OCULUS, block("oculus_table"));
                level.setBlockAndUpdate(OCULUS.east(), Blocks.REDSTONE_BLOCK.defaultBlockState());
                level.setBlockAndUpdate(CORE, block("portal_frame_core"));
                player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND));
                useOn(player(minecraft), ALTAR);
            });
            context.waitTicks(10);

            shot(context, server, ALTAR, "jade-reason-altar");
            shot(context, server, RELAY, "jade-reason-relay");
            shot(context, server, REPOSITORY, "jade-reason-repository");
            shot(context, server, OCULUS, "jade-reason-oculus");
            shot(context, server, CORE, "jade-reason-portal-core");
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
        }
    }

    private static net.minecraft.world.level.block.state.BlockState block(String path)
    {
        return BuiltInRegistries.BLOCK.getValue(id(path)).defaultBlockState();
    }

    /** From two blocks south, looking at the block, once Jade has had time to ask the server. */
    private static void shot(ClientGameTestContext context, TestServerContext server, BlockPos target, String name)
    {
        aimFrom(context, server, target.getX() + 0.5, GROUND, target.getZ() + 2.5, target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5, 20);
        context.waitTicks(30);
        context.takeScreenshot(name);
    }
}
