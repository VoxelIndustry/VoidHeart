package net.voxelindustry.voidheart.common.energy.reactor;

import org.junit.jupiter.api.Test;

import java.util.function.LongUnaryOperator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class ReactorBurnTest
{
    private static final LongUnaryOperator TAKES_ALL  = amount -> amount;
    private static final LongUnaryOperator TAKES_NONE = amount -> 0;

    @Test
    void fullOutputsMatchTheNumbers()
    {
        assertThat(ReactorEssence.FIERY.fullOutput()).isEqualTo(400);
        assertThat(ReactorEssence.STILLNESS.fullOutput()).isEqualTo(320);
        assertThat(ReactorEssence.SUFFERING.fullOutput()).isEqualTo(500);
    }

    @Test
    void theFullestBurnCancelsAPairEveryFourTicks()
    {
        for (var fuel : ReactorEssence.values())
        {
            var credit = 0.0;
            var taken = 0;
            for (int tick = 0; tick < 8; tick++)
            {
                var step = ReactorBurn.step(fuel, 1_000, 1_000, credit, TAKES_ALL);
                assertThat(step.energy()).as(fuel.name()).isEqualTo(fuel.fullOutput());
                assertThat(step.burned()).as(fuel.name()).isEqualTo(ReactorBalance.MAX_PAIRS);
                credit = step.credit();
                taken += step.pairs();
            }
            assertThat(taken).as(fuel.name()).isEqualTo(2);
            assertThat(credit).as(fuel.name()).isCloseTo(0, within(1e-9));
        }
    }

    @Test
    void aContravoidCancelsEightEssenceAndAReactorBurnsWhatPlayersGather()
    {
        assertThat(ReactorEssence.FIERY.essencePerPair()).isEqualTo(ReactorBalance.ESSENCE_PER_PAIR).isEqualTo(8);
        assertThat(ReactorEssence.ALLICIUM.essencePerPair()).isEqualTo(1);
        // Contravoid an hour: 18,000 at the fullest burn, 4,500 at the least, against 144,000 and 36,000 before
        assertThat(ReactorBalance.MAX_PAIRS * 72_000).isCloseTo(18_000, within(1e-6));
        assertThat(ReactorBalance.MIN_PAIRS * 72_000).isCloseTo(4_500, within(1e-6));
        // The essence it draws is as it was: two a tick at the fullest burn
        assertThat(ReactorBalance.MAX_PAIRS * ReactorBalance.ESSENCE_PER_PAIR).isCloseTo(2, within(1e-9));
    }

    @Test
    void withNothingTakenItStillBurnsTheMinimum()
    {
        var credit = 0.0;
        var taken = 0;
        for (int tick = 0; tick < 64; tick++)
        {
            var step = ReactorBurn.step(ReactorEssence.FIERY, 1_000, 1_000, credit, TAKES_NONE);
            assertThat(step.energy()).isZero();
            assertThat(step.burned()).isEqualTo(ReactorBalance.MIN_PAIRS);
            credit = step.credit();
            taken += step.pairs();
        }
        // A quarter of the fullest burn, over 64 ticks
        assertThat(taken).isEqualTo(4);
        assertThat(credit).isCloseTo(0, within(1e-9));
    }

    @Test
    void itBurnsJustWhatTheNetworkTakesAboveTheMinimum()
    {
        // The advanced base's 131 VE/t with Fiery: 0.081875 pairs a tick
        var credit = 0.0;
        var taken = 0;
        for (int tick = 0; tick < 200; tick++)
        {
            var step = ReactorBurn.step(ReactorEssence.FIERY, 1_000, 1_000, credit, amount -> Math.min(amount, 131));
            assertThat(step.energy()).isEqualTo(131);
            assertThat(step.burned()).isCloseTo(131 / ReactorEssence.FIERY.pairEnergy(), within(1e-9));
            credit = step.credit();
            taken += step.pairs();
        }
        // What was taken is what burned, and the part of a pair taken and not yet burned
        assertThat(taken - credit).isCloseTo(200 * 131 / ReactorEssence.FIERY.pairEnergy(), within(1e-6));
    }

    @Test
    void theCreditIsBurnedBeforeNewFuel()
    {
        var step = ReactorBurn.step(ReactorEssence.FIERY, 1_000, 1_000, 0.75, TAKES_NONE);
        assertThat(step.pairs()).isZero();
        assertThat(step.burned()).isEqualTo(ReactorBalance.MIN_PAIRS);
        assertThat(step.credit()).isCloseTo(0.75 - ReactorBalance.MIN_PAIRS, within(1e-9));
    }

    @Test
    void theShorterInputSetsWhatCanBurn()
    {
        // No Contravoid left, only a tenth of a pair taken before: that is all it burns
        var step = ReactorBurn.step(ReactorEssence.SUFFERING, 0, 1_000, 0.1, TAKES_ALL);
        assertThat(step.pairs()).isZero();
        assertThat(step.energy()).isEqualTo(Math.round(0.1 * ReactorEssence.SUFFERING.pairEnergy()));
        assertThat(step.burned()).isCloseTo(0.1, within(1e-9));
        assertThat(step.credit()).isCloseTo(0, within(1e-9));
    }

    @Test
    void nothingToBurnOffersNothing()
    {
        long[] offered = {0};
        var step = ReactorBurn.step(ReactorEssence.STILLNESS, 0, 1_000, 0, amount ->
        {
            offered[0] += amount;
            return amount;
        });
        assertThat(offered[0]).isZero();
        assertThat(step).isEqualTo(new ReactorBurn.Step(0, 0, 0, 0));
    }

    @Test
    void anOfferTakingMoreThanItWasGivenIsClamped()
    {
        var step = ReactorBurn.step(ReactorEssence.FIERY, 1_000, 1_000, 0, amount -> amount * 10);
        assertThat(step.energy()).isEqualTo(400);
        assertThat(step.pairs()).isEqualTo(1);
    }

    @Test
    void creditNeverReachesAWholePair()
    {
        var credit = 0.0;
        for (int tick = 0; tick < 500; tick++)
        {
            var takes = tick % 3 == 0 ? 0 : 97L;
            var step = ReactorBurn.step(ReactorEssence.STILLNESS, 1_000, 1_000, credit, amount -> Math.min(amount, takes));
            credit = step.credit();
            assertThat(credit).isBetween(0.0, 1.0);
            assertThat(credit).isLessThan(1.0);
        }
    }

    // Allicium

    @Test
    void alliciumGivesTwiceWhatFieryDoes()
    {
        assertThat(ReactorEssence.ALLICIUM.fullOutput()).isEqualTo(2 * ReactorEssence.FIERY.fullOutput()).isEqualTo(800);
    }

    @Test
    void alliciumBurnsWithNoContravoidHeld_andNoOtherFuelDoes()
    {
        var step = ReactorBurn.step(ReactorEssence.ALLICIUM, 0, ReactorBalance.SHARD_PAIRS, 0, TAKES_ALL);
        assertThat(step.pairs()).isEqualTo(1);
        assertThat(step.energy()).isEqualTo(800);
        for (var fuel : new ReactorEssence[]{ReactorEssence.STILLNESS, ReactorEssence.FIERY, ReactorEssence.SUFFERING})
            assertThat(ReactorBurn.step(fuel, 0, 1_000, 0, TAKES_ALL).pairs()).as(fuel.name()).isZero();
    }

    @Test
    void onlyAlliciumSparesContravoid()
    {
        assertThat(ReactorEssence.ALLICIUM.consumesContravoid()).isFalse();
        assertThat(ReactorEssence.FIERY.consumesContravoid()).isTrue();
        assertThat(ReactorEssence.STILLNESS.consumesContravoid()).isTrue();
        assertThat(ReactorEssence.SUFFERING.consumesContravoid()).isTrue();
    }

    @Test
    void aShardLastsAMinuteAtTheFullestBurn()
    {
        assertThat(ReactorBalance.SHARD_PAIRS / ReactorBalance.MAX_PAIRS).isEqualTo(60 * 20);
    }
}
