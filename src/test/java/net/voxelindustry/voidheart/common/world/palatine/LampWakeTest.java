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

    /** Looking at one block in 27, every dark lamp planned whole in a lampadarium is found once, at its middle, and nothing else of the hall is. */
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
                for (int y = Math.ceilDiv(hall.y0(), 3) * 3; y <= hall.y1(); y += 3)
                {
                    for (int x = Math.ceilDiv(hall.x0(), 3) * 3; x <= hall.x1(); x += 3)
                    {
                        for (int z = Math.ceilDiv(hall.z0(), 3) * 3; z <= hall.z1(); z += 3)
                        {
                            int[] lamp = looks.glass(x, y, z) ? LampWake.lampOf(looks, x, y, z) : null;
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
