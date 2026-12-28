package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.SplittableRandom;
import java.util.random.RandomGenerator;

import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static net.voxelindustry.voidheart.common.content.glebe.GlebeField.at;
import static org.assertj.core.api.Assertions.assertThat;

class GlebeTest
{
    static final Genome LIGHT_STRAIN = GenomeTest.PLAIN;
    static final Genome HEAVY_STRAIN = Genome.pure(CANOPY, RUNNER, VOID, ESSENCE, HUNGRY, PARASITIC, FIXED);
    static final Genome YIELDING   = Genome.pure(YIELDS, FIXED);
    static final Genome HOLDING    = Genome.pure(HOLDS, FIXED);
    static final Genome OVERGROWER = Genome.pure(OVERGROWS, FIXED);
    static final Genome FLESH      = Genome.BREACH_FLESH;
    static final Genome STEADY     = LIGHT_STRAIN.with(Locus.STEADINESS, FIXED, true).with(Locus.STEADINESS, FIXED, false);

    /** Steps every planting once, as one round of the clock. */
    static void round(Glebe glebe, GlebeGround ground, RandomGenerator random)
    {
        for (var planting : glebe.plantings())
            glebe.step(planting.id(), ground, random);
    }

    static int stepsToFill(Genome genome, long seed)
    {
        var field = new GlebeField(64, 64);
        var glebe = new Glebe();
        var planting = glebe.plant(genome, at(32, 32));
        var random = new SplittableRandom(seed);
        int reach = genome.reach();
        for (int step = 1; step <= 2000; step++)
        {
            round(glebe, field, random);
            assertThat(glebe.lineage(planting.lineage()).count()).isLessThanOrEqualTo(reach);
            if (glebe.lineage(planting.lineage()).count() == reach)
                return step;
        }
        return Integer.MAX_VALUE;
    }

    @Test
    void aLightStrainFillsItsReachInAboutAnHour()
    {
        assertThat(LIGHT_STRAIN.reach()).isEqualTo(256);
        int total = 0;
        for (long seed = 0; seed < 8; seed++)
            total += stepsToFill(LIGHT_STRAIN, seed);
        // An hour is 450 steps of 8 seconds.
        assertThat(total / 8).isBetween(380, 540);
    }

    @Test
    void aHeavyStrainFillsASmallerReachInAboutTwoHours()
    {
        assertThat(HEAVY_STRAIN.weight()).isEqualTo(16);
        assertThat(HEAVY_STRAIN.reach()).isEqualTo(32);
        int total = 0;
        for (long seed = 0; seed < 8; seed++)
            total += stepsToFill(HEAVY_STRAIN, seed);
        // Two hours is 900 steps of 8 seconds.
        assertThat(total / 8).isBetween(740, 1060);
    }

    /** A sprout holds its ground without spreading, and gives no scion until it is ripe. */
    @Test
    void aSproutNeitherSpreadsNorGivesAScion()
    {
        for (long seed = 0; seed < 50; seed++)
        {
            var field = new GlebeField(16, 16);
            var glebe = new Glebe();
            var planting = glebe.plant(STEADY, at(8, 8));
            var random = new SplittableRandom(seed);
            for (int step = 1; step < GlebeBalance.GROWN_STEPS; step++)
                round(glebe, field, random);
            assertThat(planting.size()).isEqualTo(1);
            assertThat(glebe.givesScion(at(8, 8))).isFalse();
            for (int step = GlebeBalance.GROWN_STEPS; step < GlebeBalance.RIPE_STEPS; step++)
                round(glebe, field, random);
            assertThat(glebe.givesScion(at(8, 8))).as("grown but not ripe").isFalse();
            round(glebe, field, random);
            assertThat(glebe.givesScion(at(8, 8))).as("ripe").isTrue();
        }
    }

    /** One that sprang where its feed never reaches would otherwise stand there for good without ever giving its strain. */
    @Test
    void aSportsOddPlantGivesAScionUnripe()
    {
        var field = new GlebeField(16, 16);
        var glebe = new Glebe();
        var planting = glebe.plant(STEADY, at(8, 8));
        glebe.sport(planting, at(8, 8), Pressure.WATER, field, new SplittableRandom(1), new java.util.ArrayList<>());
        assertThat(glebe.cell(at(8, 8)).stage()).isEqualTo(Glebe.Stage.SPROUT);
        assertThat(glebe.givesScion(at(8, 8))).isTrue();
    }

