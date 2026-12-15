package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.api.VoidHeartApi;
import net.voxelindustry.voidheart.api.essence.VoidHeartEssences;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.RavenousCollectorTile;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.testmod.TestAddon;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The test addon's essence, Brine, stands in the registry beside the mod's own, on both sides: a prismarine shard attunes a collector to it through the
 * addon's item tag, the collector eats a wet sponge in its reach through the block tag, and its name carries its icon.
 */
public class AddonEssenceClientTest implements FabricClientGameTest
{
    private static final BlockPos COLLECTOR = new BlockPos(0, FLAT_FEET, 40);
    private static final BlockPos SPONGE    = COLLECTOR.east(2);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var brineId = TestAddon.brine.id();
        expect(VoidHeartApi.essences().get(brineId).isPresent(), "The API should find the addon's essence");
        expect(VoidHeartApi.essences().get(VoidHeartEssences.FIERY).isPresent(), "The API should find the mod's own essences");
        expect(VoidHeartApi.essences().all().size() == 7, "The API should list six essences of the mod's and one of the addon's, got "
                + VoidHeartApi.essences().all().size());
        var brine = EssenceRegistry.ESSENCE_REGISTRY.getValue(brineId);
        expect(brine != null && brine != EssenceRegistry.EMPTY, "The registry should hold the addon's essence");

        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");
            server.runCommand("tp @a " + (COLLECTOR.getX() - 2) + " " + (FLAT_FEET + 2) + " " + (COLLECTOR.getZ() - 4) + " -30 30");

            expectClient(context, "The essence should be named with its icon", client -> brine.named().getString().equals("≈ Brine"));
            server.runOnServer(minecraft ->
            {
                var level = minecraft.overworld();
                expect(EssenceRegistry.getTypeFromCatalyst(new ItemStack(Items.PRISMARINE_SHARD)) == brine,
                        "A prismarine shard should attune a collector to Brine through the addon's tag");
                expect(EssenceRegistry.getTypeFromCatalyst(new ItemStack(Items.PRISMARINE_CRYSTALS)) == null, "Nothing else of the sea should attune one");
                level.setBlockAndUpdate(COLLECTOR, VoidHeartBlocks.RAVENOUS_COLLECTOR.defaultBlockState());
                collector(minecraft).storage().attune(brine);
                level.setBlockAndUpdate(SPONGE, Blocks.WET_SPONGE.defaultBlockState());
            });
            context.waitTicks(30);
            context.takeScreenshot("addon-essence-collector");
            waitFor(context, server, 600, "Expected the collector to eat the wet sponge for Brine", minecraft ->
                    collector(minecraft).storage().type() == brine && collector(minecraft).storage().amount() >= RavenousCollectorTile.HARVEST_AMOUNT);
            server.runOnServer(minecraft -> expect(minecraft.overworld().getBlockState(SPONGE).isAir(), "Expected the sponge eaten"));
        }
    }

    private static RavenousCollectorTile collector(MinecraftServer minecraft)
    {
        if (minecraft.overworld().getBlockEntity(COLLECTOR) instanceof RavenousCollectorTile collector)
            return collector;
        throw new AssertionError("No collector at " + COLLECTOR.toShortString());
    }
}
