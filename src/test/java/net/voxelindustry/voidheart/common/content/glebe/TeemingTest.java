package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.core.BlockPos;
import net.voxelindustry.voidheart.common.content.glebe.herbal.Herbal;
import net.voxelindustry.voidheart.common.content.glebe.herbal.Origin;
import net.voxelindustry.voidheart.common.energy.distil.DistillBalance;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static net.voxelindustry.voidheart.common.content.glebe.GlebeField.at;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** How a garden comes to carry Teeming, what a strain showing it gives and costs, and that it gives nothing where it lies dormant. */
class TeemingTest
{
    private static final Genome HEAVY  = GlebeTest.HEAVY_STRAIN;
    private static final Genome STEADY = GlebeTest.STEADY;

    /** Ground whose strains are all one side's, where new ones may carry Teeming. */
    private static class Garden extends GlebeField
    {
        final Glebe glebe    = new Glebe();
        boolean     conceives = true;
        boolean     dormant;
        /** The lineages of a side of their own. */
        List<Integer> strangers = new ArrayList<>();

        Garden(int width, int depth)
        {
            super(width, depth);
        }

        /** Strains told apart by what they feed on and yield, each one clump, in a row. */
        static Garden of(int strains, int apart)
        {
            return sown(new Garden(strains * apart + 8, 9), strains, apart, 4);
        }

        /** The same with no room between or beside the clumps, so each borders the next. */
        static Garden hedged(int strains)
        {
            return sown(new Garden(strains * 3, 3), strains, 3, 1);
        }

        private static Garden sown(Garden garden, int strains, int apart, int from)
        {
            for (int i = 0; i < strains; i++)
                garden.glebe.plant(Genome.pure(SESSILE, Allele.bred(Locus.FEED).get(i), HOLDS, FIXED), at(from + i * apart, from));
            return garden.grown(200);
        }

        Garden grown(int steps)
        {
            var random = new SplittableRandom(3);
            for (int step = 0; step < steps; step++)
                GlebeTest.round(glebe, this, random);
            return this;
        }

        /** Throws a sport of chance in the middle of the first strain, and gives the strain it made. */
        Genome sport(long seed)
        {
            long at = at(4, 4);
            glebe.sport(glebe.planting(glebe.cell(at).planting()), at, null, this, new SplittableRandom(seed), new ArrayList<>());
            return glebe.planting(glebe.cell(at).planting()).genome();
        }

        @Override
        public boolean sameSide(int lineage, int other)
        {
            return strangers.contains(lineage) == strangers.contains(other);
        }

        @Override
        public boolean conceives(int lineage, long position)
        {
            return conceives;
        }

        @Override
        public boolean dormant(long position)
        {
            return dormant;
        }
    }

    private static int carriers(int strains, int apart, java.util.function.Consumer<Garden> with)
    {
        int carriers = 0;
        for (long seed = 0; seed < 600; seed++)
        {
            var garden = Garden.of(strains, apart);
            with.accept(garden);
            var sport = garden.sport(seed);
            assertThat(sport.expressed(Locus.STEADINESS)).as("a sport of chance came to show it").isNotEqualTo(TEEMING);
            if (sport.hidden(Locus.STEADINESS) == TEEMING)
                carriers++;
        }
        return carriers;
    }

    private static boolean gardenAt(int strains, int apart)
    {
        var garden = Garden.of(strains, apart);
        return garden.glebe.inGarden(0, at(4, 4), garden);
    }

    @Test
    void nothingBreedsIt()
    {
        assertThat(TEEMING.bred).isFalse();
        for (var steadiness : Allele.of(Locus.STEADINESS))
            assertThat(steadiness.dominantOver(TEEMING)).as("%s", steadiness).isTrue();
        var random = new SplittableRandom(1);
        var strain = STEADY;
        for (int i = 0; i < 20_000; i++)
        {
            strain = strain.sport(random);
            assertThat(strain.hidden(Locus.STEADINESS)).isNotEqualTo(TEEMING);
        }
        for (var source : WildStock.Source.values())
            for (int i = 0; i < 200; i++)
                assertThat(WildStock.cut(source, random).hidden(Locus.STEADINESS)).isNotEqualTo(TEEMING);
    }

    @Test
    void aSportInAGardenOfFiveStrainsNowAndThenHidesIt()
    {
        assertThat(carriers(5, 5, garden -> {}) / 600D).isCloseTo(GlebeBalance.TEEMING_ODDS, within(0.025));
        assertThat(carriers(5, 5, garden -> garden.conceives = false)).isZero();
    }

