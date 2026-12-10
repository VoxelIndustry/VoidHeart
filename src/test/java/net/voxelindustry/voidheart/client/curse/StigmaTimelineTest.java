package net.voxelindustry.voidheart.client.curse;

import org.junit.jupiter.api.Test;

import static net.voxelindustry.voidheart.client.curse.StigmaTimeline.*;
import static org.assertj.core.api.Assertions.assertThat;

class StigmaTimelineTest
{
    private static final int DURATION = 6000;

    @Test
    void shiftsComeNowAndThenNeverTooClose()
    {
        for (long seed = 0; seed < 50; seed++)
        {
            int first = nextShift(seed, 0);
            assertThat(first).isBetween(FIRST_SHIFT, FIRST_SHIFT + SHIFT_SPREAD);
            int last = first;
            int count = 1;
            while (true)
            {
                int next = nextShift(seed, last + SHIFT_TICKS);
                assertThat(next - last).isGreaterThanOrEqualTo(SHIFT_GAP);
                if (next >= DURATION)
                    break;
                last = next;
                count++;
            }
            assertThat(count).as("shifts in five minutes").isBetween(5, 15);
        }
    }

    @Test
    void aShiftLetsGoThenGripsAgain()
    {
        long seed = 7;
        int at = nextShift(seed, 0);
        assertThat(shift(seed, at - 1)).isZero();
        assertThat(shift(seed, at + SHIFT_TICKS / 2F)).isCloseTo(1, org.assertj.core.data.Offset.offset(0.01F));
        assertThat(shift(seed, at + SHIFT_TICKS)).isZero();
        assertThat(nextShift(seed, at + 2)).as("the shift under way is the one returned").isEqualTo(at);
    }

    @Test
    void itSlidesOffAndComesApartOnlyAtTheEnd()
    {
        assertThat(slide(DURATION - SLIDE_TICKS - 1, DURATION)).isZero();
        assertThat(slide(DURATION, DURATION)).isEqualTo(1);
        assertThat(remaining(DURATION - DISSOLVE_TICKS, DURATION)).isEqualTo(1);
        assertThat(remaining(DURATION, DURATION)).isZero();
        assertThat(DISSOLVE_TICKS).isLessThan(SLIDE_TICKS);
    }

    @Test
    void itTurnsItsHeadSlowlyPastTheFrontNeverRoundItsBack()
    {
        assertThat(turn(100, -100, TURN_STEP)).isEqualTo(100 - TURN_STEP);
        assertThat(turn(-91, 91, TURN_STEP)).isEqualTo(-91 + TURN_STEP);
        assertThat(turn(0, 3, TURN_STEP)).isEqualTo(3);
        assertThat(turn(0, -90, TURN_STEP)).isEqualTo(-TURN_STEP);
    }

    @Test
    void bothShouldersAreUsed()
    {
        assertThat(side(2)).isEqualTo(1);
        assertThat(side(3)).isEqualTo(-1);
    }
}
