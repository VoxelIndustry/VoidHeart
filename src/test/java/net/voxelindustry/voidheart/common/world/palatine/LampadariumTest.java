package net.voxelindustry.voidheart.common.world.palatine;

import net.voxelindustry.voidheart.common.world.palatine.VolumePlan.Fate;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LampadariumTest
{
    private static final long[] SEEDS = { 1234L, 77L, -9001L };
    private static final int REACH = 1280;

    /** Its lamps fill the hall, about one in thirty lit, each hung on a chain, and its bridges are stood on from tier to tier. */
    @Test
    void hungWithLampsAndCrossed()
    {
        int halls = 0;
        int lamps = 0;
        int lit = 0;
        int bridges = 0;
        for (long seed : SEEDS)
        {
            var region = new PalatineRegion(seed);
            for (var hall : PalatineVolumes.scatter(seed, -REACH, -REACH, REACH, REACH).volumes())
            {
                var kind = HallInterior.kindOf(seed, hall);
                if (kind != HallInterior.Kind.LAMPADARIUM && kind != HallInterior.Kind.WEIGHING)
                    continue;
                var interior = HallInterior.of(seed, hall, null);
                if (interior == null || interior.kind != HallInterior.Kind.LAMPADARIUM)
                    continue;
                halls++;
                int here = 0;
                for (var box : interior.solid)
                {
                    boolean body = box.maxX() - box.minX() == 2 && box.maxY() - box.minY() == 2 && box.maxZ() - box.minZ() == 2;
                    if (!body || box.material() != PalatineMaterial.LIGHT && box.material() != PalatineMaterial.GLASS)
                        continue;
                    here++;
                    if (box.material() == PalatineMaterial.LIGHT)
                        lit++;
                    boolean chained = interior.solid.stream().anyMatch(chain -> chain.material() == PalatineMaterial.METAL && chain.minX() == box.minX() + 1
                            && chain.minZ() == box.minZ() + 1 && chain.minY() == box.maxY() + 2 && chain.maxY() > chain.minY());
                    assertThat(chained).as("a chain over the lamp at %d %d %d", box.minX(), box.minY(), box.minZ()).isTrue();
                }
                lamps += here;
                assertThat(here).as("lamps in the hall at %d %d of seed %d", hall.centreX(), hall.centreZ(), seed).isGreaterThanOrEqualTo(5);
                if (PalatineReach.fate(seed, hall) == Fate.LEFT_OUT)
                    continue;
                for (var spot : interior.spots)
                {
                    if (!spot.kindOf().equals("bridge"))
                        continue;
                    assertThat(region.canStand(spot.x(), spot.y(), spot.z())).as("the bridge at %s", spot).isTrue();
                    bridges++;
                }
            }
        }
        System.out.printf("%d lampadaria hung with %d lamps, %d lit, crossed by %d bridges%n", halls, lamps, lit, bridges);
        assertThat(halls).isPositive();
        assertThat(lamps).as("lamps in %d halls", halls).isGreaterThanOrEqualTo(40 * halls);
        assertThat(bridges).isPositive();
        assertThat(lit).as("lamps lit of %d", lamps).isBetween(lamps / 60, lamps / 15);
    }
}
