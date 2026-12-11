package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.voxelindustry.voidheart.client.shores.ReliefReading;
import net.voxelindustry.voidheart.common.content.shores.PaleReliefBlock;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.world.shores.ShoresLanding;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.ShoresRelief;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The reliefs over the Shores' way gates: the review command stands the player before the Weeper's lowest gate and its highest, the friezes stand
 * where the plan carves them, tile by tile, and looking at one a moment shows its line over the hotbar. Takes pictures of both of the Weeper's, a close
 * look at one, the Precentor's highest and the sealed pilgrim's chiselled one.
 */
public class ShoresReliefClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SETTLE_TICKS        = 20;
    /** The close look floats this far south of the frieze's face, level with its lower row. */
    private static final int CLOSE_BACK = 5;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            server.runCommand("voidheart shores weep calm 600");
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode spectator @a");
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);

                long seed = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getSeed());
                var plan = ShoresPlan.of(seed);
                int weeper = plan.dominionOf(ShoresPilgrim.WEEPER);

                for (var frieze : plan.citadel(weeper).friezes())
                {
                    server.runCommand("execute as @a run voidheart shores relief " + (frieze.fromLast() ? "brought " : "came ") + weeper);
                    context.waitTicks(SETTLE_TICKS);
                    world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                    expectFrieze(context, server, frieze, "The Weeper's");
                    hideGui(context, false);
                    context.waitTicks(2);
                    context.takeScreenshot("shores-relief-weeper-" + (frieze.fromLast() ? "brought" : "came"));
                    hideGui(context, true);
                }

                var close = plan.citadel(weeper).friezes().getFirst();
                String in = "execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a ";
                double middle = close.x() + ShoresRelief.COLUMNS / 2D;
                look(context, server, in, middle, close.y() - 0.6, close.z() + 1 + CLOSE_BACK, middle, close.y() + 1, close.z() + 1);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                context.takeScreenshot("shores-relief-close");

                int precentor = plan.dominionOf(ShoresPilgrim.PRECENTOR);
                server.runCommand("execute as @a run voidheart shores relief brought " + precentor);
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                expectFrieze(context, server, frieze(plan, precentor, true), "The Precentor's");
                context.takeScreenshot("shores-relief-precentor-brought");

                server.runCommand("execute as @a run voidheart shores relief came " + ShoresLanding.SEALED);
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                expectFrieze(context, server, frieze(plan, ShoresLanding.SEALED, false), "The sealed pilgrim's");
                context.takeScreenshot("shores-relief-sealed");
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static ShoresRelief frieze(ShoresPlan plan, int dominion, boolean fromLast)
    {
        return plan.citadel(dominion).friezes().stream().filter(each -> each.fromLast() == fromLast).findFirst()
                .orElseThrow(() -> new AssertionError("Dominion " + dominion + "'s way should have a frieze for its " + (fromLast ? "highest" : "lowest") + " gate"));
    }

    private static void expectFrieze(ClientGameTestContext context, TestServerContext server, ShoresRelief frieze, String whose)
    {
        server.runOnServer(minecraft ->
        {
            var shores = VoidShores.level(minecraft);
            for (int column : new int[] { 0, ShoresRelief.COLUMNS - 1 })
            {
                for (int row = 0; row < ShoresRelief.ROWS; row++)
                {
                    var pos = new BlockPos(frieze.x() + column, frieze.y() + row, frieze.z());
                    var state = shores.getBlockState(pos);
                    expect(state.is(ShoresContent.PALE_RELIEF) && state.getValue(PaleReliefBlock.PICTURE) == frieze.picture()
                           && state.getValue(PaleReliefBlock.TILE) == frieze.tile(pos.getX(), pos.getY(), pos.getZ()),
                            whose + " " + (frieze.fromLast() ? "highest" : "lowest") + " gate should carry its frieze at " + pos.toShortString() + ", not " + state);
                }
            }
        });
        String line = context.computeOnClient(minecraft -> Component.translatable(frieze.line()).getString());
        waitForClient(context, ReliefReading.STARE_TICKS + SETTLE_TICKS, "Looking at " + whose.toLowerCase(java.util.Locale.ROOT) + " frieze a moment should show its line",
                minecraft -> overlay(minecraft).equals(line));
    }

    private static void look(ClientGameTestContext context, TestServerContext server, String in, double x, double y, double z, double atX, double atY,
            double atZ)
    {
        server.runCommand(in + aimedPose(x, y, z, atX, atY, atZ));
        context.waitTicks(10);
    }
}
