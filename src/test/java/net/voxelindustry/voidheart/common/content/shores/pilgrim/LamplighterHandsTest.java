package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class LamplighterHandsTest
{
    @Test
    void theDarkIsSafeForItsGraceThenHandsComeAgainAndAgain()
    {
        for (int ticks = 1; ticks < LamplighterHands.GRACE; ticks++)
            assertThat(LamplighterHands.comes(ticks, 0)).as("tick %d", ticks).isFalse();
        assertThat(LamplighterHands.comes(LamplighterHands.GRACE, 0)).isTrue();
        assertThat(LamplighterHands.comes(LamplighterHands.GRACE + 1, 0)).isFalse();
        assertThat(LamplighterHands.comes(LamplighterHands.GRACE + LamplighterHands.again(0), 0)).isTrue();
        // They come more often and more at once as its runes break
        assertThat(LamplighterHands.again(0)).isEqualTo(LamplighterHands.AGAIN);
        assertThat(LamplighterHands.again(PilgrimRunes.RUNES - 1)).isEqualTo(LamplighterHands.AGAIN_LEAST);
        assertThat(LamplighterHands.count(0)).isEqualTo(1);
        assertThat(LamplighterHands.count(PilgrimRunes.STEP_EVERY)).isEqualTo(2);
        assertThat(LamplighterHands.count(PilgrimRunes.RUNES - 1)).isEqualTo(3);
        // A hand closes only after the dark has stirred and it has risen, and is gone after it sinks
        assertThat(LamplighterHands.STIR).isLessThan(LamplighterHands.CLOSES);
        assertThat(LamplighterHands.LIFE).isGreaterThan(LamplighterHands.CLOSES + LamplighterHands.HOLD);
    }

    @Test
    void theFirstHandRisesWhereSomeoneIsHeadingAndTheOthersRoundThem()
    {
        double[][] still = LamplighterHands.wave(10, 20, 0, 0, 1, 0);
        assertThat(still[0]).containsExactly(10, 20);
        // Walking east at a sprint's pace it rises ahead of them, no farther than its lead
        double[][] running = LamplighterHands.wave(10, 20, 0.28, 0, 3, 0);
        assertThat(running[0][0] - 10).isCloseTo(LamplighterHands.LEAD_MOST, within(1.0E-9));
        assertThat(running[0][1]).isEqualTo(20);
        double[][] walking = LamplighterHands.wave(10, 20, 0.1, 0, 1, 0);
        assertThat(walking[0][0] - 10).isCloseTo(0.1 * LamplighterHands.CLOSES, within(1.0E-9));
        for (int i = 1; i < running.length; i++)
            assertThat(Math.hypot(running[i][0] - 10, running[i][1] - 20)).isCloseTo(LamplighterHands.RING, within(1.0E-9));
        // The others spread evenly round them
        assertThat(Math.hypot(running[1][0] - running[2][0], running[1][1] - running[2][1])).isCloseTo(2 * LamplighterHands.RING, within(1.0E-9));
    }

    @Test
    void aHandClosesOnWhoeverStandsWithinItsReach()
    {
        assertThat(LamplighterHands.grasps(0, 64, 0, 0.5, 64, 0.5)).isTrue();
        assertThat(LamplighterHands.grasps(0, 64, 0, 0.9, 64, 0.6)).as("a step aside escapes it").isFalse();
        assertThat(LamplighterHands.grasps(0, 64, 0, 0, 65.5, 0)).as("a jump over it doesn't").isTrue();
        assertThat(LamplighterHands.grasps(0, 64, 0, 0, 66, 0)).as("standing on a slab over it does").isFalse();
    }

    @Test
    void itsClutchLeavesNowhereToStandAtItsSide()
    {
        assertThat(LamplighterHands.CLUTCH_RADII).hasSameSizeAs(LamplighterHands.CLUTCH_HANDS);
        for (int ring = 0; ring < LamplighterHands.CLUTCH_RADII.length; ring++)
        {
            double radius = LamplighterHands.CLUTCH_RADII[ring];
            var hands = PilgrimRunes.ring(0, 0, radius, LamplighterHands.CLUTCH_HANDS[ring], 0);
            // Midway between two hands of a ring is as far as anyone on it gets from one
            double middle = Math.PI / hands.length;
            double away = Math.hypot(Math.cos(middle) * radius - hands[0][0], Math.sin(middle) * radius - hands[0][1]);
            assertThat(away).as("ring %d", ring).isLessThanOrEqualTo(LamplighterHands.REACH + 0.05);
            assertThat(radius).isLessThan(PilgrimRunes.BESIDE);
        }
    }
}
