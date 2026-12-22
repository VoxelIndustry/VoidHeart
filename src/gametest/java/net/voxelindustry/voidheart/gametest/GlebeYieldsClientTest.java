package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.essence.EssenceReceivers;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * What a ripe glebe gives: a Sap strain refused before Lammas, then a Glow cell lighting the ground, a Fruit cell giving fruit to an empty hand, a Sap cell
 * filling a glass bottle, both going back to grown, and an Essence cell pouring Fiery, its Light feed's essence, into a Ravenous Storage beside it. A
 * Carrion cell waits unfed until a creature dies near it.
 */
public class GlebeYieldsClientTest implements FabricClientGameTest
{
    private static final int GROUND = FLAT_GROUND;
    private static final int CELL   = FLAT_FEET;

    private static final BlockPos GLOW    = new BlockPos(-40, CELL, 0);
    private static final BlockPos FRUIT   = new BlockPos(-36, CELL, 0);
    private static final BlockPos SAP     = new BlockPos(-32, CELL, 0);
    private static final BlockPos ESSENCE = new BlockPos(-28, CELL, 0);
    private static final BlockPos CARRION = new BlockPos(-24, CELL, 0);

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
                tpFlying(server, -31.5, CELL + 8, -8.5);
                context.waitTicks(10);
                server.runCommand("fill -44 " + GROUND + " -4 -20 " + GROUND + " 4 grass_block");
                server.runCommand("fill -44 " + CELL + " -4 -20 " + (CELL + 6) + " 4 air");
                server.runCommand("setblock " + (ESSENCE.getX() + 1) + " " + CELL + " 0 voidheart:ravenous_storage");
                context.waitTicks(5);

                plant(server, Allele.SAP, Allele.LIGHT, SAP);
                context.waitTicks(2);
                expect(plantings(server) == 0, "a Sap strain took before Lammas");

                server.runCommand("execute as @a run voidheart research grant voidheart:lammas");
                server.runCommand("execute as @a run voidheart research grant voidheart:hungry_ground");
                context.waitTicks(5);
                plant(server, Allele.GLOW, Allele.LIGHT, GLOW);
                plant(server, Allele.FRUIT, Allele.LIGHT, FRUIT);
                plant(server, Allele.SAP, Allele.LIGHT, SAP);
                plant(server, Allele.ESSENCE, Allele.LIGHT, ESSENCE);
                plant(server, Allele.NOTHING, Allele.CARRION, CARRION);
                context.waitTicks(2);
                expect(plantings(server) == 5, "only " + plantings(server) + " of five strains took");

                server.runCommand("voidheart glebe grow 30");
                context.waitTicks(10);
                expect(stage(server, GLOW) == 2 && stage(server, FRUIT) == 2 && stage(server, SAP) == 2, "the fed cells never ripened");
                expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(GLOW).getValue(GlebeCellBlock.GLOWING)), "a ripe Glow cell isn't glowing");
                expect(!server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(FRUIT).getValue(GlebeCellBlock.GLOWING)), "a Fruit cell glows");
                waitFor(context, server, 100, "a ripe Glow cell lights nothing", minecraft ->
                        minecraft.overworld().getBrightness(LightLayer.BLOCK, GLOW.above()) >= 8);

                int fiery = server.computeOnServer(minecraft ->
                {
                    var receiver = EssenceReceivers.at(minecraft.overworld(), ESSENCE.east());
                    return receiver == null ? -1 : receiver.amountOf(EssenceRegistry.FIERY);
                });
                expect(fiery > 0, "the Essence cell poured no Fiery into the storage beside it (" + fiery + ")");
                expect(server.computeOnServer(minecraft -> GlebeState.get(minecraft.overworld()).glebe().cell(CARRION.asLong()).age()) == 0,
                        "a Carrion cell grew with nothing dying near it");

                // Fruit to an empty hand, sap to a glass bottle, both picked by aiming and using as a player does
                server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
                useByHand(context, server, FRUIT);
                server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE)));
                useByHand(context, server, SAP);
                expect(server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(FRUIT).inflate(1.5),
                        item -> item.getItem().is(GlebeContent.GLEBE_FRUIT)).size()) == 1, "the ripe Fruit cell gave no fruit");
                expect(server.computeOnServer(minecraft -> player(minecraft).getInventory().countItem(GlebeContent.GLEBE_SAP) == 1), "the bottle took no sap");
                expect(stage(server, FRUIT) == 1 && stage(server, SAP) == 1, "a picked cell didn't go back to grown");

                // A death nearby feeds the Carrion cell
                server.runCommand("summon zombie " + (CARRION.getX() + 2) + " " + CELL + " 2 {NoAI:1b}");
                context.waitTicks(2);
                server.runCommand("kill @e[type=zombie]");
                context.waitTicks(2);
                server.runCommand("voidheart glebe grow 5");
                context.waitTicks(5);
                expect(server.computeOnServer(minecraft -> GlebeState.get(minecraft.overworld()).glebe().cell(CARRION.asLong()).age()) > 0,
                        "a Carrion cell stayed unfed after a death beside it");

                hideGui(context, true);
                freezeTime(server, "midnight");
                context.waitTicks(5);
                aimFrom(context, server, -34.5, CELL + 4, -6.5, -34.5, CELL, 0.5);
                context.takeScreenshot("glebe-yields-night");
                hideGui(context, false);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void plant(TestServerContext server, Allele yield, Allele feed, BlockPos cell)
    {
        var genome = Genome.pure(Allele.CARPET, Allele.SESSILE, feed, yield, Allele.INERT, Allele.YIELDS, Allele.FIXED);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setItemInHand(InteractionHand.MAIN_HAND, ScionItem.of(genome));
            useOn(player, cell.below());
        });
    }

    private static int plantings(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> GlebeState.get(minecraft.overworld()).glebe().plantings().size());
    }

    private static int stage(TestServerContext server, BlockPos pos)
    {
        return server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(pos).getOptionalValue(GlebeCellBlock.STAGE).orElse(-1));
    }

    /** Aims down at a cell from its edge, over whatever its clump grew beside it, and presses use, as a player would. */
    private static void useByHand(ClientGameTestContext context, TestServerContext server, BlockPos cell)
    {
        aimFrom(context, server, cell.getX() + 0.5, cell.getY(), cell.getZ() + 1.1, cell.getX() + 0.5, cell.getY() + 0.05, cell.getZ() + 0.5, 5);
        expectClient(context, "the player isn't looking at the cell at " + cell, minecraft -> minecraft.hitResult instanceof BlockHitResult hit
                && hit.getBlockPos().equals(cell));
        rightClick(context);
    }
}