    @Test
    void aLineagesFounderIsTheOldestOfItStillStanding()
    {
        var cells = new java.util.ArrayList<Glebe.SavedCell>();
        for (int planting = 0; planting < 3; planting++)
            cells.add(new Glebe.SavedCell(at(planting * 3, 0), planting, GlebeBalance.RIPE_STEPS));
        var glebe = Glebe.restore(3, 2, List.of(new Glebe.SavedLineage(0, 256), new Glebe.SavedLineage(1, 256)),
                List.of(new Glebe.SavedPlanting(0, 1, HOLDING), new Glebe.SavedPlanting(1, 0, LIGHT_STRAIN), new Glebe.SavedPlanting(2, 0, YIELDING)), cells);
        assertThat(glebe.founder(0).genome()).isEqualTo(LIGHT_STRAIN);
        assertThat(glebe.founder(1).genome()).isEqualTo(HOLDING);
        assertThat(glebe.founder(7)).isNull();
    }

    @Test
    void aSettledGlebeCostsNothingAndChangesNothing()
    {
        var field = new GlebeField(64, 64);
        var glebe = new Glebe();
        var planting = glebe.plant(STEADY, at(32, 32));
        var random = new SplittableRandom(1);
        for (int step = 0; step < 600; step++)
            round(glebe, field, random);
        assertThat(glebe.lineage(planting.lineage()).count()).isEqualTo(256);
        assertThat(glebe.cost(planting.id())).isZero();
        assertThat(glebe.step(planting.id(), field, random)).isEmpty();
    }

    @Test
    void cellsTakeOnlyGroundTheirFeedReaches()
    {
        var field = new GlebeField(64, 64);
        field.feed = (position, allele) -> BlockPos.getX(position) < 20;
        var glebe = new Glebe();
        glebe.plant(LIGHT_STRAIN, at(10, 32));
        var random = new SplittableRandom(2);
        for (int step = 0; step < 400; step++)
            round(glebe, field, random);
        for (var planting : glebe.plantings())
            for (long cell : planting.cells())
                assertThat(BlockPos.getX(cell)).isLessThan(20);
    }

    @Test
    void saltStopsAStrain()
    {
        var field = new GlebeField(64, 64);
        for (int z = 0; z < 64; z++)
            field.salt(30, z);
        var glebe = new Glebe();
        glebe.plant(LIGHT_STRAIN, at(25, 32));
        var random = new SplittableRandom(3);
        for (int step = 0; step < 600; step++)
            round(glebe, field, random);
        for (var planting : glebe.plantings())
            for (long cell : planting.cells())
                assertThat(BlockPos.getX(cell)).isLessThan(30);
    }

    @Test
    void sporesAndRhizomesDontJumpSalt()
    {
        for (var spread : new Allele[] { SPORE, RHIZOME })
        {
            var field = new GlebeField(64, 64);
            for (int z = 0; z < 64; z++)
                field.salt(30, z);
            var glebe = new Glebe();
            glebe.plant(Genome.pure(spread, FIXED), at(26, 32));
            var random = new SplittableRandom(13);
            for (int step = 0; step < 800; step++)
                round(glebe, field, random);
            for (var planting : glebe.plantings())
                for (long cell : planting.cells())
                    assertThat(BlockPos.getX(cell)).as(spread.name()).isLessThan(30);
        }
    }

    @Test
    void aStarvedGlebeRestsButNeverDies()
    {
        var field = new GlebeField(64, 64);
        var glebe = new Glebe();
        var planting = glebe.plant(STEADY, at(32, 32));
        var random = new SplittableRandom(4);
        for (int step = 0; step < 60; step++)
            round(glebe, field, random);
        int grown = glebe.lineage(planting.lineage()).count();
        field.feed = (position, allele) -> false;
        for (int step = 0; step < 300; step++)
            assertThat(glebe.step(planting.id(), field, random)).isEmpty();
        assertThat(glebe.lineage(planting.lineage()).count()).isEqualTo(grown);
    }

    @Test
    void aWildLineageReshufflesItsGenesButNeverPassesItsReach()
    {
        var field = new GlebeField(96, 96);
        var glebe = new Glebe();
        var wild = LIGHT_STRAIN.with(Locus.STEADINESS, WILD, true).with(Locus.STEADINESS, WILD, false);
        var founder = glebe.plant(wild, at(48, 48));
        int reach = wild.reach();
        var random = new SplittableRandom(5);
        for (int step = 0; step < 2000; step++)
        {
            round(glebe, field, random);
            int held = 0;
            for (var planting : glebe.plantings())
                if (planting.lineage() == founder.lineage())
                    held += planting.size();
            assertThat(held).isLessThanOrEqualTo(reach);
        }
        assertThat(glebe.plantings().size()).isGreaterThan(1);
    }

