package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.altar.VoidAltarTile;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.RavenousStorageTile;
import net.voxelindustry.voidheart.common.content.pillar.VoidPillarTile;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The altar rites that make vanilla's scarce ingredients: ender pearls from ender shards and blaze rods from magma, drinking Suffering and Fiery
 * from stores through a relay, each run on a real altar.
 */
public class AltarTransmutationClientTest implements FabricClientGameTest
{
    private static final int      FEET  = -60;
    private static final BlockPos ALTAR = new BlockPos(0, FEET, 140);
    private static final List<BlockPos> PILLARS = List.of(
            new BlockPos(-1, 0, 3), new BlockPos(1, 0, 3), new BlockPos(1, 0, -3), new BlockPos(-1, 0, -3),
            new BlockPos(3, 0, -1), new BlockPos(3, 0, 1), new BlockPos(-3, 0, -1), new BlockPos(-3, 0, 1));
    // Where essenceForAltar sets the stores, one per aspect in the order given
    private static final BlockPos FIERY_STORE     = ALTAR.offset(-7, 0, -1);
    private static final BlockPos SUFFERING_STORE = ALTAR.offset(-7, 0, 1);
    private static final int      DRAUGHT         = 1_000;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode creative @a");
            server.runCommand("tp @a " + (ALTAR.getX() + 5) + " " + FEET + " " + ALTAR.getZ());
            context.waitTicks(20);
            world.getConnection().waitForChunksRender();
            server.runOnServer(minecraft ->
            {
                var level = minecraft.overworld();
                level.setBlockAndUpdate(ALTAR, VoidHeartBlocks.VOID_ALTAR.defaultBlockState());
                for (var offset : PILLARS)
                    level.setBlockAndUpdate(ALTAR.offset(offset), VoidHeartBlocks.VOID_PILLAR.defaultBlockState());
                essenceForAltar(level, ALTAR, EssenceRegistry.FIERY, EssenceRegistry.SUFFERING);
            });
            // Relays look for what to link every two seconds
            context.waitTicks(50);

            rite(context, server, "ender_pearl", "minecraft:lapis_lazuli", "minecraft:ender_pearl", List.of(
                    "voidheart:ender_shard", "voidheart:ender_shard", "voidheart:ender_shard", "voidheart:ender_shard",
                    "voidheart:obsidian_shard", "voidheart:obsidian_shard"));
            expectDrunk(server, SUFFERING_STORE, EssenceRegistry.SUFFERING, "ender_pearl");
            rite(context, server, "blaze_rod", "minecraft:stick", "minecraft:blaze_rod", List.of(
                    "minecraft:magma_block", "minecraft:magma_block", "minecraft:magma_block", "minecraft:magma_block",
                    "voidheart:obsidian_shard", "voidheart:obsidian_shard"));
            expectDrunk(server, FIERY_STORE, EssenceRegistry.FIERY, "blaze_rod");
        }
    }

    private static void expectDrunk(TestServerContext server, BlockPos store, EssenceType aspect, String recipe)
    {
        server.runOnServer(minecraft ->
        {
            var left = ((RavenousStorageTile) minecraft.overworld().getBlockEntity(store)).amountOf(aspect);
            expect(left == RavenousStorageTile.CAPACITY - DRAUGHT, "the " + recipe + " rite left " + left + " of its essence in the store");
        });
    }

    private static void rite(ClientGameTestContext context, TestServerContext server, String recipe, String catalyst, String result, List<String> ingredients)
    {
        server.runOnServer(minecraft ->
        {
            expect(Knowledge.lockOf(minecraft.registryAccess(), id("altar/" + recipe)).isPresent(), "no research unlocks the " + recipe + " rite");
            Knowledge.lockOf(minecraft.registryAccess(), id("altar/" + recipe)).ifPresent(knowledge(minecraft)::grant);
            for (int index = 0; index < ingredients.size(); index++)
                pillar(minecraft, PILLARS.get(index)).setStack(stack(ingredients.get(index)));
            altar(minecraft).setStack(player(minecraft), stack(catalyst));
            expect(altar(minecraft).isCrafting(), "the " + recipe + " rite did not start");
        });
        waitFor(context, server, 1200, () -> "the " + recipe + " rite never finished: " + server.computeOnServer(minecraft -> PILLARS.stream()
                .map(offset -> pillar(minecraft, offset).getStack().toString()).toList() + " warm " + altar(minecraft).getWarmProgress()),
                minecraft -> !altar(minecraft).isCrafting());
        server.runOnServer(minecraft ->
        {
            expect(altar(minecraft).getStack().is(BuiltInRegistries.ITEM.getValue(Identifier.parse(result))),
                    "the " + recipe + " rite made " + altar(minecraft).getStack());
            for (var offset : PILLARS)
                expect(pillar(minecraft, offset).getStack().isEmpty(), "the " + recipe + " rite left an offering on a pillar");
            altar(minecraft).setStack(player(minecraft), ItemStack.EMPTY);
        });
        context.waitTicks(10);
    }

    private static ItemStack stack(String item)
    {
        return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(item)));
    }

    private static VoidAltarTile altar(MinecraftServer minecraft)
    {
        return (VoidAltarTile) minecraft.overworld().getBlockEntity(ALTAR);
    }

    private static VoidPillarTile pillar(MinecraftServer minecraft, BlockPos offset)
    {
        return (VoidPillarTile) minecraft.overworld().getBlockEntity(ALTAR.offset(offset));
    }
}
