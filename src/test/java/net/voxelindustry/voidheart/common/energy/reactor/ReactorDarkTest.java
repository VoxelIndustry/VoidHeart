package net.voxelindustry.voidheart.common.energy.reactor;

import org.junit.jupiter.api.Test;

import static net.voxelindustry.voidheart.common.energy.reactor.ReactorBalance.*;
import static org.assertj.core.api.Assertions.assertThat;

class ReactorDarkTest
{
    private static ReactorScar scar(float essence, ReactorEssence aftermath)
    {
        return ReactorScar.left(1, 0, 64, 0, 1_000, 0.5F, essence, aftermath);
    }

    @Test
    void onlyAlliciumLeavesADark()
    {
        assertThat(ReactorDark.reachAt(scar(1, ReactorEssence.FIERY), 1_000 + ALLICIUM_DARK_SPREAD)).isZero();
        assertThat(ReactorDark.reachAt(scar(1, ReactorEssence.ALLICIUM), 1_000 + ALLICIUM_DARK_SPREAD)).isEqualTo(ALLICIUM_DARK_MAX_REACH);
    }

    @Test
    void theFillSetsItsFullReach()
    {
        assertThat(ReactorDark.reachAt(scar(0, ReactorEssence.ALLICIUM), 1_000 + ALLICIUM_DARK_SPREAD)).isEqualTo(ALLICIUM_DARK_MIN_REACH);
        assertThat(ReactorDark.reachAt(scar(0.5F, ReactorEssence.ALLICIUM), 1_000 + ALLICIUM_DARK_SPREAD))
                .isEqualTo((ALLICIUM_DARK_MIN_REACH + ALLICIUM_DARK_MAX_REACH) / 2);
    }

    @Test
    void itSpreadsOutAndDrawsBackInWholeSteps()
    {
        var scar = scar(1, ReactorEssence.ALLICIUM);
        var end = 1_000 + scar.aftermathTicks();
        assertThat(ReactorDark.reachAt(scar, 1_000)).isZero();
        int last = 0;
        for (long tick = 1_000; tick <= 1_000 + ALLICIUM_DARK_SPREAD; tick += 20)
        {
            var reach = ReactorDark.reachAt(scar, tick);
            assertThat(reach % ALLICIUM_DARK_STEP).isZero();
            assertThat(reach).isGreaterThanOrEqualTo(last);
            last = reach;
        }
        assertThat(ReactorDark.reachAt(scar, 1_000 + ALLICIUM_DARK_SPREAD / 2)).isEqualTo(ALLICIUM_DARK_MAX_REACH / 2);
        assertThat(ReactorDark.reachAt(scar, end - ALLICIUM_DARK_SPREAD / 2)).isEqualTo(ALLICIUM_DARK_MAX_REACH / 2);
        assertThat(ReactorDark.reachAt(scar, end)).isZero();
    }

    @Test
    void itsCoreNeverPassesHalfItsReach()
    {
        assertThat(ReactorDark.coreAt(4)).isEqualTo(2);
        assertThat(ReactorDark.coreAt(32)).isEqualTo(ALLICIUM_DARK_CORE);
    }
}
