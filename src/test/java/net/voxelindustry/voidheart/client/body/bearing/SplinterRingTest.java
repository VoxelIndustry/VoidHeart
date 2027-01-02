package net.voxelindustry.voidheart.client.body.bearing;

import net.voxelindustry.voidheart.common.content.body.bearing.Splinters;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SplinterRingTest
{
    private static final float HEAD = 5;

    @Test
    void itIsARingWithOneStretchMissing()
    {
        assertThat(SplinterRing.SPLINTERS).hasSize(Splinters.COUNT);
        int gaps = 0;
        for (int i = 1; i < Splinters.COUNT; i++)
        {
            float apart = SplinterRing.SPLINTERS.get(i).degrees() - SplinterRing.SPLINTERS.get(i - 1).degrees();
            assertThat(apart).isGreaterThan(15);
            if (apart > 40)
                gaps++;
        }
        assertThat(gaps).isEqualTo(1);
    }

    @Test
    void everySplinterTapersAndClearsTheHead()
    {
        for (var splinter : SplinterRing.SPLINTERS)
        {
            assertThat(splinter.inner()).isGreaterThan(HEAD);
            var pieces = splinter.pieces();
            assertThat(pieces.getFirst().from()).isZero();
            assertThat(pieces.getLast().to()).isEqualTo(splinter.length());
            assertThat(pieces.getLast().wide()).isLessThanOrEqualTo(2);
            for (int i = 1; i < pieces.size(); i++)
                assertThat(pieces.get(i).from()).isEqualTo(pieces.get(i - 1).to());
        }
    }
}
