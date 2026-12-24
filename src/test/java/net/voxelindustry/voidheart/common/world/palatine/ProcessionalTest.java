package net.voxelindustry.voidheart.common.world.palatine;

import net.voxelindustry.voidheart.common.content.palatine.keeper.PalatinePosts;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class ProcessionalTest
{
    private static final long[] SEEDS = { 1234L, 77L, -9001L };
    /** How far round the middle processionals are looked for. */
    private static final int SEARCH = 2 * PalatineVolumes.PROCESSIONAL_PITCH;
    /** How many of each seed's processionals are laid and painted. */
    private static final int LAID = 1;

    private static PalatineVolumes.Volume nearest(long seed)
    {
        return PalatineVolumes.processionals(seed, -SEARCH, -SEARCH, SEARCH, SEARCH).stream()
                .filter(v -> PalatineReach.fate(seed, v) != VolumePlan.Fate.LEFT_OUT)
                .min(java.util.Comparator.comparingDouble(v -> v.distanceTo(0, 0))).orElseThrow();
    }

    /** The cells a processional runs through. */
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

    @Test
    void runOnTheSeatsAxisOneATile()
    {
        for (long seed : SEEDS)
        {
            var all = PalatineVolumes.processionals(seed, -SEARCH, -SEARCH, SEARCH, SEARCH);
            System.out.printf("Seed %d: %d processionals within %d, the Seat %s%n", seed, all.size(), SEARCH, PalatineSeat.quarter(seed));
            assertThat(all).as("processionals of seed %d", seed).hasSizeGreaterThanOrEqualTo(4);
            int axis = PalatineSeat.axis(seed);
            for (var v : all)
            {
                assertThat(v.kind()).isEqualTo(PalatineVolumes.Kind.PROCESSIONAL);
                assertThat(VolumeOrnament.longAxis(v)).isEqualTo(axis);
                assertThat(v.across1(axis) - v.across0(axis) + 1).isEqualTo(PalatineVolumes.PROCESSIONAL_WIDTH);
                assertThat(v.along1(axis) - v.along0(axis) + 1).isBetween(PalatineVolumes.PROCESSIONAL_SHORTEST, PalatineVolumes.PROCESSIONAL_LONGEST);
                assertThat(v.storeys()).isEqualTo(PalatineVolumes.PROCESSIONAL_STOREYS);
                // Scattered over any window it meets, it is the same
                int x = v.centreX();
                int z = v.centreZ();
                assertThat(PalatineVolumes.scatter(seed, x - 8, z - 8, x + 8, z + 8).volumes()).contains(v);
                assertThat(PalatineVolumes.scatter(seed, v.x0() - 8, v.z0() - 8, v.x0() + 8, v.z0() + 8).volumes()).contains(v);
            }
        }
    }

    /** A company of Footmen keeping a processional is twice as long as any other, its files wide apart. */
    @Test
    void longCompaniesKeepTheProcessional()
    {
        long seed = SEEDS[0];
        int kept = 0, cells = 0;
        for (var node : cellsOf(nearest(seed)))
        {
            cells++;
            // Those watching a disruption field from its edge stand in no company
            var company = PalatinePosts.of(seed, node).stream().filter(post -> post.kind() == PalatinePosts.Kind.FOOTMAN && post.run() >= 0).toList();
            if (company.size() < 16)
                continue;
            kept++;
            assertThat(company).hasSizeLessThanOrEqualTo(24);
            assertThat(company.getFirst().run()).isEqualTo(8);
            // Its files run down the processional's length
            int axis = PalatineSeat.axis(seed);
            assertThat(company.stream().map(post -> axis == PalatineVolumes.X ? post.z() : post.x()).distinct()).hasSize(2);
        }
        System.out.println("Long companies in " + kept + " of the " + cells + " cells of a processional");
        assertThat(kept).isPositive();
    }

    /** Along the whole of a processional, colossi stand whole on both sides of every cell's edge, faced with a socket, and one can stand before each. */
    @Test
    void colossiStandWholeAlongTheProcessional()
    {
        for (long seed : SEEDS)
        {
            var v = nearest(seed);
            var region = new PalatineRegion(seed);
            int colossi = 0;
            int sites = 0;
            var balconies = new ArrayList<CellPlan.Spot>();
            int axis = VolumeOrnament.longAxis(v);
            sites = 2 * Processional.sites(v, axis).length;
            for (var node : cellsOf(v))
            {
                var plan = PalatinePlans.get(seed, node);
                for (var spot : plan.spots)
                {
                    if (spot.kindOf().equals("balcony") && v.covers(axis == PalatineVolumes.X ? v.centreX() : spot.x(), axis == PalatineVolumes.X ? spot.z() : v.centreZ()))
                        balconies.add(spot);
                    if (!spot.kindOf().equals("colossus") || !v.holds(spot.x(), spot.z()))
                        continue;
                    colossi++;
                    assertThat(region.canStand(spot.x(), spot.y(), spot.z())).as("standing before the colossus at %s", spot).isTrue();
                    int site = axis == PalatineVolumes.X ? spot.x() : spot.z();
                    int across = axis == PalatineVolumes.X ? spot.z() : spot.x();
                    int side = across < (v.across0(axis) + v.across1(axis)) / 2 ? 0 : 1;
                    var colossus = new Processional.Colossus(v, axis, side, site);
                    var boxes = new ArrayList<PlanBox>();
                    colossus.lay(boxes);
                    // Every block of it stands as it is laid, whichever cell paints it
                    var expected = new java.util.HashMap<Long, PalatineMaterial>();
                    for (var box : boxes)
                    {
                        for (int y = box.minY(); y <= box.maxY(); y++)
                            for (int bz = box.minZ(); bz <= box.maxZ(); bz++)
                                for (int bx = box.minX(); bx <= box.maxX(); bx++)
                                    expected.put(net.minecraft.core.BlockPos.asLong(bx, y, bz), box.material());
                    }
                    expected.forEach((at, material) ->
                    {
                        var pos = net.minecraft.core.BlockPos.of(at);
                        assertThat(region.get(pos.getX(), pos.getY(), pos.getZ())).as("the colossus at %s, at %s", spot, pos).isEqualTo(material);
                    });
                }
            }
            System.out.printf("Seed %d: %d colossi of %d sites along %s, balconies %s%n", seed, colossi, sites, VoidPalatine.describe(v), balconies);
            assertThat(colossi).as("colossi along the processional of seed %d", seed).isGreaterThanOrEqualTo(sites / 6);
            for (var spot : balconies)
            {
                assertThat(region.canStand(spot.x(), spot.y(), spot.z())).as("standing on the balcony at %s", spot).isTrue();
                // Toward the Seat, the air runs open past the balcony's lip
                int sense = PalatineSeat.sense(seed);
                for (int step = 1; step <= 32; step++)
                {
                    int x = spot.x() + (axis == PalatineVolumes.X ? sense * step : 0);
                    int z = spot.z() + (axis == PalatineVolumes.Z ? sense * step : 0);
                    assertThat(region.isAir(x, spot.y() + 1, z)).as("the air %d past the balcony at %s", step, spot).isTrue();
                }
            }
        }
    }

    /** Cells holding colossi and reliquaries lay the same from a wider window, so two cells always agree where one stands across their edge. */
    @Test
    void aWiderContextLaysTheSame()
    {
        for (long seed : SEEDS)
        {
            var v = nearest(seed);
            var nodes = new ArrayList<>(cellsOf(v));
            var some = List.of(nodes.get(0), nodes.get(nodes.size() / 2), nodes.get(nodes.size() - 1));
            for (var node : some)
            {
                var cell = VolumePlan.cell(seed, node);
                var wider = VolumePlan.cell(seed, node, VolumePlan.CONTEXT + 384);
                assertThat(cell.spots).as("spots of %s", node).isEqualTo(wider.spots);
                assertThat(cell.flights).as("flights of %s", node).isEqualTo(wider.flights);
                assertThat(cell.boxes).as("boxes of %s", node).isEqualTo(wider.boxes);
            }
        }
    }
}
