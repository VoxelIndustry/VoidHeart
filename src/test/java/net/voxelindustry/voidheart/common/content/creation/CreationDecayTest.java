package net.voxelindustry.voidheart.common.content.creation;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CreationDecayTest
{
    @Test
    void aStrandHoldsAnHourAndAThreadEight()
    {
        assertThat(CreationDecay.STRAND_TICKS).isEqualTo(72_000);
        assertThat(CreationDecay.THREAD_TICKS).isEqualTo(8 * CreationDecay.STRAND_TICKS);
    }

    @Test
    void stampsRoundDownToTheMinuteSoStrandsFoundTogetherStack()
    {
        long a = CreationDecay.stamp(10_805, CreationDecay.STRAND_TICKS);
        long b = CreationDecay.stamp(11_900, CreationDecay.STRAND_TICKS);
        assertThat(a).isEqualTo(b);
        assertThat(a % CreationDecay.STAMP_STEP).isZero();
        assertThat(a).isBetween(11_900 + CreationDecay.STRAND_TICKS - CreationDecay.STAMP_STEP, 10_805 + CreationDecay.STRAND_TICKS);
    }

    @Test
    void aStrandIsSpentOnceItsTickComes()
    {
        assertThat(CreationDecay.spent(1_000, 999)).isFalse();
        assertThat(CreationDecay.spent(1_000, 1_000)).isTrue();
    }

    @Test
    void aWorkingFieldMakesAStrandKeepFourTimesAsLong()
    {
        long decaysAt = CreationDecay.STRAND_TICKS;
        long now = 0;
        // Worked a second at a time, as the field does, until it comes undone
        while (!CreationDecay.spent(decaysAt, now))
        {
            now += StasisBalance.PERIOD;
            decaysAt = CreationDecay.held(decaysAt, StasisBalance.PERIOD);
        }
        assertThat(now).isEqualTo(CreationDecay.STASIS_SLOWING * CreationDecay.STRAND_TICKS);
    }

    @Test
    void theTooltipFraysAsTimeRunsOut()
    {
        long life = CreationDecay.STRAND_TICKS;
        assertThat(CreationDecay.stage(life, 0, life)).isEqualTo(CreationDecay.Stage.WHOLE);
        assertThat(CreationDecay.stage(life, life * 2 / 3, life)).isEqualTo(CreationDecay.Stage.FRAYING);
        assertThat(CreationDecay.stage(life, life - 10, life)).isEqualTo(CreationDecay.Stage.UNRAVELLING);
        assertThat(CreationDecay.stage(life, life, life)).isEqualTo(CreationDecay.Stage.SPENT);
    }
}
