package net.voxelindustry.voidheart.common.content.underway;

import net.voxelindustry.voidheart.common.world.underway.UnderwayBalance;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * A magazine's cook-off: a case set off from cold whines for 1.5 s, then the chain runs along a rack about a case every half second, as far as the cases stand within a burst's reach of each other.
 * A burst hurts most at its middle and half as much at the edge of its reach.
 */
class CookOffTest
{
    private static final int HALF_SECOND = 10;

    @Test
    void aCaseSetOffFromColdWhinesForASecondAndAHalf()
    {
        assertThat(CookOff.fuse(1)).isEqualTo(30);
        assertThat(CookOff.fuse(UnderwayBalance.COOK_STAGES)).isEqualTo(UnderwayBalance.COOK_STAGE_TICKS);
    }

    @Test
    void theChainRunsAlongARackAboutACaseEveryHalfSecond()
    {
        var rack = new ArrayList<int[]>();
        for (int x = 0; x < 8; x++)
            rack.add(new int[] { x, 0, 0 });
        int[] bursts = CookOff.chain(rack, 0);
        assertThat(bursts[0]).isEqualTo(CookOff.fuse(1));
        for (int x = 1; x < rack.size(); x++)
            assertThat(bursts[x] - bursts[x - 1]).as("case %d after case %d", x, x - 1).isEqualTo(HALF_SECOND);
    }

    @Test
    void aCaseFurtherFromABurstGoesUpLater()
    {
        assertThat(CookOff.chainStage(1)).isEqualTo(3);
        assertThat(CookOff.chainStage(Math.sqrt(2))).isEqualTo(2);
        assertThat(CookOff.chainStage(2)).isEqualTo(2);
        assertThat(CookOff.chainStage(3)).isEqualTo(1);
        // A case off its burst's line two blocks away still goes up before one three away
        int[] bursts = CookOff.chain(List.of(new int[] { 0, 0, 0 }, new int[] { 2, 0, 0 }, new int[] { 0, 0, 3 }), 0);
        assertThat(bursts[1]).isLessThan(bursts[2]);
    }

    @Test
    void aGapWiderThanABurstsReachStopsTheChain()
    {
        var racks = List.of(new int[] { 0, 0, 0 }, new int[] { 1, 0, 0 }, new int[] { 2, 0, 0 }, new int[] { 6, 0, 0 }, new int[] { 7, 0, 0 });
        int[] bursts = CookOff.chain(racks, 0);
        assertThat(bursts[2]).isPositive();
        assertThat(bursts[3]).as("past the gap").isEqualTo(-1);
        assertThat(bursts[4]).as("past the gap").isEqualTo(-1);
        // A case at the very edge of the reach is still set off
        assertThat(CookOff.chain(List.of(new int[] { 0, 0, 0 }, new int[] { 3, 0, 0 }), 0)[1]).isPositive();
    }

    @Test
    void aStackOfCasesAllGoes()
    {
        var stack = new ArrayList<int[]>();
        for (int x = 0; x < 3; x++)
            for (int y = 0; y < 2; y++)
                for (int z = 0; z < 3; z++)
                    stack.add(new int[] { x, y, z });
        int[] bursts = CookOff.chain(stack, 4);
        for (int burst : bursts)
            assertThat(burst).isPositive();
    }

    @Test
    void aBurstHurtsMostAtItsMiddle()
    {
        assertThat(CookOff.damage(0)).isEqualTo(UnderwayBalance.COOK_DAMAGE);
        assertThat(CookOff.damage(UnderwayBalance.COOK_REACH)).isCloseTo(UnderwayBalance.COOK_DAMAGE / 2, within(1.0E-4F));
        assertThat(CookOff.damage(UnderwayBalance.COOK_REACH + 0.01)).isZero();
        assertThat(CookOff.damage(1)).isGreaterThan(CookOff.damage(2));
    }

    @Test
    void aCaseGlowsBrighterAsItHeats()
    {
        assertThat(CookOff.light(0)).isZero();
        for (int stage = 1; stage < UnderwayBalance.COOK_STAGES; stage++)
            assertThat(CookOff.light(stage + 1)).isGreaterThan(CookOff.light(stage));
        assertThat(CookOff.light(UnderwayBalance.COOK_STAGES)).isLessThanOrEqualTo(15);
    }
}
