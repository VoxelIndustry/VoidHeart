package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.screen.PermeableBarrierScreen;
import net.voxelindustry.voidheart.common.content.covenant.Allies;
import net.voxelindustry.voidheart.common.content.covenant.CovenantPayloads;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.content.permeablebarrier.BarrierConfig;
import net.voxelindustry.voidheart.common.content.permeablebarrier.PermeableBarrierBlock;
import net.voxelindustry.voidheart.common.content.permeablebarrier.PermeableBarrierStructure;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import java.util.Optional;
import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A Permeable Barrier's allies are its owner's covenant. A drawbridge owned by someone away lets the player through while they are strangers, holds
 * them once they join the owner's covenant, and lets them through again once they leave: on the server, and on the player's own client, which learns
 * its mates from the server to predict the same. An ally opens its screen and finds the covenant named there instead of a list to tick.
 */
public class BarrierCovenantClientTest implements FabricClientGameTest
{
    private static final int      GROUND  = -60;
    private static final BlockPos BARRIER = new BlockPos(3, GROUND, 0);
    private static final UUID     OWNER   = UUID.fromString("a1a1a1a1-0000-4000-8000-0000000000a1");

    @Override
    public void runTest(ClientGameTestContext context)
    {
        // All tests share one client, so it gets back the camera it came with
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        try
        {
            run(context);
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
        }
    }

    private void run(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode survival @a");
            server.runCommand("tp @a 0.5 " + GROUND + " 0.5 -90 10");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            context.waitTicks(10);

            // A drawbridge of two blocks, owned by someone away: it holds its allies and lets everyone else through
            server.runOnServer(minecraft ->
            {
                var level = minecraft.overworld();
                for (var pos : new BlockPos[] { BARRIER, BARRIER.above() })
                {
                    level.setBlockAndUpdate(pos, VoidHeartBlocks.PERMEABLE_BARRIER.defaultBlockState());
                    PermeableBarrierStructure.onBlockAdded(level, pos, OWNER);
                }
                PermeableBarrierStructure.updateConfig(level, BARRIER, config -> config.withAppearance(Optional.of(Blocks.STONE_BRICKS.defaultBlockState())));
                var config = PermeableBarrierStructure.getTile(level, BARRIER).getConfig();
                expect(config.owner().equals(Optional.of(OWNER)) && config.has(BarrierConfig.Flag.ALLIES), "The barrier should be the owner's drawbridge, is " + config);
            });
            context.waitTicks(5);
            expectHeld(context, server, false, "A stranger should pass the owner's drawbridge");

            server.runOnServer(minecraft ->
            {
                var self = player(minecraft).getUUID();
                var covenants = Covenants.get(minecraft);
                expect(covenants.change(book -> book.invite(OWNER, self)).done() && covenants.change(book -> book.accept(self, OWNER)).done(),
                        "The player should join the owner's covenant");
                CovenantPayloads.sendToEveryoneAtARepository(minecraft);
            });
            context.waitFor(client -> Allies.clientMates().contains(OWNER), 40);
            expectHeld(context, server, true, "Once in the owner's covenant, the player should be held as an ally");

            // An ally works the barrier, and its screen names the covenant rather than a list of names to tick
            server.runOnServer(minecraft ->
            {
                var level = minecraft.overworld();
                var hit = new BlockHitResult(Vec3.atCenterOf(BARRIER), Direction.WEST, BARRIER, false);
                level.getBlockState(BARRIER).useWithoutItem(level, player(minecraft), hit);
            });
            context.waitFor(client -> client.gui.screen() instanceof PermeableBarrierScreen, 40);
            context.waitTicks(5);
            context.takeScreenshot("barrier-covenant-screen");
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(5);

            server.runOnServer(minecraft ->
            {
                Covenants.get(minecraft).change(book -> book.leave(player(minecraft).getUUID()));
                CovenantPayloads.sendToEveryoneAtARepository(minecraft);
            });
            context.waitFor(client -> !Allies.clientMates().contains(OWNER), 40);
            expectHeld(context, server, false, "Out of the covenant, the player should pass again");
        }
    }

    /** Whether the barrier holds the player, asked of the server and of the player's own client, which must agree. */
    private static void expectHeld(ClientGameTestContext context, TestServerContext server, boolean held, String message)
    {
        boolean onServer = server.computeOnServer(minecraft ->
                PermeableBarrierBlock.isSolidFor(minecraft.overworld().getBlockState(BARRIER), minecraft.overworld(), BARRIER, player(minecraft)));
        boolean onClient = context.computeOnClient(client ->
                PermeableBarrierBlock.isSolidFor(client.level.getBlockState(BARRIER), client.level, BARRIER, client.player));
        expect(onServer == held, message + " (server says " + (onServer ? "held" : "through") + ")");
        expect(onClient == held, message + " (the player's client says " + (onClient ? "held" : "through") + ")");
    }
}
