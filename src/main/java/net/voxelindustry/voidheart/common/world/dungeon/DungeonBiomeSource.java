package net.voxelindustry.voidheart.common.world.dungeon;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.voxelindustry.voidheart.common.world.sanctum.SanctumAddress;

import java.util.EnumMap;
import java.util.Map;
import java.util.stream.Stream;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Each dungeon has the biome of its theme, read from where it lies. Biomes bring the fog, water color and sounds of the world it was taken from.
 */
public final class DungeonBiomeSource extends BiomeSource implements BiomeResolver
{
    private static final ResourceKey<Biome> BETWEEN = key("dungeon_between");
    private static final ResourceKey<Biome> CATHEDRAL = key("dungeon_cathedral");
    private static final ResourceKey<Biome> FOUNDRY = key("dungeon_foundry");
    private static final ResourceKey<Biome> PALACE = key("dungeon_palace");
    private static final ResourceKey<Biome> TEMPLE = key("dungeon_temple");
    private static final ResourceKey<Biome> FOREST = key("dungeon_forest");
    private static final ResourceKey<Biome> MYCOSIS = key("dungeon_mycosis");
    private static final ResourceKey<Biome> DEPTHS = key("dungeon_depths");
    private static final ResourceKey<Biome> RIME = key("dungeon_rime");
    public static final ResourceKey<Biome> MONASTERY = key("dungeon_monastery");
    private static final ResourceKey<Biome> GLASSED = key("dungeon_glassed");
    private static final ResourceKey<Biome> SALT_PITS = key("dungeon_salt_pits");
    private static final ResourceKey<Biome> GEODE = key("dungeon_geode");
    private static final ResourceKey<Biome> THEATRE = key("dungeon_theatre");
    private static final ResourceKey<Biome> BELLY = key("dungeon_belly");

    public static final MapCodec<DungeonBiomeSource> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                    RegistryOps.retrieveElement(BETWEEN),
                    RegistryOps.retrieveElement(CATHEDRAL),
                    RegistryOps.retrieveElement(FOUNDRY),
                    RegistryOps.retrieveElement(PALACE),
                    RegistryOps.retrieveElement(TEMPLE),
                    RegistryOps.retrieveElement(FOREST),
                    RegistryOps.retrieveElement(MYCOSIS),
                    RegistryOps.retrieveElement(DEPTHS),
                    RegistryOps.retrieveElement(RIME),
                    RegistryOps.retrieveElement(MONASTERY),
                    RegistryOps.retrieveElement(GLASSED),
                    RegistryOps.retrieveElement(SALT_PITS),
                    RegistryOps.retrieveElement(GEODE),
                    RegistryOps.retrieveElement(THEATRE),
                    RegistryOps.retrieveElement(BELLY))
            .apply(instance, instance.stable(DungeonBiomeSource::new)));

    private final Holder<Biome> between;
    private final Holder<Biome> belly;
    private final Map<DungeonTheme, Holder<Biome>> byTheme = new EnumMap<>(DungeonTheme.class);

    private DungeonBiomeSource(Holder<Biome> between,
                               Holder<Biome> cathedral,
                               Holder<Biome> foundry,
                               Holder<Biome> palace,
                               Holder<Biome> temple,
                               Holder<Biome> forest,
                               Holder<Biome> mycosis,
                               Holder<Biome> depths,
                               Holder<Biome> rime,
                               Holder<Biome> monastery,
                               Holder<Biome> glassed,
                               Holder<Biome> saltPits,
                               Holder<Biome> geode,
                               Holder<Biome> theatre,
                               Holder<Biome> belly)
    {
        this.between = between;
        this.belly = belly;
        byTheme.put(DungeonTheme.CATHEDRAL, cathedral);
        byTheme.put(DungeonTheme.FOUNDRY, foundry);
        byTheme.put(DungeonTheme.PALACE, palace);
        byTheme.put(DungeonTheme.TEMPLE, temple);
        byTheme.put(DungeonTheme.FOREST, forest);
        byTheme.put(DungeonTheme.MYCOSIS, mycosis);
        byTheme.put(DungeonTheme.DEPTHS, depths);
        byTheme.put(DungeonTheme.RIME, rime);
        byTheme.put(DungeonTheme.MONASTERY, monastery);
        byTheme.put(DungeonTheme.GLASSED, glassed);
        byTheme.put(DungeonTheme.SALT_PITS, saltPits);
        byTheme.put(DungeonTheme.GEODE, geode);
        byTheme.put(DungeonTheme.THEATRE, theatre);
    }

    private static ResourceKey<Biome> key(String name)
    {
        return ResourceKey.create(Registries.BIOME, Identifier.fromNamespaceAndPath(MODID, name));
    }

    @Override
    protected MapCodec<? extends BiomeSource> codec()
    {
        return CODEC;
    }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes()
    {
        return Stream.concat(Stream.of(between, belly), byTheme.values().stream());
    }

    @Override
    public BiomeResolver createResolver(Climate.Sampler sampler)
    {
        return this;
    }

    @Override
    public Holder<Biome> getNoiseBiome(int quartX, int quartY, int quartZ)
    {
        // A sanctum is a temple of the same old world, under the same sky
        if (SanctumAddress.at(QuartPos.toBlock(quartX), QuartPos.toBlock(quartZ)) >= 0)
            return byTheme.get(DungeonTheme.TEMPLE);
        // A worm's belly is its own, its bile tinted the colour of what it digests
        if (net.voxelindustry.voidheart.common.world.belly.BellyAddress.at(QuartPos.toBlock(quartX), QuartPos.toBlock(quartZ)) >= 0)
            return belly;
        var address = DungeonAddress.at(QuartPos.toBlock(quartX), QuartPos.toBlock(quartZ));
        return address == null ? between : byTheme.get(address.theme());
    }
}
