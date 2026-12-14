package net.voxelindustry.voidheart.common.energy.distil;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.assertj.core.api.Assertions.withinPercentage;

class DistillStepTest
{
    private static final int PLENTY = 1_000_000;

    private static DistillStep.Band band(DistillRung rung, DistillPace pace, double costFactor, double taintFactor)
    {
        return new DistillStep.Band(rung, 8, pace, costFactor, taintFactor);
    }

    /**
     * Runs a band for some ticks given all it asks, and returns what it made in all.
     */
    private static int[] runFor(DistillStep.Band band, int ticks, long[] drawn)
    {
        var progress = 0D;
        var made = 0;
        var taken = 0;
        for (int tick = 0; tick < ticks; tick++)
        {
            var ask = DistillStep.ask(band, PLENTY, PLENTY, progress);
            drawn[0] += ask;
            var step = DistillStep.run(band, PLENTY, PLENTY, progress, ask);
            progress = step.progress();
            made += step.made();
            taken += step.inputTaken();
        }
        return new int[]{made, taken};
    }

    /**
     * Progress paid at the full price can cover a unit once a catalyst lowers it: the band asks nothing, and run on nothing still makes that unit.
     */
    @Test
    void progressPaidBeforeACatalystMakesItsUnitWithoutAsking()
    {
        var band = new DistillStep.Band(DistillRung.FIERY, 2, DistillPace.STEADY, DistillCatalyst.FRACTAL_SEED.costFactor(), 1);
        var progress = DistillRung.FIERY.energy() * 0.75;

        assertThat(progress).isGreaterThanOrEqualTo(band.unitEnergy());
        assertThat(DistillStep.ask(band, 1, PLENTY, progress)).isZero();
        var step = DistillStep.run(band, 1, PLENTY, progress, 0);
        assertThat(step.made()).isEqualTo(1);
        assertThat(step.inputTaken()).isEqualTo(1);
        assertThat(step.progress()).isCloseTo(progress - band.unitEnergy(), within(1e-9));
    }

    @Test
    void aFullContravoidBandMakesHalfAUnitATick()
    {
        var drawn = new long[1];
        var result = runFor(band(DistillRung.CONTRAVOID, DistillPace.STEADY, 1, 1), 40, drawn);
        assertThat(result[0]).isEqualTo(20);
        assertThat(result[1]).isEqualTo(60);
        assertThat(drawn[0]).isEqualTo(40 * 256);
    }

    @Test
    void aFullStillnessBandMakesSixtyFourATick()
    {
        var drawn = new long[1];
        var result = runFor(band(DistillRung.STILLNESS, DistillPace.STEADY, 1, 1), 20, drawn);
        assertThat(result[0]).isEqualTo(20 * 64);
        assertThat(result[1]).isZero();
        assertThat(drawn[0]).isEqualTo(20 * 128);
    }

    @Test
    void aCatalystLowersTheDrawNotTheSpeed()
    {
        var plain = new long[1];
        var seeded = new long[1];
        var withoutSeed = runFor(band(DistillRung.CONTRAVOID, DistillPace.STEADY, 1, 1), 100, plain);
        var withSeed = runFor(band(DistillRung.CONTRAVOID, DistillPace.STEADY, DistillCatalyst.FRACTAL_SEED.costFactor(), 1), 100, seeded);
        assertThat(withSeed[0]).isEqualTo(withoutSeed[0]);
        assertThat((double) seeded[0]).isCloseTo(plain[0] * 0.6, withinPercentage(1));
    }

    @Test
    void aFasterPaceMakesMoreForMorePerUnit()
    {
        var steady = new long[1];
        var forced = new long[1];
        var atSteady = runFor(band(DistillRung.CONTRAVOID, DistillPace.STEADY, 1, 1), 100, steady);
        var atForced = runFor(band(DistillRung.CONTRAVOID, DistillPace.FORCED, 1, 1), 100, forced);
        assertThat(atForced[0]).isEqualTo(atSteady[0] * 2);
        assertThat((double) forced[0]).isCloseTo(steady[0] * 3.2, withinPercentage(1));
    }

