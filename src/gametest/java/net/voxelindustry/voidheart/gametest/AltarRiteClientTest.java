package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.altar.AltarIngredients;
import net.voxelindustry.voidheart.common.content.altar.AltarStreams;
import net.voxelindustry.voidheart.common.content.altar.VoidAltarTile;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.content.pillar.VoidPillarTile;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

import java.util.List;
import java.util.function.Predicate;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A rite at the void altar, start to end: the rift opens as a seam over the altar and parts on the void, the offerings stream up into it from the
 * pillars, it pours into the catalyst and flares as it swallows each one, then closes in a flash and a ring across the floor. The result floats over
 * the altar meanwhile, facing whoever looks at it, its front toward them as in the inventory, from every side. Each moment of the rite is heard,
 * and a rite whose catalyst is taken off gutters out.
 */
public class AltarRiteClientTest implements FabricClientGameTest
{
    private static final int      FEET  = -60;
    private static final BlockPos ALTAR = new BlockPos(0, FEET, 120);
    private static final List<BlockPos> PILLARS = List.of(
            new BlockPos(-1, 0, 3), new BlockPos(1, 0, 3), new BlockPos(1, 0, -3), new BlockPos(-1, 0, -3),
            new BlockPos(3, 0, -1), new BlockPos(3, 0, 1), new BlockPos(-3, 0, -1), new BlockPos(-3, 0, 1));
    private static final List<String> INGREDIENTS = List.of("minecraft:rotten_flesh", "minecraft:rotten_flesh", "minecraft:rotten_flesh",
            "minecraft:diamond", "minecraft:diamond", "voidheart:obsidian_shard", "voidheart:obsidian_shard", "voidheart:obsidian_shard");
    private static final double HOLOGRAM_Y = FEET + 2;
    private static final double RIFT_Y     = FEET + AltarStreams.RIFT_HEIGHT;
    // What this rite is heard doing; it drinks no essence and drains no skull, so those are only checked to resolve
    private static final List<net.minecraft.sounds.SoundEvent> RITE_SOUNDS = List.of(VoidHeartSounds.ALTAR_IGNITE, VoidHeartSounds.ALTAR_HUM,
            VoidHeartSounds.ALTAR_DRAW, VoidHeartSounds.ALTAR_SWALLOW, VoidHeartSounds.ALTAR_SWALLOW_GLINT, VoidHeartSounds.ALTAR_COMPLETE,
            VoidHeartSounds.ALTAR_COMPLETE_RING, VoidHeartSounds.ALTAR_CLOSE);
    private static final List<net.minecraft.sounds.SoundEvent> ALL_SOUNDS = List.of(VoidHeartSounds.ALTAR_IGNITE, VoidHeartSounds.ALTAR_HUM,
            VoidHeartSounds.ALTAR_DRAW, VoidHeartSounds.ALTAR_SWALLOW, VoidHeartSounds.ALTAR_SWALLOW_GLINT, VoidHeartSounds.ALTAR_DRINK,
            VoidHeartSounds.ALTAR_DRAIN, VoidHeartSounds.ALTAR_DRAIN_SOUL, VoidHeartSounds.ALTAR_COMPLETE, VoidHeartSounds.ALTAR_COMPLETE_RING,
            VoidHeartSounds.ALTAR_INFUSE, VoidHeartSounds.ALTAR_CLOSE, VoidHeartSounds.ALTAR_FAIL);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");
            context.waitTicks(20);
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try (var sounds = HeardSounds.listen(context, ALL_SOUNDS))
            {
                captureRite(context, server, sounds);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void captureRite(ClientGameTestContext context, TestServerContext server, HeardSounds sounds)
    {
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        hideGui(context, true);
        side(context, server, 40);

        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(ALTAR, VoidHeartBlocks.VOID_ALTAR.defaultBlockState());
            for (var offset : PILLARS)
                level.setBlockAndUpdate(ALTAR.offset(offset), VoidHeartBlocks.VOID_PILLAR.defaultBlockState());
            Knowledge.lockOf(minecraft.registryAccess(), id("altar/experience_skull")).ifPresent(knowledge(minecraft)::grant);
        });
        context.waitTicks(20);
        server.runOnServer(minecraft ->
        {
            for (int index = 0; index < PILLARS.size(); index++)
                pillar(minecraft, PILLARS.get(index)).setStack(stack(INGREDIENTS.get(index)));
            altar(minecraft).setStack(player(minecraft), stack("voidheart:void_skeleton_head"));
            expect(altar(minecraft).isCrafting(), "the experience skull rite did not start");
        });

        waitForAltar(context, 100, "the rift never began its seam", altar -> altar.getWarmProgress() >= 14);
        context.takeScreenshot(TestScreenshotOptions.of("altar-rift-seam").withSize(1280, 720));
        waitForAltar(context, 100, "the rift never parted", altar -> altar.getWarmProgress() >= 46);
        context.takeScreenshot(TestScreenshotOptions.of("altar-rift-parting").withSize(1280, 720));

