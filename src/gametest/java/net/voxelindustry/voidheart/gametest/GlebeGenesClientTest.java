package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeShade;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * What genes do in a real world: a ripe Shade glebe drinks a lamp's light round it on both sides, a canopy stands a trunk under where it was set and
 * loses it with that cell, and a Hungry glebe eats a creature's drops as it dies on it, while one dying off it leaves them.
 */
public class GlebeGenesClientTest implements FabricClientGameTest
{
    private static final int GROUND = FLAT_GROUND;
    private static final int CELL   = FLAT_FEET;

    private static final int SHADE_X  = 40;
    private static final int CANOPY_X = 56;
    private static final int HUNGRY_X = 72;
    private static final int HALF     = 3;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("gamemode creative @a");
                server.runCommand("gamerule spawn_mobs false");
                tpFlying(server, 56.5, CELL + 14, -12.5);
                context.waitTicks(20);
                world.getConnection().waitForChunksRender();
                server.runCommand("fill 30 " + GROUND + " -10 90 " + GROUND + " 10 oak_planks");
                server.runCommand("fill 30 " + CELL + " -10 90 " + (CELL + 8) + " 10 air");
                for (int x : new int[] { SHADE_X, CANOPY_X, HUNGRY_X })
                    server.runCommand("fill " + (x - HALF) + " " + GROUND + " " + -HALF + " " + (x + HALF) + " " + GROUND + " " + HALF + " grass_block");
                server.runCommand("execute as @a run voidheart research grant voidheart:climbing_things");
                server.runCommand("execute as @a run voidheart research grant voidheart:hungry_ground");
                // A lamp in the shade glebe's ground, lighting the cells round it
                var lamp = new BlockPos(SHADE_X, GROUND, 0);
                server.runCommand("setblock " + lamp.getX() + " " + lamp.getY() + " " + lamp.getZ() + " glowstone");
                context.waitTicks(5);

                plant(server, Genome.pure(Allele.CARPET, Allele.RUNNER, Allele.LIGHT, Allele.SHADE, Allele.INERT, Allele.YIELDS, Allele.FIXED),
                        new BlockPos(SHADE_X + 1, GROUND, 0));
                plant(server, Genome.pure(Allele.CANOPY, Allele.RUNNER, Allele.LIGHT, Allele.NOTHING, Allele.INERT, Allele.YIELDS, Allele.FIXED),
                        new BlockPos(CANOPY_X, GROUND, 0));
                plant(server, Genome.pure(Allele.CARPET, Allele.RUNNER, Allele.LIGHT, Allele.NOTHING, Allele.HUNGRY, Allele.YIELDS, Allele.FIXED),
                        new BlockPos(HUNGRY_X, GROUND, 0));
                context.waitTicks(3);
                expect(server.computeOnServer(minecraft -> GlebeState.get(minecraft.overworld()).glebe().plantings().size()) == 3, "not every strain took");

