package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.voxelindustry.voidheart.common.content.beam.FormationError;
import net.voxelindustry.voidheart.common.content.beam.FormationFault;
import net.voxelindustry.voidheart.common.content.beam.ForgeFrame;
import net.voxelindustry.voidheart.common.content.shatterforge.ForgeFaultText;
import net.voxelindustry.voidheart.common.content.shatterforge.ShatterForgeLayout;
import net.voxelindustry.voidheart.common.content.shatterforge.ShatterForgeTile;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import java.util.Objects;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A forge built a little wrong on real blocks names what is wrong and marks where: a pillar a block past its slot, red, with a ghost where it belongs;
 * a conduit taken from the line, as a ghost the moment it goes; a collector ending the track beside its line, red, with its ghost over the slot.
 * Jade tells each in words naming the block.
 */
public class ShatterForgeFaultsClientTest implements FabricClientGameTest
{
    private static final int        FEET  = FLAT_FEET;
    private static final ForgeFrame FRAME = ForgeFrame.GRAVEN;
    private static final int        PAIRS = 2;

    private static final BlockPos FAR      = new BlockPos(0, FEET, 0);
    private static final BlockPos FAR_SLOT = ShatterForgeLayout.endSlot(FAR, Direction.NORTH, PAIRS, FRAME);

    private static final BlockPos GAP         = new BlockPos(20, FEET, 0);
    private static final BlockPos GAP_CONDUIT = GAP.north(FRAME.pitch() + 2).below();

    private static final BlockPos BESIDE           = new BlockPos(40, FEET, 0);
    private static final BlockPos BESIDE_SLOT      = ShatterForgeLayout.endSlot(BESIDE, Direction.NORTH, PAIRS, FRAME);
    private static final BlockPos BESIDE_COLLECTOR = BESIDE_SLOT.above().east();

    private static final int JADE_SETTLE_TICKS = 20;
    private static final int CHECK_TICKS       = 80;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            try
            {
                freezeTime(server, "noon");
                server.runCommand("gamemode creative @a");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, false);
                tp(server, 20, FEET, 12);
                context.waitTicks(20);

                pillarTooFar(context, server);
                conduitTaken(context, server);
                collectorBeside(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void pillarTooFar(ClientGameTestContext context, TestServerContext server)
    {
        build(server, FAR, true);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(FAR_SLOT, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(FAR_SLOT.north(), VoidHeartBlocks.VOID_PILLAR.defaultBlockState());
        });

        var fault = waitForFault(context, server, FAR, FormationError.END_TOO_FAR);
        expect(FAR_SLOT.north().equals(fault.at()), "the pillar a block too far should be marked, the fault marks " + fault.at());
        expect(FAR_SLOT.equals(fault.expected()), "its slot should be shown, the fault shows " + fault.expected());
        expectSynced(context, FAR, fault);
        var text = context.computeOnClient(minecraft -> ForgeFaultText.message(fault, FRAME).getString());
        expect(text.contains("Void Pillar") && !text.contains("voidheart."), "the message should name the pillar in words, it reads " + text);

        jade(context, server, FAR, "forge-fault-far-jade");
        // Looking at the forge leaves its marks up a while, so they are captured from aside
        overview(context, server, FAR, "forge-fault-far");
        hideGui(context, true);
        aimFrom(context, server, FAR.getX() - 5.5, FEET + 4, FAR.getZ() - 15.5, FAR.getX() + 0.5, FEET, FAR.getZ() - 8.5, 3);
        context.takeScreenshot("forge-fault-far-behind");
        // From the north-east, past the track's end, the pillar and its slot side by side
        aimFrom(context, server, FAR.getX() + 3.5, FEET + 1.5, FAR_SLOT.getZ() - 3.5, FAR.getX() + 0.5, FEET + 0.5, FAR_SLOT.getZ(), 3);
        context.takeScreenshot("forge-fault-far-close");
        hideGui(context, false);
    }