        waitForAltar(context, 200, "no offering streamed up into the rift",
                altar -> altar.getWarmProgress() >= VoidAltarTile.WARMING_TIME && altar.getRibbons().stream().anyMatch(ribbon -> ribbon.endedAt() < 0)
                         && altar.getLevel().getGameTime() - altar.getRibbons().getLast().startedAt() >= 20);
        context.takeScreenshot(TestScreenshotOptions.of("altar-rift-stream").withSize(1280, 720));
        checkHologram(context, server);

        // Frozen, the tear holds still while the camera steps, so anything popping between frames flickers
        server.runCommand("tick freeze");
        for (int step = 0; step < 6; step++)
        {
            aimFrom(context, server, ALTAR.getX() + 3.5 + step * 0.05, FEET + 1.4, ALTAR.getZ() + 0.6 + step * 0.08,
                    ALTAR.getX() + 0.5, RIFT_Y, ALTAR.getZ() + 0.5, 2);
            context.takeScreenshot(TestScreenshotOptions.of("altar-rift-sweep-" + step).withSize(1280, 720));
        }
        server.runCommand("time set midnight");
        context.waitTicks(3);
        side(context, server, 3);
        context.takeScreenshot(TestScreenshotOptions.of("altar-rift-night").withSize(1280, 720));
        server.runCommand("time set noon");
        server.runCommand("tick unfreeze");
        side(context, server, 3);

        var swallowed = context.computeOnClient(minecraft -> clientAltar(minecraft).getSwallowedAt());
        waitForAltar(context, 200, "the rift never swallowed an offering", altar -> altar.getSwallowedAt() > swallowed);
        context.takeScreenshot(TestScreenshotOptions.of("altar-rift-flare").withSize(1280, 720));

        waitForAltar(context, 1200, "the rift never began closing", altar -> altar.getCoolProgress() > 0 && altar.getCoolProgress() <= 30);
        context.takeScreenshot(TestScreenshotOptions.of("altar-rift-closing").withSize(1280, 720));
        waitForAltar(context, 100, "the rift never closed", altar -> altar.getClosedAt() >= 0 && altar.getLevel().getGameTime() - altar.getClosedAt() >= 1);
        context.takeScreenshot(TestScreenshotOptions.of("altar-rift-flash").withSize(1280, 720));
        aimFrom(context, server, ALTAR.getX() + 5.5, FEET + 3.5, ALTAR.getZ() + 0.5, ALTAR.getX() + 0.5, FEET, ALTAR.getZ() + 0.5, 1);
        waitForAltar(context, 40, "the ring never spread", altar -> altar.getLevel().getGameTime() - altar.getClosedAt() >= 7);
        context.takeScreenshot(TestScreenshotOptions.of("altar-rift-ring").withSize(1280, 720));

        server.runOnServer(minecraft ->
                expect(altar(minecraft).getStack().is(BuiltInRegistries.ITEM.getValue(id("experience_skull"))), "the rite made " + altar(minecraft).getStack()));
        sounds.expect(RITE_SOUNDS, "an altar rite");

