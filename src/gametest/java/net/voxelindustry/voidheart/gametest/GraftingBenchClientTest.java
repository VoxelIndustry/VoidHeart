package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.screen.GraftingBenchScreen;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.GlebeBalance;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GraftingBenchMenu;
import net.voxelindustry.voidheart.common.content.glebe.GraftingBenchTile;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;

import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Two scions set on a Grafting Bench show on its screen, a real click on Graft starts it, it waits on Offering, and once paid it lays children crossed
 * from both parents, keeping the parents, until its outputs are full. A hopper under it takes the children alone, leaving the parents and the mutagen,
 * and one over it brings it mutagens. Broken, it drops what it holds.
 */
public class GraftingBenchClientTest implements FabricClientGameTest
{
    private static final Genome MOTHER = Genome.carrying(new Allele[] { CARPET, RUNNER, LIGHT, GLOW, INERT, YIELDS, FIXED }, LEY, SNARING);
    private static final Genome FATHER = Genome.carrying(new Allele[] { STALK, BUD, DARK, FRUIT, THORNED, HOLDS, DRIFTING }, SESSILE, WILD);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");
            var bench = new BlockPos(0, FLAT_FEET, 3);
            server.runCommand("setblock 0 " + FLAT_FEET + " 3 voidheart:grafting_bench");
            tp(server, 0.5, FLAT_FEET, 0.5);
            server.runOnServer(minecraft ->
            {
                var tile = (GraftingBenchTile) minecraft.overworld().getBlockEntity(bench);
                tile.setItem(GraftingBenchTile.MOTHER, ScionItem.of(MOTHER));
                tile.setItem(GraftingBenchTile.FATHER, ScionItem.of(FATHER));
                var player = player(minecraft);
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                useOn(player, bench);
            });
            waitForClient(context, 100, "the bench's screen never opened", minecraft -> minecraft.gui.screen() instanceof GraftingBenchScreen);
            context.waitTicks(5);
            context.takeScreenshot("grafting-bench-parents");

            // Once The Hidden Seed is studied, each parent's carried genes show beside the ones it shows
            server.runCommand("execute as @a run voidheart research grant voidheart:the_hidden_seed");
            waitForClient(context, 100, "the client never learned The Hidden Seed", minecraft ->
                    net.voxelindustry.voidheart.client.ResearchUnlocks.knows(net.voxelindustry.voidheart.common.content.glebe.GlebeContent.HIDDEN_SEED));
            context.waitTicks(3);
            context.takeScreenshot("grafting-bench-hidden");

            // The Graft plate, clicked for real
            float[] plate = context.computeOnClient(minecraft ->
            {
                var screen = minecraft.gui.screen();
                float left = (screen.width - GraftingBenchMenu.PANEL_W) / 2F;
                float top = (screen.height - GraftingBenchMenu.PANEL_H) / 2F;
                return new float[] { left + 150, top + 32 };
            });
            click(context, plate[0], plate[1], 5);
            expect(server.computeOnServer(minecraft -> tile(minecraft, bench).data().get(GraftingBenchTile.DATA_STATE)) == 2,
                    "pressing Graft didn't start the bench waiting on Offering");
            context.takeScreenshot("grafting-bench-waiting");

            server.runOnServer(minecraft ->
            {
                var tile = tile(minecraft, bench);
                expect(tile.spaceFor(EssenceRegistry.OFFERING) == GlebeBalance.GRAFT_TANK, "the grafting bench doesn't ask relays for Offering");
                tile.receive(EssenceRegistry.OFFERING, GlebeBalance.GRAFT_TANK);
            });
            waitFor(context, server, GlebeBalance.GRAFT_TICKS + 40, "no graft came out of the bench", minecraft ->
                    !tile(minecraft, bench).getItem(GraftingBenchTile.OUTPUT).isEmpty());
            context.takeScreenshot("grafting-bench-grafted");

