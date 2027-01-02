package net.voxelindustry.voidheart.common.content.conquest.haul;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class HaulFoldTest
{
    private static final double STEP = 0.05;

    @Test
    void comesTautThenShut()
    {
        assertThat(HaulFold.bent(HaulFold.THROWN)).isZero();
        assertThat(HaulFold.bent(HaulFold.TAUT)).isEqualTo(HaulFold.BENT_TAUT, within(0.001));
        assertThat(HaulFold.bent(HaulFold.SHUT)).isEqualTo(HaulFold.BENT_SHUT, within(0.001));
        assertThat(HaulFold.bent(HaulBalance.SECONDS)).isBetween(HaulFold.BENT_SHUT, 1.0);
    }

    @Test
    void neverLeaps()
    {
        for (double seconds = 0; seconds < HaulBalance.SECONDS; seconds += STEP)
        {
            double step = HaulFold.bent(seconds + STEP) - HaulFold.bent(seconds);
            assertThat(Math.abs(step)).as("at %.2f", seconds).isLessThan(0.006);
            assertThat(Math.abs(HaulFold.lift(HaulFold.bent(seconds + STEP)) - HaulFold.lift(HaulFold.bent(seconds)))).isLessThan(0.25);
        }
    }

    @Test
    void goesBackOnlyAsAChainSlips()
    {
        double slipped = 0;
        for (double seconds = 0; seconds < HaulBalance.SECONDS; seconds += STEP)
        {
            double step = HaulFold.bent(seconds + STEP) - HaulFold.bent(seconds);
            if (step >= 0)
                continue;
            slipped -= step;
            assertThat(seconds).isBetween(88.0, 90.0);
        }
        assertThat(slipped).isGreaterThan(0.02);
    }

    @Test
    void isHeldABeatBeforeItGives()
    {
        assertThat(HaulFold.bent(163.9) - HaulFold.bent(HaulFold.SHUT)).isLessThan(0.001);
        assertThat(HaulFold.given(HaulBalance.SECONDS)).isZero();
        assertThat(HaulFold.given(HaulBalance.SECONDS + HaulFold.GIVES)).isEqualTo(1);
    }

    @Test
    void everyChainIsOutBeforeTheyComeTaut()
    {
        for (int chain = 0; chain < 8; chain++)
        {
            assertThat(HaulFold.thrown(HaulFold.THROWN, chain)).as("chain %d", chain).isEqualTo(1);
            assertThat(HaulFold.thrown(0, chain)).isZero();
        }
        assertThat(HaulFold.slack(HaulFold.THROWN)).isEqualTo(1);
        assertThat(HaulFold.slack(HaulFold.TAUT)).isZero();
    }

    @Test
    void everyJerkIsFeltAsItComes()
    {
        int jerks = 0;
        for (double seconds = 0; seconds < HaulBalance.SECONDS; seconds += STEP)
        {
            int now = HaulFold.jerks(seconds);
            if (now > jerks)
                assertThat(HaulFold.shakes(seconds)).as("at %.2f", seconds).isGreaterThan(0.9);
            jerks = now;
        }
        assertThat(jerks).isEqualTo(18);
    }

    @Test
    void cracksOnlyWiden()
    {
        for (double bent = 0; bent < 0.96; bent += 0.01)
            assertThat(HaulFold.cracked(bent + 0.01)).isGreaterThanOrEqualTo(HaulFold.cracked(bent));
        assertThat(HaulFold.cracked(HaulFold.BENT_SHUT)).isGreaterThan(0.99);
    }

    @Test
    void everyThrowPullSlipAndTighteningIsHeardOnceAndItsEndLast()
    {
        var heard = new ArrayList<HaulFold.Cue>();
        for (int tick = 1; tick <= (HaulBalance.SECONDS + HaulBalance.AFTER_SECONDS) * 20; tick++)
        {
            var cue = HaulFold.cue((tick - 1) / 20D, tick / 20D);
            if (cue != null)
                heard.add(cue);
        }
        assertThat(heard).filteredOn(HaulFold.Cue.THROWN::equals).hasSize(7);
        assertThat(heard).filteredOn(HaulFold.Cue.PULL::equals).hasSize(13);
        assertThat(heard).filteredOn(HaulFold.Cue.TIGHTEN::equals).hasSize(4);
        assertThat(heard).containsOnlyOnce(HaulFold.Cue.SLIP, HaulFold.Cue.GIVE).endsWith(HaulFold.Cue.GIVE);
    }
}
