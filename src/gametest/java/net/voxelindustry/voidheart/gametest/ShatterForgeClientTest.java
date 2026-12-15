package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.voxelindustry.voidheart.common.content.pillar.VoidPillarTile;
import net.voxelindustry.voidheart.common.content.shatterforge.ShatterForgeLayout;
import net.voxelindustry.voidheart.common.content.shatterforge.ShatterForgeTile;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.client.render.ForgeSlotHintRender;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartRecipes;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.minecraft.sounds.SoundEvent;
import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A gold ingot clicked onto the source pillar crafts through the forge: the void beams form over the warm-up and
 * dissolve once it stops, a full output slot holds the next craft back and taking the output starts it. Each moment of the craft is heard, and a
 * craft whose structure breaks fails aloud.
 */
public class ShatterForgeClientTest implements FabricClientGameTest
{
    private static final int FORGE_Y = -60;
    private static final BlockPos FORGE = new BlockPos(0, FORGE_Y, 0);
    private static final Direction TRACK = Direction.NORTH;
    private static final int TRACK_PAIRS = 2;
    private static final BlockPos PILLAR = ShatterForgeLayout.endSlot(FORGE, TRACK, TRACK_PAIRS, net.voxelindustry.voidheart.common.content.beam.ForgeFrame.GRAVEN);
    private static final double BEAM_Y = FORGE_Y + ShatterForgeTile.BEAM_HEIGHT;
    private static final double TRACK_MIDDLE_Z = (FORGE.getZ() + PILLAR.getZ()) / 2D + 0.5;
    // The crackle comes by chance, so it is only checked to resolve
    private static final List<SoundEvent> CRAFT_SOUNDS = List.of(VoidHeartSounds.FORGE_CHARGE, VoidHeartSounds.FORGE_RUNE, VoidHeartSounds.FORGE_HUM,
            VoidHeartSounds.FORGE_HEARTBEAT, VoidHeartSounds.FORGE_SHATTER, VoidHeartSounds.FORGE_SHATTER_SHARDS, VoidHeartSounds.FORGE_FORGED,
            VoidHeartSounds.FORGE_FORGED_RING);
    private static final List<SoundEvent> ALL_SOUNDS = List.of(VoidHeartSounds.FORGE_CHARGE, VoidHeartSounds.FORGE_RUNE, VoidHeartSounds.FORGE_HUM,
            VoidHeartSounds.FORGE_HEARTBEAT, VoidHeartSounds.FORGE_CRACKLE, VoidHeartSounds.FORGE_SHATTER, VoidHeartSounds.FORGE_SHATTER_SHARDS,
            VoidHeartSounds.FORGE_FORGED, VoidHeartSounds.FORGE_FORGED_RING, VoidHeartSounds.FORGE_FAIL);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");
            server.runCommand("give @a gold_ingot");
            server.runOnServer(ShatterForgeClientTest::assertFirstPreviewCanCraft);
            server.runOnServer(ShatterForgeClientTest::buildForge);
            context.waitTicks(20);
            try (var sounds = HeardSounds.listen(context, ALL_SOUNDS))
            {
                craft(context, server, sounds);
            }
            previewLabel(context, server);
            slotHints(context, server);
        }
    }

    private static void craft(ClientGameTestContext context, TestServerContext server, HeardSounds sounds)
    {
        // The client is shared between tests, an earlier one may have left the camera behind the player
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        // The HUD, hand, chat and recipe toast would sit over the captures
        context.getInput().pressKey(InputConstants.KEY_F1);

        aimFrom(context, server, 7.5, FORGE_Y + 2, TRACK_MIDDLE_Z, 0.5, BEAM_Y, TRACK_MIDDLE_Z, 10);
        if (context.computeOnClient(minecraft -> forge(minecraft).getBeamFormation(1)) != 0)
            throw new AssertionError("Expected no beam on an idle forge");
        context.takeScreenshot("forge-idle");

        clickPillar(context, server);
        if (server.computeOnServer(minecraft -> pillar(minecraft).getStack().isEmpty()))
            throw new AssertionError("Expected the clicked ingot on the source pillar");
        context.waitFor(minecraft -> forge(minecraft).isCrafting(), 40);

        aimFrom(context, server, 7.5, FORGE_Y + 2, TRACK_MIDDLE_Z, 0.5, BEAM_Y, TRACK_MIDDLE_Z, 3);
        context.waitFor(minecraft -> forge(minecraft).getBeamFormation(1) >= 0.5F, 60);
        context.takeScreenshot("forge-beam-forming");
        context.waitFor(minecraft -> forge(minecraft).getBeamFormation(1) >= 1F, 60);
        context.takeScreenshot("forge-beam-formed");

        // Frozen, the animation holds still: only the camera moves between frames, so anything popping between them flickers
        server.runCommand("tick freeze");
        for (int step = 0; step < 6; step++)
        {
            aimFrom(context, server, 4.5 + step * 0.05, FORGE_Y + 1, TRACK_MIDDLE_Z + step * 0.08, 0.5, BEAM_Y, TRACK_MIDDLE_Z, 2);
            context.takeScreenshot(TestScreenshotOptions.of("forge-beam-sweep-" + step).withSize(1280, 720));
        }
        server.runCommand("tick unfreeze");

        aimFrom(context, server, -6.5, FORGE_Y + 2, TRACK_MIDDLE_Z, 0.5, BEAM_Y, TRACK_MIDDLE_Z, 3);
        context.takeScreenshot("forge-beam-opposite");
        aimFrom(context, server, 0.5, FORGE_Y, PILLAR.getZ() - 4.5, 0.5, BEAM_Y, TRACK_MIDDLE_Z, 3);
        context.takeScreenshot("forge-beam-along-track");
        aimFrom(context, server, 0.5, FORGE_Y + 8, TRACK_MIDDLE_Z + 0.5, 0.5, BEAM_Y, TRACK_MIDDLE_Z, 3);
        context.takeScreenshot("forge-beam-above");

        if (!context.computeOnClient(minecraft -> forge(minecraft).isCrafting()))
            throw new AssertionError("Expected the captures to fit within the craft");

        aimFrom(context, server, 7.5, FORGE_Y + 2, TRACK_MIDDLE_Z, 0.5, BEAM_Y, TRACK_MIDDLE_Z, 1);
        context.waitFor(minecraft -> !forge(minecraft).isCrafting(), 100);
        context.waitFor(minecraft -> forge(minecraft).getBeamFormation(1) <= 0.5F, 60);
        context.takeScreenshot("forge-beam-dissolving");
        context.waitFor(minecraft -> forge(minecraft).getBeamFormation(1) == 0F, 60);
        context.takeScreenshot("forge-beam-gone");
        context.getInput().pressKey(InputConstants.KEY_F1);
        sounds.expect(CRAFT_SOUNDS, "a forge craft");

        server.runOnServer(minecraft ->
        {
            if (!pillar(minecraft).getStack().isEmpty())
                throw new AssertionError("Expected the craft to consume the ingot");
            if (!forge(minecraft).getStack().is(VoidHeartItems.RAVENOUS_GOLD_INGOT))
                throw new AssertionError("Expected ravenous gold in the output, got " + forge(minecraft).getStack());
        });

        clickPillar(context, server);
        context.waitTicks(30);
        if (server.computeOnServer(minecraft -> forge(minecraft).isCrafting()))
            throw new AssertionError("Expected a full output slot to hold the next craft back");

        aimFrom(context, server, 0.5, FORGE_Y, -3.5, 0.5, FORGE_Y + 0.875, 0.5, 10);
        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            if (!player(minecraft).getInventory().contains(stack -> stack.is(VoidHeartItems.RAVENOUS_GOLD_INGOT)))
                throw new AssertionError("Expected the output in the player's inventory");
            if (!forge(minecraft).isCrafting())
                throw new AssertionError("Expected taking the output to start the next craft");
            // Breaking the track fails the craft at its next check
            minecraft.overworld().removeBlock(ShatterForgeLayout.expected(FORGE, TRACK, TRACK_PAIRS, net.voxelindustry.voidheart.common.content.beam.ForgeFrame.GRAVEN).stream()
                    .filter(expected -> expected.part().isColumn())
                    .findFirst().orElseThrow().pos(), false);
        });
        sounds.waitFor(VoidHeartSounds.FORGE_FAIL, 40, "a craft whose track broke was never heard failing");
    }

    /**
     * A collector in hand is offered the spots over a built forge's pairs; once one stands there, a relay in hand is offered a spot that feeds it, and
     * nothing more once a relay does.
     */
    private static void slotHints(ClientGameTestContext context, TestServerContext server)
    {
        var forge = new BlockPos(-30, FORGE_Y, 30);
        var tops = ShatterForgeLayout.optionalCollectors(forge, TRACK, TRACK_PAIRS, net.voxelindustry.voidheart.common.content.beam.ForgeFrame.GRAVEN);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            // The crafting forge stands within reach of the hints, so it goes first, or its spots would be offered too
            level.removeBlock(FORGE, false);
            level.setBlockAndUpdate(forge, VoidHeartBlocks.SHATTER_FORGE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_AXIS, Direction.Axis.Z));
            for (var expected : ShatterForgeLayout.expected(forge, TRACK, TRACK_PAIRS, net.voxelindustry.voidheart.common.content.beam.ForgeFrame.GRAVEN))
            {
                var block = switch (expected.part())
                {
                    case CONDUIT -> VoidHeartBlocks.VOID_CONDUIT;
                    case PILLAR -> VoidHeartBlocks.VOID_PILLAR;
                    default -> VoidHeartBlocks.VOID_CONDUIT;
                };
                level.setBlockAndUpdate(expected.pos(), block.defaultBlockState());
            }
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartBlocks.RAVENOUS_COLLECTOR));
        });
        aimFrom(context, server, forge.getX() + 6.5, FORGE_Y, forge.getZ() - 1.5, forge.getX() + 0.5, FORGE_Y + 2, forge.getZ() - 4.5, 15);
        var offered = context.computeOnClient(minecraft -> ForgeSlotHintRender.shownCollectorSpots());
        if (!new java.util.HashSet<>(offered).equals(new java.util.HashSet<>(tops)))
            throw new AssertionError("A collector in hand should be offered the tops of the forge's pairs " + tops + ", got " + offered);
        context.getInput().pressKey(InputConstants.KEY_F1);
        context.takeScreenshot("forge-hint-collector");

        var collector = tops.getLast();
        server.runOnServer(minecraft ->
        {
            minecraft.overworld().setBlockAndUpdate(collector, VoidHeartBlocks.RAVENOUS_COLLECTOR.defaultBlockState());
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartBlocks.RAVENOUS_RELAY));
        });
        context.waitTicks(15);
        var relays = context.computeOnClient(minecraft -> ForgeSlotHintRender.shownRelaySpots());
        if (relays.size() != 1)
            throw new AssertionError("A relay in hand should be offered one spot feeding the track's collector, got " + relays);
        context.takeScreenshot("forge-hint-relay");

        server.runOnServer(minecraft -> minecraft.overworld().setBlockAndUpdate(relays.getFirst(), VoidHeartBlocks.RAVENOUS_RELAY.defaultBlockState()));
        context.waitTicks(15);
        if (!context.computeOnClient(minecraft -> ForgeSlotHintRender.shownRelaySpots()).isEmpty())
            throw new AssertionError("A track whose collector a relay already feeds should ask for no other");
        if (!context.computeOnClient(minecraft -> ForgeSlotHintRender.shownCollectorSpots()).isEmpty())
            throw new AssertionError("A relay in hand should not be offered collector spots");
        context.getInput().pressKey(InputConstants.KEY_F1);
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
    }

    /**
     * A lone forge's preview names the spots a collector may take over its pairs; the words have to read upright and unmirrored from where a player
     * stands to build.
     */
    private static void previewLabel(ClientGameTestContext context, TestServerContext server)
    {
        var lone = new BlockPos(30, FORGE_Y, 30);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(lone, VoidHeartBlocks.SHATTER_FORGE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_AXIS, Direction.Axis.Z));
            ((ShatterForgeTile) level.getBlockEntity(lone)).stepPreview(player(minecraft), false);
        });
        context.waitTicks(5);
        var spot = ShatterForgeLayout.optionalCollectors(lone, TRACK, ShatterForgeTile.STARTING_TRACK_PAIRS, net.voxelindustry.voidheart.common.content.beam.ForgeFrame.GRAVEN).getFirst();
        // The preview's own overlay message and the hotbar would sit over the captures
        context.getInput().pressKey(InputConstants.KEY_F1);
        aimFrom(context, server, spot.getX() + 5.5, FORGE_Y, spot.getZ() + 3.5, spot.getX() + 0.5, spot.getY() + 1, spot.getZ() + 0.5, 10);
        context.takeScreenshot("forge-preview-label");
        aimFrom(context, server, spot.getX() - 4.5, FORGE_Y, spot.getZ() - 4.5, spot.getX() + 0.5, spot.getY() + 1, spot.getZ() + 0.5, 10);
        context.takeScreenshot("forge-preview-label-behind");
        context.getInput().pressKey(InputConstants.KEY_F1);
        server.runOnServer(minecraft -> minecraft.overworld().removeBlock(lone, false));
    }

    /**
     * A lone forge's first preview has to be a structure that works when built as shown, for a recipe needing no essence.
     */
    private static void assertFirstPreviewCanCraft(MinecraftServer minecraft)
    {
        var level = minecraft.overworld();
        var lone = new BlockPos(30, FORGE_Y, 30);
        level.setBlockAndUpdate(lone, VoidHeartBlocks.SHATTER_FORGE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_AXIS, Direction.Axis.Z));

        var tile = (ShatterForgeTile) level.getBlockEntity(lone);
        tile.stepPreview(player(minecraft), false);
        if (tile.getPreviewPairs() != ShatterForgeTile.STARTING_TRACK_PAIRS)
            throw new AssertionError("Expected the first preview to show " + ShatterForgeTile.STARTING_TRACK_PAIRS + " track pairs, got " + tile.getPreviewPairs());

        int needed = VoidHeartRecipes.SHATTER_FORGE_CATEGORY.findOneRecipe(new ItemStack(Items.GOLD_INGOT)).orElseThrow().getMonolithCount();
        if (tile.getPreviewPairs() + 1 < needed)
            throw new AssertionError("Gold needs " + needed + " monolith pairs, the first preview shows " + (tile.getPreviewPairs() + 1));

        tile.stepPreview(player(minecraft), false);
        if (tile.getPreviewPairs() != ShatterForgeTile.STARTING_TRACK_PAIRS + 1)
            throw new AssertionError("Expected a second use to lengthen the preview, got " + tile.getPreviewPairs());

        level.removeBlock(lone, false);
    }

    private static void buildForge(MinecraftServer minecraft)
    {
        var level = minecraft.overworld();
        level.setBlockAndUpdate(FORGE, VoidHeartBlocks.SHATTER_FORGE.defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_AXIS, Direction.Axis.Z));
        for (var expected : ShatterForgeLayout.expected(FORGE, TRACK, TRACK_PAIRS, net.voxelindustry.voidheart.common.content.beam.ForgeFrame.GRAVEN))
        {
            var block = switch (expected.part())
            {
                case CONDUIT -> VoidHeartBlocks.VOID_CONDUIT;
                case PILLAR -> VoidHeartBlocks.VOID_PILLAR;
                default -> VoidHeartBlocks.VOID_CONDUIT;
            };
            level.setBlockAndUpdate(expected.pos(), block.defaultBlockState());
        }
    }

    private static void clickPillar(ClientGameTestContext context, TestServerContext server)
    {
        aimFrom(context, server, PILLAR.getX() + 0.5, FORGE_Y, PILLAR.getZ() - 3.5, PILLAR.getX() + 0.5, FORGE_Y + 0.5, PILLAR.getZ() + 0.5, 10);
        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(5);
    }

    private static ShatterForgeTile forge(MinecraftServer minecraft)
    {
        return (ShatterForgeTile) minecraft.overworld().getBlockEntity(FORGE);
    }

    private static VoidPillarTile pillar(MinecraftServer minecraft)
    {
        return (VoidPillarTile) minecraft.overworld().getBlockEntity(PILLAR);
    }

    private static ShatterForgeTile forge(Minecraft minecraft)
    {
        return (ShatterForgeTile) minecraft.level.getBlockEntity(FORGE);
    }
}
