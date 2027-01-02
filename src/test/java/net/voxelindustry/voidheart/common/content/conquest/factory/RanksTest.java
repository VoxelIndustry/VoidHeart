package net.voxelindustry.voidheart.common.content.conquest.factory;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RanksTest
{
    private static final BlockPos KILN = new BlockPos(100, 64, -40);
    /** As wide as the widest body there is, a Large beast. */
    private static final double   WIDEST = 1.7;

    @Test
    void nobodyStandsInAnother()
    {
        for (int one = 0; one < Ranks.PLACES; one++)
            for (int other = 0; other < one; other++)
                assertThat(Math.max(Math.abs(Ranks.ahead(one) - Ranks.ahead(other)), Math.abs(Ranks.aside(one) - Ranks.aside(other)))).isGreaterThan(WIDEST);
    }

    @Test
    void theFarthestFillFirstSoThatNobodyIsInTheWay()
    {
        for (int place = 1; place < Ranks.PLACES; place++)
            assertThat(Ranks.ahead(place)).isLessThanOrEqualTo(Ranks.ahead(place - 1));
        assertThat(Ranks.ahead(Ranks.PLACES - 1)).isGreaterThan(Ranks.DOORSTEP + WIDEST / 2);
        assertThat(Math.abs(Ranks.aside(0))).isEqualTo(Math.abs(Ranks.aside(1))).isLessThan(Math.abs(Ranks.aside(2)));
    }

    @Test
    void theyStandBeforeTheDoorWhicheverWayItOpens()
    {
        for (var out : Direction.Plane.HORIZONTAL)
            for (int place = 0; place < Ranks.PLACES; place++)
            {
                var from = Ranks.at(KILN, out, place).subtract(KILN.getX() + 0.5, KILN.getY(), KILN.getZ() + 0.5);
                assertThat(from.dot(out.getUnitVec3())).isEqualTo(Ranks.ahead(place));
                assertThat(from.dot(out.getClockWise().getUnitVec3())).isEqualTo(Ranks.aside(place));
                assertThat(from.y).isZero();
            }
    }
}
