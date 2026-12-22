package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;

import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static net.voxelindustry.voidheart.common.content.glebe.GlebeField.at;
import static net.voxelindustry.voidheart.common.content.glebe.GlebeTest.round;
import static org.assertj.core.api.Assertions.assertThat;

/** How an Armed strain raises its heads, spends them and raises them again. */
class GlebeArmedTest
{
    private static final Genome RUNNING = Genome.pure(ARMED, THORNED, FIXED);
    private static final Genome CLUMP   = Genome.pure(SESSILE, ARMED, THORNED, FIXED);
    private static final int    GROWN   = GlebeBalance.GROWN_STEPS;
    private static final int    RIPE    = GlebeBalance.RIPE_STEPS;
    private static final int    RELOAD  = RIPE - GROWN;

    private static void rounds(Glebe glebe, GlebeGround ground, int steps)
    {
        var random = new SplittableRandom(7);
        for (int step = 0; step < steps; step++)
            round(glebe, ground, random);
    }

    private static List<Long> allHeads(Glebe glebe)
    {
        var heads = new ArrayList<Long>();
        for (var planting : glebe.plantings())
        {
            for (long head : glebe.heads(planting.id()))
                heads.add(head);
        }
        return heads;
    }

    private static int apart(long a, long b)
    {
        return Math.max(Math.abs(BlockPos.getX(a) - BlockPos.getX(b)),
                Math.max(Math.abs(BlockPos.getY(a) - BlockPos.getY(b)), Math.abs(BlockPos.getZ(a) - BlockPos.getZ(b))));
    }

    private static void assertSpaced(List<Long> heads)
    {
        for (int i = 0; i < heads.size(); i++)
        {
            for (int j = i + 1; j < heads.size(); j++)
                assertThat(apart(heads.get(i), heads.get(j))).isGreaterThan(GlebeBalance.ARMED_SPACING);
        }
    }

    /** One lineage per age, a cell each, in a row from (4, 4) eastward. */
    private static Glebe row(Genome genome, int... ages)
    {
        var lineages = new ArrayList<Glebe.SavedLineage>();
        var plantings = new ArrayList<Glebe.SavedPlanting>();
        var cells = new ArrayList<Glebe.SavedCell>();
        for (int i = 0; i < ages.length; i++)
        {
            lineages.add(new Glebe.SavedLineage(i, 1));
            plantings.add(new Glebe.SavedPlanting(i, i, genome));
            cells.add(new Glebe.SavedCell(at(4 + i, 4), i, ages[i]));
        }
        return Glebe.restore(ages.length, ages.length, lineages, plantings, cells);
    }

    /** A field where every lineage is one planter's. */
    private static GlebeGround onePlanter(GlebeField field)
    {
        return new GlebeGround()
        {
            @Override
            public boolean holds(long position, Allele habit, int lineage)
            {
                return field.holds(position, habit, lineage);
            }

            @Override
            public boolean barred(long from, long to)
            {
                return field.barred(from, to);
            }

            @Override
            public boolean fed(long position, Allele feed)
            {
                return field.fed(position, feed);
            }

            @Override
            public boolean samePlanter(int lineage, int other)
            {
                return true;
            }
        };
    }

    @Test
    void headsStandApartAndTheirGlebeRests()
    {
        var field = new GlebeField(48, 48);
        for (int seed = 0; seed < 6; seed++)
        {
            var glebe = new Glebe();
            var planting = glebe.plant(RUNNING, at(24, 24));
            var random = new SplittableRandom(seed);
            for (int step = 0; step < 900; step++)
            {
                round(glebe, field, random);
                assertSpaced(allHeads(glebe));
            }
            assertThat(planting.size()).isEqualTo(RUNNING.reach());
            // Every cell is a head or stands in one's shadow, so there are never fewer than one in 25 of them
            assertThat(allHeads(glebe)).hasSizeGreaterThanOrEqualTo(planting.size() / 25);
            for (long cell : planting.cells())
                assertThat(allHeads(glebe)).anyMatch(head -> apart(head, cell) <= GlebeBalance.ARMED_SPACING);
            assertThat(planting.cost()).as("cells a settled Armed glebe still looks at").isZero();
        }
    }

