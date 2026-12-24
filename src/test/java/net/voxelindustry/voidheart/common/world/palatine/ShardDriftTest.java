package net.voxelindustry.voidheart.common.world.palatine;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ShardDriftTest
{
    private static final long[] SEEDS = { 1234L, 77L, -9001L };

    /** Every fragment, wherever it is on its way round, hangs in the well's open air as the world is written, clear of the crystal and of every way across. */
    @Test
    void goesRoundThroughOpenAirOnly()
    {
        for (long seed : SEEDS)
        {
            int reach = 2 * FallenShard.PITCH;
            var shard = FallenShard.near(seed, -reach, -reach, reach - 1, reach - 1).getFirst();
            long started = System.nanoTime();
            var fragments = ShardDrift.of(seed, shard);
            long swinging = fragments.stream().filter(fragment -> fragment.swing() > 0).count();
            System.out.printf("Seed %d: %d fragments, %d of them swinging, found in %.0f ms%n", seed, fragments.size(), swinging, (System.nanoTime() - started) / 1e6);
            assertThat(fragments.size()).as("fragments round the shard of seed %d", seed).isGreaterThanOrEqualTo(ShardDrift.FRAGMENTS / 3);
            var region = new PalatineRegion(seed);
            int[] in = shard.inside();
            for (var fragment : fragments)
            {
                for (int second = 0; second < 1200; second += 7)
                {
                    double[] at = fragment.at(second);
                    double reachOut = fragment.reach();
                    assertThat(at[0] - reachOut).isGreaterThanOrEqualTo(in[0] - 0.5);
                    assertThat(at[0] + reachOut).isLessThanOrEqualTo(in[2] + 1.5);
                    for (int corner = 0; corner < 9; corner++)
                    {
                        // The middle, then its corners however it is turned: the ball they lie on
                        double r = corner == 8 ? 0 : reachOut / Math.sqrt(3);
                        int x = (int) Math.floor(at[0] + ((corner & 1) == 0 ? -r : r));
                        int y = (int) Math.floor(at[1] + ((corner & 2) == 0 ? -r : r));
                        int z = (int) Math.floor(at[2] + ((corner & 4) == 0 ? -r : r));
                        assertThat(region.isAir(x, y, z)).as("open air at %d %d %d, %d s round, for %s", x, y, z, second, fragment.material()).isTrue();
                    }
                }
            }
        }
    }

    /** What a client looks for to know the land holds a shard is a block of it left standing, even where a way cuts through its middle. */
    @Test
    void isKnownByABlockOfItsCrystalThatStands()
    {
        // One whose middle is cut away, by a way through its well
        long seed = -572232029098950513L;
        var shard = FallenShard.near(seed, 2089, -4919, 2091, -4917).getFirst();
        assertThat(materialAt(seed, shard.cx(), shard.cy(), shard.cz())).isEqualTo(PalatineMaterial.AIR);
        var held = ShardDrift.held(seed, shard);
        assertThat(shard.holds(held.x(), held.y(), held.z())).isTrue();
        assertThat(materialAt(seed, held.x(), held.y(), held.z())).isEqualTo(PalatineMaterial.SHARD);
        assertThat(Math.sqrt(Math.pow(held.x() - shard.cx(), 2) + Math.pow(held.y() - shard.cy(), 2) + Math.pow(held.z() - shard.cz(), 2))).isLessThan(shard.half());
        assertThat(held.fragments()).isNotEmpty();
    }

    private static PalatineMaterial materialAt(long key, double x, double y, double z)
    {
        return PalatinePlans.materialAt(key, (int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
    }

    /** They go slowly and all one way, no two ever meet, and the same come out however often they are asked for. */
    @Test
    void goesSlowlyAndApart()
    {
        long seed = SEEDS[0];
        int reach = 2 * FallenShard.PITCH;
        var shard = FallenShard.near(seed, -reach, -reach, reach - 1, reach - 1).getFirst();
        var fragments = ShardDrift.of(seed, shard);
        assertThat(ShardDrift.of(seed, shard)).usingRecursiveComparison().isEqualTo(fragments);
        for (var fragment : fragments)
        {
            assertThat(Math.signum(fragment.speed())).isEqualTo(Math.signum(fragments.getFirst().speed()));
            for (int second = 0; second < 600; second += 11)
            {
                double[] a = fragment.at(second);
                double[] b = fragment.at(second + 1);
                double moved = Math.sqrt(Math.pow(b[0] - a[0], 2) + Math.pow(b[1] - a[1], 2) + Math.pow(b[2] - a[2], 2));
                assertThat(moved).isLessThanOrEqualTo(ShardDrift.FASTEST + 1e-6);
                for (var other : fragments)
                {
                    if (other == fragment)
                        continue;
                    double[] c = other.at(second);
                    assertThat(Math.sqrt(Math.pow(c[0] - a[0], 2) + Math.pow(c[1] - a[1], 2) + Math.pow(c[2] - a[2], 2))).as("two fragments apart")
                            .isGreaterThan(fragment.reach() + other.reach());
                }
            }
        }
    }
}
