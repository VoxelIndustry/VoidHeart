package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.crystal.BundleSize;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.content.crystal.CrystalKind;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.Glebe;
import net.voxelindustry.voidheart.common.content.glebe.GlebeBalance;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.hoard.HoardCofferTile;
import net.voxelindustry.voidheart.common.content.hoard.HoardContent;
import net.voxelindustry.voidheart.common.content.hoard.PocketHoard;
import net.voxelindustry.voidheart.common.content.works.OfficiantTile;
import net.voxelindustry.voidheart.common.content.works.StationKind;
import net.voxelindustry.voidheart.common.content.works.WorksContent;
import net.voxelindustry.voidheart.common.content.works.WorksState;
import net.voxelindustry.voidheart.common.energy.creative.CreativeEnergyContent;
import net.voxelindustry.voidheart.common.world.VoidPocketState;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * An Officiant under a Trellis gathers for the works: ordered Glebe Fruit and Sap, it picks them from the ripe cells within the Trellis's reach into the
 * hoard, spending a glass bottle for each sap, and the cells it picked go back to grown. A ripe cell past the Trellis's reach is left alone.
 */
public class OfficiantGlebeClientTest implements FabricClientGameTest
{
    private static final int      CELL    = FLAT_FEET;
    private static final BlockPos HAND    = new BlockPos(0, CELL, 0);
    private static final BlockPos TRELLIS = HAND.above();
    private static final BlockPos FRUIT   = new BlockPos(3, CELL, 3);
    private static final BlockPos FRUIT_2 = new BlockPos(3, CELL, -3);
    private static final BlockPos SAP     = new BlockPos(-3, CELL, 3);
    // Past the Trellis's reach of 8
    private static final BlockPos FAR     = new BlockPos(12, CELL, 0);

    private static final Genome FRUIT_STRAIN = Genome.pure(Allele.CARPET, Allele.SESSILE, Allele.LIGHT, Allele.FRUIT, Allele.INERT, Allele.YIELDS, Allele.FIXED);
    private static final Genome SAP_STRAIN   = Genome.pure(Allele.CARPET, Allele.SESSILE, Allele.LIGHT, Allele.SAP, Allele.INERT, Allele.YIELDS, Allele.FIXED);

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
                freezeTime(server, "noon");
                server.runCommand("gamemode creative @a");
                server.runCommand("gamerule random_tick_speed 0");
                tpFlying(server, 0.5, CELL + 6, -6.5);
                server.runCommand("fill -12 " + FLAT_GROUND + " -12 16 " + FLAT_GROUND + " 12 grass_block");
                server.runCommand("fill -12 " + CELL + " -12 16 " + (CELL + 4) + " 12 air");
                server.runOnServer(minecraft ->
                {
                    var knowledge = knowledge(minecraft);
                    knowledge.grant(GlebeContent.FIRST_FURROW);
                    knowledge.grant(id("grafting"));
                    knowledge.grant(id("lammas"));
                });
                server.runOnServer(OfficiantGlebeClientTest::build);
                server.runOnServer(minecraft ->
                {
                    var level = minecraft.overworld();
                    var owner = player(minecraft).getUUID();
                    for (var at : new BlockPos[] { FRUIT, FRUIT_2, SAP, FAR })
                        GlebeState.get(level).plant(level, at == SAP ? SAP_STRAIN : FRUIT_STRAIN, at, owner);
                });
                server.runCommand("voidheart glebe grow " + (GlebeBalance.RIPE_STEPS + 2));
                context.waitTicks(20);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

                int ripe = server.computeOnServer(minecraft -> ripeCells(minecraft, FRUIT) + ripeCells(minecraft, FRUIT_2) + ripeCells(minecraft, SAP));
                expect(ripe >= 3, "too few cells ripened round the Trellis: " + ripe);
                // Only folds this gathering opens may answer the check below
                context.runOnClient(minecraft -> net.voxelindustry.voidheart.client.render.OfficiantFoldRender.clear());
                server.runOnServer(minecraft ->
                {
                    var tile = (OfficiantTile) minecraft.overworld().getBlockEntity(HAND);
                    expect(tile.stationKind() == StationKind.GLEBE, "An Officiant under a Trellis should serve it, serves " + tile.stationKind());
                    hoard(minecraft).insert(ItemVariant.of(Items.GLASS_BOTTLE), 4);
                    var fruit = WorksContent.order(minecraft, player(minecraft).getUUID(), ItemVariant.of(GlebeContent.GLEBE_FRUIT), 2).plan();
                    expect(fruit.isComplete(), "Glebe Fruit planned " + fruit.tasks() + ", lacking " + fruit.lacking());
                    var sap = WorksContent.order(minecraft, player(minecraft).getUUID(), ItemVariant.of(GlebeContent.GLEBE_SAP), 1).plan();
                    expect(sap.isComplete(), "Glebe Sap planned " + sap.tasks() + ", lacking " + sap.lacking());
                });
                var farBefore = server.computeOnServer(minecraft -> ripePositions(minecraft, FAR));
                var nearBefore = server.computeOnServer(minecraft ->
                {
                    var near = ripePositions(minecraft, FRUIT);
                    near.addAll(ripePositions(minecraft, FRUIT_2));
                    near.addAll(ripePositions(minecraft, SAP));
                    return near;
                });
                expect(!farBefore.isEmpty(), "No cell ripened past the Trellis's reach, so nothing shows the Officiant leaves them be");