    @Test
    void aPressedSportThatHidesItIsJoinedByTheSameSportThrownAgain()
    {
        int hiding = 0;
        for (long seed = 0; seed < 200; seed++)
        {
            var garden = Garden.of(5, 5);
            var mother = garden.glebe.planting(garden.glebe.cell(at(4, 4)).planting());
            var cells = mother.cells();
            var random = new SplittableRandom(seed);
            garden.glebe.sport(mother, cells[0], Pressure.RIVAL, garden, random, new ArrayList<>());
            int sport = garden.glebe.cell(cells[0]).planting();
            if (garden.glebe.planting(sport).genome().hidden(Locus.STEADINESS) == TEEMING)
                hiding++;
            garden.glebe.sport(mother, cells[1], Pressure.RIVAL, garden, random, new ArrayList<>());
            assertThat(garden.glebe.cell(cells[1]).planting()).as("seed %s", seed).isEqualTo(sport);
        }
        assertThat(hiding).isPositive();
    }

    @Test
    void aGardenIsFiveStrainsOfOneSideRipeNearEachOther()
    {
        assertThat(gardenAt(5, 5)).isTrue();
        assertThat(gardenAt(4, 5)).isFalse();
        // The fifth stands thirty-two blocks off
        assertThat(gardenAt(5, 8)).isFalse();

        var shared = Garden.of(5, 5);
        shared.strangers.add(4);
        assertThat(shared.glebe.inGarden(0, at(4, 4), shared)).as("with a stranger's strain among them").isFalse();

        var young = new Garden(40, 9);
        for (int i = 0; i < 5; i++)
            young.glebe.plant(Genome.pure(SESSILE, Allele.bred(Locus.FEED).get(i), FIXED), at(4 + i * 5, 4));
        assertThat(young.glebe.inGarden(0, at(4, 4), young.grown(GlebeBalance.RIPE_STEPS - 1))).as("before any ripened").isFalse();

        // Strains that hide different genes but show the same are one
        var alike = new Garden(40, 9);
        for (int i = 0; i < 5; i++)
            alike.glebe.plant(Genome.pure(SESSILE, LIGHT, FIXED).hiding(Allele.bred(Locus.FEED).get(i + 1)), at(4 + i * 5, 4));
        assertThat(alike.grown(200).glebe.inGarden(0, at(4, 4), alike)).as("of strains that read the same").isFalse();
    }

    @Test
    void aHedgeCrossOfAGardenMayHideItAndOnlyTwoCarriersShowIt()
    {
        int hiding = 0;
        for (long seed = 0; seed < 600; seed++)
        {
            var garden = Garden.hedged(5);
            var hedge = garden.glebe.hedge(0, 0, garden, new SplittableRandom(seed));
            assertThat(hedge).isNotNull();
            assertThat(hedge.genome().expressed(Locus.STEADINESS)).isEqualTo(FIXED);
            if (hedge.genome().hidden(Locus.STEADINESS) == TEEMING)
                hiding++;
        }
        assertThat(hiding / 600D).isCloseTo(GlebeBalance.TEEMING_ODDS, within(0.025));

        var carrier = STEADY.hiding(TEEMING);
        assertThat(carrier.expressed(Locus.STEADINESS)).isEqualTo(FIXED);
        assertThat(carrier.shown()).isEqualTo(STEADY.shown());
        var random = new SplittableRandom(2);
        int showing = 0;
        for (int i = 0; i < 4000; i++)
        {
            assertThat(Genome.cross(carrier, STEADY, random).expressed(Locus.STEADINESS)).isEqualTo(FIXED);
            assertThat(carrier.sport(random).expressed(Locus.STEADINESS)).isNotEqualTo(TEEMING);
            if (Genome.cross(carrier, carrier, random).expressed(Locus.STEADINESS) == TEEMING)
                showing++;
        }
        assertThat(showing / 4000D).isCloseTo(0.25, within(0.03));
    }

    @Test
    void aStrainShowingItReachesTwiceAsFarAndRipensInHalfTheTime()
    {
        assertThat(HEAVY.bent(TEEMING).reach()).isGreaterThanOrEqualTo(2 * HEAVY.reach());
        assertThat(HEAVY.hiding(TEEMING).reach()).isEqualTo(HEAVY.reach());
        assertThat(stepsToRipen(STEADY, false)).isEqualTo(GlebeBalance.RIPE_STEPS);
        assertThat(stepsToRipen(STEADY.bent(TEEMING), false)).isEqualTo(GlebeBalance.RIPE_STEPS / GlebeBalance.TEEMING_TURNS);
        assertThat(stepsToRipen(STEADY.hiding(TEEMING), false)).isEqualTo(GlebeBalance.RIPE_STEPS);
    }