    @Test
    void aStruckHeadIsSpentAndAnotherTakesAFullReloadToRise()
    {
        var field = new GlebeField(48, 48);
        var glebe = new Glebe();
        var planting = glebe.plant(RUNNING, at(24, 24));
        rounds(glebe, field, 900);
        int before = allHeads(glebe).size();
        glebe.tilled();
        for (long head : allHeads(glebe))
            assertThat(glebe.strike(head).stage()).isEqualTo(Glebe.Stage.GROWN);
        assertThat(glebe.strike(planting.cells()[0])).as("a cell with no head").isNull();
        assertThat(glebe.tilled()).hasSize(before).allMatch(tilled -> tilled.tilling() == Glebe.Tilling.STRUCK);

        rounds(glebe, field, RELOAD - 1);
        assertThat(allHeads(glebe)).as("the cells round a head are no store of others").isEmpty();
        rounds(glebe, field, RELOAD * 4);
        assertThat(allHeads(glebe)).hasSizeGreaterThanOrEqualTo(planting.size() / 25);
        assertSpaced(allHeads(glebe));
    }

    @Test
    void onlyAGrownCellInAHeadsShadowLeavesTheHeadToIt()
    {
        var ground = onePlanter(new GlebeField(16, 16));
        var glebe = row(RUNNING, RIPE, GROWN, GROWN - 1, GROWN, GROWN);
        assertThat(glebe.leavesHead(at(4, 4), ground)).as("the head").isFalse();
        assertThat(glebe.leavesHead(at(5, 4), ground)).as("beside it").isTrue();
        assertThat(glebe.leavesHead(at(6, 4), ground)).as("a sprout").isNull();
        assertThat(glebe.leavesHead(at(7, 4), ground)).as("out of its shadow").isFalse();
        assertThat(glebe.leavesHead(at(12, 4), ground)).as("bare ground").isNull();
        assertThat(row(Genome.pure(FRUIT, THORNED, FIXED), GROWN).leavesHead(at(4, 4), ground)).as("another yield").isNull();
    }

    @Test
    void onlyAnArmedStrainStrikes()
    {
        var fruit = row(Genome.pure(FRUIT, THORNED, FIXED), RIPE);
        assertThat(fruit.strike(at(4, 4))).isNull();
        assertThat(fruit.heads(0)).isEmpty();
        assertThat(fruit.harvest(at(4, 4))).isNotNull();
    }

    @Test
    void theFurtherAlongOfTwoTakesTheHeadUnlessItStarves()
    {
        var field = new GlebeField(16, 16);
        var glebe = row(RUNNING, 10, 14);
        rounds(glebe, onePlanter(field), 1);
        assertThat(glebe.cell(at(4, 4)).age()).isEqualTo(GROWN);
        assertThat(glebe.cell(at(5, 4)).age()).isEqualTo(15);

        var starved = row(RUNNING, 10, 14);
        field.feed = (position, allele) -> position == at(4, 4);
        rounds(starved, onePlanter(field), RELOAD);
        assertThat(starved.heads(0)).containsExactly(at(4, 4));
    }

    @Test
    void onePlantersScionsCrowdEachOtherButAnothersDont()
    {
        var field = new GlebeField(16, 16);
        var mine = row(RUNNING, GROWN, GROWN, GROWN);
        rounds(mine, onePlanter(field), RELOAD * 3);
        assertThat(allHeads(mine)).hasSize(1);
        var rivals = row(RUNNING, GROWN, GROWN, GROWN);
        rounds(rivals, field, RELOAD * 3);
        assertThat(allHeads(rivals)).hasSize(3);
    }

    @Test
    void aSessileClumpRaisesOneGreatHeadInItsMiddle()
    {
        for (int seed = 0; seed < 8; seed++)
        {
            var field = new GlebeField(16, 16);
            var glebe = new Glebe();
            var planting = glebe.plant(CLUMP, at(8, 8));
            var random = new SplittableRandom(seed);
            for (int step = 0; step < 600; step++)
                round(glebe, field, random);
            assertThat(planting.size()).isEqualTo(GlebeBalance.SESSILE_CELLS);
            assertThat(glebe.heads(planting.id())).hasSize(1);
            long head = glebe.heads(planting.id())[0];
            assertThat(glebe.great(head)).isTrue();

            // Spent, it rises again from the middle, whatever its first head grew from
            glebe.strike(head);
            for (int step = 0; step < RELOAD + 1; step++)
                round(glebe, field, random);
            assertThat(glebe.heads(planting.id())).hasSize(1);
            head = glebe.heads(planting.id())[0];
            assertThat(head).isEqualTo(nearestMiddle(planting));

            // Down to fewer than five cells it is an ordinary head
            for (long cell : planting.cells())
            {
                if (cell != head && planting.size() >= GlebeBalance.GREAT_CELLS)
                    glebe.remove(cell);
            }
            assertThat(glebe.great(head)).isFalse();
        }
    }

