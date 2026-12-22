package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.SplittableRandom;

import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static net.voxelindustry.voidheart.common.content.glebe.GlebeField.at;
import static net.voxelindustry.voidheart.common.content.glebe.GlebeTest.round;
import static org.assertj.core.api.Assertions.assertThat;

/** What the Sessile, Rhizome, Symbiont and Parasitic genes do beyond their weights and rivalry numbers. */
class GlebeGenesTest
{
    private static final int RIPE = GlebeBalance.RIPE_STEPS;

    /** Two lineages of one cell each, side by side, at the given ages. */
    private static Glebe pair(Genome west, int westAge, Genome east, int eastAge)
    {
        return Glebe.restore(3, 3, List.of(new Glebe.SavedLineage(1, 64), new Glebe.SavedLineage(2, 64)),
                List.of(new Glebe.SavedPlanting(1, 1, west), new Glebe.SavedPlanting(2, 2, east)),
                List.of(new Glebe.SavedCell(at(4, 4), 1, westAge), new Glebe.SavedCell(at(5, 4), 2, eastAge)));
    }

    @Test
    void aSessileStrainFillsOutOneSmallClumpAndStops()
    {
        var field = new GlebeField(32, 32);
        var glebe = new Glebe();
        var planting = glebe.plant(Genome.pure(CARPET, SESSILE, LIGHT, NOTHING, INERT, YIELDS, FIXED), at(16, 16));
        var random = new SplittableRandom(3);
        for (int step = 0; step < 600; step++)
            round(glebe, field, random);
        assertThat(planting.size()).isEqualTo(GlebeBalance.SESSILE_CELLS);
        for (long cell : planting.cells())
            assertThat(Math.max(Math.abs(BlockPos.getX(cell) - 16), Math.abs(BlockPos.getZ(cell) - 16))).isLessThanOrEqualTo(GlebeBalance.SESSILE_CELLS / 2);
    }

    @Test
    void aSessileCellHoldsHarderThanARunnersAgainstARival()
    {
        var field = new GlebeField(16, 16);
        var overgrows = Genome.pure(CARPET, RUNNER, LIGHT, NOTHING, INERT, OVERGROWS, FIXED);
        var runner = pair(Genome.pure(CARPET, RUNNER, LIGHT, NOTHING, INERT, YIELDS, FIXED), RIPE, overgrows, RIPE);
        var sessile = pair(Genome.pure(CARPET, SESSILE, LIGHT, NOTHING, INERT, YIELDS, FIXED), RIPE, overgrows, RIPE);
        assertThat(sessile.takeOdds(at(5, 4), at(4, 4), field)).isLessThan(runner.takeOdds(at(5, 4), at(4, 4), field));
    }

    @Test
    void neitherRootingNorTendingHoldsAgainstFlesh()
    {
        var field = new GlebeField(16, 16);
        var plain = pair(Genome.pure(CARPET, RUNNER, LIGHT, NOTHING, INERT, YIELDS, FIXED), RIPE,
                Genome.pure(CARPET, RUNNER, LIGHT, NOTHING, INERT, YIELDS, FIXED), RIPE);
        var rooted = pair(Genome.pure(CARPET, SESSILE, LIGHT, NOTHING, INERT, YIELDS, FIXED), RIPE,
                Genome.pure(CARPET, RUNNER, LIGHT, NOTHING, INERT, SYMBIONT, FIXED), RIPE);
        assertThat(rooted.invadeOdds(at(4, 4), Genome.BREACH_FLESH, field)).isEqualTo(plain.invadeOdds(at(4, 4), Genome.BREACH_FLESH, field));
    }

    @Test
    void onlyRipeFedOvergrowsCellsLivingOnSeepReclaimFlesh()
    {
        var field = new GlebeField(16, 16);
        var reclaims = Genome.pure(CARPET, RUNNER, SEEP, NOTHING, INERT, OVERGROWS, FIXED);
        assertThat(pair(reclaims, RIPE, reclaims, RIPE - 1).reclaimers(1, field, () -> 0)).containsExactly(at(4, 4));
        assertThat(pair(reclaims, RIPE, reclaims, RIPE - 1).reclaimers(2, field, () -> 0)).isEmpty();
        assertThat(pair(reclaims, RIPE, reclaims, RIPE).reclaimers(1, field, () -> GlebeBalance.RECLAIM_ODDS)).isEmpty();
        for (var other : List.of(Genome.pure(CARPET, RUNNER, SEEP, NOTHING, INERT, HOLDS, FIXED), Genome.pure(CARPET, RUNNER, LIGHT, NOTHING, INERT, OVERGROWS, FIXED)))
            assertThat(pair(other, RIPE, other, RIPE).reclaimers(1, field, () -> 0)).isEmpty();
        field.feed = (position, allele) -> false;
        assertThat(pair(reclaims, RIPE, reclaims, RIPE).reclaimers(1, field, () -> 0)).isEmpty();
    }

