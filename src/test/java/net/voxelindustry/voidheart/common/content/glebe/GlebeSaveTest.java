package net.voxelindustry.voidheart.common.content.glebe;

import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.SplittableRandom;

import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static net.voxelindustry.voidheart.common.content.glebe.GlebeField.at;
import static org.assertj.core.api.Assertions.assertThat;

class GlebeSaveTest
{
    @Test
    void aGenomeWritesAndReadsBackWithItsHiddenAlleles()
    {
        var genome = Genome.carrying(new Allele[] { CARPET, RUNNER, LIGHT, NOTHING, INERT, YIELDS, DRIFTING }, LEY, SNARING, FIXED);
        var json = GlebeCodecs.GENOME.encodeStart(JsonOps.INSTANCE, genome).getOrThrow();
        assertThat(GlebeCodecs.GENOME.parse(JsonOps.INSTANCE, json).getOrThrow()).isEqualTo(genome);
    }

    @Test
    void aGenomeWithAnAlleleAtTheWrongLocusIsRefused()
    {
        var json = GlebeCodecs.GENOME.encodeStart(JsonOps.INSTANCE, WildStock.PLAIN).getOrThrow().getAsJsonObject();
        json.getAsJsonArray("first").set(0, new com.google.gson.JsonPrimitive("runner"));
        assertThat(GlebeCodecs.GENOME.parse(JsonOps.INSTANCE, json).isError()).isTrue();
    }

    @Test
    void aRestoredGlebeGrowsOnAsTheOriginalWould()
    {
        var field = new GlebeField(64, 64);
        var original = new Glebe();
        original.plant(GlebeTest.STEADY, at(20, 20));
        original.plant(GlebeTest.OVERGROWER, at(40, 40));
        var random = new SplittableRandom(3);
        for (int step = 0; step < 60; step++)
            GlebeTest.round(original, field, random);

        var restored = Glebe.restore(original.nextPlanting(), original.nextLineage(), original.savedLineages(), original.savedPlantings(), original.savedCells());
        assertThat(restored.savedCells()).containsExactlyInAnyOrderElementsOf(original.savedCells());
        assertThat(restored.savedLineages()).containsExactlyInAnyOrderElementsOf(original.savedLineages());
        for (var lineage : original.lineages())
            assertThat(restored.lineage(lineage.id()).count()).isEqualTo(lineage.count());

        var a = new SplittableRandom(9);
        var b = new SplittableRandom(9);
        for (int step = 0; step < 40; step++)
        {
            GlebeTest.round(original, field, a);
            GlebeTest.round(restored, field, b);
        }
        assertThat(restored.savedCells()).containsExactlyInAnyOrderElementsOf(original.savedCells());
        assertThat(restored.plant(GlebeTest.STEADY, at(2, 2)).id()).isEqualTo(original.plant(GlebeTest.STEADY, at(2, 2)).id());
    }

    @Test
    void aStaleSaveLosesOnlyWhatDoesntHoldTogether()
    {
        var restored = Glebe.restore(0, 0,
                List.of(new Glebe.SavedLineage(0, 256)),
                List.of(new Glebe.SavedPlanting(0, 0, GlebeTest.STEADY), new Glebe.SavedPlanting(1, 7, GlebeTest.STEADY), new Glebe.SavedPlanting(2, 0, GlebeTest.STEADY)),
                List.of(new Glebe.SavedCell(at(1, 1), 0, 5), new Glebe.SavedCell(at(1, 1), 0, 9), new Glebe.SavedCell(at(2, 1), 1, 0), new Glebe.SavedCell(at(3, 1), 0, 99)));
        assertThat(restored.plantings()).extracting(Glebe.Planting::id).containsExactly(0);
        assertThat(restored.lineage(0).count()).isEqualTo(2);
        assertThat(restored.cell(at(1, 1)).age()).isEqualTo(5);
        assertThat(restored.cell(at(3, 1)).stage()).isEqualTo(Glebe.Stage.RIPE);
        assertThat(restored.nextPlanting()).isEqualTo(1);
    }

    @Test
    void wildStockIsAPlainCarpetFromTheWildPools()
    {
        var random = new SplittableRandom(1);
        for (int i = 0; i < 500; i++)
        {
            var genome = WildStock.cut(random);
            assertThat(genome.expressed(Locus.HABIT)).isEqualTo(CARPET);
            for (var locus : Locus.values())
            {
                assertThat(WildStock.POOLS.get(locus)).contains(genome.first()[locus.ordinal()]);
                assertThat(WildStock.CARRIED.get(locus)).contains(genome.second()[locus.ordinal()]);
            }
            assertThat(genome.reach()).isGreaterThanOrEqualTo(128);
        }
    }

    @Test
    void crossingWeedsSometimesBringsOutAHabitNoWeedShows()
    {
        var random = new SplittableRandom(2);
        int brought = 0;
        for (int i = 0; i < 2000; i++)
        {
            var child = Genome.cross(WildStock.cut(random), WildStock.cut(random), random);
            if (child.expressed(Locus.HABIT) != CARPET)
                brought++;
        }
        assertThat(brought).isBetween(10, 200);
    }
}
