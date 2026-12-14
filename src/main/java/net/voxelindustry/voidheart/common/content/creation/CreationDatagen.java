package net.voxelindustry.voidheart.common.content.creation;

import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.world.item.Item;
import net.voxelindustry.voidheart.common.content.hoard.CovenantLookModels;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.data.energy.EnergyRecipes;

import java.util.EnumSet;

/**
 * Datagen hand-off for the strands of creation and the Stasis Field, called through EnergyDatagen by each provider. Rerun runDatagen after changing it.
 * The Stasis Field's looks follow the hoard blocks', drawn by .claude/tools/covenant_textures.lua from the plain faces that
 * .claude/tools/creation_textures.lua draws.
 */
public final class CreationDatagen
{
    private CreationDatagen()
    {
    }

    public static void blockModels(BlockModelGenerators generators)
    {
        var topAndSides = EnumSet.complementOf(EnumSet.of(net.minecraft.core.Direction.DOWN));
        CovenantLookModels.generate(generators, CreationContent.STASIS_FIELD, ModelTemplates.CUBE_BOTTOM_TOP, suffix -> new TextureMapping()
                        .put(TextureSlot.SIDE, texture("stasis_field_side" + suffix))
                        .put(TextureSlot.TOP, texture("stasis_field_top" + suffix))
                        .put(TextureSlot.BOTTOM, texture("voidstone_polished")),
                suffix -> CovenantLookModels.bottomTop("stasis_field_side", "stasis_field_top", "voidstone_polished", suffix, true), topAndSides);
    }

    private static Material texture(String path)
    {
        return new Material(CovenantLookModels.block(path));
    }

    public static void itemModels(ItemModelGenerators generators)
    {
        for (Item item : new Item[]{ CreationContent.STRAND_OF_CREATION, CreationContent.INERT_STRAND, CreationContent.CREATION_THREAD, CreationContent.INERT_THREAD })
            generators.generateFlatItem(item, ModelTemplates.FLAT_ITEM);
    }

    /**
     * Nine strands spun into a thread, drinking every essence there is, as a world is made of all of them. The field is seeded with a strand that
     * already came undone, held in memoriam, which keeps, and a pearl to hold the void still round it.
     */
    public static void recipes(EnergyRecipes recipes)
    {
        var strand = CreationContent.STRAND_OF_CREATION;
        recipes.altar("creation_thread", CreationContent.CREATION_THREAD, strand, strand, strand, strand, strand, strand, strand, strand, strand);
        recipes.altar("stasis_field", CreationContent.STASIS_FIELD, CreationContent.INERT_STRAND,
                VoidHeartItems.MEMORIAM_SHARD, VoidHeartItems.MEMORIAM_SHARD, VoidHeartBlocks.MEDIUM_MEMORIAM_BUNDLE, VoidHeartItems.VOID_PEARL,
                VoidHeartBlocks.VOIDSTONE_POLISHED, VoidHeartBlocks.VOIDSTONE_POLISHED, VoidHeartItems.SEETHING_STEEL_INGOT, VoidHeartItems.SEETHING_STEEL_INGOT);
    }

    public static void loot(BlockLootSubProvider loot)
    {
        loot.dropSelf(CreationContent.STASIS_FIELD);
    }
}
