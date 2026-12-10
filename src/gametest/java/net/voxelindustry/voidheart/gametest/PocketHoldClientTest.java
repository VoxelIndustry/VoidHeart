package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.world.VoidPocketState;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A pocket keeps ticking while its owner is online but elsewhere: a furnace in it smelts while they stand in the overworld.
 */
public class PocketHoldClientTest implements FabricClientGameTest
{
    // Smelting one item takes 200 ticks, so a few smelted shows the pocket ran on its own
    private static final int SMELT_WAIT = 4 * 200 + 40;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode creative @a");

            var furnace = server.computeOnServer(minecraft ->
            {
                var owner = player(minecraft).getUUID();
                var pockets = VoidPocketState.getVoidPocketState(minecraft.overworld());
                var voidLevel = voidLevel(minecraft);
                pockets.createPocket(voidLevel, owner);
                var heart = pockets.getHeartData(owner).pocketPos();
                var pos = heart.offset(2, 0, 2);
                voidLevel.setBlockAndUpdate(pos, Blocks.FURNACE.defaultBlockState());
                var tile = (FurnaceBlockEntity) voidLevel.getBlockEntity(pos);
                tile.setItem(0, new ItemStack(Items.RAW_IRON, 16));
                tile.setItem(1, new ItemStack(Items.COAL, 8));
                tile.setChanged();
                return pos;
            });
            expect(server.computeOnServer(minecraft -> player(minecraft).level().dimension() != VoidHeart.VOID_WORLD_KEY),
                    "the player should stand outside their pocket");

            context.waitTicks(SMELT_WAIT);
            int smelted = server.computeOnServer(minecraft -> ((FurnaceBlockEntity) voidLevel(minecraft).getBlockEntity(furnace)).getItem(2).getCount());
            expect(smelted >= 3, "a furnace in the pocket smelted " + smelted + " iron while its owner was in the overworld");
            expect(server.computeOnServer(minecraft -> voidLevel(minecraft).shouldTickBlocksAt(furnace)), "the pocket's blocks should tick while its owner is online");
        }
    }

    private static ServerLevel voidLevel(MinecraftServer minecraft)
    {
        return minecraft.getLevel(VoidHeart.VOID_WORLD_KEY);
    }
}