    @Test
    void theContravoidBandSlowsWithTaint()
    {
        var drawn = new long[1];
        var half = runFor(band(DistillRung.CONTRAVOID, DistillPace.STEADY, 1, 0.5), 80, drawn);
        assertThat(half[0]).isEqualTo(20);

        var clean = band(DistillRung.CONTRAVOID, DistillPace.STEADY, 1, 0);
        assertThat(DistillStep.ask(clean, PLENTY, PLENTY, 0)).isZero();

        // Other bands ignore the node
        var fiery = band(DistillRung.FIERY, DistillPace.STEADY, 1, 0);
        assertThat(DistillStep.ask(fiery, PLENTY, PLENTY, 0)).isEqualTo(128);
    }

    @Test
    void itAsksOnlyForWhatItsInputAndRoomAllow()
    {
        var contravoid = band(DistillRung.CONTRAVOID, DistillPace.STEADY, 1, 1);
        assertThat(DistillStep.ask(contravoid, 2, PLENTY, 0)).isZero();
        assertThat(DistillStep.ask(contravoid, 3, PLENTY, 100)).isEqualTo(256);
        assertThat(DistillStep.ask(contravoid, PLENTY, 0, 0)).isZero();

        var fiery = band(DistillRung.FIERY, DistillPace.STEADY, 1, 1);
        assertThat(DistillStep.ask(fiery, 5, PLENTY, 0)).isEqualTo(20);
        assertThat(DistillStep.ask(fiery, 5, 2, 0)).isEqualTo(8);
        assertThat(DistillStep.ask(fiery, 5, 2, 3)).isEqualTo(5);
        assertThat(DistillStep.ask(fiery, 5, 2, 8)).isZero();
    }

    @Test
    void progressWaitsWhenTheInputRunsDry()
    {
        var contravoid = band(DistillRung.CONTRAVOID, DistillPace.STEADY, 1, 1);
        var step = DistillStep.run(contravoid, 3, PLENTY, 0, 256);
        assertThat(step.made()).isZero();
        assertThat(step.progress()).isEqualTo(256);

        var dry = DistillStep.run(contravoid, 0, PLENTY, step.progress(), 0);
        assertThat(dry.made()).isZero();
        assertThat(dry.progress()).isEqualTo(256);

        var fed = DistillStep.run(contravoid, 3, PLENTY, dry.progress(), 256);
        assertThat(fed.made()).isEqualTo(1);
        assertThat(fed.inputTaken()).isEqualTo(3);
        assertThat(fed.progress()).isZero();
    }

    @Test
    void aBandWithNoCoilsIsCold()
    {
        var cold = new DistillStep.Band(DistillRung.FIERY, 0, DistillPace.FRANTIC, 1, 1);
        assertThat(DistillStep.ask(cold, PLENTY, PLENTY, 0)).isZero();
    }

    @Test
    void sharesFollowTheAsks()
    {
        assertThat(DistillStep.share(new long[]{100, 300}, 1_000)).containsExactly(100, 300);
        assertThat(DistillStep.share(new long[]{100, 300}, 200)).containsExactly(50, 150);
        assertThat(DistillStep.share(new long[]{1, 1, 1}, 2)).containsExactly(1, 1, 0);
        assertThat(DistillStep.share(new long[]{0, 0}, 50)).containsExactly(0, 0);
        assertThat(DistillStep.share(new long[]{128, 0, 256}, 0)).containsExactly(0, 0, 0);

        var shares = DistillStep.share(new long[]{7, 13, 256, 3}, 101);
        assertThat(shares[0] + shares[1] + shares[2] + shares[3]).isEqualTo(101);
        long[] asks = {7, 13, 256, 3};
        for (int i = 0; i < asks.length; i++)
            assertThat(shares[i]).isBetween(0L, asks[i]);
    }
}