    @Test
    void dormantItGrowsAsAPlainDriftingStrain()
    {
        var teeming = HEAVY.bent(TEEMING);
        assertThat(teeming.dormant()).isEqualTo(HEAVY.bent(DRIFTING));
        assertThat(HEAVY.hiding(TEEMING).dormant()).as("a carrier has nothing to lose").isEqualTo(HEAVY.hiding(TEEMING));
        assertThat(stepsToRipen(STEADY.bent(TEEMING), true)).isEqualTo(GlebeBalance.RIPE_STEPS);

        var garden = new Garden(5, 5);
        garden.dormant = true;
        var planting = garden.glebe.plant(teeming, at(2, 2));
        assertThat(garden.glebe.turns(planting, garden)).isEqualTo(1);
        garden.dormant = false;
        assertThat(garden.glebe.turns(planting, garden)).isEqualTo(GlebeBalance.TEEMING_TURNS);
    }

    /** What it costs: as many sports as a Wild strain throws, and dormant only as many as a Drifting one. */
    @Test
    void itThrowsSportsAsAWildStrainDoes()
    {
        int wild = sports(STEADY.bent(WILD), false);
        assertThat(sports(STEADY.bent(TEEMING), false)).isBetween(wild * 6 / 10, wild * 16 / 10);
        assertThat(sports(STEADY.bent(TEEMING), true)).isLessThan(wild / 2);
        assertThat(sports(STEADY.hiding(TEEMING), false)).isZero();
    }

    /** The Distilling Pit stays the way to make essence in bulk, however much a lineage pours. */
    @Test
    void aWholeLineagePoursFarLessThanAPit()
    {
        double pours = (double) GlebeBalance.FULL_REACH * GlebeBalance.ESSENCE_PER_STEP * GlebeBalance.TEEMING_TURNS / GlebeBalance.STEP_TICKS;
        double pit = DistillBalance.MAX_COILS * DistillBalance.COIL_ENERGY / DistillBalance.FIERY_ENERGY;
        assertThat(pours).isLessThan(pit / 4);
    }

    /** Any gardener's Herbal tells that a strain hides something breeding never gives, but holds it for met only once a strain shows it. */
    @Test
    void theHerbalTellsACarrierButMeetsTheGeneOnlyOnceShown()
    {
        var carrier = STEADY.hiding(TEEMING);
        for (boolean seesHidden : new boolean[] { false, true })
        {
            var herbal = new Herbal();
            assertThat(herbal.genes(Locus.STEADINESS)).containsExactly(DRIFTING, WILD, FIXED);
            herbal.cut(carrier, Origin.GLEBE, seesHidden);
            herbal.grow(carrier, seesHidden);
            var hidden = herbal.hidden(carrier, Locus.STEADINESS, seesHidden);
            assertThat(hidden.sure()).isTrue();
            assertThat(hidden.gene()).isEqualTo(TEEMING);
            assertThat(herbal.met()).doesNotContainKey(TEEMING);
            assertThat(herbal.genes(Locus.STEADINESS)).containsExactly(DRIFTING, WILD, FIXED, TEEMING);

            herbal.graft(carrier, carrier, STEADY.bent(TEEMING), null, seesHidden);
            assertThat(herbal.met()).containsKey(TEEMING);
        }
        var plain = new Herbal();
        assertThat(plain.hidden(STEADY.bent(DRIFTING), Locus.STEADINESS, false).may()).as("one that carries none").doesNotContain(TEEMING);
    }

    @Test
    void itWaitsOnSportAsWildDoes()
    {
        assertThat(GlebeStudies.unstudied(STEADY.bent(TEEMING), List.of())).isEqualTo(GlebeStudies.SPORT);
        assertThat(GlebeStudies.unstudied(STEADY.hiding(TEEMING), List.of())).isNull();
    }

    private static int stepsToRipen(Genome strain, boolean dormant)
    {
        var garden = new Garden(1, 1);
        garden.dormant = dormant;
        garden.glebe.plant(strain, at(0, 0));
        var random = new SplittableRandom(1);
        for (int step = 1; step <= 100; step++)
        {
            GlebeTest.round(garden.glebe, garden, random);
            if (garden.glebe.cell(at(0, 0)).stage() == Glebe.Stage.RIPE)
                return step;
        }
        return Integer.MAX_VALUE;
    }

    /** How many sports the founder of a small full field throws in a while, over several fields. */
    private static int sports(Genome strain, boolean dormant)
    {
        int thrown = 0;
        for (long seed = 0; seed < 40; seed++)
        {
            var garden = new Garden(6, 6);
            garden.dormant = dormant;
            garden.conceives = false;
            for (int x = 0; x < 6; x++)
                for (int z = 0; z < 6; z++)
                    if (x == 0 && z == 0)
                        garden.glebe.plant(strain, at(0, 0));
                    else
                        garden.glebe.sow(0, at(x, z));
            var random = new SplittableRandom(seed);
            for (int step = 0; step < 80; step++)
                garden.glebe.step(0, garden, random);
            thrown += (int) garden.glebe.tilled().stream().filter(tilled -> tilled.tilling() == Glebe.Tilling.SPORTED).count();
        }
        return thrown;
    }
}
