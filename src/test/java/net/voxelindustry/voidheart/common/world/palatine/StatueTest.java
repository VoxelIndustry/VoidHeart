package net.voxelindustry.voidheart.common.world.palatine;

import net.voxelindustry.voidheart.common.content.palatine.seneschal.ArmRamp;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class StatueTest
{
    private static final long[] SEEDS = { 1234L, 77L };

    private static List<Statue> near(long seed)
    {
        int reach = 2 * PalatineVolumes.PROCESSIONAL_PITCH;
        var v = PalatineVolumes.processionals(seed, -reach, -reach, reach, reach).stream().filter(p -> PalatineReach.fate(seed, p) != VolumePlan.Fate.LEFT_OUT)
                .min(java.util.Comparator.comparingDouble(p -> p.distanceTo(0, 0))).orElseThrow();
        var statues = new ArrayList<Statue>();
        for (int j = Palatine.nodeOf(v.z0()); j <= Palatine.nodeOf(v.z1()); j++)
        {
            for (int i = Palatine.nodeOf(v.x0()); i <= Palatine.nodeOf(v.x1()); i++)
                statues.addAll(PalatinePlans.get(seed, new NodePos(i, j)).statues);
        }
        return statues;
    }

    /** Its frame leads to the world and back, whichever wall it sits against. */
    @Test
    void frameGoesThereAndBack()
    {
        for (int axis : new int[] { PalatineVolumes.X, PalatineVolumes.Z })
        {
            for (int out : new int[] { 1, -1 })
            {
                var statue = new Statue(axis, 100, 40, out, 8);
                double[] at = statue.at(3.25, 14.5, 60);
                assertThat(statue.local(at[0], at[1], at[2])).containsExactly(3.25, 14.5, 60);
                for (int u : new int[] { -12, 0, 11 })
                {
                    for (int c : new int[] { 0, 17 })
                    {
                        int[] block = statue.block(u, c, 5);
                        double[] middle = statue.local(block[0] + 0.5, block[1] + 0.5, block[2] + 0.5);
                        assertThat(middle).containsExactly(u + 0.5, c + 0.5, 5.5);
                        assertThat(statue.holds(block[0], block[1], block[2])).isTrue();
                    }
                }
                int[] before = statue.block(0, Processional.COLOSSUS_DEPTH, 5);
                assertThat(statue.holds(before[0], before[1], before[2])).isFalse();
                int[] way = statue.facing();
                double yaw = Math.toRadians(statue.yaw());
                assertThat(-Math.sin(yaw)).isEqualTo(way[0], org.assertj.core.data.Offset.offset(1e-6));
                assertThat(Math.cos(yaw)).isEqualTo(way[1], org.assertj.core.data.Offset.offset(1e-6));
            }
        }
    }

    /** What it says are its arms are the halls' blocks, its chest's socket is where it says, and its other arm mostly has room to lie down. */
    @Test
    void agreesWithTheHalls()
    {
        java.util.Arrays.stream(SEEDS).parallel().forEach(seed ->
        {
            var region = new PalatineRegion(seed);
            var statues = near(seed);
            assertThat(statues).hasSizeGreaterThan(8).doesNotHaveDuplicates();
            int wearable = 0;
            for (var statue : statues)
            {
                statue.arms((x, y, z, material) -> assertThat(region.get(x, y, z)).as("%s at %d %d %d", statue, x, y, z).isEqualTo(material));
                int[] socket = statue.block(0, 13, 62);
                assertThat(region.get(socket[0], socket[1], socket[2])).isEqualTo(PalatineMaterial.SOCKET);
                ArmRamp.Open open = (u, c, y) -> {
                    int[] at = statue.block(u, c, y);
                    return region.isAir(at[0], at[1], at[2]);
                };
                if (ArmRamp.isClear(1, open) || ArmRamp.isClear(-1, open))
                    wearable++;
            }
            System.out.printf("Seed %d: %d of %d statues have room for an arm%n", seed, wearable, statues.size());
            assertThat(wearable).isGreaterThanOrEqualTo(statues.size() * 2 / 3);
        });
    }
}
