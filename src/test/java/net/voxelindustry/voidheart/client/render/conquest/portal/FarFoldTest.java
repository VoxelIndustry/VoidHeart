package net.voxelindustry.voidheart.client.render.conquest.portal;

import net.voxelindustry.voidheart.common.content.conquest.haul.HaulBalance;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FarFoldTest
{
    @Test
    void untilItsChainsAreTautNothingMoves()
    {
        assertThat(FarFold.of(-1)).isSameAs(FarFold.NONE);
        assertThat(FarFold.of(9).at(12, 3, -40)).isEqualTo(new Vector3f(12, 3, -40));
    }

    @Test
    void theFartherLandRisesFirstAndNoneOfItComesOutOfThePortal()
    {
        for (int second = 11; second < HaulBalance.SECONDS; second += 3)
        {
            var fold = FarFold.of(second);
            float last = fold.at(0, 0, -3).y;
            assertThat(fold.at(0, 0, 0).y).as("at %d, at its sill", second).isBetween(-0.05F, 0.05F);
            for (float z = -4; z > -55; z -= 3)
            {
                float high = fold.at(0, 0, z).y;
                assertThat(high).as("at %d, %.0f out", second, z).isGreaterThan(last);
                last = high;
            }
            for (float x = -400; x <= 400; x += 25)
                for (float z = -1; z > -410; z -= 20)
                    assertThat(fold.at(x, 6, z).z).as("at %d, %.0f %.0f", second, x, z).isLessThan(0);
        }
    }

    @Test
    void itsFirstBlocksAreStillGroundToStandOnWhenItIsShut()
    {
        var shut = FarFold.of(170);
        assertThat(shut.at(0, 0, -8).y).isLessThan(1.5F);
        assertThat(shut.at(0, 0, -100).y).isGreaterThan(60);
    }

    @Test
    void whoeverStandsOnItLeansAsItDoes()
    {
        var fold = FarFold.of(120);
        for (float[] at : new float[][] { { 4, -9 }, { -30, -40 }, { 0, -20 }, { 15, -3 } })
        {
            var up = fold.at(at[0], 0.01F, at[1]).sub(fold.at(at[0], 0, at[1])).normalize();
            var leans = fold.leans(at[0], at[1]).transform(new Vector3f(0, 1, 0));
            assertThat(leans.distance(up)).as("%.0f %.0f", at[0], at[1]).isLessThan(0.02F);
        }
    }

    @Test
    void whenItGivesAllOfItIsDrawnToOnePlace()
    {
        var gone = FarFold.of(HaulBalance.SECONDS + 1);
        assertThat(gone.gone()).isTrue();
        assertThat(gone.at(40, 3, -70).distance(gone.at(-20, 0, -5))).isLessThan(0.01F);
    }
}
