package net.voxelindustry.voidheart.common.world.palatine;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class ConfluenceTest
{
    private static final long[] SEEDS = { 1234L, 77L, -9001L };
    private static final int SEARCH = 3072;

    private static List<Confluence> confluences(long seed)
    {
        return Confluence.near(seed, -SEARCH, -SEARCH, SEARCH, SEARCH);
    }

    private static Set<NodePos> cellsOf(PalatineVolumes.Volume v)
    {
        var nodes = new LinkedHashSet<NodePos>();
        for (int j = Palatine.nodeOf(v.z0() - PalatineVolumes.WALL); j <= Palatine.nodeOf(v.z1() + PalatineVolumes.WALL); j++)
        {
            for (int i = Palatine.nodeOf(v.x0() - PalatineVolumes.WALL); i <= Palatine.nodeOf(v.x1() + PalatineVolumes.WALL); i++)
                nodes.add(new NodePos(i, j));
        }
        return nodes;
    }

    /** About one wide well in fourteen holds one, never with a fallen shard, the same whichever window finds it. */
    @Test
    void inAboutOneWideWellInFourteen()
    {
        int all = 0;
        for (long seed : SEEDS)
        {
            var found = confluences(seed);
            long wide = PalatineVolumes.wells(seed, -SEARCH, -SEARCH, SEARCH, SEARCH).stream()
                    .filter(w -> Math.min(w.x1() - w.x0() + 1, w.z1() - w.z0() + 1) / 2 >= Confluence.LEAST_HALF).count();
            System.out.printf("Seed %d: %d confluences in %d wide wells%n", seed, found.size(), wide);
            all += found.size();
            for (var confluence : found)
            {
                var well = confluence.well();
                assertThat(FallenShard.in(seed, well)).as("no shard in the well of %s", well).isNull();
                var small = Confluence.near(seed, well.centreX() - 4, well.centreZ() - 4, well.centreX() + 4, well.centreZ() + 4);
                assertThat(small).containsExactly(confluence);
            }
        }
        assertThat(all).isGreaterThanOrEqualTo(3);
    }

    /** Its glass, core, rings and conduits stand as laid whichever cell paints them, and one can stand on a tier before it. */
    @Test
    void hangsInItsWellAsLaid()
    {
        for (long seed : SEEDS)
        {
            var confluence = confluences(seed).getFirst();
            var well = confluence.well();
            var region = new PalatineRegion(seed);
            int cx = confluence.cx();
            int cy = confluence.cy();
            int cz = confluence.cz();
            int r = confluence.radius();
            System.out.printf("Seed %d: a confluence in %s, radius %d at %d %d %d, oculus %s%n", seed, VoidPalatine.describe(well), r, cx, cy, cz, confluence.oculus());
            assertThat(region.get(cx, cy, cz)).as("its core").isEqualTo(PalatineMaterial.LIGHT);
            int glass = 0;
            int air = 0;
            for (int[] way : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } })
            {
                var shell = region.get(cx + way[0] * (r - 2), cy, cz + way[1] * (r - 2));
                // Glass, or the light threading it
                if (shell == PalatineMaterial.CONDUIT || shell == PalatineMaterial.LIGHT)
                    glass++;
                if (region.isAir(cx + way[0] * (r - Confluence.SHELL - 2), cy + 1, cz + way[1] * (r - Confluence.SHELL - 2)))
                    air++;
            }
            assertThat(glass).as("the bulb's glass round its waist").isGreaterThanOrEqualTo(3);
            assertThat(air).as("the air inside the bulb round its core").isGreaterThanOrEqualTo(3);
            int metal = 0;
            for (int up = r + Confluence.RING_GAP; up < r + Confluence.RING_GAP + Confluence.RING_WIDTH; up++)
                if (region.get(cx, cy + up, cz) == PalatineMaterial.METAL || region.get(cx, cy - up, cz) == PalatineMaterial.METAL)
                    metal++;
            assertThat(metal).as("its rings over and under it").isPositive();
            assertThat(region.get(cx, cy + r - 2, cz)).as("the light threading its glass over its crown").isEqualTo(PalatineMaterial.LIGHT);
            int[] feeder = confluence.tubes()[0];
            int tube = 0;
            int span = 0;
            for (int y = cy + r + Confluence.RING_GAP + Confluence.RING_WIDTH + 2; y <= confluence.top(); y++, span++)
                if (region.get(feeder[0], y, feeder[1]) == PalatineMaterial.CONDUIT)
                    tube++;
            System.out.printf("Seed %d: its first feeder's glass stands %d of %d blocks up to %d under %s, the roof at %d%n", seed, tube, span, confluence.top(),
                    region.get(feeder[0], confluence.top() + 1, feeder[1]), well.y1());
            assertThat(tube).as("a feeder climbing to the roof, but where a way cuts it").isGreaterThan(span / 2);
            assertThat(region.isAir(feeder[0], confluence.top() + 1, feeder[1])).as("what the feeder hangs from").isFalse();
            if (confluence.oculus())
                assertThat(region.isAir(cx, well.roof(), cz)).as("the oculus through the roof").isTrue();
            int spots = 0;
            for (var node : cellsOf(well))
            {
                for (var spot : PalatinePlans.get(seed, node).spots)
                {
                    if (spot.kindOf().equals("confluence") && well.holds(spot.x(), spot.z()) && region.canStand(spot.x(), spot.y(), spot.z()))
                        spots++;
                }
            }
            assertThat(spots).as("tiers to stand on before the confluence of seed %d", seed).isPositive();
        }
    }

    /** The cells a confluence's well meets lay the same from a wider window. */
    @Test
    void aWiderContextLaysTheSame()
    {
        for (long seed : SEEDS)
        {
            var confluence = confluences(seed).getFirst();
            for (var node : cellsOf(confluence.well()))
            {
                var cell = VolumePlan.cell(seed, node);
                var wider = VolumePlan.cell(seed, node, VolumePlan.CONTEXT + 384);
                assertThat(cell.spots).as("spots of %s", node).isEqualTo(wider.spots);
                assertThat(cell.boxes).as("boxes of %s", node).isEqualTo(wider.boxes);
            }
        }
    }
}
