package net.voxelindustry.voidheart.common.content.glebe;

import com.mojang.serialization.JsonOps;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static net.voxelindustry.voidheart.common.content.glebe.GlebeField.at;
import static org.assertj.core.api.Assertions.assertThat;

class GlebeHedgeTest
{
    private static final Genome THORNS = Genome.pure(CARPET, SESSILE, LIGHT, FRUIT, THORNED, YIELDS, FIXED);
    private static final Genome SNARES = Genome.pure(CARPET, SESSILE, WATER, SAP, SNARING, YIELDS, FIXED);

    /** Two strains filling a small field from its two ends, planted by whoever {@code planters} says. */
    private static class Bed extends GlebeField
    {
        final Map<Integer, String> planters = new HashMap<>();
        final Glebe                glebe    = new Glebe();
        final LongArrayList        trellis  = new LongArrayList();
        /** The planter every Trellis serves, or null for all. */
        String                     served;

        Bed(int width, int depth)
        {
            super(width, depth);
        }

        int plant(Genome genome, int x, int z, String planter)
        {
            var planting = glebe.plant(genome, at(x, z));
            planters.put(planting.lineage(), planter);
            return planting.id();
        }

        Bed grown(int steps)
        {
            var random = new SplittableRandom(4);
            for (int step = 0; step < steps; step++)
                GlebeTest.round(glebe, this, random);
            return this;
        }

        @Override
        public boolean sameSide(int lineage, int other)
        {
            return planters.get(lineage).equals(planters.get(other));
        }

        @Override
        public boolean holds(long position, Allele habit, int lineage)
        {
            return !trellis.contains(position) && super.holds(position, habit, lineage);
        }

        @Override
        public long[] trellises()
        {
            return trellis.toLongArray();
        }

        @Override
        public boolean trains(long trellis, int lineage)
        {
            return served == null || served.equals(planters.get(lineage));
        }
    }

    /** Six by three: nine cells each, meeting along a line of three. */
    private static Bed bed(Genome first, Genome second, String planter, String other)
    {
        var bed = new Bed(6, 3);
        bed.plant(first, 1, 1, planter);
        bed.plant(second, 4, 1, other);
        return bed.grown(400);
    }

    private static Glebe.Hedge raise(Bed bed, int id)
    {
        return bed.glebe.hedge(id, 0, bed, new SplittableRandom(1));
    }

    @Test
    void twoRipeStrainsOfOnePlanterRaiseACrossOnTheirBorder()
    {
        var bed = bed(THORNS, SNARES, "one", "one");
        int cells = bed.glebe.savedCells().size();
        var hedge = raise(bed, 0);
        assertThat(hedge).isNotNull();
        assertThat(bed.glebe.savedCells()).hasSize(cells - 1);
        assertThat(java.util.stream.IntStream.of(-1, 1).mapToObj(dx -> bed.glebe.cell(net.minecraft.core.BlockPos.offset(hedge.position(), dx, 0, 0))))
                .as("cells either side of it").doesNotContainNull();
        assertThat(bed.glebe.cell(hedge.position())).isNull();
        assertThat(bed.glebe.hedgeAt(hedge.position())).isEqualTo(hedge);
        // One gene of each at every place, as a graft takes them
        for (var locus : Locus.values())
            assertThat(List.of(hedge.genome().expressed(locus), hedge.genome().hidden(locus)))
                    .containsExactlyInAnyOrder(THORNS.expressed(locus), SNARES.expressed(locus));
    }

    /** Two ripe strains of one planter side by side, three by three each, however the second would have grown. */
    private static Glebe.Hedge beside(Genome second)
    {
        var bed = new Bed(6, 3);
        bed.planters.put(0, "one");
        bed.planters.put(1, "one");
        var cells = new java.util.ArrayList<Glebe.SavedCell>();
        for (int x = 0; x < 6; x++)
            for (int z = 0; z < 3; z++)
                cells.add(new Glebe.SavedCell(at(x, z), x < 3 ? 0 : 1, GlebeBalance.RIPE_STEPS));
        var glebe = Glebe.restore(2, 2, List.of(new Glebe.SavedLineage(0, 256), new Glebe.SavedLineage(1, 256)),
                List.of(new Glebe.SavedPlanting(0, 0, THORNS), new Glebe.SavedPlanting(1, 1, second)), cells);
        return glebe.hedge(0, 0, bed, new SplittableRandom(1));
    }

    @Test
    void aBarrenStrainRaisesNone()
    {
        assertThat(beside(SNARES)).isNotNull();
        assertThat(beside(SNARES.bent(BARREN))).isNull();
    }