        // A rite whose catalyst is taken off before it ends gutters out
        server.runOnServer(minecraft ->
        {
            for (int index = 0; index < PILLARS.size(); index++)
                pillar(minecraft, PILLARS.get(index)).setStack(stack(INGREDIENTS.get(index)));
            altar(minecraft).setStack(player(minecraft), stack("voidheart:void_skeleton_head"));
            expect(altar(minecraft).isCrafting(), "the second rite did not start");
            altar(minecraft).setStack(player(minecraft), ItemStack.EMPTY);
        });
        sounds.waitFor(VoidHeartSounds.ALTAR_FAIL, 40, "a rite stopped by taking its catalyst was never heard failing");
        catalystAlsoOnAPillar(context, server);
        bundleGrownInACradle(server);
        server.runOnServer(minecraft -> minecraft.overworld().removeBlock(ALTAR, false));
        server.runCommand("kill @e[type=item]");
    }

    /**
     * A bundle grown in a cradle carries its plain habit and what it soaked, and still is the bundle a rite names, while a rite that names a habit takes
     * only that one.
     */
    private static void bundleGrownInACradle(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var wanted = stack("voidheart:small_memoriam_bundle");
            var grown = CrystalBundles.withSoak(CrystalBundles.withHabit(stack("voidheart:small_memoriam_bundle"), CrystalHabit.PLAIN), 3);
            expect(AltarIngredients.accepts(grown, wanted), "a rite waiting on a small memoriam bundle refused one grown in a cradle");
            var fouled = CrystalBundles.withHabit(stack("voidheart:small_memoriam_bundle"), CrystalHabit.FOULED);
            expect(!AltarIngredients.accepts(fouled, wanted), "a rite waiting on a plain bundle took a Fouled one");
            expect(AltarIngredients.accepts(fouled, fouled.copy()), "a rite waiting on a Fouled bundle refused one");
            expect(!AltarIngredients.accepts(wanted, grown), "a rite waiting on a grown bundle took a bare one");
        });
    }

    /**
     * A rite whose catalyst is also laid on a pillar, as the first Avenging Reach's bone is, eats just the one on the pillar and finishes, rather than
     * counting it toward the catalyst and waiting on another.
     */
    private static void catalystAlsoOnAPillar(ClientGameTestContext context, TestServerContext server)
    {
        var laid = List.of("voidheart:obsidian_shard", "voidheart:obsidian_shard", "voidheart:ender_shard", "voidheart:ender_shard", "minecraft:bone",
                "minecraft:rotten_flesh", "minecraft:rotten_flesh");
        server.runCommand("kill @e[type=item]");
        server.runOnServer(minecraft ->
        {
            Knowledge.lockOf(minecraft.registryAccess(), id("altar/avenging_reach_1")).ifPresent(knowledge(minecraft)::grant);
            for (int index = 0; index < PILLARS.size(); index++)
                pillar(minecraft, PILLARS.get(index)).setStack(index < laid.size() ? stack(laid.get(index)) : ItemStack.EMPTY);
            altar(minecraft).setStack(player(minecraft), stack("minecraft:bone"));
            expect(altar(minecraft).isCrafting(), "the first Avenging Reach rite did not start");
        });
        waitForClient(context, 1200, "the first Avenging Reach rite never finished on one bone laid on a pillar",
                minecraft -> minecraft.level.getBlockEntity(ALTAR) instanceof VoidAltarTile altar
                             && altar.getStack().is(BuiltInRegistries.ITEM.getValue(id("avenging_reach_1"))));
        server.runOnServer(minecraft ->
        {
            for (var offset : PILLARS)
                expect(pillar(minecraft, offset).getStack().isEmpty(), "a pillar kept " + pillar(minecraft, offset).getStack() + " after the rite");
            altar(minecraft).setStack(player(minecraft), ItemStack.EMPTY);
        });
    }

    /**
     * The result floats over the altar facing the camera from all four sides, held still so each shot shows the same moment.
     */
    private static void checkHologram(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("tick freeze");
        hologram(context, server, "altar-hologram-south", ALTAR.getX() + 0.5, ALTAR.getZ() + 2.5);
        hologram(context, server, "altar-hologram-north", ALTAR.getX() + 0.5, ALTAR.getZ() - 1.5);
        hologram(context, server, "altar-hologram-east", ALTAR.getX() + 2.5, ALTAR.getZ() + 0.5);
        hologram(context, server, "altar-hologram-west", ALTAR.getX() - 1.5, ALTAR.getZ() + 0.5);
        server.runCommand("tick unfreeze");
        side(context, server, 3);
    }

    private static void hologram(ClientGameTestContext context, TestServerContext server, String name, double x, double z)
    {
        aimFrom(context, server, x, HOLOGRAM_Y - 1.5, z, ALTAR.getX() + 0.5, HOLOGRAM_Y, ALTAR.getZ() + 0.5, 3);
        context.takeScreenshot(TestScreenshotOptions.of(name).withSize(1280, 720));
    }

    /**
     * From the side, outside the ring of pillars, with the rift, the pillars and the altar in frame.
     */
    private static void side(ClientGameTestContext context, TestServerContext server, int settle)
    {
        aimFrom(context, server, ALTAR.getX() + 6.5, FEET, ALTAR.getZ() + 2.5, ALTAR.getX() + 0.5, FEET + 1.8, ALTAR.getZ() + 0.5, settle);
    }

    private static void waitForAltar(ClientGameTestContext context, int ticks, String message, Predicate<VoidAltarTile> condition)
    {
        waitForClient(context, ticks, message, minecraft -> minecraft.level.getBlockEntity(ALTAR) instanceof VoidAltarTile altar && condition.test(altar));
    }

    private static ItemStack stack(String item)
    {
        return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(item)));
    }

    private static VoidAltarTile altar(MinecraftServer minecraft)
    {
        return (VoidAltarTile) minecraft.overworld().getBlockEntity(ALTAR);
    }

    private static VoidAltarTile clientAltar(Minecraft minecraft)
    {
        return (VoidAltarTile) minecraft.level.getBlockEntity(ALTAR);
    }

    private static VoidPillarTile pillar(MinecraftServer minecraft, BlockPos offset)
    {
        return (VoidPillarTile) minecraft.overworld().getBlockEntity(ALTAR.offset(offset));
    }
}
