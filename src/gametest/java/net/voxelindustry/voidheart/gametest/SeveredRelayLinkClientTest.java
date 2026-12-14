package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.RavenousCollectorTile;
import net.voxelindustry.voidheart.common.content.essence.RavenousRelayTile;
import net.voxelindustry.voidheart.common.content.essence.RavenousStorageTile;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A block set across a working relay link marks that link severed on both relays, drawn up to the block from each side, while a block in range that
 * never linked stays unmarked; clearing the block heals the link.
 */
public class SeveredRelayLinkClientTest implements FabricClientGameTest
{
    private static final int FEET = -60;

    private static final BlockPos COLLECTOR    = new BlockPos(0, FEET, 0);
    private static final BlockPos FIRST_RELAY  = new BlockPos(3, FEET, 0);
    private static final BlockPos SECOND_RELAY = new BlockPos(9, FEET, 0);
    private static final BlockPos STORAGE      = new BlockPos(12, FEET, 0);
    private static final BlockPos CUT          = new BlockPos(6, FEET, 0);
    // In range of the first relay but behind a wall from the start, so it never links to it, though it links the collector and the second relay
    private static final BlockPos HIDDEN       = new BlockPos(3, FEET, 5);
    private static final BlockPos HIDING_WALL  = new BlockPos(3, FEET, 3);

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
            context.waitTicks(20);
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

            server.runOnServer(minecraft ->
            {
                var level = level(minecraft);
                level.setBlockAndUpdate(COLLECTOR, VoidHeartBlocks.RAVENOUS_COLLECTOR.defaultBlockState());
                var collector = (RavenousCollectorTile) level.getBlockEntity(COLLECTOR);
                collector.storage().attune(EssenceRegistry.FIERY);
                collector.storage().fill(EssenceRegistry.FIERY, RavenousCollectorTile.CAPACITY);
                level.setBlockAndUpdate(HIDING_WALL, Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(HIDDEN, VoidHeartBlocks.RAVENOUS_RELAY.defaultBlockState());
                level.setBlockAndUpdate(FIRST_RELAY, VoidHeartBlocks.RAVENOUS_RELAY.defaultBlockState());
                level.setBlockAndUpdate(SECOND_RELAY, VoidHeartBlocks.RAVENOUS_RELAY.defaultBlockState());
                placeStorage(level, STORAGE);
            });
            waitFor(context, server, 300, "the relays carried no essence into the storage",
                    minecraft -> ((RavenousStorageTile) level(minecraft).getBlockEntity(STORAGE)).storage().amount() > 0);
            server.runOnServer(minecraft ->
            {
                expect(relay(minecraft, FIRST_RELAY).severed().isEmpty(), "a relay marked a link severed before anything cut it");
                expect(relay(minecraft, FIRST_RELAY).blockedLinks() > 0, "the relay behind the wall is not counted as blocked");
            });

            // A wall across the working link
            server.runOnServer(minecraft -> level(minecraft).setBlockAndUpdate(CUT, Blocks.STONE.defaultBlockState()));
            waitFor(context, server, 120, "the cut link was not marked severed on both relays", minecraft ->
                    relay(minecraft, FIRST_RELAY).severed().contains(SECOND_RELAY) && relay(minecraft, SECOND_RELAY).severed().contains(FIRST_RELAY));
            server.runOnServer(minecraft -> expect(!relay(minecraft, FIRST_RELAY).severed().contains(HIDDEN),
                    "a relay never linked, only out of sight, was marked severed"));
            waitForClient(context, 40, "the client does not see where the severed link is cut", minecraft ->
                    minecraft.level.getBlockEntity(FIRST_RELAY) instanceof RavenousRelayTile relay && relay.severedObstructions().containsKey(SECOND_RELAY));
            context.runOnClient(minecraft ->
            {
                var cut = ((RavenousRelayTile) minecraft.level.getBlockEntity(FIRST_RELAY)).severedObstructions().get(SECOND_RELAY);
                expect(Math.abs(cut.x - CUT.getX()) < 1.0E-4, "the cut is drawn at " + cut + ", not on the near face of " + CUT);
            });

            context.getInput().pressKey(InputConstants.KEY_F1);
            for (var frame = 0; frame < 3; frame++)
            {
                aimFrom(context, server, 4.5, FEET + 1.6, -3.5, 6, FEET + 0.5, 0.5, frame == 0 ? 10 : 3);
                context.takeScreenshot("severed-link-" + frame);
            }
            aimFrom(context, server, 6.5, FEET + 1.6, -3.5, 6.5, FEET + 0.5, 0.5, 3);
            context.takeScreenshot("severed-link-front");
            aimFrom(context, server, 1.5, FEET + 2.5, 2, 6, FEET + 0.5, 0.5, 3);
            context.takeScreenshot("severed-link-behind");
            freezeTime(server, "noon");
            aimFrom(context, server, 4.5, FEET + 1.6, -3.5, 6, FEET + 0.5, 0.5, 5);
            context.takeScreenshot("severed-link-day");
            context.getInput().pressKey(InputConstants.KEY_F1);

            // Hovering a placed relay shows its blocked links too
            aimFrom(context, server, FIRST_RELAY.getX() + 0.5, FEET + 2.5, FIRST_RELAY.getZ() - 2.5, FIRST_RELAY.getX() + 0.5, FEET + 0.5, FIRST_RELAY.getZ() + 0.5, 5);
            context.takeScreenshot("severed-link-hover");

            // Clearing the cut heals the link
            server.runOnServer(minecraft -> level(minecraft).setBlockAndUpdate(CUT, Blocks.AIR.defaultBlockState()));
            waitFor(context, server, 120, "clearing the cut did not heal the link", minecraft ->
                    relay(minecraft, FIRST_RELAY).severed().isEmpty() && relay(minecraft, SECOND_RELAY).severed().isEmpty());
            waitForClient(context, 40, "the client still draws the healed link severed", minecraft ->
                    minecraft.level.getBlockEntity(FIRST_RELAY) instanceof RavenousRelayTile relay && relay.severed().isEmpty());
        }
    }

    private static void placeStorage(ServerLevel level, BlockPos pos)
    {
        var block = VoidHeartBlocks.RAVENOUS_STORAGE;
        level.setBlockAndUpdate(pos, block.defaultBlockState());
        block.setPlacedBy(level, pos, block.defaultBlockState(), null, new ItemStack(block));
    }

    private static RavenousRelayTile relay(MinecraftServer minecraft, BlockPos pos)
    {
        if (level(minecraft).getBlockEntity(pos) instanceof RavenousRelayTile relay)
            return relay;
        throw new AssertionError("No relay at " + pos);
    }

    private static ServerLevel level(MinecraftServer minecraft)
    {
        return minecraft.overworld();
    }
}
