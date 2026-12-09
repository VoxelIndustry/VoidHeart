package net.voxelindustry.voidheart.common.content.armillary;

import net.voxelindustry.voidheart.common.world.dungeon.DungeonSize;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ConnectionSpanTest
{
    private static final long MIN = 12 * 1200;
    private static final long MAX = 30 * 1200;

    @Test
    void smallestShallowestHoldsTheShortestAndLargestDeepestTheLongest()
    {
        assertThat(ConnectionSpan.ticks(MIN, MAX, DungeonSize.SMALL, 1, 0.5F)).isEqualTo(MIN);
        assertThat(ConnectionSpan.ticks(MIN, MAX, DungeonSize.LARGE, 5, 0.5F)).isEqualTo(MAX);
    }

    @Test
    void growsWithSizeAndDepth()
    {
        long small = ConnectionSpan.ticks(MIN, MAX, DungeonSize.SMALL, 3, 0.5F);
        long medium = ConnectionSpan.ticks(MIN, MAX, DungeonSize.MEDIUM, 3, 0.5F);
        long large = ConnectionSpan.ticks(MIN, MAX, DungeonSize.LARGE, 3, 0.5F);
        assertThat(small).isLessThan(medium);
        assertThat(medium).isLessThan(large);

        assertThat(ConnectionSpan.ticks(MIN, MAX, DungeonSize.MEDIUM, 1, 0.5F))
                .isLessThan(ConnectionSpan.ticks(MIN, MAX, DungeonSize.MEDIUM, 5, 0.5F));
    }

    @Test
    void jitterStaysWithinItsShare()
    {
        long low = ConnectionSpan.ticks(MIN, MAX, DungeonSize.SMALL, 1, 0);
        long high = ConnectionSpan.ticks(MIN, MAX, DungeonSize.SMALL, 1, 1);
        assertThat(low).isEqualTo(Math.round(MIN * (1 - ConnectionSpan.JITTER)));
        assertThat(high).isEqualTo(Math.round(MIN * (1 + ConnectionSpan.JITTER)));
    }

    @Test
    void eachNewcomerTakesAShareUntilTheFloor()
    {
        long duration = 1000;
        long left = duration;
        left = ConnectionSpan.afterNewcomer(left, duration);
        assertThat(left).isEqualTo(850);
        left = ConnectionSpan.afterNewcomer(left, duration);
        left = ConnectionSpan.afterNewcomer(left, duration);
        left = ConnectionSpan.afterNewcomer(left, duration);
        assertThat(left).isEqualTo(400);
        assertThat(ConnectionSpan.afterNewcomer(left, duration)).isEqualTo(400);
    }

    @Test
    void newcomersLeaveTheLastStretchAlone()
    {
        assertThat(ConnectionSpan.afterNewcomer(300, 1000)).isEqualTo(300);
        assertThat(ConnectionSpan.afterNewcomer(450, 1000)).isEqualTo(400);
    }
}
