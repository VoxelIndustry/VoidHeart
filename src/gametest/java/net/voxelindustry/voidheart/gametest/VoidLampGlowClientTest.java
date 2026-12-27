package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.voxelindustry.voidheart.common.block.VoidLampBlock;
import net.voxelindustry.voidheart.common.content.altar.VoidAltarTile;
import net.voxelindustry.voidheart.common.content.beam.ForgeFrame;
import net.voxelindustry.voidheart.common.content.pillar.VoidPillarTile;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.shatterforge.ShatterForgeLayout;
import net.voxelindustry.voidheart.common.content.shatterforge.ShatterForgeTile;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Lit void lamps near a working altar or forge turn violet as it is seen, whichever of the two works, one placed meanwhile included, and turn back once
 * none near them works, or the one that did is broken. Dark lamps and those out of reach stay as they were, and no lamp's state changes.
 */
public class VoidLampGlowClientTest implements FabricClientGameTest
{
    private static final int       FEET  = -60;
    private static final BlockPos  ALTAR = new BlockPos(0, FEET, 0);
    private static final BlockPos  FORGE = new BlockPos(0, FEET, -20);
    private static final Direction TRACK = Direction.NORTH;
    private static final BlockPos  SOURCE = ShatterForgeLayout.endSlot(FORGE, TRACK, 2, ForgeFrame.GRAVEN);

    private static final BlockPos LIT       = new BlockPos(6, FEET, 0);
    private static final BlockPos CORRUPTED = new BlockPos(6, FEET, -2);
    private static final BlockPos DARK      = new BlockPos(6, FEET, 2);
    private static final BlockPos LATE      = new BlockPos(6, FEET, 4);
    private static final BlockPos FAR       = new BlockPos(0, FEET, 20);
    private static final BlockPos SHARED    = new BlockPos(2, FEET, -10);
    private static final BlockPos BY_FORGE  = new BlockPos(5, FEET, -24);

    private static final List<BlockPos> PILLARS = List.of(
            new BlockPos(-1, 0, 3), new BlockPos(1, 0, 3), new BlockPos(1, 0, -3), new BlockPos(-1, 0, -3),
            new BlockPos(3, 0, -1), new BlockPos(3, 0, 1), new BlockPos(-3, 0, -1), new BlockPos(-3, 0, 1));
    private static final List<String> INGREDIENTS = List.of("minecraft:rotten_flesh", "minecraft:rotten_flesh", "minecraft:rotten_flesh",
            "minecraft:diamond", "minecraft:diamond", "voidheart:obsidian_shard", "voidheart:obsidian_shard", "voidheart:obsidian_shard");

