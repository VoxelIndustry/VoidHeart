package net.voxelindustry.voidheart.common.content.conquest.muster;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MusterRanksTest
{
    private static final BlockPos PERCH = new BlockPos(100, 64, -40);
    /** As wide as the widest body there is, a Large beast. */
    private static final double   WIDEST = 1.7;

    @Test
    void nobodyStandsInAnotherOrInThePerch()
    {
        for (int one = 0; one < MusterBalance.MOST; one++)
        {
            assertThat(MusterRanks.ahead(one)).isGreaterThan(WIDEST / 2 + 1);
            for (int other = 0; other < one; other++)
                assertThat(Math.max(Math.abs(MusterRanks.ahead(one) - MusterRanks.ahead(other)), Math.abs(MusterRanks.aside(one) - MusterRanks.aside(other)))).isGreaterThan(WIDEST);
        }
    }

    @Test
    void theFirstScoreStandsInFront()
    {
        for (int place = 1; place < MusterBalance.MOST; place++)
            assertThat(MusterRanks.ahead(place)).isGreaterThanOrEqualTo(MusterRanks.ahead(place - 1));
        for (var front : Direction.Plane.HORIZONTAL)
            assertThat(MusterRanks.at(PERCH, front, 5).subtract(Vec3.atBottomCenterOf(PERCH)).dot(front.getUnitVec3())).isEqualTo(MusterRanks.ahead(5));
    }

    @Test
    void theColumnHasAPlaceForEverybodyTwoAbreast()
    {
        for (boolean outward : new boolean[] { true, false })
            for (int size = 1; size <= MusterBalance.MOST; size++)
            {
                var slots = new ArrayList<MusterRanks.Slot>();
                for (int place = 0; place < size; place++)
                    slots.add(MusterRanks.slot(place, size, outward));
                assertThat(slots).doesNotHaveDuplicates();
                assertThat(slots.stream().mapToDouble(MusterRanks.Slot::behind).max().orElseThrow()).isLessThanOrEqualTo(MusterRanks.length(size) + MusterRanks.GAP);
                // Nobody marches ahead of where they stood
                for (int place = 0; place < size; place++)
                    assertThat(slots.get(place).behind()).isGreaterThanOrEqualTo(MusterRanks.LEADS);
            }
        assertThat(MusterRanks.slot(8, 12, true).behind()).isEqualTo(MusterRanks.LEADS);
        assertThat(MusterRanks.slot(0, 12, false).behind()).isEqualTo(MusterRanks.LEADS);
    }

    @Test
    void theyStepOffWithoutCrossing()
    {
        for (var front : List.of(Direction.EAST, Direction.NORTH))
            for (boolean outward : new boolean[] { true, false })
                for (int place = 0; place < MusterBalance.MOST; place++)
                {
                    var goes = outward ? front : front.getOpposite();
                    double stood = MusterRanks.at(PERCH, front, place).subtract(Vec3.atBottomCenterOf(PERCH)).dot(goes.getClockWise().getUnitVec3());
                    assertThat(Math.signum(stood)).isEqualTo(MusterRanks.slot(place, 12, outward).side());
                }
    }
}
