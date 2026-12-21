package net.voxelindustry.voidheart.common.world.palatine;

import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class ConduitLightTest
{
    private static final long[] KEYS = { 1234L, -77L, 0x5EEDL };

    @Test
    void theTubesFoundAreTheOnesPlanned()
    {
        int planned = 0;
        for (long key : KEYS)
        {
            for (int i = -1; i <= 1; i++)
            {
                for (int j = -1; j <= 1; j++)
                {
                    var node = NodePos.containing(i * Palatine.PITCH, j * Palatine.PITCH);
                    var plan = VolumePlan.cell(key, node);
                    var found = new HashSet<Long>();
                    for (var tube : ConduitLight.tubesNear(key, node.centreX(), node.centreZ(), Palatine.PITCH))
                    {
                        for (int x = 0; x < 4; x++)
                        {
                            for (int z = 0; z < 4; z++)
                                found.add(column(ConduitLight.glassX(tube) + x, ConduitLight.glassZ(tube) + z));
                        }
                    }
                    // A confluence's glass is its own, not the lattice's
                    var confluences = Confluence.near(key, node.centreX() - Palatine.PITCH, node.centreZ() - Palatine.PITCH, node.centreX() + Palatine.PITCH, node.centreZ() + Palatine.PITCH);
                    // A tube on a cell's edge is planned cut to the cell, so every column of it must be found
                    for (var box : plan.boxes)
                    {
                        if (box.material() != PalatineMaterial.CONDUIT
                                || confluences.stream().anyMatch(c -> c.well().holds(box.minX(), box.minZ()) && c.well().holds(box.maxX(), box.maxZ())))
                            continue;
                        planned++;
                        for (int x = box.minX(); x <= box.maxX(); x++)
                        {
                            for (int z = box.minZ(); z <= box.maxZ(); z++)
                                assertThat(found).as("a tube planned over %s %s in %s", x, z, node).contains(column(x, z));
                        }
                    }
                }
            }
        }
        assertThat(planned).as("conduit tubes planned").isGreaterThan(30);
    }

    @Test
    void dropsFallSteadilyOneAfterAnother()
    {
        var tube = new ConduitLight.Tube(0, 0, 0.37, 0, 0);
        for (double seconds = 0; seconds < 400; seconds += 7.3)
        {
            double[] now = ConduitLight.heads(tube, seconds);
            double[] later = ConduitLight.heads(tube, seconds + 1);
            assertThat(now.length).isGreaterThan(3);
            for (int i = 1; i < now.length; i++)
                assertThat(now[i - 1] - now[i]).isCloseTo(ConduitLight.SPACING, within(1e-9));
            // Each drop a second on lies FALL lower, unless a new one came in at the top
            double head = now[now.length - 1] - ConduitLight.FALL;
            boolean found = false;
            for (double next : later)
                found |= Math.abs(next - head) < 1e-6;
            assertThat(found || head < Palatine.MIN_Y - ConduitLight.TAIL).isTrue();
            for (double each : now)
                assertThat(each).isBetween(Palatine.MIN_Y - ConduitLight.TAIL, Palatine.MAX_Y + 1 + ConduitLight.LEAD);
        }
    }

    @Test
    void aHeadPassesEachHeightOnceASpacing()
    {
        var tube = new ConduitLight.Tube(0, 0, 0.81, 0, 0);
        double step = 0.05;
        double period = ConduitLight.SPACING / ConduitLight.FALL;
        for (double height : new double[] { Palatine.MIN_Y + 3, 0, 200.5, Palatine.MAX_Y - 1 })
        {
            int passes = 0;
            for (double seconds = 0; seconds < period * 5; seconds += step)
            {
                for (double head : ConduitLight.heads(tube, seconds))
                {
                    if (head >= height && head - ConduitLight.FALL * step < height)
                        passes++;
                }
            }
            assertThat(passes).as("heads passing %s in five spacings", height).isEqualTo(5);
        }
    }

    @Test
    void theLightComesInAndTrailsOff()
    {
        assertThat(ConduitLight.glow(0)).isCloseTo(1, within(1e-9));
        assertThat(ConduitLight.glow(-ConduitLight.LEAD)).isZero();
        assertThat(ConduitLight.glow(ConduitLight.TAIL)).isZero();
        double last = 0;
        for (double d = -ConduitLight.LEAD - 1; d <= ConduitLight.TAIL + 1; d += 0.01)
        {
            double glow = ConduitLight.glow(d);
            assertThat(glow).isBetween(0.0, 1.0);
            assertThat(Math.abs(glow - last)).as("the glow at %s runs on smoothly", d).isLessThan(0.02);
            last = glow;
        }
    }

    private static long column(int x, int z)
    {
        return (long) x << 32 | (z & 0xFFFFFFFFL);
    }
}
