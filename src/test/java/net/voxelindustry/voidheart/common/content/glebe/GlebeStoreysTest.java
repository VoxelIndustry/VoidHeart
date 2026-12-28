package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;

import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static net.voxelindustry.voidheart.common.content.glebe.GlebeTest.round;
import static net.voxelindustry.voidheart.common.content.glebe.StoreyField.LEAVES;
import static net.voxelindustry.voidheart.common.content.glebe.StoreyField.SOIL;
import static net.voxelindustry.voidheart.common.content.glebe.StoreyField.SURFACE;
import static net.voxelindustry.voidheart.common.content.glebe.StoreyField.at;
import static org.assertj.core.api.Assertions.assertThat;

/** What the habits of one side give each other: a root its feed, a canopy its shade, a stalk its stem, a creeper its hold and a Symbiont its care. */
class GlebeStoreysTest
{
    private static final int RIPE  = GlebeBalance.RIPE_STEPS;
    private static final int GROWN = GlebeBalance.GROWN_STEPS;
    private static final int POND  = 4;

    private record Bed(Genome genome, int age, long... cells)
    {
    }

    /** One lineage to each bed, numbered from 1 in order, its cells at the bed's age. */
    private static Glebe laid(Bed... beds)
    {
        var lineages = new java.util.ArrayList<Glebe.SavedLineage>();
        var plantings = new java.util.ArrayList<Glebe.SavedPlanting>();
        var cells = new java.util.ArrayList<Glebe.SavedCell>();
        for (int bed = 0; bed < beds.length; bed++)
        {
            int id = bed + 1;
            lineages.add(new Glebe.SavedLineage(id, 256));
            plantings.add(new Glebe.SavedPlanting(id, id, beds[bed].genome));
            for (long cell : beds[bed].cells)
                cells.add(new Glebe.SavedCell(cell, id, beds[bed].age));
        }
        return Glebe.restore(beds.length + 1, beds.length + 1, lineages, plantings, cells);
    }

    /** Water at the near end alone; everything else everywhere but the dark, under an open sky. */
    private static StoreyField byAPond(Glebe glebe, int width, int depth)
    {
        var field = new StoreyField(glebe, width, depth);
        field.feed = (position, feed) -> feed == WATER ? BlockPos.getX(position) <= POND : feed != DARK;
        return field;
    }

    private static Genome strain(Allele... genes)
    {
        return Genome.pure(genes).with(Locus.STEADINESS, FIXED, true).with(Locus.STEADINESS, FIXED, false);
    }

    private static long[] row(int y, int from, int to)
    {
        long[] cells = new long[to - from + 1];
        for (int x = from; x <= to; x++)
            cells[x - from] = at(x, y, 0);
        return cells;
    }

    private static boolean fed(Glebe glebe, long position, Genome strain, GlebeGround ground)
    {
        return glebe.wouldFeed(position, strain, lineage -> true, ground);
    }

    private static int furthest(Glebe.Planting planting)
    {
        return Arrays.stream(planting.cells()).mapToInt(BlockPos::getX).max().orElseThrow();
    }

    @Test
    void aRootGivesItsFeedToWhateverOfItsSideGrowsOverIt()
    {
        var glebe = laid(new Bed(strain(ROOT, WATER), GROWN, row(SOIL, POND, 10)));
        var field = byAPond(glebe, 24, 1);
        for (var habit : List.of(CARPET, STALK, CREEPER))
            assertThat(fed(glebe, at(10, SURFACE, 0), strain(habit, WATER), field)).as(habit + " over it").isTrue();
        assertThat(fed(glebe, at(10, LEAVES, 0), strain(CANOPY, WATER), field)).as("canopy over it").isTrue();

        assertThat(fed(glebe, at(11, SURFACE, 0), strain(CARPET, WATER), field)).as("beside it").isFalse();
        assertThat(fed(glebe, at(10, SOIL + GlebeBalance.ROOT_LENDS + 1, 0), strain(CREEPER, WATER), field)).as("too high over it").isFalse();
        assertThat(glebe.wouldFeed(at(10, SURFACE, 0), strain(CARPET, WATER), lineage -> false, field)).as("another side's").isFalse();
        field.feed = (position, feed) -> feed == WATER && BlockPos.getX(position) <= POND;
        assertThat(fed(glebe, at(10, SURFACE, 0), strain(CARPET, LEY), field)).as("another feed").isFalse();
    }

