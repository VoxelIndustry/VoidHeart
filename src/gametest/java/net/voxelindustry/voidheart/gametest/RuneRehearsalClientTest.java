package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.client.render.RehearsalRender;
import net.voxelindustry.voidheart.client.screen.GravingScreen;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.GravingTableBlock;
import net.voxelindustry.voidheart.common.content.rune.GravingTableTile;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexDesign;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexGraph;
import net.voxelindustry.voidheart.common.content.rune.face.RuneRehearsals;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Rehearsing from the Graving Table's Foresight: a face rune shown as a ghost on the floor the player looks at, with the ice its Fiery Beam would melt
 * outlined, then a tablet's complex laid over the floor, and sneaking ends each. Nothing is laid.
 */
public class RuneRehearsalClientTest implements FabricClientGameTest
{
    private static final int      GROUND_Y = -60;
    private static final BlockPos TABLE    = new BlockPos(0, GROUND_Y, 3);
    /** The floor face looked at, as far off as the player reaches so the ice over it is in view, and the ice a Fiery Beam rising from it would melt. */
    private static final BlockPos FLOOR    = new BlockPos(4, GROUND_Y - 1, 0);
    private static final BlockPos ICE      = new BlockPos(4, GROUND_Y + 1, 0);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode survival @a");
            server.runCommand("clear @a");
            // The caption and the shaded bands are part of what is shown
            hideGui(context, false);
            server.runOnServer(minecraft ->
            {
                minecraft.overworld().setBlockAndUpdate(TABLE, RuneContent.GRAVING_TABLE.defaultBlockState());
                table(minecraft).setOwner(player(minecraft).getUUID());
                minecraft.overworld().setBlockAndUpdate(ICE, Blocks.ICE.defaultBlockState());
            });
            context.waitTicks(10);

            // A face rune: Fiery as a beam, answering a signal, aimed at blocks
            var beam = GearRuneClientTest.rune(RuneCarrier.FACE, Glyph.FIERY, Glyph.BEAM, Glyph.SIGNAL, Glyph.BLOCK);
            server.runOnServer(minecraft ->
            {
                var slate = new ItemStack(RuneContent.LESSER_SLATE);
                slate.set(VoidHeartDataComponents.RUNE, beam);
                table(minecraft).work().setItem(0, slate);
            });
            rehearse(context, server);

