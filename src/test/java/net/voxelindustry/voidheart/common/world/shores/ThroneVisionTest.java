package net.voxelindustry.voidheart.common.world.shores;

import org.junit.jupiter.api.Test;

import static net.voxelindustry.voidheart.common.world.shores.ThroneVision.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class ThroneVisionTest
{
    private static final long FROM = 12_000;

    @Test
    void noVisionLeavesTheSkyAsItIs()
    {
        assertThat(showing(NONE, FROM)).isFalse();
        assertThat(parted(NONE, FROM)).isZero();
        assertThat(apart(NONE, FROM)).isZero();
        assertThat(haze(NONE, FROM)).isZero();
        assertThat(scale(NONE, FROM)).isEqualTo(1);
        assertThat(farShape(NONE, FROM)).isEqualTo(1);
    }

    @Test
    void isSeenForThirtySecondsFromItsStart()
    {
        assertThat(LENGTH).isEqualTo(30 * 20);
        assertThat(showing(FROM, FROM - 1)).isFalse();
        assertThat(showing(FROM, FROM)).isTrue();
        assertThat(showing(FROM, FROM + LENGTH - 1)).isTrue();
        assertThat(showing(FROM, FROM + LENGTH)).isFalse();
    }

    @Test
    void theHazeGathersOverTheFaintShapeBeforeAnythingShows()
    {
        assertThat(haze(FROM, FROM)).isZero();
        assertThat(haze(FROM, FROM + GATHER)).isEqualTo(1);
        assertThat(farShape(FROM, FROM + GATHER)).isZero();
        for (int age = 0; age <= GATHER; age++)
        {
            assertThat(parted(FROM, FROM + age)).isZero();
            assertThat(apart(FROM, FROM + age)).isZero();
            assertThat(scale(FROM, FROM + age)).isEqualTo(1);
        }
    }

    @Test
    void theThroneComesOutAsTheHazePartsHoldsAndGoesAsItCloses()
    {
        float last = 0;
        for (int age = GATHER; age <= GATHER + PART; age++)
        {
            float now = parted(FROM, FROM + age);
            assertThat(now).isGreaterThanOrEqualTo(last);
            last = now;
        }
        assertThat(last).isEqualTo(1);
        for (int age = GATHER + PART; age <= LENGTH - CLOSE; age += 20)
        {
            assertThat(parted(FROM, FROM + age)).isEqualTo(1);
            assertThat(apart(FROM, FROM + age)).isEqualTo(1);
            assertThat(haze(FROM, FROM + age)).isZero();
        }
        for (int age = LENGTH - CLOSE; age < LENGTH; age++)
        {
            float now = parted(FROM, FROM + age);
            assertThat(now).isLessThanOrEqualTo(last);
            last = now;
        }
        assertThat(parted(FROM, FROM + LENGTH - 1)).isCloseTo(0, within(0.01F));
        assertThat(parted(FROM, FROM + LENGTH)).isZero();
    }

    @Test
    void theBanksLeadTheThroneSoItsEdgesNeverShowPastThem()
    {
        // Parting, they draw aside ahead of it coming out; closing, they draw together ahead of it going, so what is left of it is behind them
        for (int age = GATHER; age <= GATHER + PART; age++)
            assertThat(apart(FROM, FROM + age)).isGreaterThanOrEqualTo(parted(FROM, FROM + age) - 0.0001F);
        for (int age = LENGTH - CLOSE; age < LENGTH; age++)
            assertThat(apart(FROM, FROM + age)).isLessThanOrEqualTo(parted(FROM, FROM + age) + 0.0001F);
        assertThat(apart(FROM, FROM + GATHER + (int) (PART * LEAD))).isEqualTo(1);
        assertThat(apart(FROM, FROM + LENGTH - (int) (CLOSE * (1 - LEAD)))).isZero();
        assertThat(haze(FROM, FROM + LENGTH - (int) (CLOSE * (1 - LEAD)))).isEqualTo(1);
    }

    @Test
    void theThroneLoomsFromTheFaintShapeToItsClosestAndStaysThere()
    {
        assertThat(scale(FROM, FROM + GATHER + GROW / 2.0)).isGreaterThan(1 + (FULL - 1) / 2);
        assertThat(scale(FROM, FROM + GATHER + GROW)).isEqualTo(FULL);
        assertThat(scale(FROM, FROM + LENGTH - 1)).isEqualTo(FULL);
        assertThat(GROW).isGreaterThan(PART);
    }

    @Test
    void theHazeThinsAwayOnTheFaintShapeAfter()
    {
        assertThat(farShape(FROM, FROM + LENGTH - 1)).isZero();
        assertThat(haze(FROM, FROM + LENGTH)).isEqualTo(1);
        assertThat(farShape(FROM, FROM + LENGTH + RETURN / 2.0)).isCloseTo(0.5F, within(0.01F));
        assertThat(farShape(FROM, FROM + LENGTH + RETURN)).isEqualTo(1);
        assertThat(haze(FROM, FROM + LENGTH + RETURN)).isZero();
        assertThat(scale(FROM, FROM + LENGTH)).isEqualTo(FULL);
        assertThat(scale(FROM, FROM + LENGTH + RETURN)).isEqualTo(1);
    }
}
