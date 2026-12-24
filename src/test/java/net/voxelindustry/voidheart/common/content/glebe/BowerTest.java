package net.voxelindustry.voidheart.common.content.glebe;

import net.voxelindustry.voidheart.common.content.glebe.BowerSite.Lack;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static net.voxelindustry.voidheart.common.content.glebe.StoreyField.LEAVES;
import static net.voxelindustry.voidheart.common.content.glebe.StoreyField.SURFACE;
import static net.voxelindustry.voidheart.common.content.glebe.StoreyField.at;
import static org.assertj.core.api.Assertions.assertThat;

/** What makes a bower of the storeys round a Trellis, what holds one up, what speaks for it, how fast it goes and what it gathers. */
class BowerTest
{
    private static final int  RIPE    = GlebeBalance.RIPE_STEPS;
    private static final int  GROWN   = GlebeBalance.GROWN_STEPS;
    private static final long TRELLIS = at(10, SURFACE, 10);
    private static final long[] ALONE = {};

    /** Beds laid one lineage each, numbered from 1, a cell to each position at the bed's age. */
    private static final class Garden
    {
        private final List<Glebe.SavedLineage>  lineages  = new ArrayList<>();
        private final List<Glebe.SavedPlanting> plantings = new ArrayList<>();
        private final List<Glebe.SavedCell>     cells     = new ArrayList<>();

        Garden bed(Genome genome, int age, long... at)
        {
            int id = plantings.size() + 1;
            lineages.add(new Glebe.SavedLineage(id, 256));
            plantings.add(new Glebe.SavedPlanting(id, id, genome));
            for (long cell : at)
                cells.add(new Glebe.SavedCell(cell, id, age));
            return this;
        }

        Glebe grown()
        {
            return Glebe.restore(100, 100, lineages, plantings, cells);
        }
    }

    private static Genome strain(Allele... genes)
    {
        return Genome.pure(genes);
    }

    private static long[] patch(int y, int fromX, int fromZ, int width, int depth)
    {
        var cells = new ArrayList<Long>();
        for (int x = fromX; x < fromX + width; x++)
            for (int z = fromZ; z < fromZ + depth; z++)
                cells.add(at(x, y, z));
        return cells.stream().mapToLong(Long::longValue).toArray();
    }

    private static long[] column(int x, int z, int height)
    {
        return java.util.stream.IntStream.range(0, height).mapToLong(up -> at(x, SURFACE + up, z)).toArray();
    }

    /** Nine roofed cells and one full stalk, at an age. */
    private static Garden garden(Allele temper, Allele yield, int age)
    {
        return new Garden().bed(strain(CARPET, LEY), age, patch(SURFACE, 5, 5, 3, 3))
                .bed(strain(CANOPY, temper), age, patch(LEAVES, 5, 5, 3, 3))
                .bed(strain(STALK, yield), age, column(12, 12, 4));
    }

    private static BowerSite look(Glebe glebe, long... others)
    {
        return BowerSite.look(glebe, new StoreyField(glebe, 24, 24), TRELLIS, others);
    }

    @Test
    void ripeStoreysFormTheBowerTheirGenesMake()
    {
        for (var bower : Bower.values())
        {
            var site = look(garden(bower.temper, bower.yield, RIPE).grown());
            assertThat(site.bower(false)).isEqualTo(bower);
            assertThat(site.floor().gene()).isEqualTo(LEY);
            assertThat(site.floor().cells().size()).isEqualTo(9);
            assertThat(site.lacks()).isEmpty();
        }
        for (var temper : Allele.of(Locus.TEMPER))
            for (var yield : Allele.of(Locus.YIELD))
            {
                boolean made = Arrays.stream(Bower.values()).anyMatch(bower -> bower.temper == temper && bower.yield == yield);
                assertThat(look(garden(temper, yield, RIPE).grown()).bower(true) != null).as(temper + " over " + yield).isEqualTo(made);
            }
    }

