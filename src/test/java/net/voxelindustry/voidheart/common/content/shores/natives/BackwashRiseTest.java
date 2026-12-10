package net.voxelindustry.voidheart.common.content.shores.natives;

import net.voxelindustry.voidheart.common.world.shores.ShoresTide;
import org.junit.jupiter.api.Test;

import java.util.SplittableRandom;

import static org.assertj.core.api.Assertions.assertThat;

class BackwashRiseTest
{
    private static final double HIGH    = ShoresTide.start(ShoresTide.Phase.HIGH) + 100;
    private static final double LOW     = 100;
    private static final double RISING  = ShoresTide.start(ShoresTide.Phase.RISING) + ShoresTide.RISE / 3.0;

    @Test
    void itReachesOnlyForThoseNearTheEdgeOfAHighTide()
    {
        double line = ShoresTide.line(HIGH);
        assertThat(BackwashRise.reaches(HIGH, line + 2)).isTrue();
        assertThat(BackwashRise.reaches(HIGH, line - 4)).isTrue();
        assertThat(BackwashRise.reaches(HIGH, line + BackwashRise.SHORE + 1)).isFalse();
        // Nowhere with the tide out or still coming in
        assertThat(BackwashRise.reaches(LOW, 2)).isFalse();
        assertThat(BackwashRise.reaches(RISING, ShoresTide.line(RISING))).isFalse();
    }

    @Test
    void itRisesInTheTideSeawardOfThem()
    {
        var random = new SplittableRandom(7);
        double line = ShoresTide.line(HIGH);
        for (double inland = line + BackwashRise.SHORE - 0.5; inland > -ShoresTide.SHORE_SLACK; inland -= 0.75)
        {
            for (int roll = 0; roll < 20; roll++)
            {
                double[] spot = BackwashRise.spot(HIGH, 10, inland, random);
                if (spot == null)
                {
                    // Only where the open sea leaves no room seaward of them
                    assertThat(Math.min(inland, line) - BackwashRise.LEAST).isLessThan(-ShoresTide.SHORE_SLACK + BackwashRise.INSIDE + BackwashRise.MOST);
                    continue;
                }
                assertThat(ShoresTide.covers(HIGH, spot[1])).as("rising under the tide for one at %.1f", inland).isTrue();
                assertThat(spot[1]).isLessThanOrEqualTo(line - BackwashRise.INSIDE).isGreaterThanOrEqualTo(-ShoresTide.SHORE_SLACK + BackwashRise.INSIDE);
                assertThat(spot[1]).as("seaward of one at %.1f", inland).isLessThan(inland);
                assertThat(Math.abs(spot[0] - 10)).isLessThanOrEqualTo(BackwashRise.ASIDE);
            }
        }
        // Someone standing well inside the tide has it rise a few blocks out from them
        double[] spot = BackwashRise.spot(HIGH, 0, line - 10, random);
        assertThat(line - 10 - spot[1]).isBetween(BackwashRise.LEAST, BackwashRise.MOST);
    }
}
