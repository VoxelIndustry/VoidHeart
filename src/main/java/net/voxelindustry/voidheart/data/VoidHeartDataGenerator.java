package net.voxelindustry.voidheart.data;

import net.fabricmc.fabric.api.datagen.v1.DataGeneratorEntrypoint;
import net.fabricmc.fabric.api.datagen.v1.FabricDataGenerator;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.BlockFamilies;
import net.minecraft.data.BlockFamily;
import net.voxelindustry.voidheart.common.content.monastery.MonasteryContent;
import net.voxelindustry.voidheart.common.content.rime.RimeContent;
import net.voxelindustry.voidheart.common.content.saltpits.SaltPitsContent;
import net.voxelindustry.voidheart.common.content.theatre.TheatreContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.data.provider.AdvancementsProvider;
import net.voxelindustry.voidheart.data.provider.BlockLootsProvider;
import net.voxelindustry.voidheart.data.provider.BlockTagsProvider;
import net.voxelindustry.voidheart.data.provider.EntityTypeTagsProvider;
import net.voxelindustry.voidheart.data.provider.ModelsProvider;
import net.voxelindustry.voidheart.data.provider.RecipesProvider;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

public class VoidHeartDataGenerator implements DataGeneratorEntrypoint
{
    @Override
    public void onInitializeDataGenerator(FabricDataGenerator generator)
    {
        BlockFamilies.familyBuilder(VoidHeartBlocks.RAVENOUS_GOLD_BLOCK)
                .cut(VoidHeartBlocks.CUT_RAVENOUS_GOLD)
                .getFamily();
        BlockFamilies.familyBuilder(VoidHeartBlocks.CUT_RAVENOUS_GOLD)
                .stairs(VoidHeartBlocks.CUT_RAVENOUS_GOLD_STAIRS)
                .slab(VoidHeartBlocks.CUT_RAVENOUS_GOLD_SLAB)
                .wall(VoidHeartBlocks.CUT_RAVENOUS_GOLD_WALL)
                .getFamily();

        BlockFamilies.familyBuilder(VoidHeartBlocks.ARROGANT_IRON_BLOCK)
                .cut(VoidHeartBlocks.CUT_ARROGANT_IRON)
                .getFamily();
        BlockFamilies.familyBuilder(VoidHeartBlocks.CUT_ARROGANT_IRON)
                .stairs(VoidHeartBlocks.CUT_ARROGANT_IRON_STAIRS)
                .slab(VoidHeartBlocks.CUT_ARROGANT_IRON_SLAB)
                .wall(VoidHeartBlocks.CUT_ARROGANT_IRON_WALL)
                .getFamily();

        BlockFamilies.familyBuilder(VoidHeartBlocks.SEETHING_STEEL_BLOCK)
                .cut(VoidHeartBlocks.CUT_SEETHING_STEEL)
                .getFamily();
        BlockFamilies.familyBuilder(VoidHeartBlocks.CUT_SEETHING_STEEL)
                .stairs(VoidHeartBlocks.CUT_SEETHING_STEEL_STAIRS)
                .slab(VoidHeartBlocks.CUT_SEETHING_STEEL_SLAB)
                .wall(VoidHeartBlocks.CUT_SEETHING_STEEL_WALL)
                .getFamily();

        BlockFamilies.familyBuilder(VoidHeartBlocks.COVETOUS_COPPER_BLOCK)
                .cut(VoidHeartBlocks.CUT_COVETOUS_COPPER)
                .getFamily();
        BlockFamilies.familyBuilder(VoidHeartBlocks.CUT_COVETOUS_COPPER)
                .stairs(VoidHeartBlocks.CUT_COVETOUS_COPPER_STAIRS)
                .slab(VoidHeartBlocks.CUT_COVETOUS_COPPER_SLAB)
                .wall(VoidHeartBlocks.CUT_COVETOUS_COPPER_WALL)
                .getFamily();

        BlockFamilies.familyBuilder(VoidHeartBlocks.LISTLESS_LEAD_BLOCK)
                .cut(VoidHeartBlocks.CUT_LISTLESS_LEAD)
                .getFamily();
        BlockFamilies.familyBuilder(VoidHeartBlocks.CUT_LISTLESS_LEAD)
                .stairs(VoidHeartBlocks.CUT_LISTLESS_LEAD_STAIRS)
                .slab(VoidHeartBlocks.CUT_LISTLESS_LEAD_SLAB)
                .wall(VoidHeartBlocks.CUT_LISTLESS_LEAD_WALL)
                .getFamily();

        BlockFamilies.familyBuilder(RimeContent.RIME_STONE_BRICKS)
                .stairs(RimeContent.RIME_STONE_BRICKS_STAIRS)
                .slab(RimeContent.RIME_STONE_BRICKS_SLAB)
                .wall(RimeContent.RIME_STONE_BRICKS_WALL)
                .cracked(RimeContent.CRACKED_RIME_STONE_BRICKS)
                .getFamily();

        // Its rock is laid in several drawings at random, so MonasteryModels draws the family itself
        BlockFamilies.familyBuilder(MonasteryContent.PILLAR_ROCK)
                .stairs(MonasteryContent.PILLAR_ROCK_STAIRS)
                .slab(MonasteryContent.PILLAR_ROCK_SLAB)
                .wall(MonasteryContent.PILLAR_ROCK_WALL)
                .dontGenerateModel()
                .getFamily();
        BlockFamilies.familyBuilder(MonasteryContent.ROOF_TILES)
                .stairs(MonasteryContent.ROOF_TILE_STAIRS)
                .slab(MonasteryContent.ROOF_TILE_SLAB)
                .getFamily();
        BlockFamilies.familyBuilder(MonasteryContent.GALLERY_PLANKS)
                .fence(MonasteryContent.GALLERY_FENCE)
                .getFamily();
        BlockFamilies.familyBuilder(SaltPitsContent.SALT_BRICKS)
                .stairs(SaltPitsContent.SALT_BRICK_STAIRS)
                .slab(SaltPitsContent.SALT_BRICK_SLAB)
                .wall(SaltPitsContent.SALT_BRICK_WALL)
                .dontGenerateModel()
                .getFamily();

        // Its bricks are laid in several drawings at random, so GeodeModels draws the family itself
        BlockFamilies.familyBuilder(net.voxelindustry.voidheart.common.content.geode.GeodeContent.NOUVEAU_STONE_BRICKS)
                .stairs(net.voxelindustry.voidheart.common.content.geode.GeodeContent.NOUVEAU_STONE_BRICK_STAIRS)
                .slab(net.voxelindustry.voidheart.common.content.geode.GeodeContent.NOUVEAU_STONE_BRICK_SLAB)
                .wall(net.voxelindustry.voidheart.common.content.geode.GeodeContent.NOUVEAU_STONE_BRICK_WALL)
                .dontGenerateModel()
                .getFamily();

        BlockFamilies.familyBuilder(VoidHeartBlocks.ABYSSAL_ROCK)
                .stairs(VoidHeartBlocks.ABYSSAL_ROCK_STAIRS)
                .slab(VoidHeartBlocks.ABYSSAL_ROCK_SLAB)
                .wall(VoidHeartBlocks.ABYSSAL_ROCK_WALL)
                .getFamily();

        BlockFamilies.familyBuilder(VoidHeartBlocks.SUN_SANDSTONE)
                .stairs(VoidHeartBlocks.SUN_SANDSTONE_STAIRS)
                .slab(VoidHeartBlocks.SUN_SANDSTONE_SLAB)
                .wall(VoidHeartBlocks.SUN_SANDSTONE_WALL)
                .getFamily();
        // Its bricks are laid in several drawings at random, so GlassedModels draws the family itself
        BlockFamilies.familyBuilder(VoidHeartBlocks.SUN_SANDSTONE_BRICKS)
                .stairs(VoidHeartBlocks.SUN_SANDSTONE_BRICK_STAIRS)
                .slab(VoidHeartBlocks.SUN_SANDSTONE_BRICK_SLAB)
                .wall(VoidHeartBlocks.SUN_SANDSTONE_BRICK_WALL)
                .dontGenerateModel()
                .getFamily();

        // The theatre's plaster, boards and marble come in several drawings at random, so TheatreModels draws their families itself
        BlockFamilies.familyBuilder(TheatreContent.THEATRE_PLASTER)
                .stairs(TheatreContent.THEATRE_PLASTER_STAIRS)
                .slab(TheatreContent.THEATRE_PLASTER_SLAB)
                .wall(TheatreContent.THEATRE_PLASTER_WALL)
                .dontGenerateModel()
                .getFamily();
        BlockFamilies.familyBuilder(TheatreContent.STAGE_BOARDS)
                .stairs(TheatreContent.STAGE_BOARD_STAIRS)
                .slab(TheatreContent.STAGE_BOARD_SLAB)
                .dontGenerateModel()
                .getFamily();
        BlockFamilies.familyBuilder(TheatreContent.THEATRE_MARBLE)
                .stairs(TheatreContent.THEATRE_MARBLE_STAIRS)
                .slab(TheatreContent.THEATRE_MARBLE_SLAB)
                .dontGenerateModel()
                .getFamily();

        BlockFamilies.familyBuilder(VoidHeartBlocks.VOIDSTONE)
                .polished(VoidHeartBlocks.VOIDSTONE_POLISHED)
                .stairs(VoidHeartBlocks.VOIDSTONE_STAIRS)
                .slab(VoidHeartBlocks.VOIDSTONE_SLAB)
                .wall(VoidHeartBlocks.VOIDSTONE_WALL)
                .getFamily();

        BlockFamilies.familyBuilder(VoidHeartBlocks.VOIDSTONE_POLISHED)
                .slab(VoidHeartBlocks.VOIDSTONE_POLISHED_SLAB)
                .stairs(VoidHeartBlocks.VOIDSTONE_POLISHED_STAIRS)
                .wall(VoidHeartBlocks.VOIDSTONE_POLISHED_WALL)
                .getFamily();

        BlockFamilies.familyBuilder(VoidHeartBlocks.VOIDSTONE_BRICKS)
                .stairs(VoidHeartBlocks.VOIDSTONE_BRICKS_STAIRS)
                .slab(VoidHeartBlocks.VOIDSTONE_BRICKS_SLAB)
                .wall(VoidHeartBlocks.VOIDSTONE_BRICKS_WALL)
                .getFamily();

        BlockFamilies.familyBuilder(VoidHeartBlocks.VOIDSTONE_BRICKS_CRACKED)
                .stairs(VoidHeartBlocks.VOIDSTONE_BRICKS_CRACKED_STAIRS)
                .slab(VoidHeartBlocks.VOIDSTONE_BRICKS_CRACKED_SLAB)
                .wall(VoidHeartBlocks.VOIDSTONE_BRICKS_CRACKED_WALL)
                .getFamily();

        BlockFamilies.familyBuilder(VoidHeartBlocks.VOIDSTONE_BRICKS_VERTICAL)
                .getFamily();

        BlockFamilies.familyBuilder(VoidHeartBlocks.VOIDSTONE_TILE)
                .getFamily();

        BlockFamilies.familyBuilder(VoidHeartBlocks.VOIDSTONE_TILE_SMALL_CHISELED)
                .getFamily();

        BlockFamilies.familyBuilder(VoidHeartBlocks.VOIDSTONE_TILE_SMALL_CARVED)
                .getFamily();

        BlockFamilies.familyBuilder(VoidHeartBlocks.VOIDSTONE_TILE_SMALL)
                .stairs(VoidHeartBlocks.VOIDSTONE_TILE_SMALL_STAIRS)
                .slab(VoidHeartBlocks.VOIDSTONE_TILE_SMALL_SLAB)
                .wall(VoidHeartBlocks.VOIDSTONE_TILE_SMALL_WALL)
                .getFamily();

        var pack = generator.createPack();

        pack.addProvider(AdvancementsProvider::new);
        pack.addProvider(ModelsProvider::new);
        pack.addProvider(BlockTagsProvider::new);
        pack.addProvider(EntityTypeTagsProvider::new);
        pack.addProvider(BlockLootsProvider::new);
        pack.addProvider(RecipesProvider::new);
    }

    public static boolean isVoidHeartFamily(BlockFamily family)
    {
        return BuiltInRegistries.BLOCK.getKey(family.getBaseBlock()).getNamespace().equals(MODID);
    }
}