    /**
     * Built whole, the forge has nothing to mark. A conduit taken from its line while its player stands near is marked at once, without looking
     * back at the forge.
     */
    private static void conduitTaken(ClientGameTestContext context, TestServerContext server)
    {
        build(server, GAP, true);
        waitFor(context, server, CHECK_TICKS, () -> "the whole build should form, it shows " + faultOf(server, GAP),
                minecraft -> forge(minecraft, GAP).getFormationFault() == null);
        hideGui(context, true);
        // From the east between the two pairs, down at the line, where the crosshair rests on the ground under it
        aimFrom(context, server, GAP.getX() + 3.5, FEET + 2, GAP_CONDUIT.getZ() + 0.5, GAP.getX() + 0.5, FEET - 0.5, GAP_CONDUIT.getZ() + 0.5, 10);

        server.runOnServer(minecraft -> minecraft.overworld().setBlockAndUpdate(GAP_CONDUIT, Blocks.AIR.defaultBlockState()));
        var fault = waitForFault(context, server, GAP, FormationError.CONDUIT_MISSING);
        expect(GAP_CONDUIT.equals(fault.at()), "the conduit taken should be marked, the fault marks " + fault.at());
        expectSynced(context, GAP, fault);
        expectClient(context, "the camera should not rest on the forge or the gap", minecraft -> !(minecraft.hitResult instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK || !hit.getBlockPos().equals(GAP) && !hit.getBlockPos().equals(GAP_CONDUIT));
        context.takeScreenshot("forge-fault-gap-noticed");
        hideGui(context, false);

        jade(context, server, GAP, "forge-fault-gap-jade");
    }

    /**
     * A collector meant to end the track stands one aside, over nothing: drawn red over itself, its ghost floating over the slot.
     */
    private static void collectorBeside(ClientGameTestContext context, TestServerContext server)
    {
        build(server, BESIDE, false);
        server.runOnServer(minecraft -> minecraft.overworld().setBlockAndUpdate(BESIDE_COLLECTOR, VoidHeartBlocks.RAVENOUS_COLLECTOR.defaultBlockState()));

        var fault = waitForFault(context, server, BESIDE, FormationError.END_BESIDE);
        expect(BESIDE_COLLECTOR.equals(fault.at()), "the collector beside the track should be marked, the fault marks " + fault.at());
        expect(BESIDE_SLOT.above().equals(fault.expected()), "the spot over the slot should be shown, the fault shows " + fault.expected());

        jade(context, server, BESIDE, "forge-fault-beside-jade");
        overview(context, server, BESIDE, "forge-fault-beside");
        hideGui(context, true);
        aimFrom(context, server, BESIDE_SLOT.getX() + 2.5, FEET + 2, BESIDE_SLOT.getZ() - 3.5, BESIDE_SLOT.getX() + 1, FEET + 1.5, BESIDE_SLOT.getZ() + 0.5, 3);
        context.takeScreenshot("forge-fault-beside-close");
        hideGui(context, false);
    }

    /**
     * A forge facing north with two pairs of conduit columns along its track, and its source pillar if asked.
     */
    private static void build(TestServerContext server, BlockPos forge, boolean pillar)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(forge, VoidHeartBlocks.SHATTER_FORGE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_AXIS, Direction.Axis.Z));
            for (var expected : ShatterForgeLayout.expected(forge, Direction.NORTH, PAIRS, FRAME))
            {
                if (expected.part() == ShatterForgeLayout.Part.PILLAR)
                {
                    if (pillar)
                        level.setBlockAndUpdate(expected.pos(), VoidHeartBlocks.VOID_PILLAR.defaultBlockState());
                }
                else
                    level.setBlockAndUpdate(expected.pos(), VoidHeartBlocks.VOID_CONDUIT.defaultBlockState());
            }
        });
    }

    private static FormationFault waitForFault(ClientGameTestContext context, TestServerContext server, BlockPos forge, FormationError expected)
    {
        waitFor(context, server, CHECK_TICKS, () -> "the forge should show " + expected + ", it shows " + faultOf(server, forge),
                minecraft -> forge(minecraft, forge).getFormationError() == expected);
        return server.computeOnServer(minecraft -> forge(minecraft, forge).getFormationFault());
    }

    private static void expectSynced(ClientGameTestContext context, BlockPos forge, FormationFault fault)
    {
        waitForClient(context, 40, "the client's forge should hold the server's fault " + fault,
                minecraft -> minecraft.level.getBlockEntity(forge) instanceof ShatterForgeTile tile && Objects.equals(tile.getFormationFault(), fault));
    }

    /**
     * From two blocks south, the forge in the crosshair, once Jade has asked the server.
     */
    private static void jade(ClientGameTestContext context, TestServerContext server, BlockPos forge, String name)
    {
        aimFrom(context, server, forge.getX() + 0.5, FEET, forge.getZ() + 2.5, forge.getX() + 0.5, forge.getY() + 0.5, forge.getZ() + 0.5, 2);
        waitForClient(context, 40, "the forge should be in the crosshair",
                minecraft -> minecraft.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(forge));
        context.waitTicks(JADE_SETTLE_TICKS);
        context.takeScreenshot(name);
    }

    /**
     * From the south-east and above, the whole track in view.
     */
    private static void overview(ClientGameTestContext context, TestServerContext server, BlockPos forge, String name)
    {
        hideGui(context, true);
        aimFrom(context, server, forge.getX() + 7.5, FEET + 5, forge.getZ() + 1.5, forge.getX() + 0.5, FEET, forge.getZ() - 6.5, 3);
        context.takeScreenshot(name);
        hideGui(context, false);
    }

    private static ShatterForgeTile forge(MinecraftServer minecraft, BlockPos pos)
    {
        return (ShatterForgeTile) minecraft.overworld().getBlockEntity(pos);
    }

    private static String faultOf(TestServerContext server, BlockPos forge)
    {
        return server.computeOnServer(minecraft -> String.valueOf(forge(minecraft, forge).getFormationFault()));
    }
}
