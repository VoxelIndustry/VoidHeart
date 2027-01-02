package net.voxelindustry.voidheart.common.world.shores;

import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashSet;

import static net.voxelindustry.voidheart.common.world.shores.HauledWorld.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class HauledWorldTest
{
    /** The sun's bearing, due south, and the far shape's west edge, so a world never stands before either. */
    private static final double SUN_CLEAR  = -6;
    private static final double SHAPE_WEST = 8;

    @Test
    void comesAboutEveryFortyFiveMinutesAndIsSeenAboutTen()
    {
        assertThat(EVERY).isEqualTo(45 * 60 * 20);
        assertThat(LENGTH).isEqualTo(10 * 60 * 20);
        int risings = 0;
        boolean was = false;
        for (long time = 0; time < EVERY * 4L; time += 20)
        {
            boolean now = showing(time, 0);
            if (now && !was)
                risings++;
            was = now;
        }
        assertThat(risings).isEqualTo(4);
    }

    @Test
    void theFirstComesTwentyMinutesIntoAWorld()
    {
        assertThat(showing(0, 0)).isFalse();
        assertThat(showing(24_000 - 1, 0)).isFalse();
        assertThat(age(24_000, 0)).isZero();
    }

    @Test
    void risesOutOfTheHazeAndHangsWhileItsChainsComeTautBeforeItMoves()
    {
        assertThat(shown(0)).isZero();
        assertThat(haze(0)).isEqualTo(1);
        assertThat(shown(RISE)).isEqualTo(1);
        float last = 0;
        double lastFoot = Double.NEGATIVE_INFINITY;
        for (int age = 0; age <= RISE + TAKE_UP; age += 10)
        {
            var pose = pose(7, age);
            assertThat(pose.travel()).isZero();
            assertThat(pose.shown()).isGreaterThanOrEqualTo(last);
            assertThat(pose.foot()).isGreaterThanOrEqualTo(lastFoot);
            last = pose.shown();
            lastFoot = pose.foot();
        }
        var sunk = pose(7, 0);
        assertThat(sunk.elevationAt(1)).as("its top starts under the horizon").isLessThan(0);
        assertThat(pose(7, RISE).foot()).isCloseTo(HANGS, within(1e-9));
        assertThat(sag(RISE)).isCloseTo(SLACK, within(1e-9));
        assertThat(sag(RISE + TAKE_UP)).isCloseTo(TAUT, within(1e-9));
        assertThat(pose(7, RISE + TAKE_UP + 200).travel()).isPositive();
    }

    @Test
    void isDrawnWestShrinkingAndSinkingAndNeverBack()
    {
        for (long haul = 0; haul < 40; haul++)
        {
            var last = pose(haul, RISE);
            for (int age = RISE; age < LENGTH; age += 50)
            {
                var pose = pose(haul, age);
                assertThat(pose.bearing()).isLessThanOrEqualTo(last.bearing());
                assertThat(pose.width()).isLessThanOrEqualTo(last.width());
                assertThat(pose.foot()).isLessThanOrEqualTo(last.foot() + 1e-9);
                assertThat(pose.foot()).as("hangs over the horizon once risen").isGreaterThanOrEqualTo(HANGS_FAR - 1e-9);
                last = pose;
            }
            var end = pose(haul, LENGTH - 1);
            assertThat(end.travel()).isCloseTo(1, within(1e-6));
            assertThat(end.width()).isCloseTo(FAR_WIDTH, within(1e-3));
            assertThat(end.bearing()).isBetween(ENDS_AT - ENDS_SPREAD, ENDS_AT);
            assertThat(end.moored()).as("its chains meet the coast past where it stops").isLessThan(end.bearingAt(1));
        }
    }

    @Test
    void fadesIntoTheHazeAtTheEnd()
    {
        assertThat(shown(LENGTH - FADE)).isEqualTo(1);
        assertThat(shown(LENGTH - 1)).isLessThan(0.01F);
        assertThat(haze(LENGTH - FADE * 0.3)).isEqualTo(1);
        assertThat(haze(LENGTH - 1)).isLessThan(0.01F);
        assertThat(pose(3, LENGTH)).isNull();
        assertThat(pose(3, -1)).isNull();
    }

    @Test
    void neverStandsBeforeTheSunOrTheFarShape()
    {
        for (long haul = 0; haul < 200; haul++)
            for (int age = 0; age < LENGTH; age += 100)
            {
                var pose = pose(haul, age);
                assertThat(pose.bearingAt(-1)).isLessThan(SUN_CLEAR);
                assertThat(pose.bearingAt(-1)).isLessThan(SHAPE_WEST);
            }
    }

    @Test
    void eachHaulPicksItsWorldAndWayFromTheClockAlone()
    {
        var worlds = new HashSet<Integer>();
        var risings = new HashSet<Long>();
        for (long haul = 0; haul < 30; haul++)
        {
            var pose = pose(haul, 0);
            assertThat(pose).isEqualTo(pose(haul, 0));
            assertThat(pose.bearing()).isBetween(RISES_AT - RISES_SPREAD, RISES_AT);
            worlds.add(pose.world());
            risings.add(Math.round(pose.bearing()));
        }
        assertThat(worlds).containsExactlyInAnyOrder(0, 1, 2);
        assertThat(risings.size()).isGreaterThan(4);
        assertThat(haul(24_000, 0)).isNotEqualTo(haul(24_000 + EVERY, 0));
        assertThat(at(24_000 + 500, 0)).isEqualTo(pose(haul(24_000, 0), 500));
    }

    @Test
    void reviewShiftsTheClockToAnAgeNow()
    {
        long now = 987_654;
        for (long age : new long[] { 0, RISE, LENGTH / 2, LENGTH - 10 })
            assertThat(age(now, shiftTo(now, age))).isEqualTo(age);
        assertThat(showing(now, shiftTo(now, LENGTH))).isFalse();
        long shift = shiftTo(now, 0);
        assertThat(age(now + EVERY, shift)).as("the next comes on the same clock").isZero();
        for (int world = 0; world < WORLDS; world++)
        {
            long of = shiftTo(now, RISE, world);
            assertThat(age(now, of)).isEqualTo(RISE);
            assertThat(at(now, of).world()).isEqualTo(world);
        }
    }

    @Test
    void whoeverHauledOneInSeesItsLand()
    {
        assertThat(row(1, null)).isEqualTo(1);
        var rows = Arrays.stream(Land.values()).map(land -> row(1, land)).toList();
        assertThat(rows).doesNotHaveDuplicates().allMatch(row -> row >= WORLDS && row < ROWS);
    }
}