    @Test
    void aRootCarriesOnlySoFarAndOnlyThroughGrownCellsInOneRun()
    {
        int last = POND + GlebeBalance.ROOT_CARRY;
        var root = strain(ROOT, WATER);
        var water = strain(CARPET, WATER);
        var long1 = laid(new Bed(root, GROWN, row(SOIL, POND, last + 2)));
        assertThat(fed(long1, at(last, SURFACE, 0), water, byAPond(long1, 32, 1))).isTrue();
        assertThat(fed(long1, at(last + 1, SURFACE, 0), water, byAPond(long1, 32, 1))).isFalse();

        long1.hew(at(8, SOIL, 0));
        assertThat(fed(long1, at(9, SURFACE, 0), water, byAPond(long1, 32, 1))).as("past a sprout").isFalse();
        assertThat(fed(long1, at(7, SURFACE, 0), water, byAPond(long1, 32, 1))).as("short of it").isTrue();

        // Another root of the side takes nothing on from it: one strain's length is all the feed runs
        var two = laid(new Bed(root, GROWN, row(SOIL, POND, 7)), new Bed(root, GROWN, row(SOIL, 8, 12)));
        assertThat(fed(two, at(10, SURFACE, 0), water, byAPond(two, 32, 1))).isFalse();
    }

    @Test
    void aRootRunsInlandAndACarpetFollowsItAndBothComeToRest()
    {
        var glebe = new Glebe();
        var field = byAPond(glebe, 40, 3);
        var root = glebe.plant(strain(ROOT, WATER), at(POND, SOIL, 1));
        var random = new SplittableRandom(4);
        // The carpet fills the pond's bank and rests there, before the root has got anywhere
        var carpet = glebe.plant(strain(CARPET, WATER), at(POND, SURFACE, 1));
        for (int step = 0; step < 2700; step++)
            round(glebe, field, random);
        assertThat(furthest(root)).isEqualTo(POND + GlebeBalance.ROOT_CARRY);
        assertThat(furthest(carpet)).isEqualTo(POND + GlebeBalance.ROOT_CARRY);
        assertThat(glebe.cost(root.id()) + glebe.cost(carpet.id())).as("cells still looked at").isZero();
    }

    @Test
    void aCarpetRestingShortOfARootLooksAgainOnceTheFeedComes()
    {
        // The carpet rests ripe at the water's edge; the root under the ground past it has yet to grow
        var glebe = laid(new Bed(strain(ROOT, WATER), 0, row(SOIL, POND, 10)), new Bed(strain(CARPET, WATER), RIPE, row(SURFACE, 0, POND)));
        var field = byAPond(glebe, 11, 1);
        var random = new SplittableRandom(8);
        glebe.step(2, field, random);
        assertThat(glebe.cost(2)).as("the carpet at rest").isZero();
        for (int step = 0; step < 400; step++)
            round(glebe, field, random);
        assertThat(furthest(glebe.planting(2))).isEqualTo(10);
    }

    @Test
    void theDarkIsNothingToCarryButACanopyShades()
    {
        var dark = strain(CARPET, DARK);
        // A root deep in the soil is in the dark, and gives none of it
        var rooted = laid(new Bed(strain(ROOT, DARK), RIPE, at(3, SOIL - 1, 0)));
        var night = byAPond(rooted, 8, 1);
        night.feed = (position, feed) -> feed != DARK || BlockPos.getY(position) < SOIL;
        assertThat(fed(rooted, at(3, SURFACE, 0), dark, night)).isFalse();

        var shaded = laid(new Bed(strain(CANOPY, LIGHT, FRUIT), GROWN, at(3, LEAVES, 0)));
        var day = byAPond(shaded, 8, 1);
        assertThat(fed(shaded, at(3, SURFACE, 0), dark, day)).isTrue();
        assertThat(fed(shaded, at(3, SOIL, 0), strain(ROOT, DARK), day)).as("a root under it").isTrue();
        assertThat(fed(shaded, at(3, SURFACE, 0), strain(CARPET, LIGHT), day)).as("the light still reaches under it").isTrue();
        assertThat(fed(shaded, at(4, SURFACE, 0), dark, day)).as("beside it").isFalse();
        assertThat(fed(shaded, at(3, LEAVES, 0), strain(CANOPY, DARK), day)).as("itself").isFalse();
        shaded.hew(at(3, LEAVES, 0));
        assertThat(fed(shaded, at(3, SURFACE, 0), dark, day)).as("under a sprout").isFalse();
    }