    @Test
    void grownStoreysHoldABowerButNeverFormOne()
    {
        var grown = look(garden(HUNGRY, FRUIT, GROWN).grown());
        assertThat(grown.bower(false)).isNull();
        assertThat(grown.bower(true)).isEqualTo(Bower.LENT);
        assertThat(grown.lacks()).containsExactly(Lack.RIPENESS);

        var glebe = garden(HUNGRY, FRUIT, RIPE).grown();
        for (long cell : column(12, 12, 4))
            glebe.harvest(cell);
        assertThat(look(glebe).bower(true)).as("every fruit reaped").isEqualTo(Bower.LENT);
        glebe.hew(at(12, SURFACE, 12));
        assertThat(look(glebe).bower(true)).as("a stalk hewn down").isNull();
    }

    @Test
    void onlyCarpetUnderLeavesIsFloor()
    {
        var glebe = new Garden().bed(strain(CARPET), RIPE, patch(SURFACE, 3, 3, 6, 6)).bed(strain(CANOPY, HUNGRY), RIPE, patch(LEAVES, 7, 3, 4, 4))
                .bed(strain(STALK, FRUIT), RIPE, column(12, 12, 4)).grown();
        var site = look(glebe);
        assertThat(site.floor().cells().size()).as("two columns of six under the leaves").isEqualTo(8);
        assertThat(site.lacks()).containsExactly(Lack.FLOOR);
        assertThat(site.begun()).isTrue();
        // A Trellis among one crop alone is only a Trellis
        assertThat(look(new Garden().bed(strain(CARPET), RIPE, patch(SURFACE, 3, 3, 6, 6)).grown()).begun()).isFalse();
    }

    @Test
    void itSaysWhatItLacks()
    {
        var bare = new Garden().bed(strain(CARPET), RIPE, patch(SURFACE, 5, 5, 3, 3)).bed(strain(CANOPY, HUNGRY), RIPE, patch(LEAVES, 5, 5, 3, 3)).grown();
        assertThat(look(bare).lacks()).containsExactly(Lack.STALKS);
        assertThat(look(garden(INERT, FRUIT, RIPE).grown()).lacks()).containsExactly(Lack.MATCH);
        assertThat(look(garden(THORNED, FRUIT, GROWN).grown()).lacks()).containsExactly(Lack.MATCH);
    }

    @Test
    void theGeneMostCellsShowSpeaksForItsStorey()
    {
        var glebe = garden(NOURISHING, FRUIT, RIPE).bed(strain(CARPET, WATER), RIPE, patch(SURFACE, 5, 8, 2, 3)).bed(strain(CANOPY, HUNGRY), RIPE, patch(LEAVES, 5, 8, 2, 3))
                .bed(strain(STALK, SAP), RIPE, column(12, 14, 3)).grown();
        var site = look(glebe);
        assertThat(site.floor().cells().size()).isEqualTo(15);
        assertThat(site.bower(false)).isEqualTo(Bower.HARVEST_HOME);
        assertThat(site.floor().gene()).isEqualTo(LEY);
        for (long cell : patch(LEAVES, 5, 5, 3, 3))
            if (net.minecraft.core.BlockPos.getX(cell) > 5)
                glebe.remove(cell);
        assertThat(look(glebe).bower(true)).as("most of its leaves gone, another strain's speak").isEqualTo(Bower.LENT);
    }

    @Test
    void creepersOnItsStalksAddTheirOwnTempers()
    {
        long[] climbing = { at(13, SURFACE, 12), at(13, SURFACE + 1, 12), at(11, SURFACE, 12), at(12, SURFACE + 1, 13) };
        var glebe = garden(HUNGRY, FRUIT, RIPE).bed(strain(CREEPER, SOPORIFIC), RIPE, climbing).grown();
        assertThat(look(glebe).second(Bower.LENT, false)).isEqualTo(Bower.POPPIED_REST);
        assertThat(look(glebe).second(null, false)).as("without a bower").isNull();

        glebe.harvest(climbing[0]);
        assertThat(look(glebe).second(Bower.LENT, true)).as("one reaped").isEqualTo(Bower.POPPIED_REST);
        assertThat(look(glebe).second(Bower.LENT, false)).isNull();
        glebe.remove(climbing[0]);
        assertThat(look(glebe).second(Bower.LENT, true)).isNull();

        assertThat(look(garden(HUNGRY, FRUIT, RIPE).bed(strain(CREEPER, HUNGRY), RIPE, climbing).grown()).second(Bower.LENT, false)).as("the same again").isNull();
        assertThat(look(garden(HUNGRY, FRUIT, RIPE).bed(strain(CREEPER, SNARING), RIPE, climbing).grown()).second(Bower.LENT, false)).as("one that does nothing").isNull();
        // A creeper on a wall is none of its stalks'
        assertThat(look(garden(HUNGRY, FRUIT, RIPE).bed(strain(CREEPER, SOPORIFIC), RIPE, patch(SURFACE, 16, 16, 2, 2)).grown()).second(Bower.LENT, false)).isNull();
    }