    @Test
    void aRhizomeSendsUpWhatItLostFarFromWhatItKept()
    {
        // Each regrowth is a chance, so over several plantings a good share come back far; a runner creeps at most a block a step, never 13 in 12 steps
        int grown = 0;
        int farBack = 0;
        for (int seed = 0; seed < 16; seed++)
        {
            var field = new GlebeField(40, 3);
            var glebe = new Glebe();
            var planting = glebe.plant(Genome.pure(CARPET, RHIZOME, LIGHT, NOTHING, INERT, YIELDS, FIXED), at(0, 1));
            var random = new SplittableRandom(seed);
            for (int step = 0; step < 800 && reach(planting) < 20; step++)
                round(glebe, field, random);
            if (reach(planting) < 20)
                continue;
            grown++;

            // Cut down to its first few blocks: a runner could only creep back, a rhizome comes up where it was
            for (long cell : planting.cells())
            {
                if (BlockPos.getX(cell) > 2)
                    glebe.remove(cell);
            }
            for (int step = 0; step < 12; step++)
            {
                round(glebe, field, random);
                if (reach(planting) >= 15)
                {
                    farBack++;
                    break;
                }
            }
        }
        assertThat(grown).as("plantings that spread 20 blocks").isGreaterThanOrEqualTo(6);
        assertThat(farBack).as("plantings with a cell back 12 blocks past any they kept, of " + grown).isGreaterThanOrEqualTo(grown / 3);
    }

    private static int reach(Glebe.Planting planting)
    {
        int furthest = Integer.MIN_VALUE;
        for (long cell : planting.cells())
            furthest = Math.max(furthest, BlockPos.getX(cell));
        return furthest;
    }

    @Test
    void aSymbiontRipensItsNeighbourUnfedButNeverSendsItSpreading()
    {
        var field = new GlebeField(16, 16);
        field.feed = (position, allele) -> false;
        var plain = Genome.pure(CARPET, RUNNER, LIGHT, NOTHING, INERT, YIELDS, FIXED);
        var symbiont = Genome.pure(CARPET, RUNNER, LIGHT, NOTHING, INERT, SYMBIONT, FIXED);
        var random = new SplittableRandom(5);

        var tended = pair(plain, 0, symbiont, RIPE);
        var alone = pair(plain, 0, Genome.pure(CARPET, RUNNER, LIGHT, NOTHING, INERT, YIELDS, FIXED), RIPE);
        for (int step = 0; step < RIPE + 2; step++)
        {
            tended.step(1, field, random);
            alone.step(1, field, random);
        }
        assertThat(tended.cell(at(4, 4)).stage()).isEqualTo(Glebe.Stage.RIPE);
        assertThat(tended.planting(1).size()).as("ripened, but not spread while unfed").isEqualTo(1);
        assertThat(alone.cell(at(4, 4)).stage()).isEqualTo(Glebe.Stage.SPROUT);
    }

    @Test
    void aSymbiontMakesItsNeighbourHoldHarder()
    {
        var field = new GlebeField(16, 16);
        var overgrows = Genome.pure(CARPET, RUNNER, LIGHT, NOTHING, INERT, OVERGROWS, FIXED);
        var tended = Glebe.restore(4, 4, List.of(new Glebe.SavedLineage(1, 64), new Glebe.SavedLineage(2, 64), new Glebe.SavedLineage(3, 64)),
                List.of(new Glebe.SavedPlanting(1, 1, Genome.pure(CARPET, RUNNER, LIGHT, NOTHING, INERT, YIELDS, FIXED)),
                        new Glebe.SavedPlanting(2, 2, overgrows),
                        new Glebe.SavedPlanting(3, 3, Genome.pure(CARPET, RUNNER, LIGHT, NOTHING, INERT, SYMBIONT, FIXED))),
                List.of(new Glebe.SavedCell(at(4, 4), 1, RIPE), new Glebe.SavedCell(at(5, 4), 2, RIPE), new Glebe.SavedCell(at(4, 5), 3, RIPE)));
        var alone = pair(Genome.pure(CARPET, RUNNER, LIGHT, NOTHING, INERT, YIELDS, FIXED), RIPE, overgrows, RIPE);
        assertThat(tended.takeOdds(at(5, 4), at(4, 4), field)).isLessThan(alone.takeOdds(at(5, 4), at(4, 4), field));
    }

    @Test
    void aSymbiontOfAnotherHabitTendsNothing()
    {
        var field = new GlebeField(16, 16);
        field.feed = (position, allele) -> false;
        var glebe = pair(Genome.pure(CARPET, RUNNER, LIGHT, NOTHING, INERT, YIELDS, FIXED), 0,
                Genome.pure(ROOT, RUNNER, LIGHT, NOTHING, INERT, SYMBIONT, FIXED), RIPE);
        var random = new SplittableRandom(5);
        for (int step = 0; step < RIPE + 2; step++)
            glebe.step(1, field, random);
        assertThat(glebe.cell(at(4, 4)).stage()).isEqualTo(Glebe.Stage.SPROUT);
    }