    @Test
    void whatLendsACellItsFeedIsTold()
    {
        var glebe = laid(new Bed(strain(ROOT, WATER), GROWN, row(SOIL, POND, 8)), new Bed(strain(CARPET, WATER), RIPE, at(POND, SURFACE, 0), at(8, SURFACE, 0)),
                new Bed(strain(CANOPY, LIGHT), GROWN, at(9, LEAVES, 0)), new Bed(strain(CARPET, DARK), RIPE, at(9, SURFACE, 0), at(10, SURFACE, 0)));
        var field = byAPond(glebe, 24, 1);
        assertThat(glebe.lender(at(POND, SURFACE, 0), field)).as("by the water").isNull();
        assertThat(glebe.lender(at(8, SURFACE, 0), field)).isEqualTo(GlebeStoreys.Lender.ROOT);
        assertThat(glebe.lender(at(8, SOIL, 0), field)).as("along the root itself").isEqualTo(GlebeStoreys.Lender.ROOT);
        assertThat(glebe.lender(at(9, SURFACE, 0), field)).isEqualTo(GlebeStoreys.Lender.CANOPY);
        assertThat(glebe.lender(at(10, SURFACE, 0), field)).as("unfed").isNull();
        assertThat(glebe.carriedFrom(at(8, SURFACE, 0), glebe.planting(2), field)).isEqualTo(at(POND, SOIL, 0));
        assertThat(glebe.carriedFrom(at(9, SURFACE, 0), glebe.planting(4), field)).isEqualTo(Glebe.NOWHERE);
    }

    @Test
    void aCarriedFeedNeitherQuickensNorTakesFleshsGroundBack()
    {
        var reclaims = strain(CARPET, SEEP, OVERGROWS);
        var glebe = laid(new Bed(strain(ROOT, SEEP), GROWN, row(SOIL, POND, 8)), new Bed(reclaims, RIPE, at(POND, SURFACE, 0), at(8, SURFACE, 0)));
        var field = byAPond(glebe, 24, 1);
        field.feed = (position, feed) -> BlockPos.getX(position) <= POND;
        assertThat(glebe.fed(at(8, SURFACE, 0), glebe.planting(2), field)).isTrue();
        assertThat(glebe.reclaimers(2, field, () -> 0)).containsExactly(at(POND, SURFACE, 0));
    }

    @Test
    void aCarriedDrawThatFallsShortFeedsNothing()
    {
        var glebe = laid(new Bed(strain(ROOT, VOID), GROWN, row(SOIL, POND, 8)));
        boolean[] met = { true };
        var field = new StoreyField(glebe, 24, 1)
        {
            @Override
            public boolean carries(long source, long position, Allele feed)
            {
                return met[0] && source == at(POND, SOIL, 0);
            }
        };
        field.feed = (position, feed) -> BlockPos.getX(position) <= POND;
        assertThat(fed(glebe, at(8, SURFACE, 0), strain(CARPET, VOID), field)).isTrue();
        met[0] = false;
        assertThat(fed(glebe, at(8, SURFACE, 0), strain(CARPET, VOID), field)).isFalse();
    }

