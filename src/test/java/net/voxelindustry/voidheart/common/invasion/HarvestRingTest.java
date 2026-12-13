package net.voxelindustry.voidheart.common.invasion;

import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;

class HarvestRingTest
{
    @Test
    void ringsCoverTheLandOnceAndLeaveNoGap()
    {
        var seen = new HashSet<Long>();
        int from = HarvestRing.START, to = HarvestRing.START + 30;
        for (int radius = from; radius < to; radius++)
            for (var column : HarvestRing.ring(radius))
                assertThat(seen.add(((long) column[0] << 32) ^ (column[1] & 0xFFFFFFFFL))).as("column %d,%d twice", column[0], column[1]).isTrue();
        for (int dx = -to; dx <= to; dx++)
            for (int dz = -to; dz <= to; dz++)
            {
                double distance = Math.sqrt(dx * dx + dz * dz);
                boolean inside = distance >= from && distance < to;
                assertThat(seen.contains(((long) dx << 32) ^ (dz & 0xFFFFFFFFL))).as("column %d,%d", dx, dz).isEqualTo(inside);
                assertThat(HarvestRing.passed(dx, dz, to)).isEqualTo(inside);
            }
    }

    @Test
    void itGoesRoundInOrderOfBearing()
    {
        var ring = HarvestRing.ring(60);
        double last = -Math.PI - 1e-9;
        for (var column : ring)
        {
            double bearing = Math.atan2(column[1], column[0]);
            assertThat(bearing).isGreaterThanOrEqualTo(last);
            last = bearing;
        }
        assertThat(ring.size()).isBetween((int) (2 * Math.PI * 60 * 0.9), (int) (2 * Math.PI * 61 * 1.1));
    }

    @Test
    void theFrontCountsTheColumnsItHasGoneRoundInItsRing()
    {
        int radius = HarvestRing.START + 20;
        var ring = HarvestRing.ring(radius);
        int index = ring.size() / 3;
        for (int i = 0; i < ring.size(); i++)
        {
            var column = ring.get(i);
            assertThat(HarvestRing.passed(column[0], column[1], radius, ring.get(index))).as("column %d of %d", i, index).isEqualTo(i < index);
            assertThat(HarvestRing.passed(column[0], column[1], radius, null)).isTrue();
        }
        assertThat(HarvestRing.passed(radius + 2, 0, radius, null)).isFalse();
        assertThat(HarvestRing.passed(radius - 2, 0, radius, ring.get(0))).isTrue();
    }

    @Test
    void itStartsPastThePools()
    {
        assertThat(HarvestRing.START).isGreaterThan(InvasionBalance.POOL_REACH);
        assertThat(HarvestRing.passed(0, 0, 200)).isFalse();
    }
}
