package net.voxelindustry.voidheart.common.invasion.overgrowth;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;

import static org.assertj.core.api.Assertions.assertThat;

/** How a closed Monstrance loses its petals and its stem. */
class MonstranceWitheringTest
{
    @Test
    void itsPetalsLetGoOneByOneAndNeverTheNextOneRound()
    {
        for (int petals = 1; petals <= KindTally.PETALS; petals++)
        {
            var order = new ArrayList<Integer>();
            for (int petal = 0; petal < petals; petal++)
                order.add(petal);
            int all = petals;
            order.sort(java.util.Comparator.comparingInt(petal -> MonstranceWithering.letsGo(petal, all)));
            assertThat(order.stream().map(petal -> MonstranceWithering.letsGo(petal, all)).distinct()).hasSize(petals);
            if (petals == KindTally.PETALS)
                for (int i = 1; i < petals; i++)
                    assertThat(Math.floorMod(order.get(i) - order.get(i - 1), petals)).as("the " + i + "th after the one before").isNotIn(1, petals - 1);
        }
    }

    @Test
    void itsStemDriesOnceTheyLieAndThenCrumbles()
    {
        for (int petals = 0; petals <= KindTally.PETALS; petals++)
        {
            int bare = MonstranceWithering.bare(petals), ends = MonstranceWithering.ends(petals);
            for (int petal = 0; petal < petals; petal++)
                assertThat(MonstranceWithering.fallen(petal, petals, bare)).isEqualTo(1);
            assertThat(MonstranceWithering.dried(petals, bare)).isZero();
            assertThat(MonstranceWithering.crumbled(petals, bare + MonstranceWithering.DRIES)).isZero();
            assertThat(MonstranceWithering.dried(petals, bare + MonstranceWithering.DRIES)).isEqualTo(1);
            assertThat(MonstranceWithering.crumbled(petals, ends)).isEqualTo(1);
        }
    }
}