            aimCamera(server, 0.5, GROUND_Y, 0.5, FLOOR.getX() + 0.5, GROUND_Y, FLOOR.getZ() + 0.5);
            waitForClient(context, 40, "The rehearsal should show the rune on the floor looked at", minecraft -> RehearsalRender.aimed());
            expect(context.computeOnClient(minecraft -> !RehearsalRender.refused()), "A lone face rune should fit on open floor");
            waitForClient(context, 40, "The ice over the rune should be outlined",
                    minecraft -> RehearsalRender.reached().contains(ICE));
            context.waitTicks(10);
            context.takeScreenshot("rune-rehearsal-face");
            // The rune fires on a loop: wake, then its beam goes up to the ice, which flares as it is struck
            expect(context.computeOnClient(minecraft -> RehearsalRender.fires().size() == 1), "The lone face rune should fire");
            waitForLoop(context, 14, 18);
            context.takeScreenshot("rune-rehearsal-face-firing");
            expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(ICE).is(Blocks.ICE)), "A rehearsal should melt nothing");

            // Looking at the sky shows nothing, and sneaking ends it
            aimCamera(server, 0.5, GROUND_Y, 0.5, 0.5, GROUND_Y + 40, 0.6);
            waitForClient(context, 40, "Looking at nothing should take the ghost away", minecraft -> !RehearsalRender.aimed());
            sneak(context);
            waitForClient(context, 40, "Sneaking should end the rehearsal", minecraft -> !RehearsalRender.active());
            expect(!server.computeOnServer(minecraft -> RuneRehearsals.rehearsing(player(minecraft))), "The server should forget the rehearsal");
            expect(server.computeOnServer(minecraft -> table(minecraft).work().getItem(0).is(RuneContent.LESSER_SLATE)), "The slate should stay on the table");

            // A Stillness beam on blocks: its film shows the water it would freeze, then the ice
            var freeze = GearRuneClientTest.rune(RuneCarrier.FACE, Glyph.STILLNESS, Glyph.BEAM, Glyph.SIGNAL, Glyph.BLOCK);
            server.runOnServer(minecraft ->
            {
                var slate = new ItemStack(RuneContent.LESSER_SLATE);
                slate.set(VoidHeartDataComponents.RUNE, freeze);
                table(minecraft).work().setItem(0, slate);
            });
            server.runOnServer(minecraft -> GravingTableBlock.open(player(minecraft), TABLE));
            waitForClient(context, 40, "The Graving Table's screen should open", minecraft -> minecraft.gui.screen() instanceof GravingScreen);
            context.waitTicks(5);
            context.takeScreenshot("rune-foresight-freeze");
            context.waitTicks(60);
            context.takeScreenshot("rune-foresight-freeze-late");
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            waitForClient(context, 40, "Escape should close the table", minecraft -> minecraft.gui.screen() == null);

            // A tablet: Stillness bursting on the tide, passing on to a Fiery touch, laid over the floor around the face looked at
            var tide = GearRuneClientTest.rune(RuneCarrier.COMPLEX_NODE, Glyph.STILLNESS, Glyph.BURST, Glyph.TIDE);
            var answer = GearRuneClientTest.rune(RuneCarrier.COMPLEX_NODE, Glyph.FIERY, Glyph.TOUCH, Glyph.ANSWER);
            server.runOnServer(minecraft ->
            {
                var tablet = new ItemStack(RuneContent.GRAVEN_TABLET);
                tablet.set(VoidHeartDataComponents.RUNE_COMPLEX, new ComplexDesign(List.of(tide, answer), List.of(new ComplexGraph.Edge(0, 1))));
                table(minecraft).work().setItem(0, tablet);
            });
            rehearse(context, server);
            aimCamera(server, 0.5, GROUND_Y, 0.5, FLOOR.getX() + 0.5, GROUND_Y, FLOOR.getZ() + 1.5);
            waitForClient(context, 40, "The rehearsal should lay the tablet's complex on the floor", minecraft -> RehearsalRender.aimed());
            expect(context.computeOnClient(minecraft -> !RehearsalRender.refused()), "Two nodes should fit on open floor");
            expect(context.computeOnClient(minecraft -> RehearsalRender.marks().stream().anyMatch(mark -> mark.kind() == RuneRehearsals.ACTS)),
                    "The Stillness burst should show how far it acts");
            context.waitTicks(10);
            context.takeScreenshot("rune-rehearsal-tablet");
            // The tide wakes the burst first; its message then runs the link to the touch, which wakes after it
            expect(context.computeOnClient(minecraft -> RehearsalRender.fires().size() == 2
                    && RehearsalRender.fires().get(1).delay() > RehearsalRender.fires().get(0).delay()), "The answering rune should fire after the one feeding it");
            waitForLoop(context, 14, 18);
            context.takeScreenshot("rune-rehearsal-tablet-firing");
            int sparkFrom = context.computeOnClient(minecraft -> RehearsalRender.fires().get(0).landsAt());
            int sparkTo = context.computeOnClient(minecraft -> RehearsalRender.fires().get(1).delay());
            waitForLoop(context, sparkFrom + 1, Math.max(sparkFrom + 2, sparkTo - 1));
            context.takeScreenshot("rune-rehearsal-tablet-spark");
            sneak(context);
            waitForClient(context, 40, "Sneaking should end the tablet's rehearsal", minecraft -> !RehearsalRender.active());
            hideGui(context, true);
        }
    }

    /** Opens the table, rehearses from the Foresight, and waits for the table to close and the rehearsal to start. */
    private static void rehearse(ClientGameTestContext context, TestServerContext server)
    {
        tp(server, 0.5, GROUND_Y, 0.5);
        server.runOnServer(minecraft -> GravingTableBlock.open(player(minecraft), TABLE));
        waitForClient(context, 40, "The Graving Table's screen should open", minecraft -> minecraft.gui.screen() instanceof GravingScreen);
        context.waitTicks(5);
        expect(context.computeOnClient(minecraft -> ((GravingScreen) minecraft.gui.screen()).getMenu().rehearsable()), "What lies on the table should be rehearsable");
        context.takeScreenshot("rune-rehearsal-button");
        // Later in the film, once what the rune reaches has taken its effect
        context.waitTicks(60);
        context.takeScreenshot("rune-rehearsal-button-late");
        click(context, context.computeOnClient(minecraft -> ((GravingScreen) minecraft.gui.screen()).foresightRehearseCenter()));
        waitForClient(context, 40, "Rehearsing should close the table", minecraft -> minecraft.gui.screen() == null);
        waitForClient(context, 40, "The rehearsal should start", minecraft -> RehearsalRender.active());
        expect(server.computeOnServer(minecraft -> RuneRehearsals.rehearsing(player(minecraft))), "The server should rehearse");
    }

    /** Waits until the firing loop is between these ticks, for a shot of one moment of it. */
    private static void waitForLoop(ClientGameTestContext context, float from, float to)
    {
        waitForClient(context, 200, "The firing loop should reach tick " + from, minecraft ->
        {
            float tick = RehearsalRender.loopTick();
            return tick >= from && tick < to;
        });
    }

    private static void sneak(ClientGameTestContext context)
    {
        context.getInput().holdKey(options -> options.keyShift);
        context.waitTicks(6);
        context.getInput().releaseKey(options -> options.keyShift);
    }

    private static GravingTableTile table(MinecraftServer minecraft)
    {
        return (GravingTableTile) minecraft.overworld().getBlockEntity(TABLE);
    }
}
