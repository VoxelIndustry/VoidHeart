package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.crystal.BundleSize;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.content.crystal.CrystalKind;
import net.voxelindustry.voidheart.common.content.hoard.HoardCofferTile;
import net.voxelindustry.voidheart.common.content.hoard.HoardContent;
import net.voxelindustry.voidheart.common.content.hoard.PocketHoard;
import net.voxelindustry.voidheart.common.content.works.OfficiantTile;
import net.voxelindustry.voidheart.common.content.works.SetAside;
import net.voxelindustry.voidheart.common.content.works.StationKind;
import net.voxelindustry.voidheart.common.content.works.WorksCatalogues;
import net.voxelindustry.voidheart.common.content.works.WorksContent;
import net.voxelindustry.voidheart.common.content.works.WorksPlan;
import net.voxelindustry.voidheart.common.content.works.WorksState;
import net.voxelindustry.voidheart.common.energy.creative.CreativeEnergyContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.world.VoidPocketState;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * An Officiant under a stonecutter cuts a batch of stone from the hoard. Stairs are made both at a crafting table, six blocks for four, and at the
 * stonecutter, one for one: the planner picks the table, and once the owner sets the table's way aside the order is cut at the stonecutter instead,
 * spending a block per stair. A way set aside stays aside: with both aside the stairs go lacking, and bringing one back brings only the last.
 */
public class OfficiantStonecutterClientTest implements FabricClientGameTest
{
    private static final int      GROUND_Y    = -60;
    private static final BlockPos CUTTER_HAND = new BlockPos(0, GROUND_Y, 0);
    private static final BlockPos CUTTER      = CUTTER_HAND.above();
    private static final BlockPos TABLE_HAND  = new BlockPos(4, GROUND_Y, 0);
    private static final BlockPos TABLE       = TABLE_HAND.above();
    private static final String   TABLE_WAY   = "voidheart:abyssal_rock_stairs";
    private static final String   CUT_WAY     = "voidheart:abyssal_rock_stairs_from_abyssal_rock_stonecutting";
    private static final int      ORDERED     = 12;
    private static final int      ROCK        = 32;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("time set noon");
            server.runCommand("gamerule advance_time false");
            server.runCommand("gamemode creative @a");
            server.runOnServer(OfficiantStonecutterClientTest::build);
            context.waitTicks(20);
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            context.getInput().pressKey(InputConstants.KEY_F1);

            var stairs = ItemVariant.of(VoidHeartBlocks.ABYSSAL_ROCK_STAIRS);
            server.runOnServer(minecraft ->
            {
                var owner = player(minecraft).getUUID();
                var cutter = (OfficiantTile) minecraft.overworld().getBlockEntity(CUTTER_HAND);
                expect(cutter.stationKind() == StationKind.STONECUTTER, "An Officiant under a stonecutter should serve it, serves " + cutter.stationKind());
                hoard(minecraft).insert(ItemVariant.of(VoidHeartBlocks.ABYSSAL_ROCK), ROCK);

                var catalogue = WorksCatalogues.of(minecraft, owner, hoard(minecraft));
                var ways = catalogue.waysFor(stairs);
                expect(ways.ids().contains(TABLE_WAY) && ways.ids().contains(CUT_WAY) && ways.isChoice(), "Stairs should be made two ways, got " + ways.ids());
                var plan = WorksPlan.plan(catalogue.lookup(), hoard(minecraft).view(), stairs, ORDERED);
                expect(TABLE_WAY.equals(plan.nodes().get(stairs).recipe().id()), "With nothing set aside the plan should take the table, took "
                        + plan.nodes().get(stairs).recipe().id());

                // As a right click on the stairs in the Reckoning's plan does
                var works = WorksState.get(minecraft).owner(owner);
                setAside(minecraft, SetAside.setAside(ways.ids(), works.setAside(), TABLE_WAY));

                var ordered = WorksContent.order(minecraft, owner, stairs, ORDERED).plan();
                expect(ordered.isComplete(), "The stairs planned " + ordered.tasks() + ", lacking " + ordered.lacking());
                expect(CUT_WAY.equals(ordered.nodes().get(stairs).recipe().id()), "With the table set aside the plan should cut, took "
                        + ordered.nodes().get(stairs).recipe().id());
            });

            aimFrom(context, server, 0.5, GROUND_Y + 1, -2.5, 0.5, CUTTER.getY() + 0.6, 0.5, 4);
            waitFor(context, server, 600, "The Officiant never cut a stair", minecraft -> held(minecraft, VoidHeartBlocks.ABYSSAL_ROCK_STAIRS) > 0);
            context.takeScreenshot("officiant-stonecutter-cutting");

