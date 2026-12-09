package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.RiftGlintRender;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryConnections;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonSize;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;

import java.util.Comparator;
import java.util.concurrent.atomic.AtomicReference;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The rift back out of a dungeon glints where it stands, through the walls between, and flares faster as the connection runs out.
 */
public class RiftGlintClientTest implements FabricClientGameTest
{
    private static final int CONNECTION_TICKS = 20 * 60 * 10;
    private static final double VIEW_FROM_MIN = 20;
    private static final double VIEW_FROM_MAX = 40;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode creative @a");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

            var address = new AtomicReference<DungeonAddress>();
            server.runOnServer(minecraft ->
            {
                var opened = VoidDungeons.open(minecraft, DungeonSize.MEDIUM, DungeonTheme.CATHEDRAL, 3);
                ArmillaryConnections.get(minecraft).open(opened, Level.OVERWORLD, BlockPos.ZERO, ArmillaryConnections.now(minecraft), CONNECTION_TICKS);
                VoidDungeons.enter(player(minecraft), opened);
                address.set(opened);
            });
            context.waitTicks(40);
            world.getConnection().waitForChunksRender(false, 20 * 60);

            var rift = server.computeOnServer(minecraft ->
            {
                int[] at = VoidDungeons.plan(VoidDungeons.level(minecraft).getSeed(), address.get()).returnRift();
                return address.get().origin().offset(at[0], at[1], at[2]);
            });
            expect(server.computeOnServer(minecraft -> VoidDungeons.level(minecraft).getBlockState(rift).is(VoidHeartBlocks.ARMILLARY_RIFT)),
                    "The plan's rift should stand at " + rift);
            waitForClient(context, 100, "The client should learn where the rift is", minecraft ->
            {
                var glint = RiftGlintRender.current();
                return glint != null && glint.x() == rift.getX() && glint.y() == rift.getY() && glint.z() == rift.getZ();
            });
            expect(context.computeOnClient(minecraft -> RiftGlintRender.current().leftShare()) > 0.9F, "A fresh connection should glint calmly");

            var from = server.computeOnServer(minecraft -> VoidDungeons.plan(VoidDungeons.level(minecraft).getSeed(), address.get()).mobs().stream()
                    .map(placement -> address.get().origin().offset(placement.x(), placement.y(), placement.z()))
                    .filter(pos -> pos.distSqr(rift) >= VIEW_FROM_MIN * VIEW_FROM_MIN && pos.distSqr(rift) <= VIEW_FROM_MAX * VIEW_FROM_MAX)
                    .min(Comparator.comparingDouble(pos -> Math.abs(pos.getY() - rift.getY())))
                    .orElseThrow(() -> new AssertionError("No mob stands 20 to 40 blocks from the rift")));
            server.runCommand("kill @e[type=!player]");
            server.runCommand("gamerule spawn_mobs false");
            hideGui(context, true);

            var glintAt = Vec3.atCenterOf(rift).add(0, 1.6, 0);
            server.runCommand("tick freeze");
            for (int step = 0; step < 6; step++)
            {
                aimIn(context, server, from.getX() + 0.5 + step * 0.06, from.getY() + 0.2, from.getZ() + 0.5 + step * 0.09, glintAt);
                context.takeScreenshot("rift-glint-far-sweep-" + step);
            }
            server.runCommand("tick unfreeze");

            // Looking away and back, so a flare is caught
            for (int frame = 0; frame < 4; frame++)
            {
                aimIn(context, server, from.getX() + 0.5, from.getY() + 0.2, from.getZ() + 0.5, glintAt);
                context.waitTicks(frame * 6);
                context.takeScreenshot("rift-glint-far-" + frame);
            }

            aimIn(context, server, rift.getX() + 4.5, rift.getY(), rift.getZ() + 0.5, glintAt);
            context.takeScreenshot("rift-glint-near");

            server.runOnServer(minecraft -> ArmillaryConnections.get(minecraft).decayIn(address.get(), ArmillaryConnections.now(minecraft) + 20 * 30));
            waitForClient(context, 60, "The glint should hear the connection is nearly spent", minecraft ->
            {
                var glint = RiftGlintRender.current();
                return glint != null && glint.leftShare() < 0.1F;
            });
            for (int frame = 0; frame < 4; frame++)
            {
                aimIn(context, server, from.getX() + 0.5, from.getY() + 0.2, from.getZ() + 0.5, glintAt);
                context.waitTicks(4);
                context.takeScreenshot("rift-glint-urgent-" + frame);
            }

            server.runOnServer(minecraft -> ArmillaryConnections.leave(player(minecraft)));
            waitForClient(context, 60, "The glint should go once the player is out", minecraft -> RiftGlintRender.current() == null);
            hideGui(context, false);
        }
    }

    private static void aimIn(ClientGameTestContext context, TestServerContext server, double feetX, double feetY, double feetZ, Vec3 at)
    {
        server.runCommand("execute in " + VoidDungeons.WORLD_KEY.identifier() + " run tp @a " + aimedPose(feetX, feetY, feetZ, at.x, at.y, at.z));
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        });
        context.waitTicks(5);
    }
}
