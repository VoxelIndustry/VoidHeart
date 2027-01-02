package net.voxelindustry.voidheart.common.content.body.bearing;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class SplintersTest
{
    private static List<Integer> crowd(int from, int count)
    {
        return IntStream.range(from, from + count).boxed().toList();
    }

    @Test
    void eachOneKneelingLightsOneMoreUntilNoneIsLeft()
    {
        var splinters = new Splinters();
        for (int count = 0; count <= 30; count++)
            assertThat(Integer.bitCount(splinters.light(crowd(100, count)))).isEqualTo(Math.min(count, Splinters.COUNT));
    }

    @Test
    void oneKeepsItsSplinterWhileOthersComeAndGo()
    {
        var splinters = new Splinters();
        int alone = splinters.light(List.of(7));
        assertThat(splinters.light(List.of(3, 5, 7)) & alone).isEqualTo(alone);
        assertThat(splinters.light(List.of(7, 12))).satisfies(lit -> assertThat(lit & alone).isEqualTo(alone));
        assertThat(splinters.light(List.of(12)) & alone).isZero();
        assertThat(splinters.light(List.of())).isZero();
    }

    @Test
    void aPlaceGivenUpGoesToTheNext()
    {
        var splinters = new Splinters();
        int all = splinters.light(crowd(0, Splinters.COUNT));
        assertThat(splinters.light(crowd(1, Splinters.COUNT))).isEqualTo(all);
    }
}