    @Test
    void aCreeperBindsWhatItGrowsBesideAgainstRivalsAndFlesh()
    {
        var plain = strain(CARPET, LIGHT);
        var rival = strain(CARPET, LIGHT, OVERGROWS);
        long bed = at(5, SURFACE, 0);
        var alone = laid(new Bed(plain, RIPE, bed), new Bed(rival, RIPE, at(6, SURFACE, 0)));
        var bound = laid(new Bed(plain, RIPE, bed), new Bed(rival, RIPE, at(6, SURFACE, 0)), new Bed(strain(CREEPER, LIGHT), GROWN, at(4, SURFACE, 0)));
        assertThat(bound.takeOdds(at(6, SURFACE, 0), bed, byAPond(bound, 8, 1))).isLessThan(alone.takeOdds(at(6, SURFACE, 0), bed, byAPond(alone, 8, 1)));
        assertThat(bound.invadeOdds(bed, Genome.BREACH_FLESH, byAPond(bound, 8, 1))).isLessThan(alone.invadeOdds(bed, Genome.BREACH_FLESH, byAPond(alone, 8, 1)));

        // Creepers don't bind each other, or a wall of them would hold harder for free
        var wall = laid(new Bed(strain(CREEPER, LIGHT), RIPE, bed, at(4, SURFACE, 0)));
        var single = laid(new Bed(strain(CREEPER, LIGHT), RIPE, bed));
        assertThat(wall.invadeOdds(bed, Genome.BREACH_FLESH, byAPond(wall, 8, 1))).isEqualTo(single.invadeOdds(bed, Genome.BREACH_FLESH, byAPond(single, 8, 1)));
    }

    @Test
    void aRivalRestingAgainstABoundCellLooksAgainOnceItsCreeperGoes()
    {
        long creeper = at(4, SURFACE, 0);
        for (boolean cut : new boolean[] { true, false })
        {
            var glebe = laid(new Bed(strain(CARPET, LIGHT), RIPE, at(5, SURFACE, 0)), new Bed(strain(CARPET, LIGHT, OVERGROWS), RIPE, at(6, SURFACE, 0)),
                    new Bed(strain(CREEPER, LIGHT), GROWN, creeper));
            glebe.step(2, byAPond(glebe, 7, 1), new SplittableRandom(1));
            assertThat(glebe.cost(2)).as("cells still looked at beside a bound one").isZero();
            if (cut)
                glebe.remove(creeper);
            else
                glebe.hew(creeper);
            assertThat(glebe.cost(2)).as("cells looked at once the creeper is " + (cut ? "cut" : "beaten down")).isEqualTo(1);
        }
    }

    @Test
    void aCreeperWindsRoundALoneStalkAndUpIt()
    {
        var glebe = laid(new Bed(Genome.pure(STALK, SESSILE, HOLDS, FIXED), RIPE, at(5, SURFACE, 5), at(5, SURFACE + 1, 5), at(5, SURFACE + 2, 5)),
                new Bed(strain(CREEPER, LIGHT), 0, at(4, SURFACE, 5)));
        var field = byAPond(glebe, 11, 11);
        field.stone.addAll(it.unimi.dsi.fastutil.longs.LongArrayList.of(at(5, SURFACE + 3, 5), at(5, SURFACE, 4)));
        var random = new SplittableRandom(3);
        for (int step = 0; step < 600; step++)
            glebe.step(2, field, random);
        assertThat(glebe.planting(2).cells()).as("three high on four sides, but for the one walled up").hasSize(11)
                .contains(at(6, SURFACE, 5), at(5, SURFACE + 2, 4), at(5, SURFACE + 2, 6)).doesNotContain(at(4, SURFACE, 4), at(5, SURFACE, 4));
        assertThat(glebe.planting(2).cost()).as("cells still looked at").isZero();
    }

    @Test
    void aSymbiontTendsWhateverHabitStandsRoundItAndACanopyOverIt()
    {
        long middle = at(5, SURFACE, 0);
        var tended = laid(new Bed(strain(CARPET, WATER, SYMBIONT), RIPE, middle), new Bed(strain(CARPET, WATER), 0, at(6, SURFACE, 0)),
                new Bed(strain(ROOT, WATER), 0, at(5, SOIL, 0)), new Bed(strain(STALK, WATER), 0, at(4, SURFACE, 0)),
                new Bed(strain(CANOPY, WATER), 0, at(5, LEAVES, 0)), new Bed(strain(CANOPY, WATER), 0, at(7, LEAVES, 0)));
        var field = byAPond(tended, 8, 1);
        field.feed = (position, feed) -> false;
        var random = new SplittableRandom(1);
        for (int step = 0; step < RIPE; step++)
            round(tended, field, random);
        for (long near : new long[] { at(6, SURFACE, 0), at(5, SOIL, 0), at(4, SURFACE, 0), at(5, LEAVES, 0) })
            assertThat(tended.cell(near).stage()).as("at " + BlockPos.of(near)).isEqualTo(Glebe.Stage.RIPE);
        assertThat(tended.cell(at(7, LEAVES, 0)).stage()).as("two over and beside").isEqualTo(Glebe.Stage.SPROUT);
    }

