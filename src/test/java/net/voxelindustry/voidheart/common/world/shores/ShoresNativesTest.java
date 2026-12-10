package net.voxelindustry.voidheart.common.world.shores;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ShoresNativesTest
{
    private static final long[] SEEDS = { 1, 42, 1234567, -987654321L };

    @Test
    void everyWreckHasItsGleanersOnItsRing()
    {
        forEachDominion((seed, plan, dominion, natives) ->
        {
            var wrecks = plan.wrecks(dominion).wrecks();
            for (int number = 0; number < wrecks.size(); number++)
            {
                var wreck = wrecks.get(number);
                int at = number;
                var gleaners = natives.stands().stream().filter(stand -> stand.kind() == ShoresNatives.Kind.GLEANER && stand.wreck() == at).toList();
                assertThat(gleaners).as("seed %d dominion %d wreck %d", seed, dominion, number)
                        .hasSize(wreck.tide() ? ShoresNatives.TIDE_GLEANERS : ShoresNatives.GLEANERS);
                for (var gleaner : gleaners)
                {
                    assertThat(wreck.covers(gleaner.x(), gleaner.z()) && !wreck.inFootprint(gleaner.x(), gleaner.z())).as("%s", gleaner).isTrue();
                    // Looking toward the wreck's middle
                    double dx = (wreck.minX() + wreck.maxX()) / 2.0 - gleaner.x(), dz = (wreck.minZ() + wreck.maxZ()) / 2.0 - gleaner.z();
                    double yaw = Math.toRadians(gleaner.yaw());
                    assertThat(-Math.sin(yaw) * dx + Math.cos(yaw) * dz).as("%s faces its wreck", gleaner).isGreaterThan(0);
                }
                for (var one : gleaners)
                {
                    for (var other : gleaners)
                    {
                        if (one != other)
                            assertThat(Math.max(Math.abs(one.x() - other.x()), Math.abs(one.z() - other.z()))).isGreaterThanOrEqualTo(ShoresNatives.APART);
                    }
                }
            }
        });
    }

    @Test
    void aboutAWreckInThreeKeepsAWreckboundInsideItNearItsChest()
    {
        int[] wrecksSeen = new int[1], bound = new int[1];
        forEachDominion((seed, plan, dominion, natives) ->
        {
            var wrecks = plan.wrecks(dominion).wrecks();
            wrecksSeen[0] += wrecks.size();
            for (var stand : natives.stands())
            {
                if (stand.kind() != ShoresNatives.Kind.WRECKBOUND)
                    continue;
                bound[0]++;
                var wreck = wrecks.get(stand.wreck());
                assertThat(wreck.inFootprint(stand.x(), stand.z())).as("%s inside its wreck, seed %d", stand, seed).isTrue();
                assertThat(natives.stands().stream().filter(other -> other.kind() == ShoresNatives.Kind.WRECKBOUND && other.wreck() == stand.wreck()))
                        .as("one to a wreck").hasSize(1);
                int[] chest = wreck.chests().getFirst();
                assertThat(Math.max(Math.abs(stand.x() - chest[0]), Math.abs(stand.z() - chest[2]))).as("%s off its chest", stand)
                        .isGreaterThanOrEqualTo(ShoresNatives.BOUND_OFF_CHEST);
                // Room on each side for its breadth
                for (int[] side : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } })
                {
                    for (int up = 0; up < ShoresNatives.HEADROOM; up++)
                        assertThat(wreck.code(stand.x() + side[0], stand.y() + up, stand.z() + side[1])).as("beside %s", stand).isZero();
                }
            }
        });
        assertThat((double) bound[0] / wrecksSeen[0]).as("share of wrecks keeping one").isBetween(0.2, 0.5);
    }

    @Test
    void everyNativeStandsOnTheGroundWithRoomOverIt()
    {
        forEachDominion((seed, plan, dominion, natives) ->
        {
            var world = new ShoresArmyTest.World(plan, dominion);
            for (var stand : natives.stands())
            {
                int inland = -stand.z();
                assertThat(world.solid(stand.x(), stand.y() - 1, inland)).as("ground under %s, seed %d", stand, seed).isTrue();
                for (int up = 0; up < ShoresNatives.HEADROOM; up++)
                    assertThat(world.solid(stand.x(), stand.y() + up, inland)).as("room %d over %s, seed %d", up, stand, seed).isFalse();
            }
        });
    }

    @Test
    void theSameSeedStandsTheSameNatives()
    {
        for (long seed : SEEDS)
        {
            for (int dominion = 0; dominion < ShoresPlan.DOMINIONS; dominion++)
                assertThat(new ShoresNatives(ShoresPlan.of(seed), dominion).stands()).isEqualTo(ShoresPlan.of(seed).natives(dominion).stands());
        }
    }

    private interface DominionCheck
    {
        void check(long seed, ShoresPlan plan, int dominion, ShoresNatives natives);
    }

    private static void forEachDominion(DominionCheck check)
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            for (int dominion = 0; dominion < ShoresPlan.DOMINIONS; dominion++)
                check.check(seed, plan, dominion, plan.natives(dominion));
        }
    }
}
