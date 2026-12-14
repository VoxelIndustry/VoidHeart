package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.RavenousCollectorTile;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_FEET;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.freezeTime;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitFor;

/**
 * A collector attuned to Fiery takes lava only at its source: lava flowing in its reach from a source beyond it gives nothing, and a source set in its
 * reach is eaten. Run it alone with -PgameTest=CollectorLava.
 */
public class CollectorLavaClientTest implements FabricClientGameTest
{
    private static final BlockPos COLLECTOR = new BlockPos(0, FLAT_FEET, 40);
    // Just past the collector's reach of three, so the lava flowing from it reaches two blocks into it
    private static final BlockPos SOURCE    = COLLECTOR.east(5);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");
            server.runCommand("tp @a " + COLLECTOR.getX() + " " + (FLAT_FEET + 6) + " " + (COLLECTOR.getZ() - 6));

            // A channel of stone running east from the collector, its far end holding the source
            int x = COLLECTOR.getX(), y = COLLECTOR.getY(), z = COLLECTOR.getZ();
            server.runCommand("fill " + (x - 4) + " " + y + " " + (z - 4) + " " + (x + 8) + " " + (y + 1) + " " + (z + 4) + " stone");
            server.runCommand("fill " + (x + 1) + " " + y + " " + z + " " + SOURCE.getX() + " " + y + " " + z + " air");
            server.runOnServer(minecraft ->
            {
                var level = minecraft.overworld();
                level.setBlockAndUpdate(COLLECTOR, VoidHeartBlocks.RAVENOUS_COLLECTOR.defaultBlockState());
                collector(minecraft).storage().type(EssenceRegistry.FIERY);
                level.setBlockAndUpdate(SOURCE, Blocks.LAVA.defaultBlockState());
            });
            waitFor(context, server, 400, "Expected lava to flow from its source into the collector's reach", minecraft ->
                    minecraft.overworld().getFluidState(COLLECTOR.east(2)).is(net.minecraft.tags.FluidTags.LAVA));

            context.waitTicks(400);
            server.runOnServer(minecraft ->
            {
                var level = minecraft.overworld();
                expect(collector(minecraft).storage().amount() == 0,
                        "Expected the collector to take nothing from flowing lava, took " + collector(minecraft).storage().amount());
                expect(level.getFluidState(COLLECTOR.east(2)).is(net.minecraft.tags.FluidTags.LAVA), "Expected the flowing lava left where it ran");
                expect(level.getFluidState(SOURCE).isSource(), "Expected the source out of reach left alone");
                level.setBlockAndUpdate(COLLECTOR.east(2), Blocks.LAVA.defaultBlockState());
            });
            waitFor(context, server, 600, "Expected the collector to eat a lava source in its reach", minecraft ->
                    collector(minecraft).storage().amount() >= RavenousCollectorTile.HARVEST_AMOUNT);
        }
    }

    private static RavenousCollectorTile collector(MinecraftServer minecraft)
    {
        if (minecraft.overworld().getBlockEntity(COLLECTOR) instanceof RavenousCollectorTile collector)
            return collector;
        throw new AssertionError("No collector at " + COLLECTOR.toShortString());
    }
}
