package net.voxelindustry.voidheart.common.invasion;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class TentacleShapeTest
{
    @Test
    void itTapersFromRootToTip()
    {
        for (long seed = 0; seed < 30; seed++)
        {
            var segments = TentacleShape.segments(seed);
            assertThat(segments).hasSize(TentacleShape.SEGMENTS);
            double root = segments.subList(0, 8).stream().mapToDouble(TentacleShape.Segment::width).average().orElseThrow();
            double tip = segments.subList(TentacleShape.SEGMENTS - 8, TentacleShape.SEGMENTS).stream().mapToDouble(TentacleShape.Segment::width).average().orElseThrow();
            assertThat(root).isBetween(TentacleShape.ROOT_WIDTH * 1.1, TentacleShape.ROOT_WIDTH * (1 + TentacleShape.FLARE) * 1.25);
            assertThat(tip).isBetween(TentacleShape.TIP_WIDTH * 0.8, TentacleShape.TIP_WIDTH * 1.6);
        }
    }

    @Test
    void itFlaresWhereItLeavesTheTearAndItsThroatNarrowsAwayUpTheGullet()
    {
        for (long seed = 0; seed < 30; seed++)
        {
            var segments = TentacleShape.segments(seed);
            double mouth = segments.subList(0, 3).stream().mapToDouble(TentacleShape.Segment::width).average().orElseThrow();
            double below = segments.subList(12, 18).stream().mapToDouble(TentacleShape.Segment::width).average().orElseThrow();
            assertThat(mouth).isGreaterThan(below * 1.3);

            var throat = TentacleShape.throat(seed);
            assertThat(throat).hasSize(TentacleShape.THROAT_SEGMENTS);
            assertThat(throat.getFirst().width()).isGreaterThan(TentacleShape.ROOT_WIDTH * 1.4F);
            assertThat(throat.getLast().width()).isLessThan(throat.getFirst().width());
            assertThat(throat).allMatch(segment -> segment.spur() < 0);
        }
        assertThat(TentacleShape.throat(42)).isEqualTo(TentacleShape.throat(42));
    }

    @Test
    void itIsTheSameForTheSameBreachAndStuddedWithSpursAndKnots()
    {
        assertThat(TentacleShape.segments(42)).isEqualTo(TentacleShape.segments(42));
        assertThat(TentacleShape.segments(42)).isNotEqualTo(TentacleShape.segments(43));
        var segments = TentacleShape.segments(7);
        assertThat(segments.stream().filter(segment -> segment.spur() >= 0).count()).isBetween(8L, 35L);
        assertThat(segments.stream().filter(TentacleShape.Segment::knot).count()).isBetween(2L, 18L);
        for (var segment : segments)
        {
            assertThat(segment.sprite()).isBetween(0, segment.knot() ? TentacleShape.KNOT_SPRITES - 1 : TentacleShape.MEAT_SPRITES - 1);
            assertThat(segment.spurSprite()).isBetween(0, TentacleShape.SPUR_SPRITES - 1);
        }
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