                hideGui(context, true);
                aimFrom(context, server, 0.5, CELL + 4, -5.5, 0.5, CELL + 0.5, 2.5, 4);
                waitFor(context, server, 600, "The Officiant never gathered a fruit", minecraft -> held(minecraft, GlebeContent.GLEBE_FRUIT) > 0);
                // The fold knelt to the cell it took from, not the Trellis
                waitForClient(context, 40, "The gathering's fold never opened over a cell, folds at " + "the recent positions",
                        minecraft -> net.voxelindustry.voidheart.client.render.OfficiantFoldRender.recent().stream()
                                .anyMatch(pos -> pos.getY() == CELL && Math.max(Math.abs(pos.getX()), Math.abs(pos.getZ())) >= 2));
                context.takeScreenshot("officiant-glebe-gathering");
                waitFor(context, server, 2000, () -> "The Officiant gathered " + held(server, GlebeContent.GLEBE_FRUIT) + " fruit and "
                                                     + held(server, GlebeContent.GLEBE_SAP) + " sap", minecraft ->
                        held(minecraft, GlebeContent.GLEBE_FRUIT) >= 2 && held(minecraft, GlebeContent.GLEBE_SAP) >= 1);
                waitFor(context, server, 200, "The orders are still queued", minecraft -> WorksState.get(minecraft).of(player(minecraft).getUUID()).jobs().isEmpty());
                hideGui(context, false);

                server.runOnServer(minecraft ->
                {
                    expect(held(minecraft, GlebeContent.GLEBE_FRUIT) == 2 && held(minecraft, GlebeContent.GLEBE_SAP) == 1,
                            "Expected 2 fruit and 1 sap, the hoard holds " + held(minecraft, GlebeContent.GLEBE_FRUIT) + " and " + held(minecraft, GlebeContent.GLEBE_SAP));
                    expect(held(minecraft, Items.GLASS_BOTTLE) == 3, "The sap should take one bottle, " + held(minecraft, Items.GLASS_BOTTLE) + " are left");
                    // Cells past the reach go on ripening by themselves, but a pick would take one that was ripe back to an earlier stage
                    var farAfter = ripePositions(minecraft, FAR);
                    expect(farAfter.containsAll(farBefore), "The Officiant picked a cell past the Trellis's reach");
                    // Each pick takes its cell back to grown, and none ripens again before the test ends
                    var glebe = GlebeState.get(minecraft.overworld()).glebe();
                    long picked = nearBefore.stream().filter(position -> glebe.cell(position).stage() != Glebe.Stage.RIPE).count();
                    expect(picked == 3, "Two fruit and a sap should pick three cells, picked " + picked);
                    expect(nearBefore.stream().allMatch(position -> glebe.cell(position).stage() != Glebe.Stage.SPROUT),
                            "A picked cell should go back to grown, not to a sprout");
                });
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void build(MinecraftServer minecraft)
    {
        var level = minecraft.overworld();
        var owner = player(minecraft).getUUID();
        level.setBlockAndUpdate(HAND.below(), CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState());
        level.setBlockAndUpdate(HAND, WorksContent.OFFICIANT.defaultBlockState());
        ((OfficiantTile) level.getBlockEntity(HAND)).setOwner(owner);
        level.setBlockAndUpdate(TRELLIS, GlebeContent.TRELLIS.defaultBlockState());
        GlebeState.get(level).setTrellis(TRELLIS, owner);

        var pockets = VoidPocketState.getVoidPocketState(level);
        var voidLevel = minecraft.getLevel(VoidHeart.VOID_WORLD_KEY);
        pockets.createPocket(voidLevel, owner);
        var coffer = pockets.getHeartData(owner).pocketPos().offset(3, 0, 3);
        voidLevel.setBlockAndUpdate(coffer, HoardContent.HOARD_COFFER.defaultBlockState());
        ((HoardCofferTile) voidLevel.getBlockEntity(coffer)).setBundle(new ItemStack(CrystalBundles.bundle(CrystalKind.RUBRUM, BundleSize.LARGE)));
    }

    /** Where the ripe cells of the planting standing at a position are. */
    private static java.util.Set<Long> ripePositions(MinecraftServer minecraft, BlockPos planted)
    {
        var glebe = GlebeState.get(minecraft.overworld()).glebe();
        var cell = glebe.cell(planted.asLong());
        var planting = cell == null ? null : glebe.planting(cell.planting());
        var ripe = new java.util.HashSet<Long>();
        if (planting != null)
            for (long position : planting.cells())
                if (glebe.cell(position).stage() == Glebe.Stage.RIPE)
                    ripe.add(position);
        return ripe;
    }

    /** Ripe cells of the planting standing at a position. */
    private static int ripeCells(MinecraftServer minecraft, BlockPos planted)
    {
        var glebe = GlebeState.get(minecraft.overworld()).glebe();
        var cell = glebe.cell(planted.asLong());
        var planting = cell == null ? null : glebe.planting(cell.planting());
        if (planting == null)
            return 0;
        int ripe = 0;
        for (long position : planting.cells())
            if (glebe.cell(position).stage() == Glebe.Stage.RIPE)
                ripe++;
        return ripe;
    }

    private static PocketHoard.Hoard hoard(MinecraftServer minecraft)
    {
        return PocketHoard.get(minecraft).of(player(minecraft).getUUID());
    }

    private static long held(MinecraftServer minecraft, ItemLike item)
    {
        return hoard(minecraft).count(ItemVariant.of(item));
    }

    private static long held(TestServerContext server, ItemLike item)
    {
        return server.computeOnServer(minecraft -> held(minecraft, item));
    }
}
