package net.voxelindustry.voidheart.common.world.palatine;

import net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Volume;
import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;

class LampWakeTest
{
    private static final long[] KEYS = { 1234L, 77L };
    private static final int AROUND = 2000;
    private static final int HALLS = 3;

    private static LampWake.Looks looks(PalatineRegion region)
    {
        return new LampWake.Looks()
        {
            @Override
            public boolean glass(int x, int y, int z)
            {
                return region.get(x, y, z) == PalatineMaterial.GLASS;
            }

            @Override
            public boolean steel(int x, int y, int z)
            {
                return region.get(x, y, z) == PalatineMaterial.METAL;
            }
        };
    }

    /** Looking at one block in seven, every dark lamp planned whole in a lampadarium is found once, at its middle, and nothing else of the hall is. */
    @Test
    void findsEveryDarkLampOnce()
    {
        int found = 0;
        for (long key : KEYS)
        {
            var region = new PalatineRegion(key);
            var looks = looks(region);
            int halls = 0;
            for (var hall : PalatineVolumes.scatter(key, -AROUND, -AROUND, AROUND, AROUND).volumes())
            {
                var interior = lamps(key, hall);
                if (interior == null || halls >= HALLS)
                    continue;
                halls++;
                var planned = new HashSet<Long>();
                for (var box : interior.solid)
                {
                    if (box.material() == PalatineMaterial.GLASS && box.maxX() - box.minX() == 2 && box.maxY() - box.minY() == 2)
                        planned.add(at(box.minX() + 1, box.minY() + 1, box.minZ() + 1));
                }
                var seen = new HashSet<Long>();
                for (int y = hall.y0(); y <= hall.y1(); y++)
                {
                    for (int z = hall.z0(); z <= hall.z1(); z++)
                    {
                        for (int x = hall.x0() + LampWake.firstSampled(hall.x0(), y, z); x <= hall.x1(); x += LampWake.SAMPLE)
                        {
                            int[] lamp = looks.glass(x, y, z) ? LampWake.lampAt(looks, x, y, z) : null;
                            if (lamp == null)
                                continue;
                            assertThat(planned).as("the lamp found at %d %d %d of key %d", lamp[0], lamp[1], lamp[2], key).contains(at(lamp[0], lamp[1], lamp[2]));
                            assertThat(seen.add(at(lamp[0], lamp[1], lamp[2]))).as("a lamp found twice").isTrue();
                        }
                    }
                }
                System.out.printf("Key %d: %d of %d dark lamps found in the lampadarium at %d %d%n", key, seen.size(), planned.size(), hall.centreX(), hall.centreZ());
                assertThat(seen.size()).as("dark lamps found in the hall at " + hall.centreX() + " " + hall.centreZ()).isEqualTo(planned.size());
                found += seen.size();
            }
        }
        assertThat(found).isPositive();
    }

    /** Wherever a lamp hangs, and whichever of its corners and edges are lost, it is found at exactly one sampled block. */
    @Test
    void findsALampMissingItsCornersOnce()
    {
        for (int at = 0; at < LampWake.SAMPLE * LampWake.SAMPLE * LampWake.SAMPLE; at++)
        {
            int mx = at % LampWake.SAMPLE;
            int my = at / LampWake.SAMPLE % LampWake.SAMPLE;
            int mz = at / LampWake.SAMPLE / LampWake.SAMPLE;
            for (boolean whole : new boolean[] { true, false })
            {
                var looks = new LampWake.Looks()
                {
                    @Override
                    public boolean glass(int x, int y, int z)
                    {
                        int dx = Math.abs(x - mx);
                        int dy = Math.abs(y - my);
                        int dz = Math.abs(z - mz);
                        return whole ? Math.max(dx, Math.max(dy, dz)) <= 1 : dx + dy + dz <= 1;
                    }

                    @Override
                    public boolean steel(int x, int y, int z)
                    {
                        return y == my - 2 && x == mx && z == mz || y == my + 2 && Math.abs(x - mx) <= 1 && Math.abs(z - mz) <= 1;
                    }
                };
                int times = 0;
                for (int y = my - 3; y <= my + 3; y++)
                {
                    for (int z = mz - 3; z <= mz + 3; z++)
                    {
                        for (int x = mx - 3; x <= mx + 3; x++)
                        {
                            assertThat(LampWake.firstSampled(x, y, z)).isBetween(0, LampWake.SAMPLE - 1);
                            assertThat(LampWake.sampled(x + LampWake.firstSampled(x, y, z), y, z)).isTrue();
                            if (LampWake.sampled(x, y, z) && looks.glass(x, y, z) && LampWake.lampAt(looks, x, y, z) != null)
                                times++;
                        }
                    }
                }
                assertThat(times).as("times the lamp at %d %d %d is found", mx, my, mz).isEqualTo(1);
            }
        }
    }

    private static HallInterior lamps(long key, Volume hall)
    {
        if (HallInterior.kindOf(key, hall) != HallInterior.Kind.LAMPADARIUM || PalatineReach.fate(key, hall) != VolumePlan.Fate.KEPT)
            return null;
        return HallInterior.of(key, hall, null);
    }

    private static long at(int x, int y, int z)
    {
        return PalatineWalker.key(x, y, z);
    }

    @Test
    void kindlesFurtherThanTheSockets()
    {
        assertThat(LampWake.REACH).isGreaterThan(SocketWake.REACH);
        assertThat(LampWake.reached(0, 1)).isFalse();
        assertThat(LampWake.reached(LampWake.REACH / LampWake.RIPPLE, LampWake.REACH)).isTrue();
        assertThat(LampWake.reached(1000, LampWake.REACH + 0.1)).isFalse();
        assertThat(LampWake.brightness(LampWake.NEAR)).isEqualTo(1);
        assertThat(LampWake.brightness(LampWake.REACH)).isEqualTo(LampWake.FARTHEST);
        assertThat(LampWake.brightness(LampWake.REACH + 1)).isZero();
        // Even the farthest kindles far enough to sound
        assertThat(LampWake.FARTHEST).isGreaterThan(SocketWake.KINDLED);
    }
}
