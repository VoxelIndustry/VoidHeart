package net.voxelindustry.voidheart.compat.jade;

import net.voxelindustry.voidheart.common.content.altar.VoidAltarTile;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorBaseTile;
import net.voxelindustry.voidheart.common.content.athanor.AthanorTile;
import net.voxelindustry.voidheart.common.content.athanor.CrucibleTile;
import net.voxelindustry.voidheart.common.content.creation.StasisFieldTile;
import net.voxelindustry.voidheart.common.content.flask.PlacedFlasksTile;
import net.voxelindustry.voidheart.common.content.hoard.HoardCofferTile;
import net.voxelindustry.voidheart.common.content.mausoleum.SarcophagusTile;
import net.voxelindustry.voidheart.common.content.pillar.VoidPillarTile;
import net.voxelindustry.voidheart.common.content.repair.MendingAltarTile;
import net.voxelindustry.voidheart.common.content.rune.GravingTableTile;
import net.voxelindustry.voidheart.common.content.rune.RunePedestalTile;
import net.voxelindustry.voidheart.common.content.sanctum.BlessedCradleTile;
import net.voxelindustry.voidheart.common.content.shatterforge.ShatterForgeTile;
import net.voxelindustry.voidheart.common.energy.fold.ReverseFieldFoldTile;
import net.voxelindustry.voidheart.common.energy.ley.LeyWardTile;
import net.voxelindustry.voidheart.common.energy.storage.CellSocketTile;
import net.voxelindustry.voidheart.common.energy.storage.SocketWallGeometry;
import net.voxelindustry.voidheart.common.energy.storage.SocketWallTile;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;

import java.util.List;
import java.util.stream.IntStream;

/**
 * Every block that holds items Jade can't find by itself.
 */
final class HeldItems
{
    private static final List<HeldItemsProvider<?>> PROVIDERS = List.of(
            HeldItemsProvider.single("void_pillar", VoidPillarTile.class, VoidPillarTile::getStack),
            HeldItemsProvider.single("void_altar", VoidAltarTile.class, VoidAltarTile::getStack),
            HeldItemsProvider.single("rune_pedestal", RunePedestalTile.class, RunePedestalTile::getHeld),
            HeldItemsProvider.single("crucible", CrucibleTile.class, CrucibleTile::getStack),
            // While it has a recipe, the athanor's own lines already show what lies on it
            HeldItemsProvider.single("athanor", AthanorTile.class,
                    athanor -> athanor.getCurrentRecipe() == null ? athanor.getStack() : net.minecraft.world.item.ItemStack.EMPTY),
            HeldItemsProvider.single("shatter_forge", ShatterForgeTile.class, ShatterForgeTile::getStack),
            HeldItemsProvider.single("mending_altar", MendingAltarTile.class, MendingAltarTile::getTool),
            HeldItemsProvider.single("graving_table", GravingTableTile.class, GravingTableTile::laid),
            HeldItemsProvider.single("hoard_coffer", HoardCofferTile.class, HoardCofferTile::getBundle),
            HeldItemsProvider.single("void_armor_base", VoidArmorBaseTile.class, VoidArmorBaseTile::frame),
            HeldItemsProvider.single("blessed_cradle", BlessedCradleTile.class, BlessedCradleTile::getContents),
            // Nothing is told of what a closed sarcophagus holds
            HeldItemsProvider.single("sarcophagus", SarcophagusTile.class,
                    sarcophagus -> sarcophagus.isOpen() ? sarcophagus.getContents() : net.minecraft.world.item.ItemStack.EMPTY),
            HeldItemsProvider.single("cell_socket", CellSocketTile.class, CellSocketTile::getCell),
            new HeldItemsProvider<>("socket_wall", SocketWallTile.class,
                    wall -> IntStream.range(0, SocketWallGeometry.SLOTS).mapToObj(wall::getCell).toList()),
            HeldItemsProvider.single("ley_ward", LeyWardTile.class, LeyWardTile::memory),
            HeldItemsProvider.single("reverse_field_fold", ReverseFieldFoldTile.class, ReverseFieldFoldTile::memory),
            new HeldItemsProvider<>("stasis_field", StasisFieldTile.class, StasisFieldTile::held),
            new HeldItemsProvider<>("placed_flasks", PlacedFlasksTile.class, PlacedFlasksTile::getFlasks));

    private HeldItems()
    {
    }

    static void register(IWailaCommonRegistration registration)
    {
        PROVIDERS.forEach(provider -> registration.registerItemStorage(provider, provider.type()));
    }

    static void registerClient(IWailaClientRegistration registration)
    {
        PROVIDERS.forEach(registration::registerItemStorageClient);
    }
}
