package net.voxelindustry.voidheart.common.content.palatine.seneschal;

import org.junit.jupiter.api.Test;

import java.util.function.IntFunction;

import static org.assertj.core.api.Assertions.assertThat;

class CourtRuleTest
{
    private static Conduct run(CourtRule rule, LightWave wave, int ticks, IntFunction<Conduct.Seen> does)
    {
        var conduct = new Conduct(rule, wave);
        for (int t = 0; t < ticks; t++)
            conduct.tick(t, does.apply(t));
        return conduct;
    }

    private static Conduct court(CourtRule rule, IntFunction<Conduct.Seen> does)
    {
        return run(rule, LightWave.COURT, rule.ticks, does);
    }

    @Test
    void lastsAsLongAsItsParts()
    {
        assertThat(CourtRule.measure()).isEqualTo(CourtRule.MEASURE.ticks);
        assertThat(CourtRule.KNEEL.ticks).isGreaterThan(LightWave.COURT.ticks());
        assertThat(LightWave.COURT.radius(0)).isZero();
        assertThat(LightWave.COURT.radius(LightWave.COURT.out())).isEqualTo(LightWave.COURT.reach());
        assertThat(LightWave.COURT.radius(LightWave.COURT.ticks())).isZero();
    }

    /** Walking out of the light's way breaks nothing, but is no bow either. */
    @Test
    void walkingOutIsNoBow()
    {
        var wave = LightWave.STANDING;
        int out = wave.passes(29, false);
        var left = run(CourtRule.KNEEL, wave, wave.ticks() + 6, t -> new Conduct.Seen(t < out - 8 ? 29 : wave.reach() + 4, false, false, false));
        assertThat(left.broke()).isFalse();
        assertThat(left.completed()).isFalse();
        for (double far : new double[] { 0, 12, 29 })
        {
            int passes = wave.passes(far, false);
            assertThat(run(CourtRule.KNEEL, wave, wave.ticks() + 6, t -> new Conduct.Seen(far, Math.abs(t - passes) <= 3, false, false)).completed()).as("bowing at %s", far).isTrue();
        }
    }

    /** Kneeling as the light passes and standing as it comes back keeps the rule, anywhere in the court. */
    @Test
    void lightIsKneltToThenNot()
    {
        for (double far : new double[] { 4, 30, 60, 94 })
        {
            int out = LightWave.COURT.passes(far, false), back = LightWave.COURT.passes(far, true);
            assertThat(court(CourtRule.KNEEL, t -> new Conduct.Seen(far, Math.abs(t - out) <= 6, false, false)).broke()).as("bowing once at %s", far).isFalse();
            assertThat(court(CourtRule.KNEEL, t -> new Conduct.Seen(far, false, false, false)).broke()).as("never bowing at %s", far).isTrue();
            if (back - out > 20)
                assertThat(court(CourtRule.KNEEL, t -> new Conduct.Seen(far, true, false, false)).broke()).as("always bowing at %s", far).isTrue();
        }
        assertThat(court(CourtRule.KNEEL, t -> new Conduct.Seen(200, false, false, false)).broke()).as("out of the court").isFalse();
    }

    /** One may be a little late to walk and to stand, but not walk on or stand through. */
    @Test
    void measureIsWalked()
    {
        assertThat(court(CourtRule.MEASURE, t -> new Conduct.Seen(30, false, CourtRule.beats(Math.max(0, t - 10)), false)).broke()).as("half a second late").isFalse();
        assertThat(court(CourtRule.MEASURE, t -> new Conduct.Seen(30, false, true, false)).broke()).as("walking on").isTrue();
        assertThat(court(CourtRule.MEASURE, t -> new Conduct.Seen(30, false, false, false)).broke()).as("standing through").isTrue();
        int drums = 0;
        for (int t = 0; t < CourtRule.MEASURE.ticks; t++)
        {
            if (CourtRule.drums(t))
            {
                drums++;
                assertThat(CourtRule.beats(t)).isTrue();
            }
        }
        assertThat(drums).isGreaterThan(10);
    }

    @Test
    void nobodyStrikesUnderTheRaisedHand()
    {
        assertThat(court(CourtRule.KNOCK, t -> new Conduct.Seen(30, false, true, t < 20)).broke()).as("striking as it rises").isFalse();
        assertThat(court(CourtRule.KNOCK, t -> new Conduct.Seen(30, false, true, t == 100)).broke()).isTrue();
    }

    /** Whoever broke a rule is told once. */
    @Test
    void breaksOnce()
    {
        var conduct = new Conduct(CourtRule.KNOCK, LightWave.COURT);
        int told = 0;
        for (int t = 0; t < CourtRule.KNOCK.ticks; t++)
            told += conduct.tick(t, new Conduct.Seen(10, false, false, true)) ? 1 : 0;
        assertThat(told).isOne();
        assertThat(conduct.broke()).isTrue();
    }
}
