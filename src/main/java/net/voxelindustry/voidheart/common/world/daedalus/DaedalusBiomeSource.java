package net.voxelindustry.voidheart.common.world.daedalus;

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
import net.voxelindustry.voidheart.common.world.atelier.AtelierPlan;
import net.voxelindustry.voidheart.common.world.atelier.Ateliers;

import java.util.EnumMap;
import java.util.Map;
import java.util.stream.Stream;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Each district has the biome of its theme, which brings its fog and water. Chasms have their own, and so does the Underway beneath them all.
 */
public final class DaedalusBiomeSource extends BiomeSource implements BiomeResolver
{
    private static final ResourceKey<Biome> CHASM = key("daedalus_chasm");
    private static final ResourceKey<Biome> ARCHIVE = key("daedalus_archive");
    private static final ResourceKey<Biome> WARREN = key("daedalus_warren");
    private static final ResourceKey<Biome> GALLERY = key("daedalus_gallery");
    private static final ResourceKey<Biome> CISTERN = key("daedalus_cistern");
    private static final ResourceKey<Biome> STAIRWELL = key("daedalus_stairwell");
    private static final ResourceKey<Biome> WRITHING = key("daedalus_writhing");
    public static final ResourceKey<Biome> UNDERWAY = key("underway");
    public static final ResourceKey<Biome> ATELIER = key("atelier");

    public static final MapCodec<DaedalusBiomeSource> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                    RegistryOps.retrieveElement(CHASM),
                    RegistryOps.retrieveElement(ARCHIVE),
                    RegistryOps.retrieveElement(WARREN),
                    RegistryOps.retrieveElement(GALLERY),
                    RegistryOps.retrieveElement(CISTERN),
                    RegistryOps.retrieveElement(STAIRWELL),
                    RegistryOps.retrieveElement(WRITHING),
                    RegistryOps.retrieveElement(UNDERWAY),
                    RegistryOps.retrieveElement(ATELIER))
            .apply(instance, instance.stable(DaedalusBiomeSource::new)));

    private final Holder<Biome> chasm;
    private final Holder<Biome> underway;
    private final Holder<Biome> atelier;
    private final Map<DaedalusTheme, Holder<Biome>> byTheme = new EnumMap<>(DaedalusTheme.class);

    private DaedalusBiomeSource(Holder<Biome> chasm,
                                Holder<Biome> archive,
                                Holder<Biome> warren,
                                Holder<Biome> gallery,
                                Holder<Biome> cistern,
                                Holder<Biome> stairwell,
                                Holder<Biome> writhing,
                                Holder<Biome> underway,
                                Holder<Biome> atelier)
    {
        this.chasm = chasm;
        this.underway = underway;
        this.atelier = atelier;
        byTheme.put(DaedalusTheme.ARCHIVE, archive);
        byTheme.put(DaedalusTheme.WARREN, warren);
        byTheme.put(DaedalusTheme.GALLERY, gallery);
        byTheme.put(DaedalusTheme.CISTERN, cistern);
        byTheme.put(DaedalusTheme.STAIRWELL, stairwell);
        byTheme.put(DaedalusTheme.WRITHING, writhing);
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
        return Stream.concat(Stream.of(chasm, underway, atelier), byTheme.values().stream());
    }

    @Override
    public BiomeResolver createResolver(Climate.Sampler sampler)
    {
        return this;
    }

    /** @return where each place's biome comes from in a world of that seed, where ateliers have their own under the districts */
    public BiomeResolver resolver(long seed)
    {
        return (quartX, quartY, quartZ) ->
        {
            if (quartY < 0)
            {
                int x = QuartPos.toBlock(quartX);
                int z = QuartPos.toBlock(quartZ);
                if (DistrictPos.isInsideDistrict(x, z))
                {
                    var site = Ateliers.at(seed, DistrictPos.at(x, z));
                    if (site != null && AtelierPlan.inside(site.planX(x, z), 0, site.planZ(x, z)))
                        return atelier;
                }
            }
            return getNoiseBiome(quartX, quartY, quartZ);
        };
    }

    @Override
    public Holder<Biome> getNoiseBiome(int quartX, int quartY, int quartZ)
    {
        if (quartY < 0)
            return underway;
        int x = QuartPos.toBlock(quartX);
        int z = QuartPos.toBlock(quartZ);
        if (!DistrictPos.isInsideDistrict(x, z))
            return chasm;
        return byTheme.get(DaedalusTheme.at(DistrictPos.at(x, z)));
    }
}
