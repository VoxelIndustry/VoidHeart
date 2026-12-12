package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.core.BlockPos;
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
 * A pocket keeps ticking while its owner is online but elsewhere: a furnace in it smelts while they stand in the overworld, both in the session the
 * pocket was made in and after they log in again, and its chunks tick entities and random ticks as they would with its owner inside.
 */
public class PocketHoldClientTest implements FabricClientGameTest
{
    // Smelting one item takes 200 ticks, so a few smelted shows the pocket ran on its own
    private static final int SMELT_WAIT = 4 * 200 + 40;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        TestWorldSave save;
        BlockPos furnace;
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode creative @a");

            furnace = server.computeOnServer(minecraft ->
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
            checkTicking(context, server, furnace, "made this session");
            save = world.getWorldSave();
        }

        // Logging in again is how players meet it: the hold must be taken at login, not only when the pocket is made
        try (var world = save.open())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            checkTicking(context, server, furnace, "after logging in again");
        }
    }

    private static void checkTicking(ClientGameTestContext context, TestServerContext server, BlockPos furnace, String when)
    {
        expect(server.computeOnServer(minecraft -> player(minecraft).level().dimension() != VoidHeart.VOID_WORLD_KEY),
                "the player should stand outside their pocket");
        int before = smelted(server, furnace);
        context.waitTicks(SMELT_WAIT);
        int smelted = smelted(server, furnace) - before;
        expect(smelted >= 3, "a furnace in the pocket smelted " + smelted + " iron while its owner was in the overworld, " + when);
        expect(server.computeOnServer(minecraft -> voidLevel(minecraft).shouldTickBlocksAt(furnace)), "the pocket's blocks should tick while its owner is online, " + when);
        expect(server.computeOnServer(minecraft -> voidLevel(minecraft).isPositionEntityTicking(furnace)),
                "the pocket should random tick and tick entities while its owner is online, " + when);
    }

    private static int smelted(TestServerContext server, BlockPos furnace)
    {
        return server.computeOnServer(minecraft -> ((FurnaceBlockEntity) voidLevel(minecraft).getBlockEntity(furnace)).getItem(2).getCount());
    }

    private static ServerLevel voidLevel(MinecraftServer minecraft)
    {
        return minecraft.getLevel(VoidHeart.VOID_WORLD_KEY);
    }
}