            server.runOnServer(minecraft ->
            {
                var tile = tile(minecraft, bench);
                var child = ScionItem.genome(tile.getItem(GraftingBenchTile.OUTPUT));
                for (var locus : Locus.values())
                {
                    int at = locus.ordinal();
                    expect(child.first()[at] == MOTHER.first()[at] || child.first()[at] == MOTHER.second()[at], "the child's first " + locus + " isn't the mother's");
                    expect(child.second()[at] == FATHER.first()[at] || child.second()[at] == FATHER.second()[at], "the child's second " + locus + " isn't the father's");
                }
                expect(tile.getItem(GraftingBenchTile.MOTHER).is(GlebeContent.SCION) && tile.getItem(GraftingBenchTile.FATHER).is(GlebeContent.SCION),
                        "a graft used its parents up");
                // Two grafts' worth is paid; a third waits on more
                tile.receive(EssenceRegistry.OFFERING, GlebeBalance.GRAFT_TANK);
            });
            waitFor(context, server, 3 * GlebeBalance.GRAFT_TICKS + 40, "the bench never filled its three outputs", minecraft ->
            {
                var tile = tile(minecraft, bench);
                for (int slot = GraftingBenchTile.OUTPUT; slot < GraftingBenchTile.OUTPUT + GraftingBenchTile.OUTPUTS; slot++)
                    if (tile.getItem(slot).isEmpty())
                        return false;
                return true;
            });
            context.waitTicks(GlebeBalance.GRAFT_TICKS + 20);
            expect(server.computeOnServer(minecraft -> tile(minecraft, bench).data().get(GraftingBenchTile.DATA_STATE)) == 2,
                    "a full bench kept grafting");
            context.takeScreenshot("grafting-bench-full");

            context.runOnClient(minecraft -> minecraft.gui.setScreen(null));

            // A hopper over it brings a mutagen, and one under it takes the children and nothing else
            var above = bench.above();
            var below = bench.below();
            server.runCommand("setblock 0 " + above.getY() + " 3 hopper{Items:[{Slot:0b,id:\"minecraft:ink_sac\",count:2}]}");
            waitFor(context, server, 100, "the hopper over the bench brought no mutagen", minecraft ->
                    tile(minecraft, bench).getItem(GraftingBenchTile.MUTAGEN).getCount() == 2);
            server.runCommand("setblock 0 " + below.getY() + " 3 hopper");
            waitFor(context, server, 200, "the hopper under the bench took no children", minecraft -> held(minecraft, below, GlebeContent.SCION) >= 3);
            context.waitTicks(60);
            server.runOnServer(minecraft ->
            {
                var tile = tile(minecraft, bench);
                expect(tile.getItem(GraftingBenchTile.MOTHER).is(GlebeContent.SCION) && tile.getItem(GraftingBenchTile.FATHER).is(GlebeContent.SCION),
                        "the hopper under the bench took a parent");
                expect(tile.getItem(GraftingBenchTile.MUTAGEN).getCount() == 2, "the hopper under the bench took the mutagen");
                expect(held(minecraft, below, GlebeContent.SCION) == 3, "the hopper under the bench holds " + held(minecraft, below, GlebeContent.SCION)
                        + " scions, not the 3 children");
            });

            // Locked, or the hopper would catch a parent as it falls
            server.runOnServer(minecraft -> minecraft.overworld().setBlockAndUpdate(below.north(), net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState()));
            context.waitTicks(2);
            expect(server.computeOnServer(minecraft -> !minecraft.overworld().getBlockState(below).getValue(net.minecraft.world.level.block.HopperBlock.ENABLED)),
                    "the hopper under the bench wasn't locked");
            server.runCommand("setblock 0 " + FLAT_FEET + " 3 air destroy");
            context.waitTicks(5);
            int scions = server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new net.minecraft.world.phys.AABB(bench).inflate(2), item -> item.getItem().is(GlebeContent.SCION)).stream()
                    .mapToInt(item -> item.getItem().getCount()).sum());
            expect(scions == 2, "the broken bench dropped " + scions + " scions, not its 2 parents");
        }
    }

    /** How many of the item the container there holds. */
    private static int held(net.minecraft.server.MinecraftServer minecraft, BlockPos pos, net.minecraft.world.item.Item item)
    {
        return ((net.minecraft.world.Container) minecraft.overworld().getBlockEntity(pos)).countItem(item);
    }

    private static GraftingBenchTile tile(net.minecraft.server.MinecraftServer minecraft, BlockPos pos)
    {
        return (GraftingBenchTile) minecraft.overworld().getBlockEntity(pos);
    }
}
