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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.voxelindustry.voidheart.common.content.altar.VoidAltarTile;
import net.voxelindustry.voidheart.common.content.essence.RavenousRelayTile;
import net.voxelindustry.voidheart.common.content.oculus.OculusTableTile;
import net.voxelindustry.voidheart.common.content.portalframe.PortalFrameCoreTile;
import net.voxelindustry.voidheart.common.content.research.KnowledgeRepositoryTile;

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
    private static final int      JADE_SETTLE_TICKS = 20;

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

            // Each machine stands idle for the reason its line gives, before its tooltip is captured
            expect(server.computeOnServer(minecraft -> player(minecraft).level().getBlockEntity(ALTAR) instanceof VoidAltarTile altar
                    && altar.stall() == VoidAltarTile.Stall.PILLARS), "The altar should hold the diamond and lack its pillars");
            shot(context, server, ALTAR, "jade-reason-altar");
            expect(server.computeOnServer(minecraft -> player(minecraft).level().getBlockEntity(RELAY) instanceof RavenousRelayTile relay
                    && relay.linkedCollectors().isEmpty()), "The relay should link no collector");
            shot(context, server, RELAY, "jade-reason-relay");
            expect(server.computeOnServer(minecraft -> player(minecraft).level().getBlockEntity(REPOSITORY) instanceof KnowledgeRepositoryTile repository
                    && repository.getOwner().isEmpty()), "The repository should be unclaimed");
            shot(context, server, REPOSITORY, "jade-reason-repository");
            expect(server.computeOnServer(minecraft -> player(minecraft).level().getBlockEntity(OCULUS) instanceof OculusTableTile table
                    && table.getView().asleep()), "The Oculus Table should sleep under redstone");
            shot(context, server, OCULUS, "jade-reason-oculus");
            expect(server.computeOnServer(minecraft -> player(minecraft).level().getBlockEntity(CORE) instanceof PortalFrameCoreTile core
                    && !core.isLinked() && !core.isFormed()), "The portal core should have no frame");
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

    /** From two blocks south, looking at the block, once it is in the crosshair and Jade has had time to ask the server. */
    private static void shot(ClientGameTestContext context, TestServerContext server, BlockPos target, String name)
    {
        aimFrom(context, server, target.getX() + 0.5, GROUND, target.getZ() + 2.5, target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5, 2);
        waitForClient(context, 40, "The block should be in the crosshair",
                client -> client.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(target));
        // Jade keeps no public mark of the server's answer, so it is given a few round trips once the block is aimed at
        context.waitTicks(JADE_SETTLE_TICKS);
        context.takeScreenshot(name);
    }
}
