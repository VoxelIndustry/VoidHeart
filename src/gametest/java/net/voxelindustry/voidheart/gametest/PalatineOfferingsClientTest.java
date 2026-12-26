package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.palatine.BalanceClient;
import net.voxelindustry.voidheart.client.palatine.SteleReading;
import net.voxelindustry.voidheart.client.render.palatine.BalanceRender;
import net.voxelindustry.voidheart.client.screen.BalanceScreen;
import net.voxelindustry.voidheart.client.screen.LeafScreen;
import net.voxelindustry.voidheart.common.content.palatine.GlyphBlock;
import net.voxelindustry.voidheart.common.content.palatine.PalatineContent;
import net.voxelindustry.voidheart.common.content.palatine.mask.KeeperMask;
import net.voxelindustry.voidheart.common.content.palatine.mask.KeeperMasks;
import net.voxelindustry.voidheart.common.content.palatine.stele.SteleLeaf;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.palatine.Palatine;
import net.voxelindustry.voidheart.common.world.palatine.PalatinePlans;

import java.util.Comparator;
import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;
import static net.voxelindustry.voidheart.gametest.PalatineLootClientTest.aim;
import static net.voxelindustry.voidheart.gametest.PalatineLootClientTest.halls;
import static net.voxelindustry.voidheart.gametest.PalatineLootClientTest.setView;
import static net.voxelindustry.voidheart.gametest.PalatineLootClientTest.waitForLand;

/**
 * What the palatine halls answer to, in a real client. A stele looked at shows its line and the high one of its field that there is more to read; used, that one
 * opens a leaf and gives one rubbing of it. A mask laid in a balance's low pan is answered over the high one with the four others, comes back to an empty hand
 * and is traded for one of them; a shard for a bundle, its offers the same however often it is laid.
 */
