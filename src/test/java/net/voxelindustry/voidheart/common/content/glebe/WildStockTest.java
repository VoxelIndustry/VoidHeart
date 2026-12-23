package net.voxelindustry.voidheart.common.content.glebe;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.SplittableRandom;

import static org.assertj.core.api.Assertions.assertThat;

class WildStockTest
{
    @Test
    void eachFloraShowsAndCarriesItsSignature()
    {
        var random = new SplittableRandom(7);
        for (var source : WildStock.Source.values())
        {
            for (int i = 0; i < 50; i++)
            {
                var genome = WildStock.cut(source, random);
                for (var entry : source.signature().entrySet())
                {
                    assertThat(genome.first()[entry.getKey().ordinal()]).as(source + " shows " + entry.getValue()).isEqualTo(entry.getValue());
                    assertThat(genome.second()[entry.getKey().ordinal()]).as(source + " carries " + entry.getValue()).isEqualTo(entry.getValue());
                }
            }
        }
    }

    @Test
    void writhingGrowthHidesRareAllelesWeedsNeverCarry()
    {
        var random = new SplittableRandom(11);
        var carried = new HashSet<Allele>();
        for (int i = 0; i < 2000; i++)
        {
            var genome = WildStock.cut(WildStock.Source.WRITHING_GROWTH, random);
            for (var locus : Locus.values())
            {
                assertThat(WildStock.POOLS.get(locus)).contains(genome.first()[locus.ordinal()]);
                carried.add(genome.second()[locus.ordinal()]);
            }
        }
        assertThat(carried).contains(Allele.PARASITIC, Allele.SYMBIONT, Allele.ESSENCE, Allele.ARMED, Allele.VOID, Allele.NOURISHING, Allele.WILD)
                .doesNotContain(Allele.DEVOURS);
    }

    @Test
    void aHeadSeedBreedsTrueForItsGene()
    {
        var random = new SplittableRandom(13);
        for (int i = 0; i < 50; i++)
        {
            var genome = WildStock.seed(Allele.CANOPY, random);
            assertThat(genome.expressed(Locus.HABIT)).isEqualTo(Allele.CANOPY);
            assertThat(genome.second()[Locus.HABIT.ordinal()]).isEqualTo(Allele.CANOPY);
        }
    }

    @Test
    void theHeadsSeedsGiveEveryGeneNoGrowthShows() throws ClassNotFoundException
    {
        var given = java.util.Arrays.stream(HeadSeed.values()).map(seed -> seed.gene).toList();
        assertThat(given).doesNotHaveDuplicates();
        var shown = new HashSet<Allele>();
        for (var source : WildStock.Source.values())
            shown.addAll(source.signature().values());
        assertThat(given).containsAll(java.util.Arrays.stream(WildStock.Source.values()).map(source -> source.carriedRarely)
                .filter(gene -> gene != null && !shown.contains(gene)).toList());

        // Read without starting the game, as an entity's id follows its field's name
        var entities = java.util.Arrays.stream(Class.forName("net.voxelindustry.voidheart.common.setup.VoidHeartEntities", false, getClass().getClassLoader())
                .getDeclaredFields()).map(java.lang.reflect.Field::getName).toList();
        for (var seed : HeadSeed.values())
        {
            assertThat(entities).contains(seed.name());
            assertThat(HeadSeed.of(net.minecraft.resources.Identifier.fromNamespaceAndPath("voidheart", seed.name().toLowerCase(java.util.Locale.ROOT)))).isEqualTo(seed);
        }
    }

    @Test
    void aFarPlacesGrowthNowAndThenCarriesItsRareGeneHidden()
    {
        var random = new SplittableRandom(17);
        for (var source : WildStock.Source.values())
        {
            if (source.carriedRarely == null)
                continue;
            int carried = 0;
            int cuts = 4000;
            for (int i = 0; i < cuts; i++)
            {
                var genome = WildStock.cut(source, random);
                var locus = source.carriedRarely.locus;
                if (genome.second()[locus.ordinal()] == source.carriedRarely)
                {
                    carried++;
                    assertThat(genome.hidden(locus)).as(source + " hides " + source.carriedRarely).isEqualTo(source.carriedRarely);
                    assertThat(genome.expressed(locus)).isNotEqualTo(source.carriedRarely);
                }
                assertThat(source.signature()).doesNotContainKey(source.carriedRarely.locus);
                assertThat(WildStock.CARRIED.get(source.carriedRarely.locus)).doesNotContain(source.carriedRarely);
            }
            assertThat(carried).as(source + " carries " + source.carriedRarely).isBetween((int) (cuts * GlebeBalance.PLACE_CARRY_ODDS * 0.7),
                    (int) (cuts * GlebeBalance.PLACE_CARRY_ODDS * 1.4));
        }
    }

    /**
     * Every gene has a route that takes no luck past a sickle's cut or a crossing: a weed shows or carries it, some wild growth gives it pure, or a mutagen
     * forces it. Genes hidden one cut in eight, sports, seeds from head mobs and the strand don't count.
     */
    @Test
    void everyGeneHasADependableRoute()
    {
        var routes = new HashSet<Allele>();
        WildStock.POOLS.values().forEach(routes::addAll);
        WildStock.CARRIED.values().forEach(routes::addAll);
        for (var source : WildStock.Source.values())
            routes.addAll(source.signature().values());
        routes.addAll(GlebeMutagens.forced());
        for (var locus : Locus.values())
            assertThat(routes).as("the genes of " + locus).containsAll(Allele.bred(locus));
    }

    @Test
    void aWeedOfAPylonsFieldFeedsOnVoidEnergyAndIsPlainOtherwise()
    {
        var random = new SplittableRandom(19);
        for (int i = 0; i < 200; i++)
        {
            var genome = WildStock.cut(WildStock.Source.CHARGED_WEED, random);
            assertThat(genome.expressed(Locus.FEED)).isEqualTo(Allele.VOID);
            assertThat(genome.hidden(Locus.FEED)).isEqualTo(Allele.VOID);
            for (var locus : Locus.values())
            {
                if (locus != Locus.FEED)
                    assertThat(WildStock.POOLS.get(locus)).contains(genome.expressed(locus));
            }
        }
    }
}
