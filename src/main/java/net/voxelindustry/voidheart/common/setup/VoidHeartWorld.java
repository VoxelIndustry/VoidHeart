package net.voxelindustry.voidheart.common.setup;

import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.biome.v1.ModificationPhase;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.voxelindustry.voidheart.common.ley.LeyLattice;
import net.voxelindustry.voidheart.common.world.VoidMonolithFeature;
import net.voxelindustry.voidheart.common.world.overworld.LevelRuinStructure;
import net.voxelindustry.voidheart.common.world.overworld.LeyVeinFeature;
import net.voxelindustry.voidheart.common.world.overworld.RuinOfferingProcessor;
import net.voxelindustry.voidheart.common.world.overworld.ruin.RuneRuinPiece;
import net.voxelindustry.voidheart.common.world.overworld.ruin.RuneRuinStructure;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusBiomeSource;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusChunkGenerator;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonBiomeSource;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonChunkGenerator;
import net.voxelindustry.voidheart.common.world.shores.ShoresBiomeSource;
import net.voxelindustry.voidheart.common.world.shores.ShoresChunkGenerator;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

public class VoidHeartWorld
{
    /**
     * Ley-veined stone around the ley nodes, which DejaVuThisChunk also lays in chunks made before it, at the same step.
     */
    public static final ResourceKey<PlacedFeature> LEY_VEINS = ResourceKey.create(Registries.PLACED_FEATURE, Identifier.fromNamespaceAndPath(MODID, "ley_veins"));
    public static final GenerationStep.Decoration LEY_VEINS_STEP = GenerationStep.Decoration.UNDERGROUND_ORES;

    public static void registerGeneration()
    {
        Registry.register(BuiltInRegistries.FEATURE_TYPE, Identifier.fromNamespaceAndPath(MODID, "void_monolith"), VoidMonolithFeature.CODEC);
        Registry.register(BuiltInRegistries.FEATURE_TYPE, Identifier.fromNamespaceAndPath(MODID, "ley_veins"), LeyVeinFeature.CODEC);
        Registry.register(BuiltInRegistries.STRUCTURE_PROCESSOR, Identifier.fromNamespaceAndPath(MODID, "ruin_offering"), RuinOfferingProcessor.CODEC);
        LevelRuinStructure.TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, Identifier.fromNamespaceAndPath(MODID, "level_ruin"), () -> LevelRuinStructure.CODEC);
        RuneRuinStructure.TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, Identifier.fromNamespaceAndPath(MODID, "rune_ruin"), () -> RuneRuinStructure.CODEC);
        RuneRuinPiece.TYPE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, Identifier.fromNamespaceAndPath(MODID, "rune_ruin"),
                (StructurePieceType.ContextlessType) RuneRuinPiece::new);
        Registry.register(BuiltInRegistries.CHUNK_GENERATOR, Identifier.fromNamespaceAndPath(MODID, "dungeon_gen"), DungeonChunkGenerator.CODEC);
        Registry.register(BuiltInRegistries.BIOME_SOURCE, Identifier.fromNamespaceAndPath(MODID, "dungeon_biomes"), DungeonBiomeSource.CODEC);
        Registry.register(BuiltInRegistries.CHUNK_GENERATOR, Identifier.fromNamespaceAndPath(MODID, "daedalus_gen"), DaedalusChunkGenerator.CODEC);
        Registry.register(BuiltInRegistries.BIOME_SOURCE, Identifier.fromNamespaceAndPath(MODID, "daedalus_biomes"), DaedalusBiomeSource.CODEC);
        Registry.register(BuiltInRegistries.CHUNK_GENERATOR, Identifier.fromNamespaceAndPath(MODID, "shores_gen"), ShoresChunkGenerator.CODEC);
        Registry.register(BuiltInRegistries.CHUNK_GENERATOR, Identifier.fromNamespaceAndPath(MODID, "palatine_gen"), net.voxelindustry.voidheart.common.world.palatine.PalatineChunkGenerator.CODEC);
        Registry.register(BuiltInRegistries.BIOME_SOURCE, Identifier.fromNamespaceAndPath(MODID, "shores_biomes"), ShoresBiomeSource.CODEC);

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

        BiomeModifications.create(Identifier.fromNamespaceAndPath(MODID, "ley_veins_addition")).add(
                ModificationPhase.ADDITIONS,
                BiomeSelectors.foundInOverworld(),
                context -> context.getGenerationSettings().addFeature(LEY_VEINS_STEP, LEY_VEINS)
        );
        // The lattice reads saved data as it is made, which only the server thread may do, so make it before worldgen threads ask for it
        ServerLevelEvents.LOAD.register((server, level) -> LeyLattice.get(level));
    }
}