    private enum Hue
    {
        TEAL, VIOLET, NEITHER
    }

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
            context.waitTicks(20);
            var saved = saveClient(context);
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);
                build(server);
                lamps(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void lamps(ClientGameTestContext context, TestServerContext server)
    {
        for (var lamp : List.of(LIT, CORRUPTED, FAR, SHARED, BY_FORGE))
            see(context, server, lamp, Hue.TEAL, "at rest");
        see(context, server, DARK, Hue.NEITHER, "at rest");
        picture(context, server, "void-lamps-at-rest");

        startRite(server);
        waitForClient(context, 40, "the client never saw the rite start", minecraft -> minecraft.level.getBlockEntity(ALTAR) instanceof VoidAltarTile altar && altar.isCrafting());
        picture(context, server, "void-lamps-altar-working");
        for (var lamp : List.of(LIT, SHARED))
            see(context, server, lamp, Hue.VIOLET, "by a working altar");
        see(context, server, CORRUPTED, Hue.VIOLET, "corrupted, by a working altar");
        for (var lamp : List.of(FAR, BY_FORGE))
            see(context, server, lamp, Hue.TEAL, "out of the altar's reach");
        see(context, server, DARK, Hue.NEITHER, "by a working altar");
        server.runOnServer(minecraft ->
        {
            minecraft.overworld().setBlockAndUpdate(LATE, lit(0));
            expect(minecraft.overworld().getBlockState(LIT) == lit(0), "a lamp's state changed: " + minecraft.overworld().getBlockState(LIT));
        });
        see(context, server, LATE, Hue.VIOLET, "placed while the altar works");

        aimFrom(context, server, SOURCE.getX() + 0.5, FEET, SOURCE.getZ() - 3.5, SOURCE.getX() + 0.5, FEET + 0.5, SOURCE.getZ() + 0.5, 10);
        context.getInput().pressKey(options -> options.keyUse);
        waitForClient(context, 60, "the forge never started", minecraft -> minecraft.level.getBlockEntity(FORGE) instanceof ShatterForgeTile forge && forge.isCrafting());
        see(context, server, BY_FORGE, Hue.VIOLET, "by a working forge");
        waitForClient(context, 600, "the forge never finished", minecraft -> minecraft.level.getBlockEntity(FORGE) instanceof ShatterForgeTile forge
                && !forge.isCrafting() && forge.getBeamFormation(1) == 0);
        see(context, server, BY_FORGE, Hue.TEAL, "once the forge is done");
        startRite(server);
        see(context, server, SHARED, Hue.VIOLET, "by a forge that is done and an altar still working");

        // Broken at work, the altar never ticks again to say it stopped
        server.runOnServer(minecraft ->
        {
            expect(((VoidAltarTile) minecraft.overworld().getBlockEntity(ALTAR)).isCrafting(), "the rite ended before its altar was broken");
            minecraft.overworld().removeBlock(ALTAR, false);
        });
        for (var lamp : List.of(LIT, LATE, SHARED))
            see(context, server, lamp, Hue.TEAL, "once the altar is broken");

        // And a rite that runs its course lets them go by itself
        server.runOnServer(minecraft -> minecraft.overworld().setBlockAndUpdate(ALTAR, VoidHeartBlocks.VOID_ALTAR.defaultBlockState()));
        context.waitTicks(20);
        startRite(server);
        see(context, server, LIT, Hue.VIOLET, "by a second altar");
        waitForClient(context, 2000, "the rite never finished", minecraft -> minecraft.level.getBlockEntity(ALTAR) instanceof VoidAltarTile altar
                && !altar.isCrafting() && altar.getCoolProgress() == 0);
        see(context, server, LIT, Hue.TEAL, "once the rite is done");
    }

    private static void build(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(ALTAR, VoidHeartBlocks.VOID_ALTAR.defaultBlockState());
            for (var offset : PILLARS)
                level.setBlockAndUpdate(ALTAR.offset(offset), VoidHeartBlocks.VOID_PILLAR.defaultBlockState());
            Knowledge.lockOf(minecraft.registryAccess(), id("altar/experience_skull")).ifPresent(knowledge(minecraft)::grant);

            level.setBlockAndUpdate(FORGE, VoidHeartBlocks.SHATTER_FORGE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_AXIS, Direction.Axis.Z));
            for (var expected : ShatterForgeLayout.expected(FORGE, TRACK, 2, ForgeFrame.GRAVEN))
                level.setBlockAndUpdate(expected.pos(), (expected.pos().equals(SOURCE) ? VoidHeartBlocks.VOID_PILLAR : VoidHeartBlocks.VOID_CONDUIT).defaultBlockState());

            for (var lamp : List.of(LIT, FAR, SHARED, BY_FORGE))
                level.setBlockAndUpdate(lamp, lit(0));
            level.setBlockAndUpdate(CORRUPTED, lit(2));
            level.setBlockAndUpdate(DARK, VoidHeartBlocks.VOID_LAMP.defaultBlockState());
        });
    }

    /** Lays the rite afresh, one already going stopped first, so that it has its whole course to run. */
    private static void startRite(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var altar = (VoidAltarTile) minecraft.overworld().getBlockEntity(ALTAR);
            altar.setStack(player(minecraft), ItemStack.EMPTY);
            for (int index = 0; index < PILLARS.size(); index++)
                ((VoidPillarTile) minecraft.overworld().getBlockEntity(ALTAR.offset(PILLARS.get(index)))).setStack(stack(INGREDIENTS.get(index)));
            altar.setStack(player(minecraft), stack("voidheart:void_skeleton_head"));
            expect(altar.isCrafting(), "the experience skull rite did not start");
        });
    }

    private static void picture(ClientGameTestContext context, TestServerContext server, String name)
    {
        aimFrom(context, server, 11.5, FEET + 2, 5.5, 3.5, FEET + 0.5, 0.5, 10);
        waitForRedraw(context);
        context.takeScreenshot(TestScreenshotOptions.of(name).withSize(1280, 720));
    }

    /** Sections are drawn again on threads of their own, in real time rather than the test's. */
    private static void waitForRedraw(ClientGameTestContext context)
    {
        context.waitFor(minecraft -> minecraft.levelRenderer.hasRenderedAllSections(), 400);
    }

    /** Looks down at the middle of a lamp's top and checks the hue it is drawn in. */
    private static void see(ClientGameTestContext context, TestServerContext server, BlockPos lamp, Hue wanted, String when)
    {
        aimFrom(context, server, lamp.getX() + 0.5, FEET + 1.5, lamp.getZ() + 1.8, lamp.getX() + 0.5, FEET + 1, lamp.getZ() + 0.5, 10);
        waitForRedraw(context);
        var path = context.takeScreenshot("void-lamp-" + lamp.getX() + "_" + lamp.getZ() + "-" + wanted.name().toLowerCase(java.util.Locale.ROOT));
        long red = 0, green = 0, blue = 0;
        int count = 0;
        try
        {
            var image = ImageIO.read(path.toFile());
            for (int x = image.getWidth() / 2 - 8; x < image.getWidth() / 2 + 8; x++)
            {
                for (int y = image.getHeight() / 2 - 8; y < image.getHeight() / 2 + 8; y++)
                {
                    int rgb = image.getRGB(x, y);
                    red += rgb >> 16 & 255;
                    green += rgb >> 8 & 255;
                    blue += rgb & 255;
                    count++;
                }
            }
        }
        catch (IOException exception)
        {
            throw new UncheckedIOException(exception);
        }
        red /= count;
        green /= count;
        blue /= count;
        var seen = green > red + 40 ? Hue.TEAL : blue > green + 60 && red > green + 20 ? Hue.VIOLET : Hue.NEITHER;
        expect(seen == wanted, "the lamp at " + lamp.toShortString() + " " + when + " is drawn " + seen + ", not " + wanted + ": " + red + ", " + green + ", " + blue);
    }

    private static BlockState lit(int corruption)
    {
        return VoidHeartBlocks.VOID_LAMP.defaultBlockState().setValue(BlockStateProperties.LIT, true).setValue(VoidLampBlock.CORRUPTION, corruption);
    }

    private static ItemStack stack(String item)
    {
        return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(item)));
    }
}