    static int[] contest(Genome west, Genome east, int steps, long seed)
    {
        var field = new GlebeField(20, 10);
        var glebe = new Glebe();
        var a = glebe.plant(west, at(2, 5));
        var b = glebe.plant(east, at(17, 5));
        var random = new SplittableRandom(seed);
        for (int step = 0; step < steps; step++)
            round(glebe, field, random);
        var first = glebe.lineage(a.lineage());
        var second = glebe.lineage(b.lineage());
        return new int[] { first == null ? 0 : first.count(), second == null ? 0 : second.count() };
    }

    @Test
    void anOvergrowerPushesIntoAYieldingStrain()
    {
        var held = contest(YIELDING, OVERGROWER, 1500, 6);
        assertThat(held[1]).isGreaterThan(150);
        assertThat(held[0] + held[1]).isEqualTo(200);
    }

    @Test
    void aHoldingStrainKeepsWhatItTook()
    {
        var early = contest(HOLDING, OVERGROWER, 900, 7);
        var late = contest(HOLDING, OVERGROWER, 4500, 7);
        assertThat(early[0]).isGreaterThan(60);
        assertThat(late[0]).isEqualTo(early[0]);
    }

    @Test
    void aBreachsFleshOvergrowsAnOvergrower()
    {
        var held = contest(OVERGROWER, FLESH, 2000, 8);
        assertThat(held[1]).isGreaterThan(170);
    }

    @Test
    void aFedRipeHoldingStrainHoldsAgainstFlesh()
    {
        var field = new GlebeField(20, 10);
        var glebe = new Glebe();
        var holding = glebe.plant(HOLDING, at(2, 5));
        var random = new SplittableRandom(9);
        for (int step = 0; step < 180; step++)
            round(glebe, field, random);
        var flesh = glebe.plant(FLESH, at(19, 5), 400);
        for (int step = 0; step < 900; step++)
            round(glebe, field, random);
        int settled = glebe.lineage(holding.lineage()).count();
        assertThat(settled).isGreaterThan(40);
        for (int step = 0; step < 4500; step++)
        {
            round(glebe, field, random);
            int held = glebe.lineage(holding.lineage()).count();
            assertThat(held).isGreaterThanOrEqualTo(settled);
            settled = held;
        }
        assertThat(settled + glebe.lineage(flesh.lineage()).count()).isEqualTo(200);
    }

    @Test
    void theSameSeedGrowsAlike()
    {
        assertThat(contest(YIELDING, OVERGROWER, 400, 10)).isEqualTo(contest(YIELDING, OVERGROWER, 400, 10));
        assertThat(stepsToFill(LIGHT_STRAIN, 12)).isEqualTo(stepsToFill(LIGHT_STRAIN, 12));
    }

    @Test
    void aHarvestedCellGoesBackToGrownAndRipensAgain()
    {
        var field = new GlebeField(16, 16);
        var glebe = new Glebe();
        var planting = glebe.plant(Genome.pure(CARPET, SESSILE, LIGHT, FRUIT, INERT, YIELDS, FIXED), at(8, 8));
        long seed = planting.cells()[0];
        assertThat(glebe.harvest(seed)).as("an unripe cell gives nothing").isNull();
        var random = new SplittableRandom(1);
        for (int step = 0; step < GlebeBalance.RIPE_STEPS; step++)
            round(glebe, field, random);
        assertThat(glebe.cell(seed).stage()).isEqualTo(Glebe.Stage.RIPE);

        var change = glebe.harvest(seed);
        assertThat(change).isNotNull();
        assertThat(change.stage()).isEqualTo(Glebe.Stage.GROWN);
        assertThat(glebe.harvest(seed)).as("a cell just picked has nothing left").isNull();
        for (int step = 0; step < GlebeBalance.RIPE_STEPS - GlebeBalance.GROWN_STEPS; step++)
            round(glebe, field, random);
        assertThat(glebe.cell(seed).stage()).as("a picked cell ripens again").isEqualTo(Glebe.Stage.RIPE);
    }

