package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.athanor.AthanorTile;
import net.voxelindustry.voidheart.common.content.athanor.CrucibleTile;
import net.voxelindustry.voidheart.common.content.crystal.BundleSize;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.content.crystal.CrystalKind;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.RavenousStorageTile;
import net.voxelindustry.voidheart.common.content.hoard.HoardCofferTile;
import net.voxelindustry.voidheart.common.content.hoard.HoardContent;
import net.voxelindustry.voidheart.common.content.hoard.PocketHoard;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.works.OfficiantTile;
import net.voxelindustry.voidheart.common.content.works.StationKind;
import net.voxelindustry.voidheart.common.content.works.WorksContent;
import net.voxelindustry.voidheart.common.content.works.WorksState;
import net.voxelindustry.voidheart.common.energy.creative.CreativeEnergyContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.VoidPocketState;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * An Officiant under an athanor's aspect intake brews an order of searing oil from the hoard: a crucible is laid for each reagent, the bottle last, the
 * first brew drinks its fiery essence out of the hoard's reserve, the second, the reserve spent, from a storage the intake's relay reaches, and each
 * brew's oil goes back to the hoard. A stray item left in a crucible goes to the hoard rather than into a brew.
 */
public class OfficiantAthanorClientTest implements FabricClientGameTest
{
    private static final int      GROUND_Y  = -60;
    private static final BlockPos OFFICIANT = new BlockPos(0, GROUND_Y, 0);
    private static final BlockPos INTAKE    = OFFICIANT.above();
    private static final BlockPos CORE      = INTAKE.above();
    private static final BlockPos ALEMBIC   = CORE.above();
    private static final BlockPos EAST      = CORE.east();
    private static final BlockPos WEST      = CORE.west();
    // On the diagonal, so nothing stands between the relay and the intake
    private static final BlockPos RELAY     = new BlockPos(-3, GROUND_Y + 1, -3);
    private static final BlockPos STORAGE   = new BlockPos(-5, GROUND_Y + 1, -3);
    private static final int      ORDERED   = 2;
    private static final int      STORED    = 2000;
    private static final int      FIERY     = 500;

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
            server.runOnServer(OfficiantAthanorClientTest::build);
            context.waitTicks(20);
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            context.getInput().pressKey(InputConstants.KEY_F1);

            server.runOnServer(minecraft ->
            {
                var officiant = (OfficiantTile) minecraft.overworld().getBlockEntity(OFFICIANT);
                expect(officiant.stationKind() == StationKind.ATHANOR, "An Officiant under the intake should serve the athanor, serves " + officiant.stationKind());
                // A player's stray reagent in a crucible
                crucible(minecraft, EAST).setStack(new ItemStack(Items.GUNPOWDER));
                var hoard = hoard(minecraft);
                hoard.insert(ItemVariant.of(Items.GLASS_BOTTLE), ORDERED);
                hoard.insert(ItemVariant.of(Items.SULFUR), ORDERED);
                hoard.insert(ItemVariant.of(VoidHeartItems.QUICKSILVER), ORDERED);
                // One brew's worth in the reserve, so the second has to draw on the storage
                hoard.restoreEssence(EssenceRegistry.FIERY, FIERY);
                var plan = WorksContent.order(minecraft, player(minecraft).getUUID(), ItemVariant.of(VoidHeartItems.SEARING_OIL), ORDERED).plan();
                expect(plan.isComplete(), "The searing oil planned " + plan.tasks() + ", lacking " + plan.lacking());
            });

            waitFor(context, server, 600, "The Officiant never started a brew", minecraft -> athanor(minecraft).isBrewing());
            server.runOnServer(minecraft ->
            {
                expect(athanor(minecraft).getTicket() != null, "The brew should be the Officiant's");
                expect(held(minecraft, Items.GUNPOWDER) == 1, "The stray gunpowder should go to the hoard, holds " + held(minecraft, Items.GUNPOWDER));
            });
            aimFrom(context, server, 0.5, GROUND_Y, -3.5, 0.5, CORE.getY() + 0.5, 0.5, 10);
            context.takeScreenshot("officiant-athanor-brewing");

