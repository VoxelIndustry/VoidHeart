package net.voxelindustry.voidheart.common.content.mycosis;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The puffball's regrowth and cloud, and the ember carpet's creep: a burst puffball grows back through every stage within a minute or two, its cloud
 * spreads and then is gone, and fire creeps through a patch one cell per smoulder, slower than a player walks, reaching every cell joined to the first.
 */
class MycosisClocksTest
{
    @Test
    void aBurstPuffball_growsBackThroughEveryStage_inOneToTwoMinutes()
    {
        for (long position = 0; position < 200; position++)
        {
            long seed = PuffballCycle.seed(position * 7919);
            long regrow = PuffballCycle.regrowTicks(seed);
            assertThat(regrow).isBetween(60L * 20, 120L * 20);
            int last = PuffballCycle.SPENT;
            var seen = new HashSet<Integer>();
            for (long tick = 0; tick <= regrow + 10; tick++)
            {
                int stage = PuffballCycle.stage(seed, tick);
                assertThat(stage).isBetween(last, last + 1);
                last = stage;
                seen.add(stage);
            }
            assertThat(seen).containsExactlyInAnyOrder(0, 1, 2, 3);
            assertThat(PuffballCycle.stage(seed, regrow - 1)).isLessThan(PuffballCycle.RIPE);
            assertThat(PuffballCycle.stage(seed, regrow)).isEqualTo(PuffballCycle.RIPE);
        }
    }

    @Test
    void theCloud_spreadsAsItLingers_thenIsGone()
    {
        double last = 0;
        for (long tick = 0; tick < PuffballCycle.CLOUD_TICKS; tick++)
        {
            double radius = PuffballCycle.cloudRadius(tick);
            assertThat(radius).isBetween(PuffballCycle.CLOUD_LEAST_RADIUS, PuffballCycle.CLOUD_MOST_RADIUS);
            assertThat(radius).isGreaterThanOrEqualTo(last);
            last = radius;
        }
        assertThat(PuffballCycle.cloudRadius(PuffballCycle.CLOUD_TICKS)).isZero();
        assertThat(PuffballCycle.cloudRadius(-1)).isZero();
        // Five blocks across at its widest, as the brief has it
        assertThat(PuffballCycle.CLOUD_MOST_RADIUS * 2).isEqualTo(5);
    }

    @Test
    void aPuffball_sensesPlayersWithinReach_only()
    {
        assertThat(PuffballCycle.senses(1.5, 0, 1)).isTrue();
        assertThat(PuffballCycle.senses(2.1, 0, 0)).isFalse();
        assertThat(PuffballCycle.senses(0, 2.5, 0)).isFalse();
    }

    @Test
    void theFire_creepsSlowerThanAPlayerWalks()
    {
        assertThat(EmberCreep.creepSpeed()).isLessThan(EmberCreep.WALKING_SPEED / 2);
        assertThat(EmberCreep.SMOULDER_TICKS).isBetween(15, 30);
        assertThat(EmberCreep.BURN_TICKS).isBetween(60, 100);
    }

    @Test
    void theFire_reachesEveryJoinedCell_oneSmoulderPerStep()
    {
        // A ragged patch: a row of five, a step up at its end, and one cell off on its own
        Set<Long> cells = new HashSet<>();
        for (int x = 0; x < 5; x++)
            cells.add(EmberCreep.pack(x, 10, 0));
        cells.add(EmberCreep.pack(5, 11, 0));
        cells.add(EmberCreep.pack(5, 12, 1));
        cells.add(EmberCreep.pack(9, 10, 9));
        var times = EmberCreep.catchTimes(cells, EmberCreep.pack(0, 10, 0));
        assertThat(times).hasSize(7);
        assertThat(times.get(EmberCreep.pack(0, 10, 0))).isEqualTo(EmberCreep.SMOULDER_TICKS);
        assertThat(times.get(EmberCreep.pack(4, 10, 0))).isEqualTo(5 * EmberCreep.SMOULDER_TICKS);
        assertThat(times.get(EmberCreep.pack(5, 11, 0))).isEqualTo(6 * EmberCreep.SMOULDER_TICKS);
        assertThat(times.get(EmberCreep.pack(5, 12, 1))).isEqualTo(7 * EmberCreep.SMOULDER_TICKS);
        assertThat(times).doesNotContainKey(EmberCreep.pack(9, 10, 9));
    }

    @Test
    void packing_roundTrips_negativesToo()
    {
        for (int[] cell : new int[][] { { 0, 0, 0 }, { -5, -64, 12 }, { 123456, 319, -98765 } })
        {
            long packed = EmberCreep.pack(cell[0], cell[1], cell[2]);
            assertThat(EmberCreep.unpackX(packed)).isEqualTo(cell[0]);
            assertThat(EmberCreep.unpackY(packed)).isEqualTo(cell[1]);
            assertThat(EmberCreep.unpackZ(packed)).isEqualTo(cell[2]);
        }
    }

    @Test
    void aBurntCell_growsBackInAboutTwoMinutes()
    {
        for (long position = 0; position < 200; position++)
            assertThat(EmberCreep.regrowTicks(position * 31, 1000 + position)).isBetween(100 * 20, 140 * 20);
    }
}
