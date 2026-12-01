package net.voxelindustry.voidheart.common.curse;

import net.voxelindustry.voidheart.common.content.research.Strain;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CorruptionDriftTest
{
    private static final VoidDepth SHALLOW = new VoidDepth("shallow", 20, 1);
    private static final VoidDepth DEEP    = new VoidDepth("deep", 90, 4.5F);

    @Test
    void aDepthFillsToItsCeilingAndNoFurther()
    {
        assertThat(CorruptionDrift.of(0, 0, SHALLOW, 60 * 5, 1)).isEqualTo(new CorruptionDrift(5, 0));
        assertThat(CorruptionDrift.of(18, 0, SHALLOW, 60 * 5, 1)).isEqualTo(new CorruptionDrift(2, 0));
        assertThat(CorruptionDrift.of(20, 0, SHALLOW, 60 * 5, 1).change()).isZero();
    }

    @Test
    void corruptionAboveTheCeilingHoldsThere()
    {
        assertThat(CorruptionDrift.of(70, 0, SHALLOW, 60 * 60, 1)).isEqualTo(new CorruptionDrift(0, 0));
        assertThat(CorruptionDrift.of(70, 0, VoidDepth.holding("seep", 100), 60 * 60, 1)).isEqualTo(new CorruptionDrift(0, 0));
    }

    @Test
    void secondsAddUpThroughTheCarry()
    {
        int level = 0;
        float carry = 0;
        // A few seconds over the fill time, so float rounding over a thousand steps can't leave it a point short
        for (int second = 0; second < 60 * CorruptionBalance.FILL_MINUTES + 5; second++)
        {
            var drift = CorruptionDrift.of(level, carry, DEEP, 1, 1);
            level += drift.change();
            carry = drift.carry();
        }
        assertThat(level).isEqualTo(DEEP.ceiling());
    }

    @Test
    void deeperPlacesClimbFasterAndEveryDepthFillsInTheSameTime()
    {
        var shallow = CorruptionBalance.DUNGEONS[0];
        var deepest = CorruptionBalance.ATELIER;
        assertThat(deepest.perMinute()).isGreaterThan(CorruptionBalance.UNDERWAY.perMinute()).isGreaterThan(CorruptionBalance.DAEDALUS.perMinute())
                .isGreaterThan(CorruptionBalance.DUNGEONS[4].perMinute()).isGreaterThan(shallow.perMinute());
        for (var depth : new VoidDepth[] { shallow, CorruptionBalance.DAEDALUS, CorruptionBalance.UNDERWAY, deepest })
            assertThat(CorruptionDrift.of(0, 0, depth, 60 * CorruptionBalance.FILL_MINUTES, 1).change()).isEqualTo(depth.ceiling());
    }

    @Test
    void theUnderwayIsTheWorstAndEveryDungeonDifficultyGoesDeeper()
    {
        for (int difficulty = 1; difficulty < CorruptionBalance.DUNGEONS.length; difficulty++)
            assertThat(CorruptionBalance.DUNGEONS[difficulty].ceiling()).isGreaterThan(CorruptionBalance.DUNGEONS[difficulty - 1].ceiling());
        assertThat(CorruptionBalance.DAEDALUS.ceiling()).isGreaterThan(CorruptionBalance.DUNGEONS[4].ceiling());
        assertThat(CorruptionBalance.UNDERWAY.ceiling()).isGreaterThan(CorruptionBalance.DAEDALUS.ceiling())
                .isGreaterThan(CorruptionBalance.MAUSOLEUM.ceiling()).isGreaterThan(CorruptionBalance.SANCTUM.ceiling());
        assertThat(CorruptionBalance.ATELIER.ceiling()).isEqualTo(Corruption.MAX);
    }

    @Test
    void theAtelierBitesEvenAPlayerBearingAllTheyCan()
    {
        int rites = Strain.tolerance(Strain.MAX_ATTUNEMENT);
        // Every body rite and the three Meat Proxies a repository counts by default, at 10 strain each
        int fullest = rites + 3 * 10;
        assertThat(CurseGrades.strikeChance(CorruptionBalance.ATELIER.ceiling(), fullest)).isPositive();
        assertThat(CurseGrades.strikeChance(CorruptionBalance.UNDERWAY.ceiling(), fullest)).isZero();
        assertThat(CurseGrades.strikeChance(CorruptionBalance.UNDERWAY.ceiling(), rites)).isPositive();
    }

    @Test
    void outOfTheVoidItFadesToNothingAndNoLower()
    {
        assertThat(CorruptionDrift.of(50, 0, null, 60 * 10, 1)).isEqualTo(new CorruptionDrift(-10, 0));
        assertThat(CorruptionDrift.of(4, 0, null, 60 * 10, 1)).isEqualTo(new CorruptionDrift(-4, 0));
        assertThat(CorruptionDrift.of(0, 0, null, 60 * 10, 1)).isEqualTo(new CorruptionDrift(0, 0));
    }

    @Test
    void turningAroundStartsAfreshRatherThanSpendingTheOtherWaysCarry()
    {
        var rising = CorruptionDrift.of(10, 0, SHALLOW, 59, 1);
        assertThat(rising.change()).isZero();
        assertThat(rising.carry()).isPositive();

        var fading = CorruptionDrift.of(10, rising.carry(), null, 1, 1);
        assertThat(fading.change()).isZero();
        assertThat(fading.carry()).isNegative().isGreaterThan(-0.1F);

        var risingAgain = CorruptionDrift.of(10, fading.carry(), SHALLOW, 1, 1);
        assertThat(risingAgain.carry()).isPositive().isLessThan(0.1F);
    }
}