    private static long nearestMiddle(Glebe.Planting planting)
    {
        double x = 0;
        double z = 0;
        for (long cell : planting.cells())
        {
            x += BlockPos.getX(cell) / (double) planting.size();
            z += BlockPos.getZ(cell) / (double) planting.size();
        }
        long nearest = 0;
        double least = Double.MAX_VALUE;
        for (long cell : planting.cells())
        {
            double distance = Math.pow(BlockPos.getX(cell) - x, 2) + Math.pow(BlockPos.getZ(cell) - z, 2);
            if (distance < least - 1.0E-6)
            {
                least = distance;
                nearest = cell;
            }
        }
        return nearest;
    }

    @Test
    void sessileScionsPackedTogetherCrowdLikeAnyOthers()
    {
        var glebe = row(CLUMP, GROWN, GROWN, GROWN, GROWN);
        rounds(glebe, onePlanter(new GlebeField(16, 16)), RELOAD * 4);
        assertSpaced(allHeads(glebe));
        assertThat(allHeads(glebe)).isNotEmpty();
    }

    /** One block of ground a stalk rises four high on. */
    private static final GlebeGround COLUMN = new GlebeGround()
    {
        @Override
        public boolean holds(long position, Allele habit, int lineage)
        {
            return BlockPos.getX(position) == 0 && BlockPos.getZ(position) == 0 && BlockPos.getY(position) >= 0 && BlockPos.getY(position) < 4;
        }

        @Override
        public boolean barred(long from, long to)
        {
            return false;
        }

        @Override
        public boolean fed(long position, Allele feed)
        {
            return true;
        }
    };

    @Test
    void aStalksHeadIsItsTop()
    {
        for (var spread : List.of(RUNNER, SESSILE))
        {
            var glebe = new Glebe();
            var planting = glebe.plant(Genome.pure(STALK, spread, ARMED, THORNED, FIXED), BlockPos.asLong(0, 0, 0));
            // As it rises it carries its head up, loaded all the while
            boolean loaded = false;
            var random = new SplittableRandom(7);
            for (int round = 0; round < 900; round++)
            {
                round(glebe, COLUMN, random);
                var heads = glebe.heads(planting.id());
                assertThat(heads).as(spread.name()).hasSizeBetween(loaded ? 1 : 0, 1);
                loaded = heads.length == 1;
                for (long head : heads)
                    assertThat(glebe.cell(BlockPos.offset(head, 0, 1, 0))).as(spread.name()).isNull();
            }
            assertThat(planting.size()).isEqualTo(4);
            glebe.strike(BlockPos.asLong(0, 3, 0));
            rounds(glebe, COLUMN, RELOAD + 1);
            assertThat(glebe.heads(planting.id())).as(spread.name()).containsExactly(BlockPos.asLong(0, 3, 0));
            assertThat(planting.cost()).isZero();
        }
    }

    /** Its clump spreads to neighbouring stalks as it rises, whichever of them heads it. */
    @Test
    void aGreatStalkEndsWithOneHeadOnATop()
    {
        var bed = new GlebeGround()
        {
            @Override
            public boolean holds(long position, Allele habit, int lineage)
            {
                return Math.abs(BlockPos.getX(position)) <= 1 && Math.abs(BlockPos.getZ(position)) <= 1 && BlockPos.getY(position) >= 0
                        && BlockPos.getY(position) < 4 && (BlockPos.getY(position) == 0 || glebe.cell(BlockPos.offset(position, 0, -1, 0)) != null);
            }

            @Override
            public boolean barred(long from, long to)
            {
                return false;
            }

            @Override
            public boolean fed(long position, Allele feed)
            {
                return true;
            }

            private Glebe glebe;
        };
        for (int seed = 0; seed < 200; seed++)
        {
            var glebe = new Glebe();
            bed.glebe = glebe;
            var planting = glebe.plant(Genome.pure(STALK, SESSILE, ARMED, THORNED, FIXED), BlockPos.asLong(0, 0, 0));
            var random = new SplittableRandom(seed);
            for (int round = 0; round < 160; round++)
                round(glebe, bed, random);
            var heads = glebe.heads(planting.id());
            assertThat(heads).as("seed " + seed).hasSize(1);
            assertThat(glebe.cell(BlockPos.offset(heads[0], 0, 1, 0))).as("seed " + seed).isNull();
        }
    }