    @Test
    void eachCellGoesToTheNearerTrellis()
    {
        var glebe = garden(HUNGRY, FRUIT, RIPE).grown();
        long near = at(4, SURFACE, 4);
        assertThat(look(glebe, near).floor().cells().size()).isZero();
        assertThat(BowerSite.look(glebe, new StoreyField(glebe, 24, 24), near, new long[] { TRELLIS }).floor().cells().size()).isEqualTo(9);
        // The stalk stays with the first, so between them neither has a bower
        assertThat(look(glebe, near).stalks().cells().size()).isEqualTo(4);

        var refused = new StoreyField(glebe, 24, 24)
        {
            @Override
            public boolean trains(long trellis, int lineage)
            {
                return trellis != near;
            }
        };
        assertThat(BowerSite.look(glebe, refused, TRELLIS, new long[] { near }).bower(false)).as("a Trellis that serves someone else takes nothing").isEqualTo(Bower.LENT);
        assertThat(BowerSite.look(glebe, refused, near, ALONE).begun()).isFalse();
    }

    @Test
    void creepersBetweenTwoStalksGoToTheNearerTrellis()
    {
        long second = at(15, SURFACE, 10);
        var glebe = new Garden().bed(strain(STALK, FRUIT), RIPE, column(11, 10, 4)).bed(strain(STALK, FRUIT), RIPE, column(13, 10, 4))
                .bed(strain(CREEPER, SOPORIFIC), RIPE, column(12, 10, 4)).grown();
        var first = look(glebe, second);
        var other = BowerSite.look(glebe, new StoreyField(glebe, 24, 24), second, new long[] { TRELLIS });
        assertThat(first.stalks().cells().size()).isEqualTo(4);
        assertThat(other.stalks().cells().size()).isEqualTo(4);
        assertThat(first.creepers().cells().size()).isEqualTo(4);
        assertThat(other.creepers().cells().size()).as("climbing its stalk too, but nearer to the first").isZero();
        assertThat(BowerSite.look(glebe, new StoreyField(glebe, 24, 24), second, ALONE).creepers().cells().size()).isEqualTo(4);
    }

    @Test
    void creepersBetweenTwoReachesAreNeithers()
    {
        // A column at the very edge of what each looks over, and the creepers winding round both just past it
        int edge = 10 + GlebeBalance.TRELLIS_REACH;
        long second = at(edge + 2 + GlebeBalance.TRELLIS_REACH, SURFACE, 10);
        var glebe = new Garden().bed(strain(STALK, FRUIT), RIPE, column(edge, 10, 4)).bed(strain(STALK, FRUIT), RIPE, column(edge + 2, 10, 4))
                .bed(strain(CREEPER, SOPORIFIC), RIPE, column(edge + 1, 10, 4)).bed(strain(CREEPER, SOPORIFIC), RIPE, column(edge, 11, 4)).grown();
        var first = look(glebe, second);
        var other = BowerSite.look(glebe, new StoreyField(glebe, 24, 24), second, new long[] { TRELLIS });
        assertThat(first.stalks().cells().size()).isEqualTo(4);
        assertThat(other.stalks().cells().size()).isEqualTo(4);
        assertThat(first.creepers().cells().size()).as("those within its reach alone").isEqualTo(4);
        assertThat(other.creepers().cells().size()).isZero();
    }

