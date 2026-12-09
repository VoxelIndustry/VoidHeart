package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.phys.BlockHitResult;
import net.voxelindustry.voidheart.client.render.carving.CarvingRender;
import net.voxelindustry.voidheart.common.content.carving.Carving;
import net.voxelindustry.voidheart.common.content.carving.CarvingKind;
import net.voxelindustry.voidheart.common.content.carving.CarvingReading;
import net.voxelindustry.voidheart.common.content.carving.Carvings;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import java.util.ArrayList;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Shores' mosaic: its fragments laid on a wall like the Daedalus carving's and refused on another mural, its thrones' eyes alight once whole, read by looking
 * at it once the Shores are studied, and the Portolan telling it has found the way.
 */
public class ShoresMosaicClientTest implements FabricClientGameTest
{
    /** The wall faces north, the mosaic rising from this block. */
    private static final BlockPos ANCHOR = new BlockPos(0, -60, 10);
    private static final double FACE_Z = ANCHOR.getZ();
    private static final double FEET_X = 0.5;
    private static final double FEET_Y = -60;
    private static final double FEET_Z = 7.5;
    private static final int GLOW_SETTLE_TICKS = 80;
    private static final int READ_TIMEOUT_TICKS = CarvingReading.READ_TICKS + 60;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var cameraBefore = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        boolean hudWasHidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            try
            {
                server.runCommand("difficulty peaceful");
                freezeTime(server, "noon");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

                checkItem(context, server);
                hideGui(context, true);
                server.runCommand("fill -4 -60 10 4 -54 11 minecraft:polished_deepslate");
                server.runCommand("gamemode survival @a");

                layFirst(context, server);
                refuseOtherMural(context, server);
                finish(context, server);
                read(context, server);
                portolan(context, server);
            } finally
            {
                server.runCommand("tick unfreeze");
                server.runCommand("gamemode creative @a");
            }
        } finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(cameraBefore));
            hideGui(context, hudWasHidden);
        }
    }

    private static void checkItem(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("gamemode creative @a");
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.SHORES_MOSAIC_FRAGMENT)));
        aimFrom(context, server, FEET_X, FEET_Y, FEET_Z, FEET_X, FEET_Y + 1.6, FEET_Z + 4, 10);
        context.takeScreenshot("shores-fragment-in-hand");
    }

    /** The first fragment laid by a real click begins a mosaic of the Shores' kind. */
    private static void layFirst(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.SHORES_MOSAIC_FRAGMENT, 2)));
        aimAt(context, server, ANCHOR.getX() + 0.5, ANCHOR.getY() + 0.5);
        rightClick(context);
        var carving = onlyCarving(server);
        expect(carving.kind() == CarvingKind.SHORES, "A Shores fragment should begin the Shores' mosaic, not " + carving.kind());
        expect(carving.count() == 1, "One fragment should be laid, " + carving.count() + " are");
        waitForClient(context, 20, "The client should hear of the mosaic", minecraft -> !CarvingRender.carvings().isEmpty());
        context.takeScreenshot("shores-mosaic-first-laid");
    }

    /** A fragment of the Daedalus carving held on it is refused and told why. */
    private static void refuseOtherMural(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.DAEDALUS_CARVING_FRAGMENT)));
        aimAt(context, server, ANCHOR.getX() + 1.5, ANCHOR.getY() + 3.5);
        rightClick(context);
        expect(onlyCarving(server).count() == 1, "Another mural's fragment should not be laid on it");
        expect(overlay(context).contains("another mural"), "The refusal should be told, the action bar says " + overlay(context));
        expect(server.computeOnServer(minecraft -> player(minecraft).getMainHandItem().getCount()) == 1, "A refused fragment should stay in hand");
    }

    /** Whole, the thrones' eyes light up, and show in the dark. */
    private static void finish(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("execute as @a at @a run voidheart daedalus carving almost");
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
        context.waitTicks(5);
        aimFrom(context, server, FEET_X, FEET_Y, FEET_Z - 1, ANCHOR.getX() + 0.5, ANCHOR.getY() + 2, FACE_Z);
        context.takeScreenshot("shores-mosaic-almost");

        server.runCommand("execute as @a at @a run voidheart daedalus carving complete");
        expect(onlyCarving(server).isComplete(), "The mosaic should be whole");
        aimFrom(context, server, FEET_X, FEET_Y, FEET_Z - 1, ANCHOR.getX() + 0.5, ANCHOR.getY() + 2, FACE_Z);
        context.waitTicks(10);
        context.takeScreenshot("shores-mosaic-whole-rising");
        context.waitTicks(GLOW_SETTLE_TICKS);
        context.takeScreenshot("shores-mosaic-whole");
        aimFrom(context, server, ANCHOR.getX() + 1.6, FEET_Y + 0.5, FACE_Z - 1.6, ANCHOR.getX() + 1.6, ANCHOR.getY() + 2.4, FACE_Z, 10);
        context.takeScreenshot("shores-mosaic-thrones-near");
        server.runCommand("time set midnight");
        aimFrom(context, server, FEET_X, FEET_Y, FEET_Z - 1, ANCHOR.getX() + 0.5, ANCHOR.getY() + 2, FACE_Z);
        context.waitTicks(10);
        context.takeScreenshot("shores-mosaic-whole-night");
        server.runCommand("time set noon");
    }

    /** Looked at before the Shores are studied it only says so; studied, looking at it reads it. */
    private static void read(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("execute as @a at @a run voidheart shores mosaic forget");
        aimAt(context, server, ANCHOR.getX() + 0.5, ANCHOR.getY() + 2);
        context.waitTicks(READ_TIMEOUT_TICKS);
        expect(!server.computeOnServer(ShoresMosaicClientTest::hasRead), "An unstudied player should not read the mosaic");
        expect(overlay(context).contains("mean nothing"), "An unstudied player should be told they cannot read it, the action bar says " + overlay(context));

        server.runCommand("execute as @a at @a run voidheart research grant voidheart:the_shores");
        waitFor(context, server, READ_TIMEOUT_TICKS, "A player who studied the Shores, looking at the whole mosaic, should read it", ShoresMosaicClientTest::hasRead);
        expect(!server.computeOnServer(minecraft -> Knowledge.of(minecraft, player(minecraft).getUUID()).hasRead(CarvingKind.DAEDALUS.getSerializedName())),
                "Reading the Shores' mosaic should not read the Daedalus carving");
    }

    /** A Portolan carried by whoever has read the mosaic tells it has found the way, and forgets it with the mosaic. */
    private static void portolan(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.PORTOLAN)));
        waitFor(context, server, 20, "A carried Portolan should learn the way once the mosaic is read",
                minecraft -> player(minecraft).getMainHandItem().has(VoidHeartDataComponents.PORTOLAN_WAY));
        waitForClient(context, 20, "The client's Portolan should hear it found the way", minecraft -> minecraft.player.getMainHandItem().has(VoidHeartDataComponents.PORTOLAN_WAY));
        var lines = tooltip(context);
        expect(lines.contains("Its rings have found the way"), "The Portolan's tooltip should say it found the way, it says " + lines);

        server.runCommand("execute as @a at @a run voidheart shores mosaic forget");
        waitFor(context, server, 20, "A Portolan should lose the way once its carrier forgets the mosaic",
                minecraft -> !player(minecraft).getMainHandItem().has(VoidHeartDataComponents.PORTOLAN_WAY));
    }

    private static String tooltip(ClientGameTestContext context)
    {
        return context.computeOnClient(minecraft ->
        {
            var lines = new ArrayList<String>();
            var stack = minecraft.player.getMainHandItem();
            for (Component line : stack.getTooltipLines(Item.TooltipContext.of(minecraft.level), minecraft.player, TooltipFlag.NORMAL))
                lines.add(line.getString().replaceAll("§.", ""));
            return String.join(" | ", lines);
        });
    }

    private static void aimAt(ClientGameTestContext context, TestServerContext server, double x, double y)
    {
        aimFrom(context, server, FEET_X, FEET_Y, FEET_Z, x, y, FACE_Z, 5);
        waitForClient(context, 20, "The player should be aiming at the wall", minecraft -> minecraft.hitResult instanceof BlockHitResult hit
                                                                                     && hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK
                                                                                     && hit.getDirection() == Direction.NORTH);
    }

    private static Carving onlyCarving(TestServerContext server)
    {
        var carving = server.computeOnServer(minecraft ->
        {
            var all = Carvings.get(minecraft.overworld()).all();
            return all.size() == 1 ? all.iterator().next() : null;
        });
        expect(carving != null, "There should be one mosaic");
        return carving;
    }

    private static boolean hasRead(MinecraftServer minecraft)
    {
        return Knowledge.of(minecraft, player(minecraft).getUUID()).hasRead(CarvingKind.SHORES.getSerializedName());
    }
}