    @Test
    void whatARootCarriesPressesOnTheSportsOverIt()
    {
        var light = Genome.pure(CARPET, LIGHT, WILD);
        var glebe = laid(new Bed(strain(ROOT, WATER), GROWN, row(SOIL, POND, 8)), new Bed(light, RIPE, at(8, SURFACE, 0), at(12, SURFACE, 0)));
        var field = byAPond(glebe, 24, 1);
        field.feed = (position, feed) -> feed == LIGHT || feed == WATER && BlockPos.getX(position) <= POND;
        assertThat(glebe.pressures(at(8, SURFACE, 0), field)).contains(Pressure.WATER);
        assertThat(glebe.pressures(at(12, SURFACE, 0), field)).doesNotContain(Pressure.WATER);
    }

    @Test
    void bedsWhoseRootWasCutStarveWhereTheyStandRatherThanTradeGround()
    {
        var glebe = laid(new Bed(strain(ROOT, WATER), GROWN, row(SOIL, POND, 12)), new Bed(strain(CARPET, WATER), 0, row(SURFACE, 6, 8)),
                new Bed(strain(CARPET, WATER, FRUIT), 0, row(SURFACE, 9, 12)));
        var field = byAPond(glebe, 24, 1);
        glebe.remove(at(5, SOIL, 0));
        var random = new SplittableRandom(6);
        for (int step = 0; step < 200; step++)
            assertThat(glebe.step(2, field, random)).as("what the first bed changes").isEmpty();
        assertThat(glebe.planting(3).size()).isEqualTo(4);
    }

    /** Every habit in one bed, fed by each other: what grows there settles, and then costs nothing. */
    @Test
    void aLayeredGardenComesToRest()
    {
        for (int seed = 0; seed < 6; seed++)
        {
            var glebe = new Glebe();
            var field = byAPond(glebe, 20, 9);
            glebe.plant(strain(ROOT, WATER), at(POND, SOIL, 4));
            var random = new SplittableRandom(seed);
            for (int step = 0; step < 900; step++)
                round(glebe, field, random);
            plant(glebe, strain(CANOPY, LIGHT, FRUIT), at(9, LEAVES, 4));
            plant(glebe, strain(CARPET, WATER, SAP), at(3, SURFACE, 4));
            plant(glebe, Genome.pure(STALK, SESSILE, LIGHT, FIXED), at(9, SURFACE, 2));
            for (int step = 0; step < 450; step++)
                round(glebe, field, random);
            plant(glebe, strain(CREEPER, LIGHT, SYMBIONT), at(10, SURFACE, 2));
            plant(glebe, strain(CARPET, DARK, OVERGROWS), at(9, SURFACE, 6));
            for (int step = 0; step < 4500; step++)
                round(glebe, field, random);
            int looked = glebe.plantings().stream().mapToInt(Glebe.Planting::cost).sum();
            assertThat(looked).as("cells still looked at in garden " + seed + ": " + glebe.plantings().stream()
                    .map(planting -> planting.genome().expressed(Locus.HABIT).name() + " " + planting.cost() + " of " + planting.size()).toList()).isZero();
            assertThat(glebe.plantings().size()).as("strains left in garden " + seed).isGreaterThanOrEqualTo(4);
        }
    }

    /** Plants a strain, taking up whatever grew there first. */
    private static void plant(Glebe glebe, Genome genome, long position)
    {
        glebe.remove(position);
        glebe.plant(genome, position);
    }
}
