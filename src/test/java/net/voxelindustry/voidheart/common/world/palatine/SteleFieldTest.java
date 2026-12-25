package net.voxelindustry.voidheart.common.world.palatine;

import net.voxelindustry.voidheart.common.world.palatine.VolumePlan.Fate;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SteleFieldTest
{
    private static final long[] SEEDS = { 1234L, 77L, -9001L };
    private static final int REACH = 1536;

    /** Its steles stand by the score, most low and a few towering, written in lit glyphs, and one can stand before the tallest. */
    @Test
    void stoodWithSteles()
    {
        int courts = 0;
        int steles = 0;
        int towering = 0;
        int checked = 0;
        for (long seed : SEEDS)
        {
            var region = new PalatineRegion(seed);
            for (var court : PalatineVolumes.scatter(seed, -REACH, -REACH, REACH, REACH).volumes())
            {
                if (HallInterior.kindOf(seed, court) != HallInterior.Kind.STELES)
                    continue;
                var interior = HallInterior.of(seed, court, null);
                if (interior == null)
                    continue;
                courts++;
                for (var box : interior.solid)
                {
                    steles++;
                    int height = box.maxY() - box.minY() + 1;
                    assertThat(height).isBetween(SteleField.LOWEST, SteleField.TALLEST);
                    if (height >= 24)
                        towering++;
                }
                if (PalatineReach.fate(seed, court) == Fate.LEFT_OUT)
                    continue;
                var spot = interior.spots.stream().filter(s -> s.kindOf().equals("stele")).findFirst().orElseThrow();
                assertThat(region.canStand(spot.x(), spot.y(), spot.z())).as("before the tallest stele at %s", spot).isTrue();
                int glyphs = 0;
                for (int dx = -6; dx <= 6; dx++)
                {
                    for (int dz = -6; dz <= 6; dz++)
                    {
                        if (region.get(spot.x() + dx, spot.y() + 1, spot.z() + dz) == PalatineMaterial.SCRIPT)
                            glyphs++;
                    }
                }
                assertThat(glyphs).as("glyphs on the stele before %s", spot).isPositive();
                // Its bands alone are lit, and its cell knows it
                var high = interior.stele;
                assertThat(high).isNotNull();
                assertThat(Math.max(Math.abs(high.x() - spot.x()), Math.abs(high.z() - spot.z()))).as("the high stele before %s", spot).isLessThanOrEqualTo(5);
                assertThat(high.y1() - high.y0()).as("the high stele's height").isEqualTo(interior.solid.stream().mapToInt(box -> box.maxY() - box.minY()).max().orElseThrow());
                assertThat(interior.detail.stream().filter(box -> box.material() == PalatineMaterial.CARVED)).as("lit bands").isNotEmpty()
                        .allMatch(box -> high.holds(box.minX(), box.minY(), box.minZ()) && high.holds(box.maxX(), box.maxY(), box.maxZ()));
                assertThat(region.get(high.x0(), high.y0(), high.z0())).as("its foot at %s", high).isEqualTo(PalatineMaterial.CARVED);
                assertThat(PalatinePlans.get(seed, NodePos.containing(high.x(), high.z())).steles).as("its cell's steles").contains(high);
                checked++;
            }
        }
        System.out.printf("%d stele fields stood with %d steles, %d towering%n", courts, steles, towering);
        assertThat(courts).isPositive();
        assertThat(checked).isPositive();
        assertThat(steles).as("steles in %d courts", courts).isGreaterThanOrEqualTo(60 * courts);
        assertThat(towering).as("towering steles of %d", steles).isPositive().isLessThan(steles / 4);
    }
}
