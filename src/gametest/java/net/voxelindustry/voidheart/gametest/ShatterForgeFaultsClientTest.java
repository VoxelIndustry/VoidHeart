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
import net.voxelindustry.voidheart.client.render.ForgeTrace;
import net.voxelindustry.voidheart.client.render.ForgeTracePulse;
import net.voxelindustry.voidheart.common.content.beam.BeamResolution;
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
 * Jade tells each in words naming the block, and every fault of a build at once, each marked; a focus's branches show in its preview, and a pulse
 * runs out along the build to where it breaks.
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

    // Clear of the other builds, which a branch walking west would otherwise run into
    private static final BlockPos MULTI        = new BlockPos(60, FEET, 24);
    private static final BlockPos MULTI_FOCUS  = ShatterForgeLayout.endSlot(MULTI, Direction.NORTH, PAIRS, FRAME);
    private static final BlockPos MULTI_COLUMN = MULTI.north(FRAME.pitch()).east(2).above();
    private static final BlockPos MULTI_EAST   = ShatterForgeLayout.endSlot(MULTI_FOCUS, Direction.EAST, 1, FRAME);

    /** Once Jade has drawn from the server's data, the frames it takes its box to settle. */
    private static final int JADE_DRAWN_TICKS  = 2;
    private static final int SWEEP_STEPS       = 8;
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
                severalFaults(context, server);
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
     * A column gone from the forge's own track and, past a focus, a pillar a block past its branch's slot: both are told and marked, the column
     * first. The focus's other input, a conduit leading nowhere, is no fault, but its preview ghosts a pillar over it saying so.
     */
    private static void severalFaults(ClientGameTestContext context, TestServerContext server)
    {
        build(server, MULTI, false);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(MULTI_FOCUS, VoidHeartBlocks.BEAM_FOCUS.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
            level.setBlockAndUpdate(MULTI_COLUMN, Blocks.AIR.defaultBlockState());
            for (var block : ShatterForgeLayout.branch(MULTI_FOCUS, Direction.EAST, 1, FRAME))
            {
                if (block.part() != ShatterForgeLayout.Part.PILLAR)
                    level.setBlockAndUpdate(block.pos(), VoidHeartBlocks.VOID_CONDUIT.defaultBlockState());
            }
            level.setBlockAndUpdate(MULTI_EAST.east(), VoidHeartBlocks.VOID_PILLAR.defaultBlockState());
            level.setBlockAndUpdate(MULTI_FOCUS.west().below(), VoidHeartBlocks.VOID_CONDUIT.defaultBlockState());
        });

        waitFor(context, server, CHECK_TICKS, () -> "the forge should show two faults, it shows " + faultsOf(server, MULTI),
                minecraft -> forge(minecraft, MULTI).getFormationFaults().size() == 2);
        var faults = server.computeOnServer(minecraft -> forge(minecraft, MULTI).getFormationFaults());
        expect(faults.getFirst().error() == FormationError.TOO_FEW_MONOLITH && MULTI_COLUMN.equals(faults.getFirst().at()),
                "the missing column should be told first, the faults are " + faults);
        expect(faults.get(1).error() == FormationError.END_TOO_FAR && MULTI_EAST.east().equals(faults.get(1).at()) && MULTI_EAST.equals(faults.get(1).expected()),
                "the branch's pillar should be told too far, the faults are " + faults);
        waitForClient(context, 40, "the client's forge should hold the server's faults " + faults,
                minecraft -> minecraft.level.getBlockEntity(MULTI) instanceof ShatterForgeTile tile && tile.getFormationFaults().equals(faults));
        var idle = context.computeOnClient(minecraft -> net.voxelindustry.voidheart.common.content.beam.BeamResolver.resolve(minecraft.level, MULTI).idleInputs());
        expect(idle.equals(java.util.List.of(new net.voxelindustry.voidheart.common.content.beam.BeamResolution.Input(MULTI_FOCUS, Direction.WEST))),
                "the focus's west input should be left idle, the idle inputs are " + idle);

        jade(context, server, MULTI, "forge-fault-multi-jade");
        var told = JadeSeen.forgeErrors;
        expect(told.size() == 2, "Jade should tell each fault on a line of its own, it tells " + told);
        hideGui(context, true);
        aimFrom(context, server, MULTI.getX() + 6.5, FEET + 7, MULTI.getZ() + 1.5, MULTI.getX() + 1.5, FEET, MULTI_FOCUS.getZ() + 0.5, 3);
        context.takeScreenshot("forge-fault-multi");

        var flaring = pulse(context, server);

        server.runOnServer(minecraft -> forge(minecraft, MULTI).stepPreview(minecraft.getPlayerList().getPlayers().getFirst(), false));
        waitForClient(context, 40, "the client's forge should show its preview",
                minecraft -> minecraft.level.getBlockEntity(MULTI) instanceof ShatterForgeTile tile && tile.isPreviewActive());
        context.waitTicks(5);
        aimFrom(context, server, MULTI.getX() + 6.5, FEET + 7, MULTI.getZ() + 1.5, MULTI.getX() + 1.5, FEET, MULTI_FOCUS.getZ() + 0.5, 3);
        context.takeScreenshot("forge-fault-multi-preview");
        // From the north-west, past the pairs' columns, close on the idle input and its ghost
        aimFrom(context, server, MULTI_FOCUS.getX() - 4.5, FEET + 2.5, MULTI_FOCUS.getZ() - 2.5, MULTI_FOCUS.getX() - 0.5, FEET + 0.5, MULTI_FOCUS.getZ() + 0.5, 3);
        context.takeScreenshot("forge-fault-multi-preview-idle");
        sweep(context, server, flaring);
        hideGui(context, false);
    }

    /**
     * The trace pulse over the same build, held at each moment that tells something: the spark on the forge's track, sputtering past the missing column,
     * glinting on the focus as the branches leave it, the idle input fizzling while the east spark runs, and the east one's flare on its pillar; then the
     * flare at night.
     */
    private static float pulse(ClientGameTestContext context, TestServerContext server)
    {
        var plan = context.computeOnClient(minecraft -> ForgeTracePulse.planOf((ShatterForgeTile) minecraft.level.getBlockEntity(MULTI)));
        var forgeLeg = run(plan, MULTI, Direction.NORTH);
        var east = run(plan, MULTI_FOCUS, Direction.EAST);
        var west = run(plan, MULTI_FOCUS, Direction.WEST);
        expect(forgeLeg.end() == BeamResolution.LegEnd.SOUND && forgeLeg.leg().length() == MULTI.getZ() - MULTI_FOCUS.getZ(),
                "the forge's spark should run to the focus and end sound, it is " + forgeLeg);
        expect(east.end() == BeamResolution.LegEnd.BROKEN && MULTI_EAST.east().equals(east.leg().at()) && Math.abs(east.start() - forgeLeg.arrival()) < 1.0E-3F,
                "the east spark should leave as the first arrives and end broken on the pillar past its slot, it is " + east);
        expect(west.end() == BeamResolution.LegEnd.IDLE, "the west spark should lead nowhere, it is " + west);
        var sputter = plan.marks().stream().filter(mark -> mark.at().equals(MULTI_COLUMN)).findFirst();
        expect(sputter.isPresent() && !sputter.get().flare(), "the spark should sputter past the missing column, the marks are " + plan.marks());

        // Close beside the forge's track, then from the south-east over the whole build, then past the east pillar, the GUI already hidden
        aimFrom(context, server, MULTI.getX() + 3.5, FEET + 2, MULTI.getZ() - 0.5, MULTI.getX() + 0.5, FEET, MULTI.getZ() - 3.5, 3);
        try
        {
            held(context, forgeLeg.arrival() * 0.3F, "forge-fault-pulse-run-close");
            aimFrom(context, server, MULTI.getX() + 6.5, FEET + 7, MULTI.getZ() + 1.5, MULTI.getX() + 1.5, FEET, MULTI_FOCUS.getZ() + 0.5, 3);
            held(context, forgeLeg.arrival() * 0.3F, "forge-fault-pulse-run");
            held(context, sputter.get().time() + 1.5F, "forge-fault-pulse-sputter");
            held(context, forgeLeg.arrival() + 1, "forge-fault-pulse-focus");
            held(context, west.arrival() + 2, "forge-fault-pulse-fizzle");
            held(context, east.arrival() + 2, "forge-fault-pulse-flare");
            var pillar = MULTI_EAST.east();
            aimFrom(context, server, pillar.getX() + 3.5, FEET + 2.5, pillar.getZ() - 3.5, pillar.getX() + 0.5, FEET + 0.5, pillar.getZ() + 0.5, 3);
            held(context, east.arrival() + 2, "forge-fault-pulse-flare-close");
            freezeTime(server, "midnight");
            held(context, east.arrival() + 2, "forge-fault-pulse-flare-night");
        }
        finally
        {
            context.runOnClient(minecraft -> ForgeTracePulse.holdAt(-1));
            freezeTime(server, "noon");
        }
        return east.arrival() + 2;
    }

    private static ForgeTrace.Run run(ForgeTrace.Plan plan, BlockPos origin, Direction direction)
    {
        return plan.runs().stream().filter(run -> run.leg().origin().equals(origin) && run.leg().direction() == direction).findFirst()
                .orElseThrow(() -> new AssertionError("the pulse should run from " + origin + " " + direction + ", its runs are " + plan.runs()));
    }

    private static void held(ClientGameTestContext context, float time, String name)
    {
        context.runOnClient(minecraft -> ForgeTracePulse.holdAt(time));
        context.waitTicks(2);
        context.takeScreenshot(name);
    }

    /**
     * The game held still while the camera steps along the branch past the focus, where the fault marks, the preview's ghosts and the pulse's flare
     * overlap, so a frame that differs from its neighbours shows flicker rather than motion.
     */
    private static void sweep(ClientGameTestContext context, TestServerContext server, float flaring)
    {
        server.runCommand("tick freeze");
        context.runOnClient(minecraft -> ForgeTracePulse.holdAt(flaring));
        try
        {
            for (var step = 0; step < SWEEP_STEPS; step++)
            {
                aimFrom(context, server, MULTI_FOCUS.getX() + 2.5 + step * 0.05, FEET + 4.5, MULTI_FOCUS.getZ() + 2.5 + step * 0.08,
                        MULTI_EAST.getX() + 0.5, FEET + 0.5, MULTI_EAST.getZ() + 0.5, 2);
                context.takeScreenshot("forge-fault-multi-sweep-" + step);
            }
        }
        finally
        {
            context.runOnClient(minecraft -> ForgeTracePulse.holdAt(-1));
            server.runCommand("tick unfreeze");
        }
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
     * From two blocks south, the forge in the crosshair, once Jade has drawn its faults from the server's data.
     */
    private static void jade(ClientGameTestContext context, TestServerContext server, BlockPos forge, String name)
    {
        JadeSeen.forge = null;
        JadeSeen.forgeErrors = java.util.List.of();
        aimFrom(context, server, forge.getX() + 0.5, FEET, forge.getZ() + 2.5, forge.getX() + 0.5, forge.getY() + 0.5, forge.getZ() + 0.5, 2);
        waitForClient(context, 40, "the forge should be in the crosshair",
                minecraft -> minecraft.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(forge));
        waitForClient(context, 400, "Jade should draw the forge's faults from the server's data",
                minecraft -> forge.equals(JadeSeen.forge) && !JadeSeen.forgeErrors.isEmpty());
        context.waitTicks(JADE_DRAWN_TICKS);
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

    private static String faultsOf(TestServerContext server, BlockPos forge)
    {
        return server.computeOnServer(minecraft -> String.valueOf(forge(minecraft, forge).getFormationFaults()));
    }

    private static String faultOf(TestServerContext server, BlockPos forge)
    {
        return server.computeOnServer(minecraft -> String.valueOf(forge(minecraft, forge).getFormationFault()));
    }
}
