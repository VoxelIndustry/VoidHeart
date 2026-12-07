package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.voxelindustry.voidheart.common.block.PathBlocking;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import java.util.ArrayList;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_GROUND;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;

/**
 * Mobs plan their walks around VoidHeart's posts and machines instead of into them.
 */
public class BlockPathfindingClientTest implements FabricClientGameTest
{
    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();

            var walkedInto = server.computeOnServer(minecraft ->
            {
                var found = new ArrayList<String>();
                for (var block : BuiltInRegistries.BLOCK)
                {
                    var key = BuiltInRegistries.BLOCK.getKey(block);
                    // Open doors are walked through on purpose, as vanilla's are
                    if (!MODID.equals(key.getNamespace()) || block instanceof DoorBlock)
                        continue;
                    for (var state : block.getStateDefinition().getPossibleStates())
                    {
                        if (PathBlocking.blocksWalking(state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO))
                                && state.isPathfindable(PathComputationType.LAND))
                            found.add(state.toString());
                    }
                }
                return found;
            });
            expect(walkedInto.isEmpty(), "Mobs would plan walks into " + walkedInto);

            int feet = FLAT_GROUND + 1;
            server.runCommand("kill @e[type=!player]");
            server.runCommand("fill -8 " + feet + " -8 8 " + (feet + 3) + " 8 air");
            server.runCommand("fill -8 " + FLAT_GROUND + " -8 8 " + FLAT_GROUND + " 8 voidheart:voidstone");
            // A row of pillars with one gap at its east end
            server.runCommand("fill -6 " + feet + " 0 5 " + feet + " 0 voidheart:void_pillar");

            var target = new BlockPos(0, feet, 4);
            var villager = server.computeOnServer(minecraft -> GameTestKit.spawn(minecraft, EntityTypes.VILLAGER, 0.5, feet, -4.5));
            var pig = server.computeOnServer(minecraft -> GameTestKit.spawn(minecraft, EntityTypes.PIG, -0.5, feet, -4.5));
            GameTestKit.waitFor(context, server, 40, "The mobs should land", minecraft -> villager.onGround() && pig.onGround());
            var crossed = server.computeOnServer(minecraft ->
            {
                var path = villager.getNavigation().createPath(target, 0);
                if (path == null || !path.canReach())
                    return "no path";
                for (int i = 0; i < path.getNodeCount(); i++)
                {
                    if (minecraft.overworld().getBlockState(path.getNodePos(i)).is(VoidHeartBlocks.VOID_PILLAR))
                        return "through the pillar at " + path.getNodePos(i);
                }
                return "";
            });
            expect(crossed.isEmpty(), "A villager's path should go round the pillars, but found " + crossed);

            GameTestKit.waitFor(context, server, 400, () -> "A pig should walk round the pillars to " + target + ", but stands at " + pig.blockPosition(), minecraft ->
            {
                pig.getNavigation().moveTo(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, 1.0);
                return pig.blockPosition().distManhattan(target) <= 1;
            });
        }
    }
}
