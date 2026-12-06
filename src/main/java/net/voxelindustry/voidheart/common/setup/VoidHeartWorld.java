package net.voxelindustry.voidheart.common.setup;

import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.biome.v1.ModificationPhase;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.voxelindustry.voidheart.common.world.VoidMonolithFeature;
import net.voxelindustry.voidheart.common.world.overworld.LevelRuinStructure;
import net.voxelindustry.voidheart.common.world.overworld.RuinOfferingProcessor;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusBiomeSource;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusChunkGenerator;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonBiomeSource;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonChunkGenerator;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

public class VoidHeartWorld
{
    public static void registerGeneration()
    {
        Registry.register(BuiltInRegistries.FEATURE_TYPE, Identifier.fromNamespaceAndPath(MODID, "void_monolith"), VoidMonolithFeature.CODEC);
        Registry.register(BuiltInRegistries.STRUCTURE_PROCESSOR, Identifier.fromNamespaceAndPath(MODID, "ruin_offering"), RuinOfferingProcessor.CODEC);
        LevelRuinStructure.TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, Identifier.fromNamespaceAndPath(MODID, "level_ruin"), () -> LevelRuinStructure.CODEC);
        Registry.register(BuiltInRegistries.CHUNK_GENERATOR, Identifier.fromNamespaceAndPath(MODID, "dungeon_gen"), DungeonChunkGenerator.CODEC);
        Registry.register(BuiltInRegistries.BIOME_SOURCE, Identifier.fromNamespaceAndPath(MODID, "dungeon_biomes"), DungeonBiomeSource.CODEC);
        Registry.register(BuiltInRegistries.CHUNK_GENERATOR, Identifier.fromNamespaceAndPath(MODID, "daedalus_gen"), DaedalusChunkGenerator.CODEC);
        Registry.register(BuiltInRegistries.BIOME_SOURCE, Identifier.fromNamespaceAndPath(MODID, "daedalus_biomes"), DaedalusBiomeSource.CODEC);

        var voidMonolithPlacedRegistryKey = ResourceKey.create(Registries.PLACED_FEATURE, Identifier.fromNamespaceAndPath(MODID, "void_monolith"));
        var withoutVoidMonolith = TagKey.create(Registries.BIOME, Identifier.fromNamespaceAndPath(MODID, "without_void_monolith"));

        BiomeModifications.create(Identifier.fromNamespaceAndPath(MODID, "void_monolith_addition")).add(
                ModificationPhase.ADDITIONS,
                BiomeSelectors.foundInOverworld().and(BiomeSelectors.tag(withoutVoidMonolith).negate()),
                context ->
                {
                    context.getGenerationSettings().addFeature(GenerationStep.Decoration.SURFACE_STRUCTURES, voidMonolithPlacedRegistryKey);
                }
        );
    }
}
