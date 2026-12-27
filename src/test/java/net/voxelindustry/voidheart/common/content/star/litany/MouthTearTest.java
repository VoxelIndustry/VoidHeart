package net.voxelindustry.voidheart.common.content.star.litany;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class MouthTearTest
{
    private static final int OPENS = 40;

    @Test
    void itTearsOpenInJerksAndIsWholeBeforeItPours()
    {
        assertThat(MouthTear.open(0, OPENS)).isZero();
        assertThat(MouthTear.open(OPENS, OPENS)).isGreaterThan(0.8F).isLessThanOrEqualTo(1);
        assertThat(MouthTear.open(OPENS * 4, OPENS)).isEqualTo(MouthTear.open(OPENS, OPENS));
        float before = 0, widest = 0;
        int jerks = 0;
        boolean opening = false;
        for (float held = 0; held <= OPENS; held += 0.1F)
        {
            float open = MouthTear.open(held, OPENS);
            assertThat(open).isBetween(0F, 1F);
            // Little is ever given back
            assertThat(open).isGreaterThan(widest - 0.05F);
            widest = Math.max(widest, open);
            boolean opens = open > before + 0.001F;
            if (opens && !opening)
                jerks++;
            opening = opens;
            before = open;
        }
        assertThat(jerks).isEqualTo(MouthTear.jerks());
    }

    @Test
    void itsStarGoesWhiteThenItsFireRisesThenItPours()
    {
        assertThat(MouthTear.white(OPENS - 12, OPENS, 0)).isZero();
        assertThat(MouthTear.white(OPENS - 4, OPENS, 0)).isEqualTo(1);
        assertThat(MouthTear.fire(OPENS - 4, OPENS, 0)).isZero();
        assertThat(MouthTear.fire(OPENS, OPENS, 0)).isEqualTo(1);
        assertThat(MouthTear.fire(OPENS + 9, OPENS, 9)).isEqualTo(1);
        assertThat(MouthTear.white(OPENS + 100, OPENS, 100)).isBetween(0.1F, 0.5F);
    }

    @Test
    void cutItsBeamRunsOutAndTheHoleSnapsTo()
    {
        assertThat(MouthTear.shut(0, true)).isEqualTo(1);
        assertThat(MouthTear.shut(SunMouth.SHUTS, true)).isZero();
        assertThat(MouthTear.shut(SunMouth.SHUTS, false)).isZero();
        assertThat(MouthTear.cutAt(0)).isZero();
        // The whole of it is gone before the hole is
        assertThat(MouthTear.cutAt(SunMouth.SHUTS * 0.7F)).isGreaterThan((float) MouthMaking.REACH);
        // Yet it is seen leaving, however near what it burned
        assertThat(MouthTear.cutAt(2)).isBetween(1F, 6F);
        for (float shut = 0; shut <= SunMouth.SHUTS; shut += 0.5F)
            assertThat(MouthTear.reached(1, shut)).isGreaterThan(MouthTear.cutAt(shut));
    }
}
