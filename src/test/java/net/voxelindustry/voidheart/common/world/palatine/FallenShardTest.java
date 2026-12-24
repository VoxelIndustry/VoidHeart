package net.voxelindustry.voidheart.common.world.palatine;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class FallenShardTest
{
    private static final long[] SEEDS = { 1234L, 77L, -9001L };
    /** The tiles looked in round the middle, this many each way. */
    private static final int TILES = 2;

    private static List<FallenShard> shards(long seed)
    {
        int reach = TILES * FallenShard.PITCH;
        return FallenShard.near(seed, -reach, -reach, reach - 1, reach - 1);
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

    /** At most one to a tile, each in a well wide enough, the same whichever window finds it, and no other well of its tile holding one. */
    @Test
    void oneToATileInAWideWell()
    {
        int all = 0;
        for (long seed : SEEDS)
        {
            var found = shards(seed);
            System.out.printf("Seed %d: %d shards over %d tiles%n", seed, found.size(), (2 * TILES) * (2 * TILES));
            all += found.size();
            var tiles = new java.util.HashSet<Long>();
            for (var shard : found)
            {
                var well = shard.well();
                System.out.printf("  in %s, pierces %s, half %.0f, radius %.1f, tip %d%n", VoidPalatine.describe(well), shard.pierces(), shard.half(), shard.radius(),
                        shard.tip());
                assertThat(well.kind()).isEqualTo(PalatineVolumes.Kind.WELL);
                assertThat(Math.min(well.x1() - well.x0() + 1, well.z1() - well.z0() + 1) / 2).isGreaterThanOrEqualTo(FallenShard.LEAST_HALF);
                assertThat(tiles.add(PalatineRandom.hash(Math.floorDiv(well.centreX(), FallenShard.PITCH), Math.floorDiv(well.centreZ(), FallenShard.PITCH))))
                        .as("one shard to the tile of %s", well).isTrue();
                assertThat(FallenShard.in(seed, well)).as("the shard found from its well").isNotNull();
                var small = FallenShard.near(seed, well.centreX() - 4, well.centreZ() - 4, well.centreX() + 4, well.centreZ() + 4);
                assertThat(small).extracting(FallenShard::well).containsExactly(well);
            }
        }
        assertThat(all).as("shards over every seed").isGreaterThanOrEqualTo(6);
    }

    /**
     * The shard stands in its well as it is laid, whichever cell paints it, its middle solid crystal, clear of the well's walls and tiers, and one can
     * stand on a tier and see it.
     */
    @Test
    void lodgedInItsWellAsLaid()
    {
        for (long seed : SEEDS)
        {
            var shard = shards(seed).getFirst();
            var well = shard.well();
            var region = new PalatineRegion(seed);
            long started = System.nanoTime();
            var boxes = new ArrayList<PlanBox>();
            shard.lay(boxes, well.x0() - 64, well.z0() - 64, well.x1() + 64, well.z1() + 64);
            System.out.printf("Seed %d: %d columns of shard and splinters, laid in %.1f ms%n", seed, boxes.size(), (System.nanoTime() - started) / 1e6);
            assertThat(region.get((int) Math.floor(shard.cx()), (int) Math.floor(shard.cy()), (int) Math.floor(shard.cz()))).as("the shard's middle")
                    .isEqualTo(PalatineMaterial.SHARD);
            int[] in = shard.inside();
            int shardBlocks = 0;
            int kept = 0;
            for (var box : boxes)
            {
                assertThat(box.minX()).isGreaterThanOrEqualTo(in[0]);
                assertThat(box.maxX()).isLessThanOrEqualTo(in[2]);
                assertThat(box.minZ()).isGreaterThanOrEqualTo(in[1]);
                assertThat(box.maxZ()).isLessThanOrEqualTo(in[3]);
                if (box.material() != PalatineMaterial.SHARD)
                    continue;
                for (int y = box.minY(); y <= box.maxY(); y++)
                {
                    shardBlocks++;
                    if (region.get(box.minX(), y, box.minZ()) == PalatineMaterial.SHARD)
                        kept++;
                }
            }
            System.out.printf("  %d of %d blocks of crystal stand, the rest cut through by what crosses the well%n", kept, shardBlocks);
            assertThat(kept).as("the crystal standing in the world").isGreaterThan(shardBlocks / 2);
            if (shard.pierces())
                assertThat(region.get((int) Math.floor(shard.cx() + shard.axis()[0] * (shard.half() - 8)), shard.tip() - 8,
                        (int) Math.floor(shard.cz() + shard.axis()[2] * (shard.half() - 8)))).as("its tip over the roof").isEqualTo(PalatineMaterial.SHARD);
            int spots = 0;
            for (var node : cellsOf(well))
            {
                for (var spot : PalatinePlans.get(seed, node).spots)
                {
                    if (!spot.kindOf().equals("shard") || !well.holds(spot.x(), spot.z()))
                        continue;
                    if (region.canStand(spot.x(), spot.y(), spot.z()))
                        spots++;
                }
            }
            assertThat(spots).as("tiers to stand on before the shard of seed %d", seed).isPositive();
        }
    }

    /** Whatever crosses the wells, spaces, lightwells and rifts, none of them holds a shard only to carve most of it away. */
    @Test
    void mostOfEveryShardIsLeftStanding()
    {
        // Halls whose shards a rift and a shaft once took nearly whole
        long seed = -4869262502974590772L;
        for (var shard : FallenShard.near(seed, -6000, -6000, 6000, 6000))
        {
            int[] in = shard.inside();
            var region = new PalatineRegion(seed);
            int formed = 0;
            int left = 0;
            int top = shard.pierces() ? shard.tip() : shard.well().y1();
            for (int y = (int) (shard.cy() - shard.half()); y <= top; y += 4)
            {
                for (int x = in[0]; x <= in[2]; x += 3)
                {
                    for (int z = in[1]; z <= in[3]; z += 3)
                    {
                        if (!shard.holds(x + 0.5, y + 0.5, z + 0.5))
                            continue;
                        formed++;
                        if (region.get(x, y, z) == PalatineMaterial.SHARD)
                            left++;
                    }
                }
            }
            assertThat(left).as("blocks standing of %d sampled of the shard in %s", formed, VoidPalatine.describe(shard.well())).isGreaterThan(formed / 2);
        }
    }

    /** The cells a shard's well meets lay the same from a wider window. */
    @Test
    void aWiderContextLaysTheSame()
    {
        for (long seed : SEEDS)
        {
            var shard = shards(seed).getFirst();
            for (var node : cellsOf(shard.well()))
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
