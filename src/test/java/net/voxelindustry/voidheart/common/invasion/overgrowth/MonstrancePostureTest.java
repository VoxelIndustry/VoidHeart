package net.voxelindustry.voidheart.common.invasion.overgrowth;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** How a Monstrance opens from its bud and how it stands at each size. */
class MonstrancePostureTest
{
    @Test
    void itStartsAsTheBudItOpensFrom()
    {
        for (float gaze : new float[] { -60, -10, 25 })
        {
            var bud = BudPosture.at(BudPosture.GROWS, gaze).stem();
            var opening = MonstrancePosture.at(0, 0, gaze);
            for (float along = 0; along <= 1; along += 0.1F)
            {
                assertThat(opening.stem().up(along)).isCloseTo(bud.up(along), within(0.01F));
                assertThat(opening.stem().out(along)).isCloseTo(bud.out(along), within(0.01F));
            }
            assertThat(opening.thick()).isEqualTo(1);
        }
    }

    @Test
    void itStandsUprightAndGrowsFromSevenBlocksToFourteen()
    {
        var open = MonstrancePosture.at(MonstranceOpening.ENDS, 0, 0);
        assertThat(open.stem().bend()).isEqualTo(90);
        assertThat(MonstrancePosture.top(0)).isBetween(6.4F, 7.6F);
        assertThat(MonstrancePosture.top(4)).isBetween(13.2F, 14.5F);
        assertThat(MonstrancePosture.reach(4) * 2).isEqualTo(12);
        for (int size = 1; size <= MonstrancePosture.LARGEST; size++)
        {
            assertThat(MonstrancePosture.top(size)).isGreaterThan(MonstrancePosture.top(size - 1));
            float lowest = MonstrancePosture.at(MonstranceOpening.ENDS, size, 0).heartUp() - MonstrancePosture.reach(size);
            assertThat(lowest).as("its lowest petal hangs over a player's head at " + size).isGreaterThan(1.7F);
            assertThat(MonstrancePosture.eye(size)).isGreaterThan(MonstrancePosture.eye(size - 1)).isLessThan((int) MonstrancePosture.throat(size));
        }
    }

    @Test
    void itTipsToLookButOnlySoFar()
    {
        assertThat(MonstrancePosture.at(MonstranceOpening.ENDS, 2, -80).stem().bend()).isEqualTo(90 + MonstrancePosture.TIPS_DOWN);
        assertThat(MonstrancePosture.at(MonstranceOpening.ENDS, 2, 80).stem().bend()).isEqualTo(90 - MonstrancePosture.TIPS_UP);
    }

    @Test
    void itOpensInItsOrder()
    {
        assertThat(MonstranceOpening.sepal(0, MonstranceOpening.TEARS)).isCloseTo(0, within(1.0E-4F));
        assertThat(MonstranceOpening.ring(0, MonstranceOpening.tearsAt(2))).as("nothing springs before the last sepal tears").isCloseTo(0, within(1.0E-4F));
        assertThat(MonstranceOpening.lids(MonstranceOpening.LOOKS)).isZero();
        assertThat(MonstranceOpening.ring(1, MonstranceOpening.LOOKS - 20)).as("its rings are out a beat before it looks").isEqualTo(1);
        for (int i = 0; i < 3; i++)
            assertThat(MonstranceOpening.sepal(i, MonstranceOpening.ENDS)).isEqualTo(1);
        assertThat(MonstranceOpening.lids(MonstranceOpening.ENDS)).isEqualTo(1);
        float furthest = 0;
        for (float share = 0; share <= 1; share += 0.02F)
            furthest = Math.max(furthest, MonstranceOpening.sprung(share));
        assertThat(furthest).as("it springs past its place and back").isBetween(1.03F, 1.2F);
    }
}
