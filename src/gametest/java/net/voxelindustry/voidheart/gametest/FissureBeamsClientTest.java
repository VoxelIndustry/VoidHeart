package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.RavenousCollectorTile;
import net.voxelindustry.voidheart.common.content.essence.RavenousRelayTile;
import net.voxelindustry.voidheart.common.energy.fissure.VoidFissureContent;
import net.voxelindustry.voidheart.common.energy.fissure.VoidFissureTile;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * What reaches a fissure is seen to touch its crack: the threads of a relay closing it, for a narrow crack and a wide one, from its level and from above,
 * and the strands of a collector drinking its leak. Captured along a pulse of the beam, whose swell should run through the split unbroken.
 */
public class FissureBeamsClientTest implements FabricClientGameTest
{
    /** Each capture takes 3 ticks and a pulse 10, so every one of these catches the pulse at another place. */
    private static final int PULSE_SHOTS = 7;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "midnight");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode creative @a");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            hideGui(context, true);

            var narrow = new BlockPos(0, FLAT_FEET, 0);
            var wide = new BlockPos(40, FLAT_FEET, 0);
            var drunk = new BlockPos(80, FLAT_FEET, 0);
            var drunkWide = new BlockPos(120, FLAT_FEET, 0);

            relayed(context, server, narrow, 1, narrow.offset(3, 0, 0), "narrow");
            relayed(context, server, wide, 4, wide.offset(3, 3, 1), "wide-above");
            collected(context, server, drunk, 1, drunk.offset(2, 0, 0), "narrow");
            collected(context, server, drunkWide, 4, drunkWide.offset(4, 1, 2), "wide");

            server.runCommand("gamemode creative @a");
            hideGui(context, false);
        }
    }

    /**
     * A relay bound to the fissure by hand, fed by a full collector out of the leak's reach.
     */
    private static void relayed(ClientGameTestContext context, TestServerContext server, BlockPos fissure, int width, BlockPos relay, String name)
    {
        var collector = relay.offset(7, 0, 0);
        server.runCommand("gamemode creative @a");
        tp(server, fissure.getX() + 0.5, FLAT_FEET, fissure.getZ() + 4);
        context.waitTicks(20);
        tear(server, fissure, width);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(collector, VoidHeartBlocks.RAVENOUS_COLLECTOR.defaultBlockState());
            fill((RavenousCollectorTile) level.getBlockEntity(collector));
            level.setBlockAndUpdate(relay, VoidHeartBlocks.RAVENOUS_RELAY.defaultBlockState());
            var player = player(minecraft);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.setShiftKeyDown(true);
            player.gameMode.useItemOn(player, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(relay), Direction.UP, relay, false));
            player.setShiftKeyDown(false);
        });
        server.runCommand("gamemode spectator @a");
        waitFor(context, server, 200, "The relay should link to the fissure", minecraft ->
                minecraft.overworld().getBlockEntity(relay) instanceof RavenousRelayTile tile && tile.linkedReceivers().contains(fissure));
        // The beam takes 20 ticks to form, and the captures must end before a narrow crack is paid in full, 70 ticks after the first route
        context.waitTicks(22);

        double x = fissure.getX() + 0.5, z = fissure.getZ() + 0.5;
        aimFrom(context, server, x + 0.5, FLAT_FEET - 0.9, z + 1.4, x + 0.3, FLAT_FEET + 0.3, z, 5);
        for (var shot = 0; shot < PULSE_SHOTS; shot++)
        {
            shoot(context, "fissure-beam-" + name + "-side-" + shot);
            context.waitTick();
        }
        aimFrom(context, server, x + 1.2, FLAT_FEET + 0.8, z + 0.9, x + 0.1, FLAT_FEET, z, 5);
        shoot(context, "fissure-beam-" + name + "-down");
        aimFrom(context, server, x - 1.6, FLAT_FEET + 0.2, z - 1.2, x + 0.3, FLAT_FEET + 0.1, z, 5);
        shoot(context, "fissure-beam-" + name + "-behind");

        // Paid in full it draws shut, and what is left of the beam runs into the crack as it goes
        server.runOnServer(minecraft ->
        {
            var tile = (VoidFissureTile) minecraft.overworld().getBlockEntity(fissure);
            expect(!tile.isClosing(), "The relay should not have closed the fissure before its captures were done");
            tile.pay(tile.cost());
        });
        context.waitTicks(6);
        shoot(context, "fissure-beam-" + name + "-closing-early");
        context.waitTicks(6);
        shoot(context, "fissure-beam-" + name + "-closing-late");
    }

    /**
     * A collector drinking the Contravoid the open fissure leaks.
     */
    private static void collected(ClientGameTestContext context, TestServerContext server, BlockPos fissure, int width, BlockPos collector, String name)
    {
        server.runCommand("gamemode creative @a");
        tp(server, fissure.getX() + 0.5, FLAT_FEET, fissure.getZ() + 4);
        context.waitTicks(20);
        tear(server, fissure, width);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(collector, VoidHeartBlocks.RAVENOUS_COLLECTOR.defaultBlockState());
            ((RavenousCollectorTile) level.getBlockEntity(collector)).storage().attune(EssenceRegistry.CONTRAVOID);
        });
        server.runCommand("gamemode spectator @a");
        waitForClient(context, 400, "The collector should drink the leak", minecraft ->
                minecraft.level.getBlockEntity(collector) instanceof RavenousCollectorTile tile && tile.getHarvestStrandGrowth(1) > 0.99F);

        double x = fissure.getX() + 0.5, z = fissure.getZ() + 0.5;
        aimFrom(context, server, x + 0.9, FLAT_FEET - 0.2, z + 2.6, x + 0.6, FLAT_FEET + 0.3, z, 5);
        shoot(context, "fissure-strands-" + name + "-side");
        context.waitTicks(30);
        shoot(context, "fissure-strands-" + name + "-side-later");
        aimFrom(context, server, x + 0.4, FLAT_FEET + 1.2, z + 1.4, x + 0.3, FLAT_FEET, z, 5);
        shoot(context, "fissure-strands-" + name + "-down");
    }

    private static void tear(TestServerContext server, BlockPos fissure, int width)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(fissure, VoidFissureContent.VOID_FISSURE.defaultBlockState());
            ((VoidFissureTile) level.getBlockEntity(fissure)).setWidth(level, width);
        });
    }

    private static void fill(RavenousCollectorTile collector)
    {
        collector.storage().attune(EssenceRegistry.CONTRAVOID);
        collector.storage().fill(EssenceRegistry.CONTRAVOID, RavenousCollectorTile.CAPACITY);
    }

    private static void shoot(ClientGameTestContext context, String name)
    {
        context.takeScreenshot(TestScreenshotOptions.of(name).withSize(1280, 720));
    }
}
