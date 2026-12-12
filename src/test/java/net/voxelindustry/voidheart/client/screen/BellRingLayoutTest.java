package net.voxelindustry.voidheart.client.screen;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class BellRingLayoutTest
{
    private static final int PLATE_H = 14;
    private static final int HUB     = 28;

    private static BellRingLayout fit(int innerWidth, int outerCount, int outerWidth)
    {
        return BellRingLayout.fit(3, innerWidth, outerCount, outerWidth, PLATE_H, HUB, 46, 78);
    }

    @Test
    void englishLabelsKeepTheirRadiiOrCloseToThem()
    {
        var layout = fit(66, 3, 56);

        assertThat(layout.clear()).isTrue();
        assertThat(layout.inner()).isBetween(46, 50);
        assertThat(layout.outer()).isBetween(78, 84);
    }

    @ParameterizedTest
    @CsvSource({ "66,3,56", "90,3,90", "140,3,120", "200,3,200", "66,1,90", "160,1,160", "56,3,200", "200,3,56" })
    void everyPlateStandsClear(int innerWidth, int outerCount, int outerWidth)
    {
        var layout = fit(innerWidth, outerCount, outerWidth);

        assertThat(layout.clear()).as("plates clear at radii %d and %d", layout.inner(), layout.outer()).isTrue();
        for (boolean outer : new boolean[] { false, true })
            for (int index = 0; index < layout.count(outer); index++)
            {
                var box = layout.box(outer, index);
                assertThat(box[2] - box[0]).isEqualTo(outer ? outerWidth : innerWidth);
                assertThat(BellRingLayout.near(box, new int[] { -HUB / 2, -HUB / 2, HUB / 2, HUB / 2 })).isFalse();
            }
    }

    @Test
    void widerLabelsPushTheRingsOut()
    {
        var narrow = fit(66, 3, 56);
        var wide = fit(160, 3, 140);

        assertThat(wide.inner()).isGreaterThan(narrow.inner());
        assertThat(wide.outer()).isGreaterThan(narrow.outer());
        assertThat(wide.above()).isGreaterThan(narrow.above());
    }

    @Test
    void aLoneOuterPlateStandsAtTheFoot()
    {
        var layout = fit(66, 1, 80);

        var offset = layout.offset(true, 0);
        assertThat(offset[0]).isZero();
        assertThat(offset[1]).isEqualTo(layout.outer());
        assertThat(layout.below()).isEqualTo(layout.outer() + PLATE_H / 2);
    }
}
