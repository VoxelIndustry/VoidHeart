package net.voxelindustry.voidheart.common.world.palatine;

import net.voxelindustry.voidheart.common.world.palatine.VolumePlan.Fate;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SleepersCourtTest
{
    private static final long[] SEEDS = { 1234L, 77L, -9001L };
    private static final int REACH = 1280;

    /** Its walls hold alcoves by the score, each with a figure standing in it and a floor before it, and one can stand before the first. */
    @Test
    void linedWithSleepers()
    {
        int halls = 0;
        int sleepers = 0;
        int checked = 0;
        for (long seed : SEEDS)
        {
            var region = new PalatineRegion(seed);
            for (var hall : PalatineVolumes.scatter(seed, -REACH, -REACH, REACH, REACH).volumes())
            {
                if (HallInterior.kindOf(seed, hall) != HallInterior.Kind.SLEEPERS)
                    continue;
                var interior = HallInterior.of(seed, hall, null);
                if (interior == null)
                    continue;
                halls++;
                int here = 0;
                for (var box : interior.solid)
                {
                    if (box.material() == PalatineMaterial.METAL && box.maxY() - box.minY() == 5)
                        here++;
                }
                sleepers += here;
                if (PalatineReach.fate(seed, hall) == Fate.LEFT_OUT)
                    continue;
                var spot = interior.spots.stream().filter(s -> s.kindOf().equals("sleeper")).findFirst().orElseThrow();
                assertThat(region.canStand(spot.x(), spot.y(), spot.z())).as("before the first sleeper at %s", spot).isTrue();
                int metal = 0;
                for (int dx = -6; dx <= 6; dx++)
                {
                    for (int dz = -6; dz <= 6; dz++)
                    {
                        if (region.get(spot.x() + dx, spot.y() + 3, spot.z() + dz) == PalatineMaterial.METAL)
                            metal++;
                    }
                }
                assertThat(metal).as("the figure standing before %s", spot).isPositive();
                checked++;
            }
        }
        System.out.printf("%d sleepers' courts lined with %d sleepers%n", halls, sleepers);
        assertThat(halls).isPositive();
        assertThat(checked).isPositive();
        assertThat(sleepers).as("sleepers in %d halls", halls).isGreaterThanOrEqualTo(60 * halls);
    }

    /** No alcove opens into anything behind or beside it: its back and its sides stand whole as the plan writes them. */
    @Test
    void alcovesAreSealed()
    {
        int alcoves = 0;
        for (long seed : SEEDS)
        {
            var region = new PalatineRegion(seed);
            for (var hall : PalatineVolumes.scatter(seed, -REACH, -REACH, REACH, REACH).volumes())
            {
                if (HallInterior.kindOf(seed, hall) != HallInterior.Kind.SLEEPERS || PalatineReach.fate(seed, hall) == Fate.LEFT_OUT)
                    continue;
                var interior = HallInterior.of(seed, hall, null);
                if (interior == null)
                    continue;
                for (var box : interior.solid)
                {
                    if (box.material() != PalatineMaterial.AIR)
                        continue;
                    alcoves++;
                    // Which way the wall runs into: the box lies outside the hall on that side
                    int dx = box.maxX() < hall.x0() ? -1 : box.minX() > hall.x1() ? 1 : 0;
                    int dz = box.maxZ() < hall.z0() ? -1 : box.minZ() > hall.z1() ? 1 : 0;
                    assertThat(Math.abs(dx) + Math.abs(dz)).as("alcove %s lies in one wall of %s", box, hall).isEqualTo(1);
                    for (int y = box.minY(); y <= box.maxY(); y++)
                    {
                        if (dx != 0)
                        {
                            int back = dx < 0 ? box.minX() - 1 : box.maxX() + 1;
                            for (int z = box.minZ(); z <= box.maxZ(); z++)
                                assertThat(region.get(back, y, z)).as("behind alcove %s at %d %d %d", box, back, y, z).isNotEqualTo(PalatineMaterial.AIR);
                            for (int x = box.minX(); x <= box.maxX(); x++)
                            {
                                assertThat(region.get(x, y, box.minZ() - 1)).as("beside alcove %s at %d %d %d", box, x, y, box.minZ() - 1).isNotEqualTo(PalatineMaterial.AIR);
                                assertThat(region.get(x, y, box.maxZ() + 1)).as("beside alcove %s at %d %d %d", box, x, y, box.maxZ() + 1).isNotEqualTo(PalatineMaterial.AIR);
                            }
                        }
                        else
                        {
                            int back = dz < 0 ? box.minZ() - 1 : box.maxZ() + 1;
                            for (int x = box.minX(); x <= box.maxX(); x++)
                                assertThat(region.get(x, y, back)).as("behind alcove %s at %d %d %d", box, x, y, back).isNotEqualTo(PalatineMaterial.AIR);
                            for (int z = box.minZ(); z <= box.maxZ(); z++)
                            {
                                assertThat(region.get(box.minX() - 1, y, z)).as("beside alcove %s at %d %d %d", box, box.minX() - 1, y, z).isNotEqualTo(PalatineMaterial.AIR);
                                assertThat(region.get(box.maxX() + 1, y, z)).as("beside alcove %s at %d %d %d", box, box.maxX() + 1, y, z).isNotEqualTo(PalatineMaterial.AIR);
                            }
                        }
                    }
                }
            }
        }
        System.out.printf("%d alcoves sealed%n", alcoves);
        assertThat(alcoves).isPositive();
    }
}