    @Test
    void anOfferingBringsAnArmedCellOnlyHalfwayAndNeverInAHeadsShadow()
    {
        var field = new GlebeField(16, 16);
        var glebe = row(RUNNING, 0);
        assertThat(glebe.quicken(at(4, 4), field).stage()).isEqualTo(Glebe.Stage.GROWN);
        assertThat(glebe.quicken(at(4, 4), field).stage()).isEqualTo(Glebe.Stage.GROWN);
        assertThat(glebe.cell(at(4, 4)).age()).isEqualTo(GROWN + RELOAD / 2);
        assertThat(glebe.quickens(at(4, 4), field)).isFalse();
        assertThat(glebe.quicken(at(4, 4), field)).isNull();
        rounds(glebe, field, RELOAD / 2);
        assertThat(glebe.heads(0)).hasSize(1);

        var shadowed = row(RUNNING, RIPE, GROWN);
        assertThat(shadowed.quickens(at(5, 4), onePlanter(field))).isFalse();
        assertThat(shadowed.quicken(at(5, 4), onePlanter(field))).isNull();
    }

    @Test
    void aSpentHeadThatDevouredItsFoeRipensAgainUnlessAnotherCameUpNear()
    {
        var ground = onePlanter(new GlebeField(16, 16));
        var glebe = row(RUNNING, RIPE);
        assertThat(glebe.feast(at(4, 4), ground)).as("a head never spent").isNull();
        glebe.strike(at(4, 4));
        assertThat(glebe.feast(at(4, 4), ground).stage()).isEqualTo(Glebe.Stage.RIPE);
        assertThat(glebe.heads(0)).containsExactly(at(4, 4));

        var crowded = row(RUNNING, GROWN, RIPE);
        assertThat(crowded.feast(at(4, 4), ground)).isNull();
        assertThat(row(RUNNING, 3).feast(at(4, 4), ground)).as("a sprout").isNull();
        assertThat(row(Genome.pure(FRUIT, THORNED, FIXED), GROWN).feast(at(4, 4), ground)).as("a strain with no heads").isNull();
    }

    @Test
    void aHewnCellFallsBackToASproutAndGrowsAgain()
    {
        var field = new GlebeField(16, 16);
        var glebe = row(RUNNING, RIPE);
        assertThat(glebe.hew(at(4, 4)).stage()).isEqualTo(Glebe.Stage.SPROUT);
        assertThat(glebe.hew(at(4, 4))).as("a sprout is no lower to beat").isNull();
        assertThat(glebe.hew(at(9, 9))).as("bare ground").isNull();
        assertThat(glebe.tilled()).extracting(Glebe.Tilled::tilling).containsExactly(Glebe.Tilling.HEWN);
        rounds(glebe, field, RIPE);
        assertThat(glebe.heads(0)).containsExactly(at(4, 4));
    }

    /** Hewn at its head, or lower and rolled over whole, a stalk ends with its one head at its top again. */
    @Test
    void aHewnStalkGrowsBackToOneHead()
    {
        for (var hewn : List.of(new int[] { 3 }, new int[] { 1 }, new int[] { 0, 1, 2, 3 }))
        {
            var glebe = new Glebe();
            var planting = glebe.plant(Genome.pure(STALK, RUNNER, ARMED, THORNED, FIXED), BlockPos.asLong(0, 0, 0));
            rounds(glebe, COLUMN, 900);
            assertThat(glebe.heads(planting.id())).containsExactly(BlockPos.asLong(0, 3, 0));
            for (int y : hewn)
                assertThat(glebe.hew(BlockPos.asLong(0, y, 0))).as("cell " + y).isNotNull();
            assertThat(planting.size()).as("none dies").isEqualTo(4);
            rounds(glebe, COLUMN, 200);
            assertThat(glebe.heads(planting.id())).as(Arrays.toString(hewn)).containsExactly(BlockPos.asLong(0, 3, 0));
        }
    }

    @Test
    void theCellsAHeadShadowedRiseOnceItIsGone()
    {
        var ground = onePlanter(new GlebeField(16, 16));
        for (boolean hewn : new boolean[] { true, false })
        {
            var glebe = row(RUNNING, GROWN, GROWN, RIPE);
            rounds(glebe, ground, 50);
            assertThat(allHeads(glebe)).containsExactly(at(6, 4));
            if (hewn)
                glebe.hew(at(6, 4));
            else
                glebe.remove(at(6, 4));
            rounds(glebe, ground, RELOAD);
            assertThat(allHeads(glebe)).containsExactly(at(4, 4));
        }
    }

    @Test
    void breedingGivesItAndEveryOtherYieldShowsOverIt()
    {
        assertThat(Allele.bred(Locus.YIELD)).contains(ARMED);
        assertThat(Allele.of(Locus.YIELD)).endsWith(ARMED);
    }
}
