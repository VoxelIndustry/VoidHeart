package net.voxelindustry.voidheart.common.world.daedalus;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class DiverDrawTest
{
    private static final int FULL = 300;
    private static final int BUBBLE = 30;

    /** Draws for so many ticks from a breath, counting the hurts. */
    private static int[] drawFor(int ticks, int air, double oxygenBonus)
    {
        double owed = 0;
        int hurts = 0;
        for (int tick = 0; tick < ticks; tick++)
        {
            var breath = DiverDraw.draw(air, owed, oxygenBonus);
            air = breath.air();
            owed = breath.owed();
            if (breath.drowned())
                hurts++;
        }
        return new int[] { air, hurts };
    }

    @Test
    void drawsTwoBubblesASecond()
    {
        assertThat(drawFor(20, FULL, 0)[0]).isEqualTo(FULL - 2 * BUBBLE);
    }

    @Test
    void aWholeHoldFromFullBreathLeavesSomeAndHurtsNoOne()
    {
        int[] after = drawFor(DiverDraw.HOLD_TICKS, FULL, 0);
        assertThat(after[0]).isPositive();
        assertThat(after[1]).isZero();
    }

    @Test
    void stopsAtNoneBeforeDrowningBegins()
    {
        var breath = DiverDraw.draw(2, 0, 0);
        assertThat(breath.air()).isZero();
        assertThat(breath.drowned()).isFalse();
    }

    @Test
    void withNoAirLeftItDrownsAtThePaceOfWater()
    {
        // Underwater a creature with no air is hurt once a second
        int[] after = drawFor(60, 0, 0);
        assertThat(after[1]).isEqualTo(3);
        assertThat(after[0]).isBetween(DiverDraw.DROWN_AT + 1, 0);
    }

    @Test
    void respirationSlowsTheDrawAsItSlowsDrowning()
    {
        // Respiration III leaves a quarter of the draw
        assertThat(FULL - drawFor(40, FULL, 3)[0]).isEqualTo(30);
        assertThat(drawFor(80, 0, 3)[1]).isEqualTo(1);
    }

    @Test
    void owesWhatAFractionalDrawRunsUp()
    {
        var first = DiverDraw.draw(FULL, 0, 1);
        assertThat(first.air()).isEqualTo(FULL - 1);
        assertThat(first.owed()).isCloseTo(0.5, within(1e-9));
        var second = DiverDraw.draw(first.air(), first.owed(), 1);
        assertThat(second.air()).isEqualTo(FULL - 3);
        assertThat(second.owed()).isCloseTo(0, within(1e-9));
    }

    @Test
    void drainsASwimmerAtTheOddsWaterDoes()
    {
        assertThat(DiverDraw.drainsSwimmer(0, 0.99)).isTrue();
        assertThat(DiverDraw.drainsSwimmer(3, 0.2)).isTrue();
        assertThat(DiverDraw.drainsSwimmer(3, 0.3)).isFalse();
    }

    @Test
    void takesHoldWithinReachOfItsFoesSide()
    {
        assertThat(DiverDraw.inReach(DiverDraw.REACH + 0.25, 0.3)).isTrue();
        assertThat(DiverDraw.inReach(DiverDraw.REACH + 0.35, 0.3)).isFalse();
    }

    @Test
    void letsGoOnceTheHoldIsSpentOrTheFoeIsTornAway()
    {
        assertThat(DiverDraw.holds(DiverDraw.HOLD_TICKS - 1, 2)).isTrue();
        assertThat(DiverDraw.holds(DiverDraw.HOLD_TICKS, 2)).isFalse();
        assertThat(DiverDraw.holds(10, DiverDraw.LET_GO + 0.1)).isFalse();
    }
}
