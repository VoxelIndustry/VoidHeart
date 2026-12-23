package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.GlebeStudies;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;
import net.voxelindustry.voidheart.common.invasion.FleshBlocks;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * How a glebe treats what touches it: a pig in Snaring, Thorned and Soporific cells is slowed, pricked as it moves and dulled, the planter standing in Thorned is
 * spared and in Nourishing mended, a Hungry cell eats an item left lying a while but not one just dropped, a Spores cell puffs its Snaring over a pig
 * beside it, a Thorned strain is refused before Rogation, and a ripe fed Holds cell keeps its column from a breach's flesh while a Yields cell loses it.
 */
public class GlebeTempersClientTest implements FabricClientGameTest
{
    private static final int GROUND = FLAT_GROUND;
    private static final int CELL   = FLAT_FEET;

    private static final BlockPos SNARING    = new BlockPos(-60, CELL, 0);
    private static final BlockPos THORNED    = new BlockPos(-56, CELL, 0);
    private static final BlockPos SOPORIFIC  = new BlockPos(-52, CELL, 0);
    private static final BlockPos NOURISHING = new BlockPos(-48, CELL, 0);
    private static final BlockPos HUNGRY     = new BlockPos(-44, CELL, 0);
    private static final BlockPos SPORES     = new BlockPos(-40, CELL, 0);
    private static final BlockPos HOLDS      = new BlockPos(-36, CELL, 0);
    private static final BlockPos YIELDS     = new BlockPos(-32, CELL, 0);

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
                tpFlying(server, -46.5, CELL + 10, -12.5);
                context.waitTicks(10);
                server.runCommand("fill -64 " + GROUND + " -4 -28 " + GROUND + " 4 grass_block");
                server.runCommand("fill -64 " + CELL + " -4 -28 " + (CELL + 6) + " 4 air");
                context.waitTicks(5);

                plant(server, strain(Allele.THORNED, Allele.NOTHING, Allele.YIELDS), THORNED);
                context.waitTicks(2);
                expect(plantings(server) == 0, "a Thorned strain took before Rogation");

                for (var research : List.of(GlebeStudies.ROGATION, GlebeStudies.TARES, GlebeStudies.HUNGRY_GROUND, GlebeStudies.LAMMAS))
                    server.runCommand("execute as @a run voidheart research grant " + research);
                context.waitTicks(5);
                plant(server, strain(Allele.SNARING, Allele.NOTHING, Allele.YIELDS), SNARING);
                plant(server, strain(Allele.THORNED, Allele.NOTHING, Allele.YIELDS), THORNED);
                plant(server, strain(Allele.SOPORIFIC, Allele.NOTHING, Allele.YIELDS), SOPORIFIC);
                plant(server, strain(Allele.NOURISHING, Allele.NOTHING, Allele.YIELDS), NOURISHING);
                plant(server, strain(Allele.HUNGRY, Allele.NOTHING, Allele.YIELDS), HUNGRY);
                plant(server, strain(Allele.SNARING, Allele.SPORES, Allele.YIELDS), SPORES);
                plant(server, strain(Allele.INERT, Allele.NOTHING, Allele.HOLDS), HOLDS);
                plant(server, strain(Allele.INERT, Allele.NOTHING, Allele.YIELDS), YIELDS);
                context.waitTicks(2);
                expect(plantings(server) == 8, "only " + plantings(server) + " of eight strains took");

                // A pig beside the Spores cell, off any cell, waits for it to ripen and puff
                pig(server, SPORES.south(2));
                server.runCommand("voidheart glebe grow 60");
                context.waitTicks(5);
                expect(server.computeOnServer(minecraft -> pigAt(minecraft, SPORES.south(2)).hasEffect(MobEffects.SLOWNESS)), "the Spores cell never puffed on the pig beside it");

                pig(server, SNARING);
                pig(server, THORNED);
                pig(server, SOPORIFIC);
                context.waitTicks(30);
                expect(server.computeOnServer(minecraft -> pigAt(minecraft, SNARING).hasEffect(MobEffects.SLOWNESS)), "the Snaring cell didn't slow the pig in it");
                // Thorns prick what moves, beasts included, and nothing that stands still
                server.runOnServer(minecraft ->
                {
                    var pig = pigAt(minecraft, THORNED);
                    pig.setHealth(pig.getMaxHealth());
                });
                context.waitTicks(30);
                expect(server.computeOnServer(minecraft -> pigAt(minecraft, THORNED).getHealth() == pigAt(minecraft, THORNED).getMaxHealth()), "the Thorned cell pricked a pig standing still in it");
                server.runOnServer(minecraft -> pigAt(minecraft, THORNED).setDeltaMovement(0.1, 0, 0));
                context.waitTicks(5);
                expect(server.computeOnServer(minecraft -> pigAt(minecraft, THORNED).getHealth() < pigAt(minecraft, THORNED).getMaxHealth()), "the Thorned cell didn't prick the pig moving in it");
                expect(server.computeOnServer(minecraft -> pigAt(minecraft, SOPORIFIC).hasEffect(MobEffects.WEAKNESS)), "the Soporific cell didn't dull the pig in it");

