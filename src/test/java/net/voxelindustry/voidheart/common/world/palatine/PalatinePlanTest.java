package net.voxelindustry.voidheart.common.world.palatine;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PalatinePlanTest
{
    private static final long[] SEEDS = { 1234L, 77L, -9001L };
    /** The flights' tops, which nothing is ever laid over. */
    private static final Set<String> FLIGHT_TOPS = Set.of("landing", "climb");
    /** Floors a player arriving is stood on, most of which must be clear to stand on. */
    private static final Set<String> FLOORS = Set.of("floor", "gallery", "bay", "tier", "ring", "bridge", "loft", "step", "span", "rift", "window", "loggia", "pier", "terrace", "seat");
    /** The walk runs this far past the area sampled, so floors joined just outside it aren't counted as cut off. */
    private static final int WALK_SIZE = 640;
    private static final int WALK_MARGIN = 320;

    private static List<NodePos> nodes()
    {
        var nodes = new ArrayList<NodePos>();
        for (int j = -1; j <= 1; j++)
        {
            for (int i = -1; i <= 1; i++)
                nodes.add(new NodePos(i, j));
        }
        return nodes;
    }

    @Test
    void plansRepeat()
    {
        var node = new NodePos(2, -1);
        var first = VolumePlan.cell(1234L, node);
        var second = VolumePlan.cell(1234L, node);
        assertEquals(first.boxes, second.boxes);
        assertEquals(first.spots, second.spots);
        assertEquals(first.flights, second.flights);
        assertEquals(first.doors, second.doors);
    }

    /** Nothing further out than the volumes a cell is laid from changes it, so two cells always agree where a feature crosses between them. */
    @Test
    void aWiderContextLaysTheSameCell()
    {
        for (long seed : SEEDS)
        {
            for (var node : List.of(new NodePos(0, 0), new NodePos(1, -2), new NodePos(-3, 2)))
            {
                long start = System.nanoTime();
                var cell = VolumePlan.cell(seed, node);
                long laid = System.nanoTime() - start;
                var wider = VolumePlan.cell(seed, node, VolumePlan.CONTEXT + 384);
                System.out.printf("Seed %d, %s: %d boxes, %d spots, %d flights, %d doors, %d spaces, laid in %d ms%n", seed, node, cell.boxes.size(), cell.spots.size(),
                        cell.flights.size(), cell.doors.size(), cell.spaces.size(), laid / 1_000_000);
                assertEquals(wider.spaces, cell.spaces, "spaces of " + node);
                assertEquals(wider.doors, cell.doors, "doors of " + node);
                assertEquals(wider.flights, cell.flights, "flights of " + node);
                assertEquals(wider.spots, cell.spots, "spots of " + node);
                assertEquals(wider.boxes.size(), cell.boxes.size(), "boxes of " + node);
                for (int i = 0; i < cell.boxes.size(); i++)
                    assertEquals(wider.boxes.get(i), cell.boxes.get(i), "box " + i + " of " + node);
            }
        }
    }

    @Test
    void eachBlockReadsAsItIsPainted()
    {
        var random = new Random(5);
        var column = new byte[16 * 16 * Palatine.HEIGHT];
        for (int sample = 0; sample < 16; sample++)
        {
            int chunkX = random.nextInt(60) - 30;
            int chunkZ = random.nextInt(60) - 30;
            PalatinePlans.paintChunk(1234L, chunkX << 4, chunkZ << 4, column);
            for (int probe = 0; probe < 2000; probe++)
            {
                int x = random.nextInt(16);
                int z = random.nextInt(16);
                int y = Palatine.MIN_Y + random.nextInt(Palatine.HEIGHT);
                var painted = PalatineMaterial.of(column[CellPlan.index(x, y, z)]);
                assertEquals(painted, PalatinePlans.materialAt(1234L, (chunkX << 4) + x, y, (chunkZ << 4) + z), "at " + ((chunkX << 4) + x) + " " + y + " " + ((chunkZ << 4) + z));
            }
        }
    }

    @Test
    void spotsCanBeStoodOn()
    {
        var failed = new TreeMap<String, Integer>();
        var counted = new TreeMap<String, Integer>();
        for (long seed : SEEDS)
        {
            var region = new PalatineRegion(seed);
            for (var node : nodes())
            {
                var plan = PalatinePlans.get(seed, node);
                assertFalse(plan.spots.isEmpty(), "no spots at " + node);
                for (var spot : plan.spots)
                {
                    boolean stands = region.canStand(spot.x(), spot.y(), spot.z());
                    if (FLIGHT_TOPS.contains(spot.kindOf()))
                        assertTrue(stands, "can't stand at " + spot + " on " + region.get(spot.x(), spot.y() - 1, spot.z()) + " in " + node + " of seed " + seed);
                    if (!FLOORS.contains(spot.kindOf()))
                        continue;
                    counted.merge(spot.kindOf(), 1, Integer::sum);
                    if (!stands)
                        failed.merge(spot.kindOf(), 1, Integer::sum);
                }
            }
        }
        int all = counted.values().stream().mapToInt(Integer::intValue).sum();
        int bad = failed.values().stream().mapToInt(Integer::intValue).sum();
        System.out.println("Spots one can't stand on, of each kind: " + failed + " of " + counted);
        assertTrue(bad <= all * 0.1, bad + " of " + all + " floor spots can't be stood on: " + failed);
    }

    @Test
    void stairsClimbOneBlockAStepWithHeadroom()
    {
        for (long seed : SEEDS)
        {
            var region = new PalatineRegion(seed);
            for (var node : nodes())
            {
                for (var flight : PalatinePlans.get(seed, node).flights)
                    checkFlight(region, flight, node);
            }
        }
    }

    private static void checkFlight(PalatineRegion region, CellPlan.Flight flight, NodePos node)
    {
        for (int across = 0; across < flight.width(); across++)
        {
            int beforeX = flight.treadX(-1, across);
            int beforeZ = flight.treadZ(-1, across);
            assertTrue(region.canStand(beforeX, flight.y(), beforeZ), "no floor at the foot of " + flight + " in " + node + ": " + region.get(beforeX, flight.y() - 1, beforeZ));
            for (int tread = 0; tread < flight.rise(); tread++)
            {
                int x = flight.treadX(tread, across);
                int z = flight.treadZ(tread, across);
                int y = flight.y() + tread;
                assertTrue(region.get(x, y, z).isStair(), "tread " + tread + " of " + flight + " is " + region.get(x, y, z));
                int clear = tread == flight.rise() - 1 ? 2 : 3;
                for (int above = 1; above <= clear; above++)
                    assertTrue(region.isAir(x, y + above, z), "tread " + tread + " of " + flight + " has " + region.get(x, y + above, z) + " " + above + " over it");
            }
            // Straight on from the top tread, level with it, stands a floor: the deck it climbs to, or a landing beside that deck
            int pastX = flight.treadX(flight.rise(), across);
            int pastZ = flight.treadZ(flight.rise(), across);
            assertTrue(region.canStand(pastX, flight.y() + flight.rise(), pastZ), "no floor past the top of " + flight + " in " + node + ": "
                    + region.get(pastX, flight.y() + flight.rise() - 1, pastZ));
        }
    }

    /** Nearly every floor round the middle can be walked to from a floor near it, cells and regions crossed on the way. */
    @Test
    void theFloorsAreWalkedTo()
    {
        long seed = SEEDS[0];
        var region = new PalatineRegion(seed);
        int min = -WALK_SIZE / 2;
        var start = nodes().stream().flatMap(node -> PalatinePlans.get(seed, node).spots.stream())
                .filter(spot -> FLOORS.contains(spot.kindOf()) && region.canStand(spot.x(), spot.y(), spot.z()))
                .min(java.util.Comparator.comparingDouble(spot -> Math.hypot(spot.x(), spot.z()))).orElseThrow();
        var walker = new PalatineWalker(region, min - WALK_MARGIN, min - WALK_MARGIN, min + WALK_SIZE - 1 + WALK_MARGIN, min + WALK_SIZE - 1 + WALK_MARGIN)
                .walkFrom(start.x(), start.y(), start.z());
        var random = new Random(7);
        int floors = 0;
        int reached = 0;
        var unreached = new ArrayList<String>();
        for (int sample = 0; sample < 2000; sample++)
        {
            int x = min + random.nextInt(WALK_SIZE);
            int z = min + random.nextInt(WALK_SIZE);
            for (int y = Palatine.ABYSS_TOP; y < Palatine.MAX_Y; y++)
            {
                if (!floor(region.get(x, y - 1, z)) || !region.canStand(x, y, z))
                    continue;
                floors++;
                if (walker.reached(x, y, z))
                    reached++;
                else if (unreached.size() < 12)
                    unreached.add(x + " " + y + " " + z);
            }
        }
        System.out.printf("%d of %d sampled floor reached on foot from %s%n", reached, floors, start);
        assertTrue(floors > 500, "only " + floors + " floor sampled");
        assertTrue(reached >= floors * 0.97, reached + " of " + floors + " sampled floor reached from " + start + ", not " + unreached);
    }

    /** A deck's top, bare or laid in mosaic. */
    private static boolean floor(PalatineMaterial material)
    {
        return material == PalatineMaterial.DECK || material == PalatineMaterial.MOSAIC_SLATE || material == PalatineMaterial.MOSAIC_GREEN;
    }
}