    @Test
    void kinPlantingsSettleRatherThanTradeCellsForEver()
    {
        var field = new GlebeField(16, 16);
        var overgrows = Genome.pure(CARPET, RUNNER, LIGHT, NOTHING, INERT, OVERGROWS, FIXED);
        var yields = Genome.pure(CARPET, RUNNER, LIGHT, NOTHING, INERT, YIELDS, FIXED);
        // Two plantings of one lineage side by side, as a parent and its sport stand
        for (var sport : List.of(overgrows, yields))
        {
            var glebe = Glebe.restore(3, 2, List.of(new Glebe.SavedLineage(1, 64)),
                    List.of(new Glebe.SavedPlanting(1, 1, overgrows), new Glebe.SavedPlanting(2, 1, sport)),
                    List.of(new Glebe.SavedCell(at(4, 4), 1, GlebeBalance.RIPE_STEPS), new Glebe.SavedCell(at(5, 4), 2, GlebeBalance.RIPE_STEPS)));
            var random = new SplittableRandom(7);
            // Count the times either cell changes hands, not its growing back
            int moves = 0;
            int first = 1, second = 2;
            for (int step = 0; step < 200; step++)
            {
                for (var planting : List.copyOf(glebe.plantings()))
                    glebe.step(planting.id(), field, random);
                if (glebe.cell(at(4, 4)).planting() != first)
                    moves++;
                if (glebe.cell(at(5, 4)).planting() != second)
                    moves++;
                first = glebe.cell(at(4, 4)).planting();
                second = glebe.cell(at(5, 4)).planting();
            }
            if (sport == overgrows)
                assertThat(moves).as("two Overgrows kin, each able to take the other's ground, leave it be").isZero();
            else
            {
                assertThat(glebe.cell(at(5, 4)).planting()).as("Overgrows takes its Yields kin's cell").isEqualTo(1);
                assertThat(moves).as("and its kin never takes it back").isEqualTo(1);
            }
        }
    }

    @Test
    void anOfferingBringsACellOnAStageAndNoFurtherThanRipe()
    {
        var glebe = new Glebe();
        long seed = glebe.plant(Genome.pure(CARPET, SESSILE, LIGHT, FRUIT, INERT, YIELDS, FIXED), at(8, 8)).cells()[0];
        assertThat(glebe.quicken(at(1, 1), new GlebeField(16, 16))).as("bare ground").isNull();

        var change = glebe.quicken(seed, new GlebeField(16, 16));
        assertThat(change).isNotNull();
        assertThat(change.stage()).as("a sprout quickened").isEqualTo(Glebe.Stage.GROWN);
        assertThat(glebe.quicken(seed, new GlebeField(16, 16)).stage()).as("a grown cell quickened").isEqualTo(Glebe.Stage.RIPE);
        assertThat(glebe.quicken(seed, new GlebeField(16, 16))).as("a ripe cell has no stage left").isNull();
        assertThat(glebe.harvest(seed)).as("a quickened cell gives its yield").isNotNull();
    }

    @Test
    void onlyARipeFedHoldsStrainKeepsItsGroundAgainstBreachFlesh()
    {
        var field = new GlebeField(16, 16);
        var glebe = new Glebe();
        long holds = glebe.plant(Genome.pure(CARPET, BUD, LIGHT, NOTHING, INERT, HOLDS, FIXED), at(4, 4)).cells()[0];
        long yields = glebe.plant(Genome.pure(CARPET, BUD, LIGHT, NOTHING, INERT, YIELDS, FIXED), at(10, 10)).cells()[0];
        assertThat(glebe.invadeOdds(at(1, 1), FLESH, field)).as("bare ground").isEqualTo(1);
        assertThat(glebe.invadeOdds(holds, FLESH, field)).as("a sprouting Holds cell").isEqualTo(GlebeBalance.CONTEST_ODDS);

        var random = new SplittableRandom(3);
        for (int step = 0; step < GlebeBalance.RIPE_STEPS; step++)
            round(glebe, field, random);
        assertThat(glebe.invadeOdds(holds, FLESH, field)).as("a ripe, fed Holds cell").isZero();
        assertThat(glebe.invadeOdds(yields, FLESH, field)).as("a ripe Yields cell").isEqualTo(1);

        field.feed = (position, allele) -> false;
        assertThat(glebe.invadeOdds(holds, FLESH, field)).as("a ripe Holds cell starved").isEqualTo(GlebeBalance.CONTEST_ODDS);
    }
}