    @Test
    void aParasiteFeedsOnItsHostWhateverItsOwnFeed()
    {
        var field = new GlebeField(16, 16);
        // Only Light feeds; the parasite asks for Void
        field.feed = (position, allele) -> allele == LIGHT;
        var parasite = Genome.pure(CARPET, RUNNER, VOID, NOTHING, INERT, PARASITIC, FIXED);
        var host = Genome.pure(CARPET, SESSILE, LIGHT, FRUIT, INERT, HOLDS, FIXED);
        var glebe = pair(parasite, 0, host, RIPE);
        var random = new SplittableRandom(9);
        for (int step = 0; step < RIPE + 2; step++)
            glebe.step(1, field, random);
        assertThat(glebe.cell(at(4, 4)).stage()).isEqualTo(Glebe.Stage.RIPE);

        var starved = pair(parasite, 0, host, RIPE);
        starved.remove(at(5, 4));
        for (int step = 0; step < RIPE + 2; step++)
            starved.step(1, field, random);
        assertThat(starved.cell(at(4, 4)).stage()).as("with no host it starves").isEqualTo(Glebe.Stage.SPROUT);
    }

    @Test
    void aRipeParasiteDrainsARipeRivalBackToGrown()
    {
        var field = new GlebeField(16, 16);
        var parasite = Genome.pure(CARPET, SESSILE, LIGHT, NOTHING, INERT, PARASITIC, FIXED);
        var host = Genome.pure(CARPET, SESSILE, LIGHT, FRUIT, INERT, HOLDS, FIXED);
        var glebe = pair(parasite, RIPE, host, RIPE);
        var random = new SplittableRandom(2);
        boolean drained = false;
        for (int step = 0; step < 60 && !drained; step++)
        {
            for (var change : glebe.step(1, field, random))
                drained |= change.position() == at(5, 4) && change.planting() == 2 && change.stage() == Glebe.Stage.GROWN;
        }
        assertThat(drained).isTrue();
        assertThat(glebe.cell(at(5, 4)).planting()).as("drained, not taken").isEqualTo(2);
    }

    @Test
    void aSporeCellWithNoGroundBesideItStillSpreadsFurtherOff()
    {
        // Ground only every third block, so no cell ever has a side to creep to
        var field = new GlebeField(16, 16);
        GlebeGround sparse = new GlebeGround()
        {
            @Override
            public boolean holds(long position, Allele habit, int lineage)
            {
                return field.holds(position, habit, lineage) && BlockPos.getX(position) % 3 == 0 && BlockPos.getZ(position) % 3 == 0;
            }

            @Override
            public boolean barred(long from, long to)
            {
                return field.barred(from, to);
            }

            @Override
            public boolean fed(long position, Allele feed)
            {
                return true;
            }
        };
        var glebe = new Glebe();
        var spores = glebe.plant(Genome.pure(CARPET, SPORE, LIGHT, NOTHING, INERT, YIELDS, FIXED), at(6, 6));
        var runner = glebe.plant(Genome.pure(CARPET, RUNNER, LIGHT, NOTHING, INERT, YIELDS, FIXED), at(12, 12));
        var random = new SplittableRandom(5);
        for (int step = 0; step < 200; step++)
            round(glebe, sparse, random);
        assertThat(spores.size()).as("spore cells").isGreaterThan(1);
        assertThat(runner.size()).as("runner cells").isEqualTo(1);
    }

    @Test
    void restoringTwoEmptyPlantingsOfOneLineageDropsBoth()
    {
        var genome = Genome.pure(CARPET, RUNNER, LIGHT, NOTHING, INERT, YIELDS, FIXED);
        var glebe = Glebe.restore(3, 2, List.of(new Glebe.SavedLineage(1, 64)),
                List.of(new Glebe.SavedPlanting(1, 1, genome), new Glebe.SavedPlanting(2, 1, genome)), List.of());
        assertThat(glebe.plantings()).isEmpty();
        assertThat(glebe.lineage(1)).isNull();
    }

    @Test
    void harvestingACellWakesTheRivalBesideIt()
    {
        var plain = Genome.pure(CARPET, RUNNER, LIGHT, NOTHING, INERT, YIELDS, FIXED);
        var glebe = pair(plain, RIPE, plain, RIPE);
        // Salted round, so each ripe cell's one side is the other, which a ripe rival can't take
        var field = new GlebeField(16, 16);
        for (int[] spot : new int[][] { { 3, 4 }, { 4, 3 }, { 4, 5 }, { 6, 4 }, { 5, 3 }, { 5, 5 } })
            field.salt(spot[0], spot[1]);
        var random = new SplittableRandom(3);
        for (int step = 0; step < 4; step++)
            round(glebe, field, random);
        assertThat(glebe.planting(1).cost()).as("the west cell rests").isZero();

        glebe.harvest(at(5, 4));
        assertThat(glebe.planting(1).cost()).as("the west cell looks again at its grown neighbour").isEqualTo(1);
    }
}