            waitFor(context, server, 3000, () -> "The Officiant's athanor made no " + ORDERED + " searing oils", minecraft ->
                    held(minecraft, VoidHeartItems.SEARING_OIL) >= ORDERED);
            waitFor(context, server, 60, "The order is still queued", minecraft -> WorksState.get(minecraft).of(player(minecraft).getUUID()).jobs().isEmpty());
            server.runOnServer(minecraft ->
            {
                expect(held(minecraft, VoidHeartItems.SEARING_OIL) == ORDERED, "Expected exactly " + ORDERED + " searing oils, got "
                        + held(minecraft, VoidHeartItems.SEARING_OIL));
                for (var used : new ItemLike[] { Items.GLASS_BOTTLE, Items.SULFUR, VoidHeartItems.QUICKSILVER })
                    expect(held(minecraft, used) == 0, "The hoard still holds " + held(minecraft, used) + " " + used);
                expect(athanor(minecraft).getStack().isEmpty() && athanor(minecraft).getTicket() == null, "The athanor should be left empty and free");
                int left = storage(minecraft).amountOf(EssenceRegistry.FIERY);
                expect(left == STORED - (ORDERED - 1) * FIERY, "The reserve should pay one brew's " + FIERY + " fiery and the storage the other, the storage holds " + left);
                var reserve = hoard(minecraft).reserve().amountOf(EssenceRegistry.FIERY);
                expect(reserve == 0, "The first brew should drink the hoard's reserve, which holds " + reserve);
            });

            // The crucible's outline follows its model: foot, walls round the open bowl, and band
            context.getInput().pressKey(InputConstants.KEY_F1);
            aimFrom(context, server, EAST.getX() + 1.6, GROUND_Y + 0.9, EAST.getZ() - 1.2, EAST.getX() + 0.5, EAST.getY() + 0.3, EAST.getZ() + 0.5, 10);
            context.takeScreenshot("officiant-athanor-crucible-outline");
        }
    }

    private static void build(MinecraftServer minecraft)
    {
        var level = minecraft.overworld();
        var owner = player(minecraft).getUUID();
        Knowledge.of(minecraft, owner).grant(Identifier.fromNamespaceAndPath("voidheart", "sulfur_rite"));

        // Under the ground, it powers the brews and the Officiant
        level.setBlockAndUpdate(OFFICIANT.below(), CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState());
        level.setBlockAndUpdate(OFFICIANT, WorksContent.OFFICIANT.defaultBlockState());
        level.setBlockAndUpdate(INTAKE, VoidHeartBlocks.ASPECT_INTAKE.defaultBlockState());
        level.setBlockAndUpdate(CORE, VoidHeartBlocks.ATHANOR.defaultBlockState());
        level.setBlockAndUpdate(ALEMBIC, VoidHeartBlocks.ALEMBIC.defaultBlockState());
        for (var crucible : new BlockPos[] { EAST, WEST })
        {
            level.setBlockAndUpdate(crucible.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(crucible, VoidHeartBlocks.CRUCIBLE.defaultBlockState());
        }
        level.setBlockAndUpdate(RELAY, VoidHeartBlocks.RAVENOUS_RELAY.defaultBlockState());
        level.setBlockAndUpdate(STORAGE, VoidHeartBlocks.RAVENOUS_STORAGE.defaultBlockState());
        storage(minecraft).receive(EssenceRegistry.FIERY, STORED);

        // A pocket with a coffer, whose owner the Officiant works for
        var pockets = VoidPocketState.getVoidPocketState(level);
        var voidLevel = minecraft.getLevel(VoidHeart.VOID_WORLD_KEY);
        pockets.createPocket(voidLevel, owner);
        var coffer = pockets.getHeartData(owner).pocketPos().offset(3, 0, 3);
        voidLevel.setBlockAndUpdate(coffer, HoardContent.HOARD_COFFER.defaultBlockState());
        ((HoardCofferTile) voidLevel.getBlockEntity(coffer)).setBundle(new ItemStack(CrystalBundles.bundle(CrystalKind.MEMORIAM, BundleSize.LARGE)));
        ((OfficiantTile) level.getBlockEntity(OFFICIANT)).setOwner(owner);
    }

    private static PocketHoard.Hoard hoard(MinecraftServer minecraft)
    {
        return PocketHoard.get(minecraft).of(player(minecraft).getUUID());
    }

    private static long held(MinecraftServer minecraft, ItemLike item)
    {
        return hoard(minecraft).count(ItemVariant.of(item));
    }

    private static AthanorTile athanor(MinecraftServer minecraft)
    {
        return (AthanorTile) minecraft.overworld().getBlockEntity(CORE);
    }

    private static CrucibleTile crucible(MinecraftServer minecraft, BlockPos pos)
    {
        return (CrucibleTile) minecraft.overworld().getBlockEntity(pos);
    }

    private static RavenousStorageTile storage(MinecraftServer minecraft)
    {
        return (RavenousStorageTile) minecraft.overworld().getBlockEntity(STORAGE);
    }
}
