package net.voxelindustry.voidheart.client.render.conquest.factory;

import org.assertj.core.data.Offset;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BeatTest
{
    @Test
    void aPullAndAStrikeGoAllTheWayAndStay()
    {
        assertThat(Beat.pulled(0)).isZero();
        assertThat(Beat.pulled(Beat.PULL)).isEqualTo(1);
        assertThat(Beat.pulled(500)).isEqualTo(1);
        assertThat(Beat.struck(0)).isCloseTo(0, Offset.offset(1e-4F));
        assertThat(Beat.struck(Beat.STRIKE)).isEqualTo(1);
        assertThat(Beat.struck(500)).isEqualTo(1);
    }

    @Test
    void aSwingTrailsFirstAndHangsStillAtEveryBeat()
    {
        for (int number = 0; number < 50; number++)
        {
            assertThat(Beat.swing(number, 0)).isZero();
            assertThat(Beat.swing(number, 20)).isZero();
            assertThat(Beat.swing(number, 19.9F)).isCloseTo(0, Offset.offset(0.002F));
            assertThat(Beat.swing(number, 2)).isPositive();
        }
    }
}