            waitFor(context, server, 2000, () -> "The stonecutter made no " + ORDERED + " stairs", minecraft ->
                    held(minecraft, VoidHeartBlocks.ABYSSAL_ROCK_STAIRS) >= ORDERED);
            waitFor(context, server, 100, "The order is still queued", minecraft -> WorksState.get(minecraft).of(player(minecraft).getUUID()).jobs().isEmpty());
            server.runOnServer(minecraft ->
            {
                expect(held(minecraft, VoidHeartBlocks.ABYSSAL_ROCK_STAIRS) == ORDERED, "Expected exactly " + ORDERED + " stairs, got "
                        + held(minecraft, VoidHeartBlocks.ABYSSAL_ROCK_STAIRS));
                expect(held(minecraft, VoidHeartBlocks.ABYSSAL_ROCK) == ROCK - ORDERED, "Each stair should take one block, the hoard holds "
                        + held(minecraft, VoidHeartBlocks.ABYSSAL_ROCK));

                // Setting the last way aside leaves the stairs lacking rather than falling back on the table
                var owner = player(minecraft).getUUID();
                var works = WorksState.get(minecraft).owner(owner);
                var ways = WorksCatalogues.of(minecraft, owner, hoard(minecraft)).waysFor(stairs);
                setAside(minecraft, SetAside.setAside(ways.ids(), works.setAside(), CUT_WAY));
                var catalogue = WorksCatalogues.of(minecraft, owner, hoard(minecraft));
                expect(catalogue.outputs().contains(stairs), "Stairs with every way set aside should still be offered, so their ways can be brought back");
                var lacking = WorksPlan.plan(catalogue.lookup(), hoard(minecraft).view(), stairs, 4);
                expect(lacking.lacking().getOrDefault(stairs, 0L) == 4, "With both ways aside the stairs should be lacking, planned " + lacking.tasks());

                // Bringing a way back brings the one set aside last, the cut, and the table stays aside
                setAside(minecraft, SetAside.bringBack(ways.ids(), works.setAside()));
                var back = WorksCatalogues.of(minecraft, owner, hoard(minecraft));
                var plan = WorksPlan.plan(back.lookup(), hoard(minecraft).view(), stairs, 4);
                expect(CUT_WAY.equals(plan.nodes().get(stairs).recipe().id()), "The cut should be back and the table still aside, took "
                        + plan.nodes().get(stairs).recipe().id());
                expect(back.waysFor(stairs).setAside().stream().map(aside -> aside.id()).toList().equals(java.util.List.of(TABLE_WAY)),
                        "Only the table should stay aside, aside " + back.waysFor(stairs).setAside());
            });
            context.getInput().pressKey(InputConstants.KEY_F1);
        }
    }

    private static void build(MinecraftServer minecraft)
    {
        var level = minecraft.overworld();
        var owner = player(minecraft).getUUID();
        for (var hand : new BlockPos[] { CUTTER_HAND, TABLE_HAND })
        {
            level.setBlockAndUpdate(hand.below(), CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState());
            level.setBlockAndUpdate(hand, WorksContent.OFFICIANT.defaultBlockState());
            ((OfficiantTile) level.getBlockEntity(hand)).setOwner(owner);
        }
        level.setBlockAndUpdate(CUTTER, Blocks.STONECUTTER.defaultBlockState());
        level.setBlockAndUpdate(TABLE, Blocks.CRAFTING_TABLE.defaultBlockState());

        var pockets = VoidPocketState.getVoidPocketState(level);
        var voidLevel = minecraft.getLevel(VoidHeart.VOID_WORLD_KEY);
        pockets.createPocket(voidLevel, owner);
        var coffer = pockets.getHeartData(owner).pocketPos().offset(3, 0, 3);
        voidLevel.setBlockAndUpdate(coffer, HoardContent.HOARD_COFFER.defaultBlockState());
        ((HoardCofferTile) voidLevel.getBlockEntity(coffer)).setBundle(new ItemStack(CrystalBundles.bundle(CrystalKind.RUBRUM, BundleSize.LARGE)));
    }

    private static void setAside(MinecraftServer minecraft, java.util.Set<String> ids)
    {
        var works = WorksState.get(minecraft).owner(player(minecraft).getUUID());
        works.setAside().clear();
        works.setAside().addAll(ids);
        WorksState.get(minecraft).setDirty();
    }

    private static PocketHoard.Hoard hoard(MinecraftServer minecraft)
    {
        return PocketHoard.get(minecraft).of(player(minecraft).getUUID());
    }

    private static long held(MinecraftServer minecraft, ItemLike item)
    {
        return hoard(minecraft).count(ItemVariant.of(item));
    }
}
