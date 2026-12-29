package net.voxelindustry.voidheart.common.invasion.overgrowth;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** How the Verdure turns once an overgrowth is closed. */
class AutumnRulesTest
{
    @Test
    void theFrontRunsTwoBlocksASecondAndComesWhereItSays()
    {
        assertThat(AutumnRules.front(20)).isEqualTo(2);
        for (float out = 0; out < 200; out += 3.7F)
        {
            long at = AutumnRules.arrives(out);
            assertThat(AutumnRules.since(at, out)).isZero();
            assertThat(AutumnRules.front(at)).isGreaterThanOrEqualTo(out - 1.0E-3F);
            assertThat(AutumnRules.since(at - 1, out)).isNegative();
        }
    }

    @Test
    void aPatchGoesThroughEveryColourOnceAndIsGone()
    {
        for (float odd = 0; odd <= 1; odd += 0.25F)
        {
            int before = AutumnRules.GREEN;
            for (long since = -10; since <= AutumnRules.takes(0); since++)
            {
                int turn = AutumnRules.turn(since, odd);
                assertThat(turn - before).isBetween(0, 1);
                before = turn;
            }
            assertThat(before).isEqualTo(AutumnRules.GONE);
        }
        assertThat(AutumnRules.turn(-1, 0)).isEqualTo(AutumnRules.GREEN);
        assertThat(AutumnRules.turn(1_000_000, 1)).as("ground loaded long after").isEqualTo(AutumnRules.GONE);
    }

    @Test
    void theTurningBandIsAboutTwelveBlocksWide()
    {
        float band = AutumnRules.TURNS * 3 * AutumnRules.PACE;
        assertThat(band).isEqualTo(12);
    }
}
