package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.portalframe.PortalFrameCoreTile;
import net.voxelindustry.voidheart.common.content.portalframe.PortalFrameTile;
import net.voxelindustry.voidheart.common.content.portalframe.PortalLinker;
import net.voxelindustry.voidheart.common.content.research.VoidGrafts;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.VoidPocketState;
import net.voxelindustry.voidheart.common.world.pocket.VoidHeartData;

import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A portal pair cut by a broken frame comes back when its core is used, but only for whoever linked it, and only while their heart has a flexion to spare
 * for the pair, as linking it the first time asked.
 */
public class PortalRelinkClientTest implements FabricClientGameTest
{
    private static final BlockPos PORTAL_A = new BlockPos(6, FLAT_FEET, 6);
    private static final BlockPos PORTAL_B = new BlockPos(6, FLAT_FEET, 16);
    private static final BlockPos CORE_A   = PORTAL_A.offset(2, 0, 0);
    private static final BlockPos CORE_B   = PORTAL_B.offset(2, 0, 0);
    /** A side of the first portal's frame, broken to cut the pair and put back so it can form again. */
    private static final BlockPos SIDE     = PORTAL_A.offset(0, 2, 0);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode survival @a");
            context.waitTicks(10);

            server.runOnServer(minecraft ->
            {
                var level = minecraft.overworld();
                var player = player(minecraft);
                VoidPocketState.getVoidPocketState(level).createPocket(minecraft.getLevel(VoidHeart.VOID_WORLD_KEY), player.getUUID());
                for (var corner : new BlockPos[] { PORTAL_A, PORTAL_B })
                    for (int y = 0; y < 5; y++)
                        for (int x = 0; x < 5; x++)
                            if (x == 0 || y == 0 || x == 4 || y == 4)
                                level.setBlockAndUpdate(corner.offset(x, y, 0), VoidHeartBlocks.PORTAL_FRAME.defaultBlockState());
            });
            context.waitTicks(5);
            server.runOnServer(minecraft ->
            {
                var level = minecraft.overworld();
                var player = player(minecraft);
                var eye = new ItemStack(VoidHeartItems.PORTAL_CORE, 2);
                expect(PortalLinker.voidIronEyeInteract((PortalFrameTile) level.getBlockEntity(CORE_A), level, CORE_A, Direction.NORTH, player, eye), "The first portal should form");
                expect(PortalLinker.voidIronEyeInteract((PortalFrameTile) level.getBlockEntity(CORE_B), level, CORE_B, Direction.NORTH, player, eye), "The second portal should link");
                expect(core(minecraft, CORE_A).isLinked() && core(minecraft, CORE_B).isLinked(), "The pair should be linked");
                expect(heart(minecraft).currentFlexionCount() == 1, "The pair should hold one flexion, it holds " + heart(minecraft).currentFlexionCount());
            });

            breakSide(context, server);
            refusedWithoutFlexion(context, server);
            relinksWithFlexion(context, server);
            breakSide(context, server);
            refusedToSomeoneElse(context, server);
        }
    }

    /** A broken side cuts the pair and frees its flexion; put back, the portal can form again. */
    private static void breakSide(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> minecraft.overworld().destroyBlock(SIDE, false));
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            expect(!core(minecraft, CORE_A).isLinked() && !core(minecraft, CORE_B).isLinked(), "A broken side should cut the pair");
            expect(core(minecraft, CORE_A).isBroken(), "The portal with the broken side should be broken");
            expect(heart(minecraft).currentFlexionCount() == 0, "A cut pair should free its flexion, " + heart(minecraft).currentFlexionCount() + " held");
            minecraft.overworld().setBlockAndUpdate(SIDE, VoidHeartBlocks.PORTAL_FRAME.defaultBlockState());
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        });
        context.waitTicks(5);
    }

    private static void refusedWithoutFlexion(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            heart(minecraft).bonusFlexion(-VoidHeartData.ritesFlexion(VoidGrafts.attunementOf(player)));
            useOn(player, CORE_A);
            expect(!core(minecraft, CORE_A).isLinked() && !core(minecraft, CORE_B).isLinked(), "A heart with no flexion to spare should not bring the pair back");
            expect(core(minecraft, CORE_A).isBroken(), "A refused relink should leave the portal as it was");
        });
        context.waitTicks(3);
        expect(overlay(context).contains("capacity for another flexion"), "The player should be told their heart has no flexion left, the action bar shows: "
                                                                          + overlay(context));
    }

    private static void relinksWithFlexion(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            heart(minecraft).bonusFlexion(0);
            useOn(player(minecraft), CORE_A);
            expect(core(minecraft, CORE_A).isLinked() && core(minecraft, CORE_B).isLinked(), "With a flexion to spare, using the core should bring the pair back");
            expect(heart(minecraft).currentFlexionCount() == 1, "The pair should hold its flexion again, " + heart(minecraft).currentFlexionCount() + " held");
        });
        context.waitTicks(3);
    }

    private static void refusedToSomeoneElse(ClientGameTestContext context, TestServerContext server)
    {
        var stranger = UUID.randomUUID();
        server.runOnServer(minecraft ->
        {
            core(minecraft, CORE_A).setOwnerPlayerUUID(stranger);
            core(minecraft, CORE_B).setOwnerPlayerUUID(stranger);
            useOn(player(minecraft), CORE_A);
            expect(!core(minecraft, CORE_A).isLinked() && !core(minecraft, CORE_B).isLinked(), "Someone else's portal should not come back for the player");
        });
        context.waitTicks(3);
        expect(overlay(context).contains("Only whoever linked"), "The player should be told the portal isn't theirs to bring back, the action bar shows: "
                                                                 + overlay(context));
    }

    private static PortalFrameCoreTile core(MinecraftServer minecraft, BlockPos pos)
    {
        return (PortalFrameCoreTile) minecraft.overworld().getBlockEntity(pos);
    }

    private static VoidHeartData heart(MinecraftServer minecraft)
    {
        return VoidPocketState.getVoidPocketState(minecraft.overworld()).getHeartData(player(minecraft).getUUID());
    }
}
