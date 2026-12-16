package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.PlaceGrowthBlock;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusTheme;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusWeeds;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPlans;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;

import java.util.Comparator;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The far places sprout their own wild growth as they are written: in each Daedalus theme but the writhing, a patch stands where the district's plan
 * says, clinging to its stone, and the sickle cuts it for a scion bearing that place's signature genes.
 */
public class GlebePlaceStockClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int[] FACE_DX = { 0, 0, 0, 0, -1, 1 };
    private static final int[] FACE_DY = { -1, 1, 0, 0, 0, 0 };
    private static final int[] FACE_DZ = { 0, 0, -1, 1, 0, 0 };

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode creative @a");
            server.runCommand("gamerule spawn_mobs false");

            for (var theme : DaedalusTheme.values())
            {
                var growth = DaedalusWeeds.growthOf(theme);
                if (growth == null)
                    continue;
                var name = theme.name().toLowerCase(java.util.Locale.ROOT);
                server.runCommand("execute as @a run voidheart daedalus visit " + name);
                context.waitTicks(20);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);

                var patch = server.computeOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    var plan = DistrictPlans.get(VoidDaedalus.level(minecraft).getSeed(), DistrictPos.at(player.getBlockX(), player.getBlockZ()));
                    return plan.weeds().stream().filter(weed -> weed.face() != 1)
                            .min(Comparator.comparingDouble(weed -> player.distanceToSqr(weed.x(), weed.y(), weed.z()))).orElse(null);
                });
                expect(patch != null, "the " + name + " district the player stands in sprouted no growth");
                var pos = new BlockPos(patch.x(), patch.y(), patch.z());
                // Stand two blocks off the face it clings to, a little higher on a wall, and look at it
                double feetX = patch.x() + 0.5 - FACE_DX[patch.face()] * 2;
                double feetY = patch.y() - FACE_DY[patch.face()] * 2 + (FACE_DY[patch.face()] == 0 ? -0.6 : -1.2);
                double feetZ = patch.z() + 0.5 - FACE_DZ[patch.face()] * 2;
                var dimension = server.computeOnServer(minecraft -> VoidDaedalus.level(minecraft).dimension().identifier().toString());
                server.runCommand("execute in " + dimension + " run tp @a " + aimedPose(feetX, feetY, feetZ, patch.x() + 0.5, patch.y() + 0.5, patch.z() + 0.5));
                server.runOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    player.getAbilities().flying = true;
                    player.onUpdateAbilities();
                });
                context.waitTicks(3);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                waitFor(context, server, CHUNK_TIMEOUT_TICKS, () -> "the " + name + " growth should stand at " + pos + ", found "
                        + server.computeOnServer(minecraft -> VoidDaedalus.level(minecraft).getBlockState(pos)), minecraft ->
                        VoidDaedalus.level(minecraft).getBlockState(pos).getBlock() instanceof PlaceGrowthBlock block && block.growth == growth);
                // Past the district's title
                context.waitTicks(120);
                context.takeScreenshot("glebe-place-" + growth.id);

                var used = server.computeOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(GlebeContent.SICKLE));
                    var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos), net.minecraft.core.Direction.UP, pos, false);
                    return player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit) + " in "
                           + player.level().dimension() + " at " + player.blockPosition() + " leaving " + player.level().getBlockState(pos)
                           + " items " + player.level().getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(8)).size();
                });
                context.waitTicks(3);
                var cut = server.computeOnServer(minecraft -> VoidDaedalus.level(minecraft).getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2),
                        item -> item.getItem().is(GlebeContent.SCION)).stream().map(item -> ScionItem.genome(item.getItem())).toList());
                expect(cut.size() == 1, "the sickle gave " + cut.size() + " scions from the " + growth.id + ": " + used);
                for (var signed : growth.source.signature().entrySet())
                    expect(cut.getFirst().expressed(signed.getKey()) == signed.getValue(), "the " + growth.id + "'s scion doesn't show " + signed.getValue()
                            + ": " + cut.getFirst());
                expect(server.computeOnServer(minecraft -> !(VoidDaedalus.level(minecraft).getBlockState(pos).getBlock() instanceof PlaceGrowthBlock)),
                        "the cut " + growth.id + " stayed");
                server.runCommand("kill @e[type=item]");
            }
        }
    }
}