public class PalatineOfferingsClientTest implements FabricClientGameTest
{
    private static final int SHOT_WIDTH = 1280, SHOT_HEIGHT = 720;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("difficulty peaceful");
            server.runCommand("gamemode creative @a");
            var saved = saveClient(context);
            int view = context.computeOnClient(minecraft -> minecraft.options.renderDistance().get());
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                setView(context, PalatineLootClientTest.VIEW_CHUNKS);
                hideGui(context, true);
                steles(context, world, server);
                balance(context, world, server);
                server.runCommand("gamemode creative @a");
                server.runCommand("execute as @a run voidheart palatine leave");
                context.waitTicks(20);
            }
            finally
            {
                setView(context, view);
                restoreClient(context, server, saved);
            }
        }
    }

    private static void shoot(ClientGameTestContext context, String name)
    {
        context.takeScreenshot(TestScreenshotOptions.of("palatine-offerings-" + name).withSize(SHOT_WIDTH, SHOT_HEIGHT));
    }

    private static int count(MinecraftServer minecraft, Item item)
    {
        return player(minecraft).getInventory().countItem(item);
    }

    private static void hold(TestServerContext server, ItemStack stack)
    {
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, stack.copy()));
    }

    /** Looks at a block's middle from so far before one of its faces, on the floor there. */
    private static void before(ClientGameTestContext context, TestServerContext server, BlockPos pos, Direction face, double away, int floor)
    {
        var at = Vec3.atCenterOf(pos);
        aim(context, server, new Vec3(at.x + face.getStepX() * away, floor, at.z + face.getStepZ() * away), at);
    }

    private static void steles(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        server.runCommand("execute as @a run voidheart palatine stele");
        waitForLand(context, world, server);
        var stele = server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            return PalatinePlans.around(Palatine.key(halls(minecraft).getSeed()), player.getBlockX(), player.getBlockZ(), 8).stream().flatMap(plan -> plan.steles.stream())
                    .min(Comparator.comparingDouble(high -> player.distanceToSqr(high.x(), high.y0(), high.z()))).orElseThrow(() -> new AssertionError("A high stele should stand here"));
        });
        boolean alongX = stele.x1() - stele.x0() > stele.z1() - stele.z0() || stele.x1() - stele.x0() == 2 && server.computeOnServer(minecraft ->
                halls(minecraft).getBlockState(new BlockPos(stele.x0() + 1, stele.y0() + 1, stele.z0())).is(PalatineContent.GLYPH));
        var script = alongX ? new BlockPos(stele.x0() + 1, stele.y0() + 1, stele.z0()) : new BlockPos(stele.x0(), stele.y0() + 1, stele.z0() + 1);
        var face = alongX ? Direction.NORTH : Direction.WEST;
        before(context, server, script, face, 3, stele.y0());
        context.waitTicks(SteleReading.STARE_TICKS + 5);
        expect(overlay(context).equals(Component.translatable("voidheart.stele.high").getString()), "The high stele should say there is more to read, not: " + overlay(context));
        before(context, server, script.above(3), face, 8, stele.y0());
        shoot(context, "stele-high");

        // A copy the first time, and only then
        server.runCommand("clear @a");
        server.runCommand("gamemode survival @a");
        before(context, server, script, face, 3, stele.y0());
        rightClick(context);
        context.waitFor(minecraft -> minecraft.gui.screen() instanceof LeafScreen, 60);
        context.waitTicks(3);
        context.takeScreenshot("palatine-offerings-stele-leaf");
        String title = context.computeOnClient(minecraft -> minecraft.gui.screen().getTitle().getString());
        expect(title.equals(Component.translatable(SteleLeaf.OFFICES.leaf() + ".title").getString()), "The first leaf should be read first, not " + title);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(5);
        rightClick(context);
        context.waitFor(minecraft -> minecraft.gui.screen() instanceof LeafScreen, 60);
        expect(context.computeOnClient(minecraft -> minecraft.gui.screen().getTitle().getString()).equals(title), "The stele should hold the same leaf still");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            expect(count(minecraft, VoidHeartItems.STELE_RUBBING) == 1, "It should give one rubbing, gave " + count(minecraft, VoidHeartItems.STELE_RUBBING));
            var rubbing = player(minecraft).getInventory().getNonEquipmentItems().stream().filter(stack -> stack.is(VoidHeartItems.STELE_RUBBING)).findFirst().orElseThrow();
            expect(rubbing.get(VoidHeartDataComponents.STELE_LEAF) == SteleLeaf.OFFICES, "The rubbing should be of what was read");
        });
        server.runCommand("gamemode creative @a");

        // Another stele of the field has a line of its own, and nothing to give
        var low = server.computeOnServer(minecraft ->
        {
            var level = halls(minecraft);
            for (var pos : BlockPos.betweenClosed(stele.x() - 40, stele.y0() + 1, stele.z() - 40, stele.x() + 40, stele.y0() + 1, stele.z() + 40))
            {
                var state = level.getBlockState(pos);
                if (!state.is(PalatineContent.GLYPH) || state.getValue(GlyphBlock.SCROLL) == 0 || !level.getBlockState(pos.below()).is(PalatineContent.CARVED_DARK))
                    continue;
                for (var side : Direction.Plane.HORIZONTAL)
                {
                    if (level.getBlockState(pos.relative(side)).isAir() && level.getBlockState(pos.relative(side, 2)).isAir() && level.getBlockState(pos.relative(side, 3)).isAir())
                        return new Object[] { pos.immutable(), side };
                }
            }
            throw new AssertionError("Another stele should stand near");
        });
        before(context, server, (BlockPos) low[0], (Direction) low[1], 3, stele.y0());
        context.waitTicks(SteleReading.STARE_TICKS + 5);
        String line = Component.translatable(SteleLeaf.line(((BlockPos) low[0]).getX(), ((BlockPos) low[0]).getZ())).getString();
        expect(overlay(context).equals(line), "A stele should show its line, " + line + ", not: " + overlay(context));
        hideGui(context, false);
        shoot(context, "stele-line");
        hideGui(context, true);
        // The rubbing in hand reads as the high stele did
        rightClick(context);
        context.waitFor(minecraft -> minecraft.gui.screen() instanceof LeafScreen, 60);
        expect(context.computeOnClient(minecraft -> minecraft.gui.screen().getTitle().getString()).equals(title), "The rubbing should read as what it was taken from");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        server.runCommand("clear @a");
        context.waitTicks(5);
        rightClick(context);
        expectClient(context, "It should open nothing", minecraft -> minecraft.gui.screen() == null);
    }

    private static void balance(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        server.runCommand("execute as @a run voidheart palatine balance");
        waitForLand(context, world, server);
        var balance = server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            return PalatinePlans.around(Palatine.key(halls(minecraft).getSeed()), player.getBlockX(), player.getBlockZ(), 20).stream().flatMap(plan -> plan.balances.stream())
                    .min(Comparator.comparingDouble(found -> player.distanceToSqr(found.x(), found.y(), found.z()))).orElseThrow(() -> new AssertionError("A balance should hang here"));
        });
        var socket = new Vec3(balance.x() + 0.5, balance.y() + 0.9, balance.z() + 0.5);
        var pan = new Vec3(balance.panX() + 0.5, balance.panY(), balance.panZ() + 0.5);
        var toPan = pan.subtract(socket).multiply(1, 0, 1).normalize();
        // On the dais, the other pan beyond it
        var stand = new Vec3(socket.x, balance.y() + 1, socket.z).subtract(toPan.scale(1.8));
        server.runCommand("clear @a");
        server.runOnServer(minecraft -> player(minecraft).setGameMode(GameType.SURVIVAL));
        aim(context, server, stand, socket);
        rightClick(context);
        expect(overlay(context).equals(Component.translatable("voidheart.balance.empty").getString()), "The empty pan should say so, not: " + overlay(context));

        var verger = KeeperMasks.item(KeeperMask.VERGER);
        hold(server, new ItemStack(verger));
        context.waitTicks(5);
        rightClick(context);
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            expect(count(minecraft, verger) == 0, "The mask should be laid down");
            expect(!KeeperMasks.wears(player(minecraft), KeeperMask.VERGER), "Nor should it be put on");
        });
        expectClient(context, "It should be answered with the four others", minecraft -> BalanceClient.laid().size() == 1 && BalanceClient.laid().getFirst().offers().size() == 4);
        expect(context.computeOnClient(minecraft -> BalanceRender.drawn()) == 5, "The mask and its answers should be drawn, drew " + context.computeOnClient(minecraft -> BalanceRender.drawn()));
        aim(context, server, stand, new Vec3(socket.x, socket.y + 0.4, socket.z));
        shoot(context, "balance-low");
        aim(context, server, stand.subtract(toPan.scale(2)), pan.add(0, 3, 0));
        shoot(context, "balance-far-pan");

        // Taken up again
        aim(context, server, stand, socket);
        rightClick(context);
        context.waitTicks(5);
        expect(server.computeOnServer(minecraft -> player(minecraft).getMainHandItem().is(verger)), "An empty hand should take the mask back");
        expectClient(context, "And nothing answer any more", minecraft -> BalanceClient.laid().isEmpty());
        rightClick(context);
        context.waitTicks(5);

        var before = pan.subtract(toPan.scale(5));
        aim(context, server, before, pan.add(0, 2, 0));
        waitForLand(context, world, server);
        shoot(context, "balance-high");
        aim(context, server, before, before.add(toPan.scale(2)));
        rightClick(context);
        context.waitFor(minecraft -> minecraft.gui.screen() instanceof BalanceScreen, 60);
        context.waitTicks(10);
        context.takeScreenshot("palatine-offerings-balance-masks");
        context.getInput().pressKey(InputConstants.KEY_1);
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            expect(count(minecraft, KeeperMasks.item(KeeperMask.PALLBEARER)) == 1, "The first mask offered should be given");
            expect(count(minecraft, verger) == 0, "And the one laid down kept");
        });
        expectClient(context, "The pans should be empty again", minecraft -> BalanceClient.laid().isEmpty());
        rightClick(context);
        expectClient(context, "And offer nothing", minecraft -> minecraft.gui.screen() == null);

        // A shard, whose answers don't change by taking it up
        server.runCommand("clear @a");
        hold(server, new ItemStack(VoidHeartItems.WARP_SHARD));
        aim(context, server, stand, socket);
        waitForLand(context, world, server);
        rightClick(context);
        context.waitTicks(5);
        var first = names(context);
        expect(first.size() == 3, "A shard should be answered with three bundles, not " + first);
        rightClick(context);
        context.waitTicks(5);
        expect(server.computeOnServer(minecraft -> player(minecraft).getMainHandItem().is(VoidHeartItems.WARP_SHARD)), "The shard should come back too");
        rightClick(context);
        context.waitTicks(5);
        expect(names(context).equals(first), "Laid down again it should be answered the same, " + first + ", not " + names(context));
        aim(context, server, before, before.add(toPan.scale(2)));
        waitForLand(context, world, server);
        rightClick(context);
        context.waitFor(minecraft -> minecraft.gui.screen() instanceof BalanceScreen, 60);
        context.waitTicks(10);
        context.takeScreenshot("palatine-offerings-balance-bundles");
        var bundle = context.computeOnClient(minecraft -> ((BalanceScreen) minecraft.gui.screen()).offers().get(1).items().stream().map(ItemStack::copy).toList());
        context.getInput().pressKey(InputConstants.KEY_2);
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            for (var stack : bundle)
                expect(count(minecraft, stack.getItem()) >= stack.getCount(), "The bundle shown should be given, " + stack);
            expect(count(minecraft, VoidHeartItems.WARP_SHARD) == 0, "And the shard kept");
        });
    }

    private static List<String> names(ClientGameTestContext context)
    {
        return context.computeOnClient(minecraft -> BalanceClient.laid().stream().flatMap(laid -> laid.offers().stream()).map(stack -> stack.getItem().getDescriptionId()).toList());
    }
}