    @Test
    void strangersKinAndTheSameStrainRaiseNone()
    {
        assertThat(raise(bed(THORNS, SNARES, "one", "two"), 0)).isNull();
        assertThat(raise(bed(THORNS, THORNS, "one", "one"), 0)).isNull();

        // A strain and its own sport, sharing a lineage
        var bed = new Bed(6, 3);
        bed.planters.put(0, "one");
        var cells = new java.util.ArrayList<Glebe.SavedCell>();
        for (int x = 0; x < 6; x++)
            for (int z = 0; z < 3; z++)
                cells.add(new Glebe.SavedCell(at(x, z), x < 3 ? 0 : 1, GlebeBalance.RIPE_STEPS));
        var kin = Glebe.restore(2, 1, List.of(new Glebe.SavedLineage(0, 256)),
                List.of(new Glebe.SavedPlanting(0, 0, THORNS), new Glebe.SavedPlanting(1, 0, SNARES)), cells);
        assertThat(kin.hedge(0, 0, bed, new SplittableRandom(1))).isNull();
    }

    @Test
    void unripeOrSaltedApartTheyRaiseNone()
    {
        var bed = new Bed(6, 3);
        bed.plant(THORNS, 2, 1, "one");
        bed.plant(SNARES, 3, 1, "one");
        assertThat(raise(bed, 0)).isNull();

        var salted = new Bed(7, 3);
        for (int z = 0; z < 3; z++)
            salted.salt(3, z);
        salted.plant(THORNS, 1, 1, "one");
        salted.plant(SNARES, 5, 1, "one");
        assertThat(raise(salted.grown(400), 0)).isNull();
    }

    @Test
    void aPlantingHasOneStandingAtATimeAndNothingGrowsOverIt()
    {
        var bed = new Bed(9, 3);
        bed.plant(THORNS, 1, 1, "one");
        bed.plant(SNARES, 4, 1, "one");
        bed.plant(THORNS.with(Locus.YIELD, GLOW, true), 7, 1, "one");
        bed.grown(400);
        var hedge = raise(bed, 0);
        assertThat(hedge.father()).isEqualTo(1);
        // The middle strain borders the third too, but has one standing already
        assertThat(raise(bed, 0)).isNull();
        assertThat(raise(bed, 1)).isNull();
        bed.grown(200);
        assertThat(bed.glebe.cell(hedge.position())).isNull();

        // Cut, its ground grows over again and another may come up
        assertThat(bed.glebe.clearHedge(hedge.position())).isEqualTo(hedge);
        bed.grown(200);
        assertThat(bed.glebe.cell(hedge.position())).isNotNull();
        assertThat(raise(bed, 1)).isNotNull();
    }

    @Test
    void aRunnerGrowsRoundIt()
    {
        var bed = new Bed(8, 8);
        bed.plant(THORNS.with(Locus.SPREAD, RUNNER, true).with(Locus.SPREAD, RUNNER, false), 1, 1, "one");
        bed.plant(SNARES.with(Locus.SPREAD, RHIZOME, true).with(Locus.SPREAD, RHIZOME, false), 6, 6, "one");
        bed.grown(300);
        var hedge = raise(bed, 0);
        assertThat(hedge).isNotNull();
        bed.grown(300);
        assertThat(bed.glebe.cell(hedge.position())).isNull();
        assertThat(bed.glebe.savedCells()).hasSize(63);
    }

    @Test
    void aHeadNeverGivesWayAndNorDoesALastCell()
    {
        var armed = Genome.pure(CARPET, RUNNER, LIGHT, ARMED, THORNED, YIELDS, FIXED);
        for (int seed = 0; seed < 60; seed++)
        {
            var bed = bed(armed, SNARES, "one", "one");
            var heads = java.util.Arrays.stream(bed.glebe.heads(0)).boxed().toList();
            assertThat(heads).isNotEmpty();
            var hedge = bed.glebe.hedge(0, 0, bed, new SplittableRandom(seed));
            assertThat(hedge).isNotNull();
            assertThat(heads).doesNotContain(hedge.position());
        }

        var alone = new Bed(2, 1);
        alone.plant(THORNS, 0, 0, "one");
        alone.plant(SNARES, 1, 0, "one");
        assertThat(raise(alone.grown(100), 0)).isNull();
    }

    @Test
    void whereNoWeedStandsNoneComesUp()
    {
        var bed = new Bed(6, 3)
        {
            @Override
            public boolean sprouts(long position)
            {
                return false;
            }
        };
        bed.plant(THORNS, 1, 1, "one");
        bed.plant(SNARES, 4, 1, "one");
        assertThat(raise(bed.grown(400), 0)).isNull();
    }

