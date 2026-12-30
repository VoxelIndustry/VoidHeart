package net.voxelindustry.voidheart.common.invasion;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class TentacleShapeTest
{
    private static final double WHOLE = 140;

    @Test
    void itTapersFromRootToTipAndFlaresWhereItLeavesTheTear()
    {
        for (long seed = 0; seed < 30; seed++)
        {
            assertThat(TentacleShape.width(0, WHOLE, WHOLE, seed)).isCloseTo(TentacleShape.TIP_WIDTH, within(TentacleShape.TIP_WIDTH * TentacleShape.SWELL * 1.01F));
            double mouth = TentacleShape.width(WHOLE, WHOLE, WHOLE, seed), middle = TentacleShape.width(WHOLE / 2, WHOLE, WHOLE, seed);
            assertThat(mouth).isGreaterThan(TentacleShape.ROOT_WIDTH * 2);
            assertThat(middle).isBetween(TentacleShape.TIP_WIDTH * 1.5, mouth / 2);
            assertThat(TentacleShape.width(WHOLE + TentacleShape.THROAT, WHOLE, WHOLE, seed)).isLessThan((float) mouth * 0.5F);
        }
    }

    @Test
    void itNeverStepsAlongItsLengthHoweverFarItHasLowered()
    {
        for (long seed = 0; seed < 10; seed++)
            for (double length = 0; length <= WHOLE; length += 20)
                for (double up = 0; up < length + TentacleShape.THROAT; up += 0.25)
                {
                    float width = TentacleShape.width(up, length, WHOLE, seed);
                    assertThat(TentacleShape.width(up + 0.25, length, WHOLE, seed)).isCloseTo(width, within(width * 0.05F));
                    assertThat(TentacleShape.cordAngle(0, up + 0.25, seed)).isCloseTo(TentacleShape.cordAngle(0, up, seed), within(0.1));
                }
    }

    @Test
    void itsCordsLeaveNoGapBetweenThem()
    {
        // Square cords side by side meet at half the angle between them, which must be over their inner faces
        double half = Math.PI / TentacleShape.CORDS;
        for (long seed = 0; seed < 10; seed++)
            for (int cord = 0; cord < TentacleShape.CORDS; cord++)
                for (double up = 0; up < WHOLE; up += 0.5)
                {
                    float thick = TentacleShape.cordHalf(cord, up, seed);
                    assertThat(thick / Math.tan(half)).isGreaterThan(1 - 2 * thick + 0.1);
                }
    }

    @Test
    void itIsTheSameForTheSameBreach()
    {
        assertThat(TentacleShape.width(33, WHOLE, WHOLE, 42)).isEqualTo(TentacleShape.width(33, WHOLE, WHOLE, 42));
        assertThat(TentacleShape.width(33, WHOLE, WHOLE, 42)).isNotEqualTo(TentacleShape.width(33, WHOLE, WHOLE, 43));
    }

    @Test
    void itsRootNeverSwaysAndADockedTipIsHeld()
    {
        for (double time = 0; time < 2000; time += 37)
        {
            var root = TentacleShape.sway(0, time, 9, false, -1);
            assertThat(root[0]).isCloseTo(0, within(1e-5F));
            assertThat(root[1]).isCloseTo(0, within(1e-5F));
            var tip = TentacleShape.sway(1, time, 9, true, -1);
            assertThat(Math.hypot(tip[0], tip[1])).isLessThan(1e-4);
        }
    }

    @Test
    void hangingFreeTheTipSwaysMostAndWithinReach()
    {
        double most = 0, mid = 0;
        for (double time = 0; time < 4000; time += 13)
        {
            var tip = TentacleShape.sway(1, time, 3, false, -1);
            var middle = TentacleShape.sway(0.5F, time, 3, false, -1);
            most = Math.max(most, Math.hypot(tip[0], tip[1]));
            mid = Math.max(mid, Math.hypot(middle[0], middle[1]));
        }
        assertThat(most).isLessThanOrEqualTo(TentacleShape.SWAY_FREE + 1e-4).isGreaterThan(mid);
    }

    @Test
    void itsGripLoosensAndTightensOverTime()
    {
        assertThat(TentacleGrip.HELD.looseness(5000)).isZero();
        var loose = new TentacleGrip(true, 100);
        assertThat(loose.looseness(100)).isZero();
        assertThat(loose.looseness(100 + TentacleGrip.LOOSEN_TICKS / 2D)).isCloseTo(0.5F, within(1e-5F));
        assertThat(loose.looseness(100 + TentacleGrip.LOOSEN_TICKS)).isEqualTo(1);
        var held = new TentacleGrip(false, 100);
        assertThat(held.looseness(100)).isEqualTo(1);
        assertThat(held.looseness(5000)).isZero();
    }

    @Test
    void itsGripTurnedMidwayGoesOnFromWhereItWas()
    {
        assertThat(TentacleGrip.HELD.turned(true, 100)).isEqualTo(new TentacleGrip(true, 100));
        var loose = new TentacleGrip(true, 100);
        assertThat(loose.turned(true, 110)).isEqualTo(loose);
        for (int after = 0; after <= TentacleGrip.LOOSEN_TICKS * 2; after++)
        {
            var caught = loose.turned(false, 100 + after);
            assertThat(caught.looseness(100 + after)).isCloseTo(loose.looseness(100 + after), within(1e-5F));
            assertThat(caught.looseness(100 + after + TentacleGrip.LOOSEN_TICKS)).isZero();
        }
    }

    @Test
    void searchingTheTipFeelsFurtherRound()
    {
        double free = 0, searching = 0;
        for (double time = 0; time < 400; time += 3)
        {
            var still = TentacleShape.sway(1, time, 3, false, -1);
            var probe = TentacleShape.sway(1, time, 3, false, 0.5F);
            free = Math.max(free, Math.hypot(probe[0] - still[0], probe[1] - still[1]));
        }
        assertThat(free).isCloseTo(TentacleShape.SEARCH_RADIUS, within(0.05));
    }
}
