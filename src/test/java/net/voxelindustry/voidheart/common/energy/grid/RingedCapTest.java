package net.voxelindustry.voidheart.common.energy.grid;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RingedCapTest
{
    @Test
    void eachRingPassesFourTimesAsMuchAgain()
    {
        assertThat(VoidGridBalance.ringedCap(VoidGridBalance.LARGE_CAP, 0)).isEqualTo(192);
        assertThat(VoidGridBalance.ringedCap(VoidGridBalance.LARGE_CAP, 1)).isEqualTo(768);
        assertThat(VoidGridBalance.ringedCap(VoidGridBalance.LARGE_CAP, 2)).isEqualTo(3072);
        assertThat(VoidGridBalance.ringedCap(VoidGridBalance.LANTERN_CAP, 4)).isEqualTo(80 * 256);
    }

    @Test
    void ringsPastTheMostCountAsTheMost()
    {
        assertThat(VoidGridBalance.ringedCap(VoidGridBalance.SMALL_CAP, VoidGridBalance.MAX_RINGS + 3))
                .isEqualTo(VoidGridBalance.ringedCap(VoidGridBalance.SMALL_CAP, VoidGridBalance.MAX_RINGS));
        assertThat(VoidGridBalance.ringedCap(VoidGridBalance.SMALL_CAP, -1)).isEqualTo(VoidGridBalance.SMALL_CAP);
    }

    @Test
    void anEmptyPylonPassesNothingWhateverItWears()
    {
        assertThat(VoidGridBalance.ringedCap(0, 4)).isZero();
    }
}
