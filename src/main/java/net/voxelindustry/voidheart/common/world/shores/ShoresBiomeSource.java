package net.voxelindustry.voidheart.common.world.shores;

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

import java.util.EnumMap;
import java.util.Map;
import java.util.stream.Stream;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Each dominion has the biome of the pilgrim holding it, which brings its fog, and the islets past the coast's ends take the nearest dominion's. Which pilgrim
 * holds which dominion comes from the seed, so chunks are filled knowing it.
 */
public final class ShoresBiomeSource extends BiomeSource implements BiomeResolver
{
    public static final MapCodec<ShoresBiomeSource> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                    RegistryOps.retrieveElement(key(ShoresPilgrim.ALMONER)),
                    RegistryOps.retrieveElement(key(ShoresPilgrim.THURIFER)),
                    RegistryOps.retrieveElement(key(ShoresPilgrim.FERRYMAN)),
                    RegistryOps.retrieveElement(key(ShoresPilgrim.TALLYMAN)),
                    RegistryOps.retrieveElement(key(ShoresPilgrim.WEEPER)),
                    RegistryOps.retrieveElement(key(ShoresPilgrim.LAMPLIGHTER)),
                    RegistryOps.retrieveElement(key(ShoresPilgrim.PRECENTOR)),
                    RegistryOps.retrieveElement(key(ShoresPilgrim.SEALED)))
            .apply(instance, instance.stable(ShoresBiomeSource::new)));

    /** Without a seed, as when a command asks for a biome outside generation, the dominions take the order of this one, which may not be the world's. */
    private static final long NO_SEED = 0;

    private final Map<ShoresPilgrim, Holder<Biome>> byPilgrim = new EnumMap<>(ShoresPilgrim.class);

    private ShoresBiomeSource(Holder<Biome> almoner,
                              Holder<Biome> thurifer,
                              Holder<Biome> ferryman,
                              Holder<Biome> tallyman,
                              Holder<Biome> weeper,
                              Holder<Biome> lamplighter,
                              Holder<Biome> precentor,
                              Holder<Biome> sealed)
    {
        byPilgrim.put(ShoresPilgrim.ALMONER, almoner);
        byPilgrim.put(ShoresPilgrim.THURIFER, thurifer);
        byPilgrim.put(ShoresPilgrim.FERRYMAN, ferryman);
        byPilgrim.put(ShoresPilgrim.TALLYMAN, tallyman);
        byPilgrim.put(ShoresPilgrim.WEEPER, weeper);
        byPilgrim.put(ShoresPilgrim.LAMPLIGHTER, lamplighter);
        byPilgrim.put(ShoresPilgrim.PRECENTOR, precentor);
        byPilgrim.put(ShoresPilgrim.SEALED, sealed);
    }

    public static ResourceKey<Biome> key(ShoresPilgrim pilgrim)
    {
        return ResourceKey.create(Registries.BIOME, Identifier.fromNamespaceAndPath(MODID, "shores_" + pilgrim.getSerializedName()));
    }

    @Override
    protected MapCodec<? extends BiomeSource> codec()
    {
        return CODEC;
    }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes()
    {
        return byPilgrim.values().stream();
    }

    @Override
    public BiomeResolver createResolver(Climate.Sampler sampler)
    {
        return this;
    }

    /** @return each dominion's biome in a world of that seed */
    public BiomeResolver resolver(long seed)
    {
        var plan = ShoresPlan.of(seed);
        return (quartX, quartY, quartZ) -> byPilgrim.get(plan.pilgrim(ShoresTerrain.dominionNear(QuartPos.toBlock(quartX))));
    }

    @Override
    public Holder<Biome> getNoiseBiome(int quartX, int quartY, int quartZ)
    {
        return resolver(NO_SEED).getNoiseBiome(quartX, quartY, quartZ);
    }
}