                // The planter's own side is spared, and mended
                server.runCommand("gamemode survival @a");
                server.runCommand("effect clear @a");
                tp(server, THORNED.getX() + 0.5, CELL, 0.5);
                context.waitTicks(30);
                expect(server.computeOnServer(minecraft -> player(minecraft).getHealth() == player(minecraft).getMaxHealth()), "the Thorned cell pricked its own planter");
                tp(server, NOURISHING.getX() + 0.5, CELL, 0.5);
                context.waitTicks(30);
                expect(server.computeOnServer(minecraft -> player(minecraft).hasEffect(MobEffects.REGENERATION)), "the Nourishing cell didn't mend its planter");
                server.runCommand("gamemode creative @a");
                tpFlying(server, -46.5, CELL + 10, -12.5);

                // A Hungry cell eats what lies on it a while, never what was just dropped
                server.runCommand("summon item " + (HUNGRY.getX() + 0.3) + " " + CELL + " 0.3 {Item:{id:\"minecraft:bone\",count:1},Age:590s}");
                server.runCommand("summon item " + (HUNGRY.getX() + 0.7) + " " + CELL + " 0.7 {Item:{id:\"minecraft:stick\",count:1}}");
                context.waitTicks(40);
                expect(server.computeOnServer(minecraft -> items(minecraft, HUNGRY, Items.BONE)) == 0, "the Hungry cell didn't eat an item lying on it");
                expect(server.computeOnServer(minecraft -> items(minecraft, HUNGRY, Items.STICK)) == 1, "the Hungry cell ate an item just dropped");

                // A breach's flesh takes the Yields column but not the ripe, fed Holds one
                server.runOnServer(minecraft ->
                {
                    FleshBlocks.takeColumn(minecraft.overworld(), HOLDS.getX(), HOLDS.getZ(), 0, null);
                    FleshBlocks.takeColumn(minecraft.overworld(), YIELDS.getX(), YIELDS.getZ(), 0, null);
                });
                context.waitTicks(2);
                expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(HOLDS.below()).is(Blocks.GRASS_BLOCK)
                        && GlebeState.get(minecraft.overworld()).glebe().cell(HOLDS.asLong()) != null), "the Holds cell lost its column to the flesh");
                expect(server.computeOnServer(minecraft -> !minecraft.overworld().getBlockState(YIELDS.below()).is(Blocks.GRASS_BLOCK)
                        && GlebeState.get(minecraft.overworld()).glebe().cell(YIELDS.asLong()) == null), "the flesh didn't take the Yields column");

                hideGui(context, true);
                aimFrom(context, server, -40.5, CELL + 5, -7.5, -36.5, CELL, 0.5);
                context.takeScreenshot("glebe-tempers-flesh");
                hideGui(context, false);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static Genome strain(Allele temper, Allele yield, Allele rivalry)
    {
        return Genome.pure(Allele.CARPET, Allele.SESSILE, Allele.LIGHT, yield, temper, rivalry, Allele.FIXED);
    }

    private static void plant(TestServerContext server, Genome genome, BlockPos cell)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setItemInHand(InteractionHand.MAIN_HAND, ScionItem.of(genome));
            useOn(player, cell.below());
        });
    }

    private static void pig(TestServerContext server, BlockPos pos)
    {
        server.runCommand("summon pig " + (pos.getX() + 0.5) + " " + pos.getY() + " " + (pos.getZ() + 0.5) + " {Tags:[\"glebe\"]}");
        server.runCommand("execute as @e[type=pig] run attribute @s minecraft:movement_speed base set 0");
    }

    private static Pig pigAt(MinecraftServer minecraft, BlockPos pos)
    {
        var pigs = minecraft.overworld().getEntitiesOfClass(Pig.class, new AABB(pos).inflate(0.6));
        if (pigs.isEmpty())
            throw new AssertionError("no pig at " + pos);
        return pigs.getFirst();
    }

    private static int items(MinecraftServer minecraft, BlockPos pos, net.minecraft.world.item.Item item)
    {
        return minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(1),
                entity -> entity.getItem().is(item)).size();
    }

    private static int plantings(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> GlebeState.get(minecraft.overworld()).glebe().plantings().size());
    }
}
