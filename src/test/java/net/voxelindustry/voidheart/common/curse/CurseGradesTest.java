package net.voxelindustry.voidheart.common.curse;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

class CurseGradesTest
{
    private record Curse(String id, int grade)
    {
    }

    private static final Curse MILD   = new Curse("mild", 10);
    private static final Curse LOW    = new Curse("low", 30);
    private static final Curse MIDDLE = new Curse("middle", 50);
    private static final Curse HIGH   = new Curse("high", 70);
    private static final Curse WORST  = new Curse("worst", 90);

    private static final List<Curse> ALL = List.of(MILD, LOW, MIDDLE, HIGH, WORST);

    @Test
    void nothingStrikesUpToWhatThePlayerBears()
    {
        assertThat(CurseGrades.strikeChance(0, 0)).isZero();
        assertThat(CurseGrades.strikeChance(45, 45)).isZero();
        assertThat(CurseGrades.strikeChance(60, 85)).isZero();
    }

    @Test
    void strikesComeMoreOftenTheFurtherPastItCorruptionStands()
    {
        float barely = CurseGrades.strikeChance(11, 10);
        float well = CurseGrades.strikeChance(25, 10);
        float far = CurseGrades.strikeChance(40, 10);
        assertThat(barely).isGreaterThanOrEqualTo(CorruptionBalance.STRIKE_CHANCE_BARELY).isLessThan(well);
        assertThat(well).isLessThan(far);
        assertThat(far).isEqualTo(CorruptionBalance.STRIKE_CHANCE_FULL);
        assertThat(CurseGrades.strikeChance(100, 10)).isEqualTo(far);
    }

    @Test
    void theStrikeChanceDependsOnTheExcessButTheCurseOnTheLevel()
    {
        // A beginner and a veteran just as far past what they bear are struck as often, by curses far apart
        assertThat(CurseGrades.strikeChance(15, 10)).isEqualTo(CurseGrades.strikeChance(90, 85));
        assertThat(mostStruck(15)).isEqualTo(MILD);
        assertThat(mostStruck(90)).isEqualTo(WORST);
    }

    @Test
    void aCurseWeighsMostAtItsGradeAndNothingABandAway()
    {
        assertThat(CurseGrades.weight(50, 50)).isEqualTo(1);
        assertThat(CurseGrades.weight(40, 50)).isEqualTo(CurseGrades.weight(60, 50)).isBetween(0F, 1F);
        assertThat(CurseGrades.weight(50 + CorruptionBalance.GRADE_BAND, 50)).isZero();
        assertThat(CurseGrades.weight(0, 90)).isZero();
    }

    @Test
    void aVeteranPastWhatTheyBearNeverMeetsTheMildCurses()
    {
        var struck = strikes(90, ALL);
        assertThat(struck).containsKey(WORST).doesNotContainKeys(MILD, LOW, MIDDLE);
        assertThat(strikes(10, ALL)).containsKey(MILD).doesNotContainKeys(MIDDLE, HIGH, WORST);
    }

    @Test
    void curseNeighborsShareTheStrikesBetweenTheirGrades()
    {
        var struck = strikes(60, ALL);
        assertThat(struck).containsKeys(MIDDLE, HIGH).doesNotContainKeys(MILD, WORST);
        assertThat(struck.get(MIDDLE)).isBetween(4_000, 6_000);
    }

    @Test
    void aCurseHeldBackByTheSurroundingsGivesWayToTheNearestThatCanStrike()
    {
        // By day under a roof the night curses can't strike, so the worst corruption falls to the worst curse left
        var byDay = List.of(MILD, MIDDLE, HIGH);
        assertThat(CurseGrades.pick(100, byDay, Curse::grade, 0.5F)).isEqualTo(HIGH);
        assertThat(CurseGrades.pick(30, byDay, Curse::grade, 0.99F)).isIn(MILD, MIDDLE);
        assertThat(CurseGrades.pick(30, List.of(MIDDLE), Curse::grade, 0)).isEqualTo(MIDDLE);
        assertThat(CurseGrades.pick(30, List.<Curse>of(), Curse::grade, 0)).isNull();
    }

    @Test
    void rollsAtTheEdgesStillPickACurseInTheBand()
    {
        assertThat(CurseGrades.pick(60, ALL, Curse::grade, 0)).isEqualTo(MIDDLE);
        assertThat(CurseGrades.pick(60, ALL, Curse::grade, 1)).isEqualTo(HIGH);
        assertThat(CurseGrades.pick(60, ALL, Curse::grade, 2)).isEqualTo(HIGH);
    }

    @Test
    void theGameCursesSpanTheWholeGaugeWorstLast()
    {
        var kinds = CurseKind.values();
        for (int i = 1; i < kinds.length; i++)
            assertThat(kinds[i].grade()).isGreaterThan(kinds[i - 1].grade());
        for (int level = 0; level <= Corruption.MAX; level++)
        {
            int at = level;
            assertThat(List.of(kinds)).anyMatch(kind -> CurseGrades.weight(at, kind.grade()) > 0);
        }
    }

    private static Curse mostStruck(int level)
    {
        return strikes(level, ALL).entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow().getKey();
    }

    private static Map<Curse, Integer> strikes(int level, List<Curse> strikable)
    {
        var random = new Random(7);
        var struck = new HashMap<Curse, Integer>();
        for (int i = 0; i < 10_000; i++)
            struck.merge(CurseGrades.pick(level, strikable, Curse::grade, random.nextFloat()), 1, Integer::sum);
        return struck;
    }
}
