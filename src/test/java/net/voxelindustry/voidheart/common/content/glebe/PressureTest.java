package net.voxelindustry.voidheart.common.content.glebe;

import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.SplittableRandom;

import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static net.voxelindustry.voidheart.common.content.glebe.GlebeField.at;
import static net.voxelindustry.voidheart.common.content.glebe.GlebeTest.round;
import static org.assertj.core.api.Assertions.assertThat;

class PressureTest
{
    private static final Genome MOTHER = Genome.pure(CARPET, RUNNER, LIGHT, FRUIT, INERT, YIELDS, FIXED);
    private static final Genome WILDER = Genome.pure(CARPET, RUNNER, LIGHT, FRUIT, INERT, YIELDS, WILD);
    /** West of it a field is wet. */
    private static final int    SHORE  = 20;

    /** Light everywhere, and water west of the shore. */
    private static GlebeField shore()
    {
        var field = new GlebeField(40, 40);
        field.feed = (position, feed) -> feed == LIGHT || feed == WATER && wet(position);
        return field;
    }

    private static boolean wet(long position)
    {
        return BlockPos.getX(position) < SHORE;
    }

    private static boolean beside(Glebe glebe, long position, Glebe.Planting planting)
    {
        for (var side : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } })
        {
            var cell = glebe.cell(BlockPos.offset(position, side[0], 0, side[1]));
            if (cell != null && cell.planting() == planting.id())
                return true;
        }
        return false;
    }

    private static Glebe grown(Genome strain, GlebeField field, int steps, long seed)
    {
        var glebe = new Glebe();
        glebe.plant(strain, at(20, 20));
        var random = new SplittableRandom(seed);
        for (int step = 0; step < steps; step++)
            round(glebe, field, random);
        return glebe;
    }

    private static Glebe.Planting throwAt(Glebe glebe, long position, Pressure pressure, GlebeGround field)
    {
        glebe.sport(glebe.planting(glebe.cell(position).planting()), position, pressure, field, new SplittableRandom(5), new ArrayList<>());
        return glebe.planting(glebe.cell(position).planting());
    }

    @Test
    void aPressedSportShowsWhatItsPlaceAsksForAndBreedsTrue()
    {
        var field = shore();
        var glebe = grown(MOTHER, field, 600, 1);
        assertThat(glebe.pressures(at(18, 20), field)).containsExactly(Pressure.WATER);
        assertThat(glebe.pressures(at(22, 20), field)).isEmpty();
        var sport = throwAt(glebe, at(18, 20), Pressure.WATER, field);
        assertThat(sport.shaped()).containsExactly(Pressure.WATER);
        assertThat(sport.genome().expressed(Locus.FEED)).isEqualTo(WATER);
        assertThat(sport.genome().hidden(Locus.FEED)).isEqualTo(WATER);
        for (var locus : Locus.values())
        {
            if (locus != Locus.FEED)
                assertThat(sport.genome().expressed(locus)).isEqualTo(MOTHER.expressed(locus));
        }
        assertThat(glebe.isSport(sport)).isTrue();
        assertThat(glebe.isSport(glebe.founder(sport.lineage()))).isFalse();
    }

    /** The sport takes every cell the water reaches that it grows up to and none past it, its mother keeps the rest, and the glebe comes to rest. */
    @Test
    void aPressedSportTakesItsMothersCellsWhereThePlaceStillAsksAndNoFurther()
    {
        for (long seed = 0; seed < 6; seed++)
        {
            var field = shore();
            var glebe = grown(MOTHER, field, 600, seed);
            var mother = glebe.plantings().getFirst();
            var sport = throwAt(glebe, at(17, 20), Pressure.WATER, field);
            var random = new SplittableRandom(seed);
            for (int step = 0; step < 1200; step++)
                round(glebe, field, random);
            for (long cell : sport.cells())
                assertThat(wet(cell)).isTrue();
            for (long cell : mother.cells())
                assertThat(wet(cell) && beside(glebe, cell, sport)).as("a wet cell left to the mother beside her sport at " + BlockPos.of(cell)).isFalse();
            assertThat(sport.size()).isGreaterThan(40);
            assertThat(mother.size()).isGreaterThan(40);
            assertThat(glebe.cost(sport.id()) + glebe.cost(mother.id())).as("cells still looking once settled").isZero();
        }
    }

    /** Whatever a restless strain throws, no cell goes to a kin the place shaped less, save where a sport springs, so what a place won is never lost. */
    @Test
    void groundNeverPassesToKinThePlaceShapedLess()
    {
        var field = shore();
        field.marks = (position, pressure) -> pressure == Pressure.TREAD && Math.abs(BlockPos.getZ(position) - 20) <= 1;
        for (long seed = 0; seed < 4; seed++)
        {
            var glebe = grown(WILDER, field, 60, seed);
            var random = new SplittableRandom(seed);
            var before = new HashMap<Long, Integer>();
            int passed = 0;
            for (int step = 0; step < 600; step++)
            {
                for (var planting : glebe.plantings())
                {
                    before.clear();
                    for (var each : glebe.plantings())
                        for (long cell : each.cells())
                            before.put(cell, glebe.atHome(each, cell, field));
                    glebe.tilled();
                    glebe.step(planting.id(), field, random);
                    var sprang = glebe.tilled().stream().filter(tilled -> tilled.tilling() == Glebe.Tilling.SPORTED).map(Glebe.Tilled::position).toList();
                    for (var each : glebe.plantings())
                        for (long cell : each.cells())
                        {
                            Integer was = before.get(cell);
                            if (was == null || sprang.contains(cell))
                                continue;
                            assertThat(glebe.atHome(each, cell, field)).isGreaterThanOrEqualTo(was);
                            passed++;
                        }
                }
            }
            assertThat(passed).isPositive();
        }
    }

    /** Where two feeds are met at once, a strain one of them shaped is not asked for the other, or it would turn back and forth between them. */
    @Test
    void whatShapedAStrainKeepsItFromBeingAskedForAnother()
    {
        var field = new GlebeField(40, 40);
        field.feed = (position, feed) -> feed == LIGHT || feed == WATER || feed == DARK;
        var glebe = grown(MOTHER, field, 600, 2);
        assertThat(glebe.pressures(at(20, 20), field)).containsExactly(Pressure.WATER, Pressure.DARK);
        throwAt(glebe, at(20, 20), Pressure.WATER, field);
        assertThat(glebe.pressures(at(20, 20), field)).isEmpty();
        // The water gone, the dark may ask
        field.feed = (position, feed) -> feed == LIGHT || feed == DARK;
        assertThat(glebe.pressures(at(20, 20), field)).containsExactly(Pressure.DARK);
    }

    @Test
    void aPressureAsksForASecondGeneOnceAStrainShowsTheFirst()
    {
        assertThat(Pressure.RIVAL.asks(MOTHER)).isEqualTo(HOLDS);
        assertThat(Pressure.RIVAL.asks(MOTHER.bent(HOLDS))).isEqualTo(OVERGROWS);
        assertThat(Pressure.RIVAL.asks(MOTHER.bent(OVERGROWS))).isNull();
        assertThat(Pressure.TREAD.asks(MOTHER)).isEqualTo(SNARING);
        assertThat(Pressure.TREAD.asks(MOTHER.bent(SNARING))).isEqualTo(THORNED);
        assertThat(Pressure.WATER.asks(MOTHER.bent(WATER))).isNull();
        for (var pressure : Pressure.values())
        {
            assertThat(pressure.genes).allMatch(gene -> gene.locus == pressure.locus);
            assertThat(Pressure.byId(pressure.id())).isEqualTo(pressure);
        }

        var field = new GlebeField(40, 40);
        field.marks = (position, pressure) -> pressure == Pressure.TREAD;
        field.feed = (position, feed) -> feed == LIGHT;
        var glebe = grown(MOTHER, field, 600, 3);
        throwAt(glebe, at(20, 20), Pressure.TREAD, field);
        var thorned = throwAt(glebe, at(20, 20), Pressure.TREAD, field);
        assertThat(thorned.shaped()).containsExactly(Pressure.TREAD, Pressure.TREAD);
        assertThat(thorned.genome().expressed(Locus.TEMPER)).isEqualTo(THORNED);
        assertThat(glebe.pressures(at(20, 20), field)).isEmpty();
    }

    @Test
    void aRivalPressesOnEveryCellItTouchesCornersIncluded()
    {
        var field = new GlebeField(40, 40);
        field.feed = (position, feed) -> feed == LIGHT;
        var glebe = new Glebe();
        glebe.plant(MOTHER, at(10, 10), 1);
        assertThat(glebe.pressures(at(10, 10), field)).isEmpty();
        glebe.plant(MOTHER, at(11, 11), 1);
        assertThat(glebe.pressures(at(10, 10), field)).containsExactly(Pressure.RIVAL);
        assertThat(glebe.pressures(at(11, 11), field)).containsExactly(Pressure.RIVAL);
    }

    /** A wall asks for Creeper only where a creeper could stand, and one thrown there does stand. */
    @Test
    void aWallAsksOnlyWhereACreeperWouldHold()
    {
        var field = new GlebeField(40, 40);
        field.feed = (position, feed) -> feed == LIGHT;
        field.walls = position -> BlockPos.getX(position) == 18;
        var glebe = grown(MOTHER, field, 600, 4);
        assertThat(glebe.pressures(at(18, 20), field)).containsExactly(Pressure.WALL);
        assertThat(glebe.pressures(at(19, 20), field)).isEmpty();
        // One of chance that couldn't stand where it would spring is never thrown, and leaves no hole
        var before = glebe.cell(at(19, 20)).planting();
        assertThat(throwAt(glebe, at(19, 20), Pressure.WALL, field).id()).isEqualTo(before);
        assertThat(throwAt(glebe, at(18, 20), Pressure.WALL, field).genome().expressed(Locus.HABIT)).isEqualTo(CREEPER);
    }

    @Test
    void aSportThrownAgainJoinsTheOneStandingAndOnlyTheFirstOfAPatchIsOdd()
    {
        var field = shore();
        var glebe = grown(MOTHER, field, 600, 5);
        var first = throwAt(glebe, at(17, 20), Pressure.WATER, field);
        var beside = throwAt(glebe, at(17, 21), Pressure.WATER, field);
        var apart = throwAt(glebe, at(17, 25), Pressure.WATER, field);
        assertThat(beside).isSameAs(first);
        assertThat(apart).isSameAs(first);
        assertThat(glebe.odd(at(17, 20))).isTrue();
        assertThat(glebe.odd(at(17, 21))).as("one beside its own kind").isFalse();
        assertThat(glebe.odd(at(17, 25))).as("one that starts a patch of its own").isTrue();
        glebe.remove(at(17, 20));
        assertThat(glebe.odd(at(17, 20))).as("cut away").isFalse();
    }

    @Test
    void anOddPlantThatTurnsAgainBesideItsNewKindIsOddNoMore()
    {
        var field = shore();
        var glebe = grown(MOTHER, field, 600, 5);
        throwAt(glebe, at(17, 20), Pressure.WATER, field);
        throwAt(glebe, at(17, 21), Pressure.WATER, field);
        var turned = throwAt(glebe, at(17, 21), Pressure.RIVAL, field);
        assertThat(glebe.odd(at(17, 20))).isTrue();
        assertThat(throwAt(glebe, at(17, 20), Pressure.RIVAL, field)).isSameAs(turned);
        assertThat(glebe.odd(at(17, 20))).isFalse();
        assertThat(glebe.odd(at(17, 21))).as("the one its new kind sprang from").isTrue();
    }

    @Test
    void aSportOfChanceKeepsWhatShapedItsMotherButGainsNothingByIt()
    {
        var field = shore();
        var glebe = grown(MOTHER, field, 600, 6);
        throwAt(glebe, at(17, 20), Pressure.WATER, field);
        for (int look = 0; look < 40; look++)
        {
            var before = glebe.planting(glebe.cell(at(17, 20)).planting());
            glebe.sport(before, at(17, 20), null, field, new SplittableRandom(look), new ArrayList<>());
            var after = glebe.planting(glebe.cell(at(17, 20)).planting());
            if (after.genome().expressed(Locus.FEED) == WATER)
                assertThat(after.shaped()).isEqualTo(before.shaped());
            else
                assertThat(after.shaped()).isEmpty();
            if (after.shaped().isEmpty())
                return;
        }
    }

    /** One whose planter never studied Sport throws sports of chance alone. */
    @Test
    void aPlaceShapesNothingForWhoeverHasYetToLearnOfIt()
    {
        var field = new GlebeField(40, 40)
        {
            @Override
            public boolean shapes(int lineage)
            {
                return false;
            }
        };
        field.feed = (position, feed) -> feed == LIGHT || feed == WATER;
        var glebe = grown(WILDER, field, 900, 7);
        assertThat(glebe.pressures(glebe.plantings().getFirst().cells()[0], field)).isEmpty();
        assertThat(glebe.plantings()).hasSizeGreaterThan(1).allMatch(planting -> planting.shaped().isEmpty());
    }

    /** A Wild strain by water gives a first water-fed sport within a sitting: half within 20 minutes, nearly all within 35. */
    @Test
    void aWildStrainIsShapedWithinASitting()
    {
        var waits = new ArrayList<Integer>();
        for (long seed = 0; seed < 21; seed++)
        {
            var field = shore();
            var glebe = new Glebe();
            glebe.plant(WILDER, at(18, 20));
            var random = new SplittableRandom(seed);
            int step = 0;
            while (step < 600 && glebe.plantings().stream().noneMatch(planting -> planting.shaped().contains(Pressure.WATER)))
            {
                round(glebe, field, random);
                step++;
            }
            waits.add(step * GlebeBalance.STEP_TICKS / 1200);
        }
        waits.sort(null);
        assertThat(waits.get(10)).as("minutes, half").isLessThanOrEqualTo(20);
        assertThat(waits.get(19)).as("minutes, nearly all").isLessThanOrEqualTo(35);
    }

    /** Left alone for some nine hours a Wild strain keeps to the layers of its place and a few odd plants, and bears more only as they are cut. */
    @Test
    void aGlebeLeftAloneBearsOnlyAFewSportsOfChance()
    {
        var field = shore();
        var glebe = grown(WILDER, field, 4000, 11);
        int lineage = glebe.plantings().getFirst().lineage();
        int bearing = glebe.loneSports(lineage);
        assertThat(bearing).isBetween(GlebeBalance.LONE_SPORTS - 1, GlebeBalance.LONE_SPORTS + Pressure.values().length);
        assertThat(glebe.plantings().size()).isLessThan(4 * GlebeBalance.LONE_SPORTS);

        var before = glebe.plantings().stream().map(Glebe.Planting::id).toList();
        for (var planting : glebe.plantings().stream().filter(planting -> planting.size() < GlebeBalance.SPORT_RIPE_CELLS).toList())
            for (long position : planting.cells())
                glebe.remove(position);
        assertThat(glebe.loneSports(lineage)).isZero();
        var random = new SplittableRandom(12);
        for (int step = 0; step < 400; step++)
            round(glebe, field, random);
        assertThat(glebe.loneSports(lineage)).isPositive();
        assertThat(glebe.plantings()).anyMatch(planting -> !before.contains(planting.id()));
    }

    /** A sport whose odd plant its kin took stands on, and still counts among the few a lineage bears. */
    @Test
    void aSportStillCountsOnceTheCellItSprangAtIsGone()
    {
        var field = shore();
        var glebe = grown(MOTHER, field, 600, 8);
        int lineage = glebe.plantings().getFirst().lineage();
        int before = glebe.loneSports(lineage);
        var sport = throwAt(glebe, at(17, 20), Pressure.WATER, field);
        throwAt(glebe, at(17, 21), Pressure.WATER, field);
        assertThat(sport.size()).isEqualTo(2);
        assertThat(glebe.loneSports(lineage)).isEqualTo(before + 1);
        glebe.remove(at(17, 20));
        assertThat(glebe.odd(at(17, 20))).isFalse();
        assertThat(glebe.loneSports(lineage)).isEqualTo(before + 1);
        glebe.remove(at(17, 21));
        assertThat(glebe.loneSports(lineage)).isEqualTo(before);
    }

    @Test
    void whatRipenedIsToldAsTheStrainItWasThoughAnotherTookTheCell()
    {
        var field = shore();
        var glebe = grown(MOTHER, field, 600, 8);
        var mother = glebe.planting(glebe.cell(at(17, 20)).planting());
        glebe.harvest(at(17, 20));
        glebe.tilled();
        glebe.quicken(at(17, 20), field);
        var sport = throwAt(glebe, at(17, 20), Pressure.WATER, field);
        assertThat(glebe.cell(at(17, 20)).planting()).isEqualTo(sport.id());
        var ripened = glebe.tilled().stream().filter(tilled -> tilled.tilling() == Glebe.Tilling.RIPENED && tilled.position() == at(17, 20)).toList();
        assertThat(ripened).singleElement().satisfies(tilled ->
        {
            assertThat(tilled.planting()).isEqualTo(mother.id());
            assertThat(tilled.strain()).isEqualTo(MOTHER);
        });
    }

    @Test
    void aShapedStrainAndItsOddPlantAreSavedAndAnOlderSaveHasNeither()
    {
        var field = shore();
        var glebe = grown(MOTHER, field, 600, 8);
        var sport = throwAt(glebe, at(17, 20), Pressure.WATER, field);
        var saved = glebe.savedPlantings().stream().filter(planting -> planting.id() == sport.id()).findFirst().orElseThrow();
        var json = GlebeCodecs.PLANTING.encodeStart(JsonOps.INSTANCE, saved).getOrThrow();
        assertThat(GlebeCodecs.PLANTING.parse(JsonOps.INSTANCE, json).getOrThrow()).isEqualTo(saved);
        json.getAsJsonObject().remove("shaped");
        assertThat(GlebeCodecs.PLANTING.parse(JsonOps.INSTANCE, json).getOrThrow().shaped()).isEmpty();
        // A plain one writes nothing of it
        var plain = GlebeCodecs.PLANTING.encodeStart(JsonOps.INSTANCE, glebe.savedPlantings().getFirst()).getOrThrow().getAsJsonObject();
        assertThat(plain.has("shaped")).isFalse();

        var odd = new ArrayList<>(glebe.savedOdd());
        odd.add(at(39, 39));
        var restored = Glebe.restore(glebe.nextPlanting(), glebe.nextLineage(), glebe.savedLineages(), glebe.savedPlantings(), glebe.savedCells(), List.of(), odd);
        assertThat(restored.savedOdd()).as("one with no cell is dropped").containsExactly(at(17, 20));
        assertThat(restored.planting(sport.id()).shaped()).containsExactly(Pressure.WATER);
    }

    @Test
    void aMarkPressesOnceDeepEnoughAndFades()
    {
        var marks = new GlebeMarks();
        long spot = at(3, 3);
        int crossed = 0;
        for (int step = 1; step <= GlebeBalance.TREAD_ENOUGH; step++)
        {
            boolean presses = marks.deepen(Pressure.TREAD, spot, 1, 100);
            if (presses)
                crossed = step;
            assertThat(marks.presses(Pressure.TREAD, spot, 100)).isEqualTo(step >= GlebeBalance.TREAD_ENOUGH);
        }
        assertThat(crossed).as("told once, as it starts to press").isEqualTo((int) GlebeBalance.TREAD_ENOUGH);
        assertThat(marks.deepen(Pressure.TREAD, spot, 1, 100)).isFalse();
        assertThat(marks.presses(Pressure.LITTER, spot, 100)).isFalse();
        // Trodden without end it goes no deeper than its most, so it fades in as long
        for (int step = 0; step < 1000; step++)
            marks.deepen(Pressure.TREAD, spot, 1, 100);
        long gone = (long) (GlebeBalance.TREAD_MOST * GlebeBalance.TREAD_FADES);
        assertThat(marks.presses(Pressure.TREAD, spot, 100 + gone / 2)).isTrue();
        assertThat(marks.presses(Pressure.TREAD, spot, 100 + gone)).isFalse();
        marks.fade(99 + gone);
        assertThat(marks.size()).isEqualTo(1);
        marks.fade(100 + gone);
        assertThat(marks.size()).isZero();
    }

    /** One cut leaves its mark short of pressing, and a second before it fades has it press. */
    @Test
    void aBladeHasToComeBack()
    {
        var marks = new GlebeMarks();
        assertThat(marks.deepen(Pressure.BLADE, at(1, 1), 1, 0)).isFalse();
        long ripens = (long) GlebeBalance.RIPE_STEPS * GlebeBalance.STEP_TICKS;
        assertThat(marks.deepen(Pressure.BLADE, at(1, 1), 1, 2 * ripens)).as("cut again once it is ripe once more").isTrue();
        assertThat(marks.deepen(Pressure.BLADE, at(2, 2), 1, 0)).isFalse();
        assertThat(marks.deepen(Pressure.BLADE, at(2, 2), 1, (long) GlebeBalance.BLADE_FADES)).as("cut again long after").isFalse();
    }
}
