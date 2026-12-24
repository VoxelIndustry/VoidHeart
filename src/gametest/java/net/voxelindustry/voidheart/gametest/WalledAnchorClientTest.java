package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.common.content.trawler.AnchorDefence;
import net.voxelindustry.voidheart.common.content.trawler.TrawlAnchorEntity;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;
import static net.voxelindustry.voidheart.gametest.TrawlVisitKit.*;

/** A set trawl anchor boxed in on every side by cobblestone, then by bedrock, still loses ribs to the wave it draws and to its visitation. */
public class WalledAnchorClientTest implements FabricClientGameTest
{
    private static final int WALL = 4, ROOF = 5;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            try
            {
                world.getConnection().waitForChunksRender();
                server.runCommand("difficulty normal");
                server.runCommand("gamemode creative @a");
                context.waitTicks(20);
                var bubble = setAnchorIn(context, world, "cathedral");
                reached(context, server, bubble, Blocks.COBBLESTONE, "wave", 2400);
                reached(context, server, bubble, Blocks.BEDROCK, "wave", 2400);
                reached(context, server, bubble, Blocks.COBBLESTONE, "visitation flesh", 2400);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void reached(ClientGameTestContext context, TestServerContext server, DungeonAddress bubble, Block wall, String brings, int within)
    {
        String name = wall.getName().getString() + " and a " + brings;
        server.runOnServer(minecraft -> waveMobs(minecraft, bubble).forEach(Mob::discard));
        waitFor(context, server, 400, "The ribs should stand whole before " + name, minecraft -> anchor(minecraft, bubble).ribs() == AnchorDefence.ALL_RIBS);
        server.runOnServer(minecraft -> box(minecraft, bubble, wall));
        standAtSite(context, server, bubble);
        server.runCommand("execute as @p at @p run voidheart trawler " + brings);
        waitFor(context, server, within, () -> "Nothing reached the anchor behind " + name + ": " + server.computeOnServer(minecraft -> waveMobs(minecraft, bubble).stream()
                        .filter(mob -> mob.getTarget() instanceof TrawlAnchorEntity).map(mob -> mob.getType().toShortString() + " " + mob.position()).toList()
                        + ", site " + site(minecraft, bubble)),
                minecraft -> anchor(minecraft, bubble).ribs() != AnchorDefence.ALL_RIBS);
        context.takeScreenshot("walled-anchor-" + wall.getDescriptionId().replaceAll(".*\\.", "") + "-" + brings.replace(' ', '-'));
    }

    private static void box(MinecraftServer minecraft, DungeonAddress bubble, Block wall)
    {
        var level = VoidDungeons.level(minecraft);
        var middle = site(minecraft, bubble);
        for (var pos : BlockPos.betweenClosed(middle.offset(-WALL, 0, -WALL), middle.offset(WALL, ROOF, WALL)))
        {
            int out = Math.max(Math.abs(pos.getX() - middle.getX()), Math.abs(pos.getZ() - middle.getZ()));
            var state = level.getBlockState(pos);
            if ((out == WALL || pos.getY() == middle.getY() + ROOF) && (state.isAir() || state.is(Blocks.COBBLESTONE) || state.is(Blocks.BEDROCK)))
                level.setBlockAndUpdate(pos, wall.defaultBlockState());
        }
    }
}