                // The trunk stands at once under the canopy's first cell
                var canopy = new BlockPos(CANOPY_X, CELL + 2, 0);
                expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(canopy.below()).is(GlebeContent.GLEBE_TRUNK)
                                                           && minecraft.overworld().getBlockState(canopy.below(2)).is(GlebeContent.GLEBE_TRUNK)),
                        "no trunk stood under the canopy");

                // Measured where a shade cell will be filed, before it ripens
                var shaded = server.computeOnServer(minecraft -> scatterNear(minecraft, new BlockPos(SHADE_X, CELL, 0)));
                int before = server.computeOnServer(minecraft -> minecraft.overworld().getBrightness(LightLayer.BLOCK, shaded));
                expect(before >= 12, "the lamp lit the shade cell's block only to " + before);

                server.runCommand("voidheart glebe grow 200");
                context.waitTicks(10);
                expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(shaded).is(GlebeContent.GLEBE_CARPET)
                                                           && minecraft.overworld().getBlockState(shaded).getValue(
                        net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock.STAGE) == 2), "the shade glebe never ripened over " + shaded);
                int after = server.computeOnServer(minecraft -> minecraft.overworld().getBrightness(LightLayer.BLOCK, shaded));
                expect(after <= before - 8, "a ripe shade cell took the lamp's light only from " + before + " to " + after);
                // Where it casts its dark there is no block light at all, so by block light a monster could spawn beside the lamp
                expect(after <= server.computeOnServer(minecraft -> minecraft.overworld().dimensionType().monsterSpawnBlockLightLimit()),
                        "the shade cell's own block still has block light " + after + ", too much for a monster to spawn");
                waitForClient(context, 100, "the client never saw the shade", minecraft -> minecraft.level.getBrightness(LightLayer.BLOCK, shaded) <= before - 8);

                // A creature dying on the hungry glebe leaves nothing; one dying on bare planks leaves its drops
                var onGlebe = new BlockPos(HUNGRY_X, CELL, 0);
                var offGlebe = new BlockPos(HUNGRY_X + 8, CELL, 6);
                expect(server.computeOnServer(minecraft -> GlebeState.get(minecraft.overworld()).glebe().cell(onGlebe.asLong()) != null),
                        "the hungry glebe holds no cell where the chicken will die");
                server.runOnServer(minecraft ->
                {
                    var level = minecraft.overworld();
                    for (var at : new BlockPos[] { onGlebe, offGlebe })
                    {
                        var chicken = EntityTypes.CHICKEN.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                        chicken.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
                        level.addFreshEntity(chicken);
                        chicken.kill(level);
                    }
                });
                context.waitTicks(4);
                int eaten = server.computeOnServer(minecraft -> drops(minecraft, onGlebe));
                int left = server.computeOnServer(minecraft -> drops(minecraft, offGlebe));
                expect(left > 0, "the chicken that died off the glebe dropped nothing, so the test proves nothing");
                expect(eaten == 0, "the hungry glebe left " + eaten + " of the chicken's drops");

                hideGui(context, true);
                aimFrom(context, server, SHADE_X - 5.5, CELL + 6, -6.5, SHADE_X + 0.5, CELL, 0.5);
                context.takeScreenshot("glebe-genes-shade");
                expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(canopy).is(GlebeContent.GLEBE_CANOPY)
                                                           && minecraft.overworld().getBlockState(canopy.below()).is(GlebeContent.GLEBE_TRUNK)),
                        "the grown canopy lost its first cell or its trunk");
                aimFrom(context, server, CANOPY_X - 3.5, CELL + 0.5, -5.5, CANOPY_X + 0.5, CELL + 1.5, 0.5);
                context.takeScreenshot("glebe-genes-trunk");

                // Cut, the canopy's first cell takes its trunk with it
                server.runOnServer(minecraft -> minecraft.overworld().setBlock(canopy, Blocks.AIR.defaultBlockState(), 3));
                context.waitTicks(2);
                expect(server.computeOnServer(minecraft -> !minecraft.overworld().getBlockState(canopy.below()).is(GlebeContent.GLEBE_TRUNK)
                                                           && !minecraft.overworld().getBlockState(canopy.below(2)).is(GlebeContent.GLEBE_TRUNK)),
                        "the trunk outstood its canopy");
                hideGui(context, false);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void plant(TestServerContext server, Genome genome, BlockPos ground)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setItemInHand(InteractionHand.MAIN_HAND, ScionItem.of(genome));
            var hit = new BlockHitResult(Vec3.atCenterOf(ground).relative(Direction.UP, 0.5), Direction.UP, ground, false);
            player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        });
    }

    /** The nearest block over the glebe's ground that would carry a Shade cell's tile. */
    private static BlockPos scatterNear(MinecraftServer minecraft, BlockPos center)
    {
        var probe = GlebeContent.GLEBE_CARPET.defaultBlockState().setValue(net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock.YIELD,
                Allele.of(net.voxelindustry.voidheart.common.content.glebe.Locus.YIELD).indexOf(Allele.SHADE));
        for (int r = 1; r <= 2; r++)
            for (int dx = -r; dx <= r; dx++)
                for (int dz = -r; dz <= r; dz++)
                {
                    var at = center.offset(dx, 0, dz);
                    if (GlebeShade.carries(at, probe))
                        return at;
                }
        throw new AssertionError("no scatter block near " + center);
    }

    private static int drops(MinecraftServer minecraft, BlockPos at)
    {
        return minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(1.5), item -> !item.getItem().is(Items.AIR)).size();
    }
}
