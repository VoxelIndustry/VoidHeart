package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.screen.LineMapScreen;
import net.voxelindustry.voidheart.client.underway.CoreTugClient;
import net.voxelindustry.voidheart.common.content.atelier.CoreTug;
import net.voxelindustry.voidheart.common.content.underway.UnderwayArrowSignBlock;
import net.voxelindustry.voidheart.common.content.underway.UnderwayPropBlock;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.atelier.AtelierSite;
import net.voxelindustry.voidheart.common.world.daedalus.Compass;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.underway.AtelierGallery;
import net.voxelindustry.voidheart.common.world.underway.UnderwayLevels;
import net.voxelindustry.voidheart.common.world.underway.UnderwayPlans;
import net.voxelindustry.voidheart.common.world.underway.UnderwayProp;
import net.voxelindustry.voidheart.common.world.underway.UnderwaySignGuide;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The hints that lead to an atelier: the astrolabe signs at its gallery's mouth and the arrow signs of its hub, each read by looking at it, a line map
 * charting the hub's sector, and a held Kernacian Core pulling toward the atelier's lock below and its hub's hatch above.
 */
public class UnderwayHintsClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SEARCH = 40;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode creative @a");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            server.runCommand("execute as @a run voidheart atelier gallery");
            context.waitTicks(20);
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
            var site = server.computeOnServer(minecraft ->
            {
                var player = player(minecraft);
                expect(player.level().dimension() == VoidDaedalus.WORLD_KEY, "The command did not lead into the Daedalus");
                return CoreTug.nearest(player.level().getSeed(), player.getBlockX(), player.getBlockZ());
            });

            readAtelierSigns(context, world, site);
            readArrowSign(context, world);
            readLineMap(context, world);
            feelTheCore(context, world, site);
        } finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
        }
    }

    private static void readAtelierSigns(ClientGameTestContext context, TestSingleplayerContext world, AtelierSite site)
    {
        var server = world.getServer();
        var mouth = AtelierGallery.legs(site).getFirst();
        int inward = site.district().z() > site.hub().z() ? -1 : 1;
        int y = UnderwayLevels.PLATFORM_FLOOR + 3;
        var sign = new BlockPos(mouth.x0() + AtelierGallery.WIDTH / 2 + 2, y, mouth.z0() + inward);
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var other = new BlockPos(mouth.x0() - AtelierGallery.WIDTH / 2 - 2, y, mouth.z0() + inward);
            for (var at : new BlockPos[] { sign, other })
                expect(level.getBlockState(at).is(VoidHeartBlocks.underwayProp(UnderwayProp.ATELIER_SIGN)), "No astrolabe sign hangs at " + at + " by the gallery's mouth, but "
                        + level.getBlockState(at));
        });
        aim(context, server, sign.getX() - 1.5, UnderwayLevels.PLATFORM_FLOOR + 1, sign.getZ() + inward * 3 + 0.5, sign.getX() + 0.5, y + 0.5, sign.getZ() + 0.5, 10);
        expectLine(context, "voidheart.underway.sign.atelier_gallery");
        context.takeScreenshot(TestScreenshotOptions.of("hints-atelier-sign").withSize(1280, 720));
    }

    private static void readArrowSign(ClientGameTestContext context, TestSingleplayerContext world)
    {
        var server = world.getServer();
        // An arrow sign of the hub pointing down its gallery, as the guide planned it
        var found = server.computeOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var player = player(minecraft);
            var origin = player.blockPosition();
            BlockPos best = null;
            int pointed = 0, total = 0;
            for (var at : BlockPos.betweenClosed(origin.offset(-SEARCH, -12, -SEARCH), origin.offset(SEARCH, 12, SEARCH)))
            {
                var state = level.getBlockState(at);
                if (!state.is(VoidHeartBlocks.underwayProp(UnderwayProp.ARROW_SIGN)))
                    continue;
                total++;
                var planned = UnderwaySignGuide.at(level.getSeed(), at.getX(), at.getY(), at.getZ());
                expect(UnderwayArrowSignBlock.written(VoidHeartBlocks.underwayProp(UnderwayProp.ARROW_SIGN).defaultBlockState().setValue(UnderwayPropBlock.FACING,
                        state.getValue(UnderwayPropBlock.FACING)), planned).equals(state), "The sign at " + at + " shows " + state + ", not as planned: " + planned);
                if (state.getValue(UnderwayArrowSignBlock.LEADS) == UnderwayArrowSignBlock.Leads.ATELIER)
                {
                    pointed++;
                    if (best == null || at.distSqr(origin) < best.distSqr(origin))
                        best = at.immutable();
                }
            }
            expect(best != null, "None of the " + total + " arrow signs round the hub's platform points to the atelier");
            return new int[] { best.getX(), best.getY(), best.getZ(), level.getBlockState(best).getValue(UnderwayPropBlock.FACING).get2DDataValue(), pointed, total };
        });
        var sign = new BlockPos(found[0], found[1], found[2]);
        var facing = net.minecraft.core.Direction.from2DDataValue(found[3]);
        aim(context, server, sign.getX() + 0.5 + facing.getStepX() * 3, sign.getY() - 1, sign.getZ() + 0.5 + facing.getStepZ() * 3, sign.getX() + 0.5, sign.getY() + 0.5,
                sign.getZ() + 0.5, 10);
        expectLine(context, "voidheart.underway.sign.atelier");
        context.takeScreenshot(TestScreenshotOptions.of("hints-arrow-sign").withSize(1280, 720));
        System.out.println("[UnderwayHints] " + found[4] + " of " + found[5] + " arrow signs near the platform point to the atelier");
    }

    private static void readLineMap(ClientGameTestContext context, TestSingleplayerContext world)
    {
        var server = world.getServer();
        // The hub's control room hangs a line map; failing that, one is set on a wall to read
        var map = server.computeOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var player = player(minecraft);
            var origin = player.blockPosition();
            for (var at : BlockPos.betweenClosed(origin.offset(-SEARCH, -12, -SEARCH), origin.offset(SEARCH, 12, SEARCH)))
            {
                if (level.getBlockState(at).is(VoidHeartBlocks.underwayProp(UnderwayProp.LINE_MAP)))
                    return at.immutable();
            }
            var at = origin.above();
            level.setBlockAndUpdate(at, VoidHeartBlocks.underwayProp(UnderwayProp.LINE_MAP).defaultBlockState());
            return at;
        });
        server.runOnServer(minecraft -> useOn(player(minecraft), map));
        waitForClient(context, 40, "Using the line map did not open its screen", minecraft -> minecraft.gui.screen() instanceof LineMapScreen);
        expectClient(context, "The line map charts no hub and atelier", minecraft ->
        {
            var chart = ((LineMapScreen) minecraft.gui.screen()).chart();
            boolean hub = false;
            for (byte cell : chart.cells())
                hub |= cell == net.voxelindustry.voidheart.common.world.underway.UnderwayLineChart.KIND_HUB;
            return hub && chart.atelier() >= 0;
        });
        context.waitTicks(5);
        context.takeScreenshot(TestScreenshotOptions.of("hints-line-map").withSize(1280, 720));
        context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
    }

    private static void feelTheCore(ClientGameTestContext context, TestSingleplayerContext world, AtelierSite site)
    {
        var server = world.getServer();
        // Back out on the platform, clear of the line map's wall
        server.runCommand("execute as @a run voidheart atelier gallery");
        context.waitTicks(20);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.KERNACIAN_CORE)));
        var lock = server.computeOnServer(minecraft -> CoreTug.toward(VoidDaedalus.level(minecraft).getSeed(), player(minecraft).getBlockX(), player(minecraft).getBlockY(),
                player(minecraft).getBlockZ()));
        waitForClient(context, 40, "A held core never pulled toward the atelier's lock", minecraft -> lock.equals(CoreTugClient.toward()));
        // Looking a little aside of the pull, so the thread runs across the view
        server.runCommand("execute as @a at @s run tp @s ~ ~ ~ " + aside(server, lock) + " 10");
        context.waitTicks(10);
        context.takeScreenshot(TestScreenshotOptions.of("hints-core-underway").withSize(1280, 720));

        var hatch = server.computeOnServer(minecraft ->
        {
            var fort = UnderwayPlans.fort(VoidDaedalus.level(minecraft).getSeed(), site.hub());
            return new BlockPos(fort.hatchX() + 4, 1, fort.hatchZ() + 4);
        });
        // In the hatch room a little way off the hatch, over its floor
        aim(context, server, hatch.getX() + 7.5, 3, hatch.getZ() + 0.5, hatch.getX() + 0.5, 1, hatch.getZ() + 0.5, 3);
        context.waitTicks(20);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        waitForClient(context, 40, "Over the Underway a held core never pulled toward the hub's hatch", minecraft -> hatch.equals(CoreTugClient.toward()));
        server.runCommand("execute as @a at @s run tp @s ~ ~ ~ " + aside(server, hatch) + " 30");
        context.waitTicks(10);
        context.takeScreenshot(TestScreenshotOptions.of("hints-core-district").withSize(1280, 720));
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        context.waitTicks(5);
        context.takeScreenshot(TestScreenshotOptions.of("hints-core-district-third").withSize(1280, 720));
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY));
        waitForClient(context, 40, "The pull lingered once the core was put away", minecraft -> CoreTugClient.toward() == null);
    }

    /** @return a yaw turned a little right of the way from the player to a place, so what reaches toward it crosses the view from the left */
    private static float aside(net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server, BlockPos to)
    {
        return server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            double dx = to.getX() + 0.5 - player.getX(), dz = to.getZ() + 0.5 - player.getZ();
            return (float) Math.toDegrees(Math.atan2(-dx, dz)) + 35;
        });
    }

    /** Aims the player in the Daedalus and keeps them flying there. */
    private static void aim(ClientGameTestContext context, net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server, double feetX, double feetY, double feetZ,
            double x, double y, double z, int settleTicks)
    {
        server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(feetX, feetY, feetZ, x, y, z));
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        });
        context.waitTicks(settleTicks);
        // The chat and toasts of arriving would hide what is being read
        context.runOnClient(minecraft ->
        {
            minecraft.gui.hud.getChat().clearMessages(false);
            minecraft.gui.toastManager().clear();
        });
    }

    private static void expectLine(ClientGameTestContext context, String key)
    {
        var line = Component.translatable(key).getString();
        waitForClient(context, 60, "Looking at the sign never showed \"" + line + "\", the overlay reads \"" + context.computeOnClient(GameTestKit::overlay) + "\"",
                minecraft -> line.equals(overlay(minecraft)));
    }
}