    @Test
    void aNearerTrellisThatCannotReachACellLeavesIt()
    {
        // A row along the edge of what the first looks over, some of it nearer to a second that looks no further than the column before it
        var glebe = new Garden().bed(strain(CARPET, LEY), RIPE, patch(SURFACE, 18, 10, 1, 9)).bed(strain(CANOPY, HUNGRY), RIPE, patch(LEAVES, 18, 10, 1, 9))
                .bed(strain(STALK, FRUIT), RIPE, column(3, 10, 4)).grown();
        assertThat(look(glebe, at(9, SURFACE, 14)).bower(false)).isEqualTo(Bower.LENT);
        assertThat(look(glebe, at(10, SURFACE, 14)).floor().cells().size()).as("one that reaches it takes what is nearer to it").isLessThan(9);
    }

    @Test
    void aRoofOfHeadsIsAsRipeAsItComes()
    {
        var glebe = new Garden().bed(strain(CARPET), RIPE, patch(SURFACE, 5, 5, 3, 3)).bed(strain(CANOPY, SOPORIFIC, ARMED), GROWN, patch(LEAVES, 5, 5, 3, 3))
                .bed(strain(STALK, FRUIT), RIPE, column(12, 12, 4)).grown();
        assertThat(look(glebe).bower(false)).isNull();
        var field = new StoreyField(glebe, 24, 24);
        var random = new java.util.SplittableRandom(3);
        for (int step = 0; step < 40; step++)
            glebe.step(2, field, random);
        assertThat(glebe.heads(2)).isNotEmpty().hasSizeLessThan(9);
        assertThat(look(glebe).bower(false)).isEqualTo(Bower.POPPIED_REST);
    }

    @Test
    void aCostlierFeedGoesFaster()
    {
        assertThat(Bower.pace(LIGHT, 0)).isEqualTo(1);
        assertThat(Bower.pace(LEY, GlebeBalance.GROWER_QUICKENING)).isEqualTo(1.5);
        assertThat(Bower.pace(VOID, 0)).as("brought by a root as much as by the field").isEqualTo(1.5);
        assertThat(Bower.pace(BLOOD, 0)).isEqualTo(2);
        assertThat(Bower.pace(CARRION, 0)).isEqualTo(2);
    }

    @Test
    void dewGathersToFourDropsAndGoesOneAtATime()
    {
        var dew = BowerDew.NONE;
        int steps = Math.ceilDiv(GlebeBalance.DEW_TICKS, GlebeBalance.STEP_TICKS);
        for (int step = 0; step < steps; step++)
            dew = dew.over(GlebeBalance.STEP_TICKS, 1);
        assertThat(dew.drops()).isEqualTo(1);
        assertThat(BowerDew.NONE.over(GlebeBalance.DEW_TICKS, 2).drops()).isEqualTo(2);
        assertThat(dew.over(GlebeBalance.DEW_TICKS * 20, 1)).isEqualTo(new BowerDew(GlebeBalance.DEW_HOLDS));
        assertThat(dew.over(GlebeBalance.DEW_TICKS * 20, 1).full()).isTrue();

        assertThat(dew.spent().drops()).isZero();
        assertThat(BowerDew.NONE.over(GlebeBalance.DEW_TICKS / 2, 1).spent().gathered()).as("one still forming isn't given").isEqualTo(0.5);
        assertThat(new BowerDew(Double.NaN)).isEqualTo(BowerDew.NONE);
        assertThat(new BowerDew(-3)).isEqualTo(BowerDew.NONE);
    }

    @Test
    void aGlebeCountsWhatChangesOfItAndNothingElse()
    {
        var glebe = garden(HUNGRY, FRUIT, RIPE).grown();
        int before = glebe.revision();
        look(glebe);
        var field = new StoreyField(glebe, 24, 24);
        field.feed = (position, feed) -> false;
        glebe.step(1, field, new java.util.SplittableRandom(1));
        assertThat(glebe.revision()).isEqualTo(before);
        glebe.harvest(at(12, SURFACE, 12));
        assertThat(glebe.revision()).isGreaterThan(before);
        before = glebe.revision();
        glebe.remove(at(12, SURFACE + 3, 12));
        assertThat(glebe.revision()).isGreaterThan(before);
    }
}