    @Test
    void eachPairRaisesOneInAboutFourHundredSteps()
    {
        var bed = bed(THORNS, SNARES, "one", "one");
        var random = new SplittableRandom(7);
        int raised = 0;
        for (int step = 0; step < 200_000; step++)
        {
            for (int id : new int[] { 0, 1 })
            {
                var hedge = bed.glebe.hedge(id, bed, random);
                if (hedge == null)
                    continue;
                raised++;
                bed.glebe.clearHedge(hedge.position());
                bed.grown(40);
            }
        }
        assertThat(raised).isBetween(430, 570);
    }

    /** Seven by three, two strains meeting at a Trellis in the middle, or at the lines of cells before and behind it. */
    private static Bed trained(String served)
    {
        var bed = new Bed(7, 3);
        bed.trellis.add(at(3, 1));
        bed.served = served;
        bed.plant(THORNS, 1, 1, "one");
        bed.plant(SNARES, 5, 1, "one");
        return bed.grown(400);
    }

    @Test
    void aTrellisTrainsTheCrossesUpBesideIt()
    {
        var bed = trained(null);
        assertThat(bed.glebe.meet(at(3, 1), bed)).isTrue();
        var places = new java.util.HashSet<Long>();
        for (int seed = 0; seed < 60; seed++)
        {
            var hedge = bed.glebe.trained(0, bed.trellises(), bed, new SplittableRandom(seed));
            assertThat(hedge).isNotNull();
            places.add(hedge.position());
            assertThat(bed.glebe.trained(0, bed.trellises(), bed, new SplittableRandom(seed))).as("a second while one stands").isNull();
            bed.glebe.clearHedge(hedge.position());
            bed.grown(60);
        }
        assertThat(places).hasSizeGreaterThan(2).allSatisfy(place ->
        {
            assertThat(Math.abs(net.minecraft.core.BlockPos.getX(place) - 3)).isLessThanOrEqualTo(1);
            assertThat(net.minecraft.core.BlockPos.getZ(place)).isBetween(0, 2);
        });
    }

    @Test
    void itTrainsOnlyWhatItServesAndOnlyWhereTheyMeet()
    {
        var strangers = trained("two");
        assertThat(strangers.glebe.meet(at(3, 1), strangers)).isFalse();
        assertThat(strangers.glebe.trained(0, strangers.trellises(), strangers, new SplittableRandom(1))).isNull();

        var aside = new Bed(7, 3);
        aside.trellis.add(at(0, 1));
        aside.plant(THORNS, 2, 1, "one");
        aside.plant(SNARES, 5, 1, "one");
        aside.grown(400);
        assertThat(aside.glebe.meet(at(0, 1), aside)).isFalse();
        assertThat(aside.glebe.trained(0, aside.trellises(), aside, new SplittableRandom(1))).isNull();
    }

    @Test
    void aTrainedPairRaisesOneInAboutFortySteps()
    {
        var bed = trained(null);
        // More Trellises on one border bring no more
        bed.trellis.add(at(3, 1));
        var random = new SplittableRandom(7);
        int raised = 0;
        for (int step = 0; step < 20_000; step++)
        {
            for (int id : new int[] { 0, 1 })
            {
                var hedge = bed.glebe.hedge(id, bed, random);
                if (hedge == null)
                    continue;
                raised++;
                bed.glebe.clearHedge(hedge.position());
                bed.grown(40);
            }
        }
        // One in forty trained and one in four hundred on the border itself
        assertThat(raised).isBetween(470, 630);
    }

    @Test
    void aStandingCrossIsSaved()
    {
        var bed = bed(THORNS, SNARES, "one", "one");
        var hedge = raise(bed, 0);
        var json = GlebeCodecs.HEDGE.encodeStart(JsonOps.INSTANCE, hedge).getOrThrow();
        assertThat(GlebeCodecs.HEDGE.parse(JsonOps.INSTANCE, json).getOrThrow()).isEqualTo(hedge);

        var glebe = bed.glebe;
        // A stale one over a cell is dropped
        var stale = new Glebe.Hedge(glebe.savedCells().getFirst().position(), THORNS, 0, 1);
        var restored = Glebe.restore(glebe.nextPlanting(), glebe.nextLineage(), glebe.savedLineages(), glebe.savedPlantings(), glebe.savedCells(),
                List.of(hedge, stale), List.of());
        assertThat(restored.hedges()).containsExactly(hedge);
        assertThat(restored.hedge(0, 0, bed, new SplittableRandom(1))).isNull();
    }
}
