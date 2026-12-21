package net.voxelindustry.voidheart.common.world.palatine;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PalatinePlanTest
{
    private static final long[] SEEDS = { 1234L, 77L, -9001L };
    private static final int NODES = 10;

    private static List<NodePos> nodes(NodeKind kind, int count)
    {
        var nodes = new ArrayList<NodePos>();
        for (int i = 0; nodes.size() < count; i++)
        {
            var node = new NodePos(i % 7 - 3, i / 7 - 3);
            if (NodeKind.at(node) == kind)
                nodes.add(node);
        }
        return nodes;
    }

    @Test
    void everyKindIsCommon()
    {
        var counts = new java.util.EnumMap<NodeKind, Integer>(NodeKind.class);
        for (int i = -20; i < 20; i++)
        {
            for (int j = -20; j < 20; j++)
                counts.merge(NodeKind.at(new NodePos(i, j)), 1, Integer::sum);
        }
        assertTrue(counts.getOrDefault(NodeKind.WELL, 0) > 1600 * 0.28 && counts.get(NodeKind.WELL) < 1600 * 0.40, "wells " + counts);
        assertTrue(counts.getOrDefault(NodeKind.NAVE, 0) > 1600 * 0.26 && counts.get(NodeKind.NAVE) < 1600 * 0.38, "naves " + counts);
        assertTrue(counts.getOrDefault(NodeKind.CARCERI, 0) > 1600 * 0.12 && counts.get(NodeKind.CARCERI) < 1600 * 0.22, "carceri " + counts);
        assertTrue(counts.getOrDefault(NodeKind.HYPOSTYLE, 0) > 1600 * 0.12 && counts.get(NodeKind.HYPOSTYLE) < 1600 * 0.22, "hypostyles " + counts);
        assertTrue(counts.getOrDefault(NodeKind.AUDIENCE, 0) > 1600 * 0.02 && counts.get(NodeKind.AUDIENCE) < 1600 * 0.07, "audiences " + counts);
    }

    @Test
    void plansRepeat()
    {
        var node = new NodePos(2, -1);
        var first = CellPlanner.plan(1234L, node);
        var second = CellPlanner.plan(1234L, node);
        assertEquals(first.boxes, second.boxes);
        assertEquals(first.spots, second.spots);
    }

    @Test
    void eachBlockReadsAsItIsPainted()
    {
        var random = new Random(5);
        var column = new byte[16 * 16 * Palatine.HEIGHT];
        for (int sample = 0; sample < 24; sample++)
        {
            int chunkX = random.nextInt(80) - 40;
            int chunkZ = random.nextInt(80) - 40;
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
    void everyLaneKeepsItsWallsInItsBand()
    {
        for (long seed : SEEDS)
        {
            for (int line = -10; line < 10; line++)
            {
                for (var axis : Lane.Axis.values())
                {
                    var lanes = Lanes.of(seed, axis, line);
                    assertFalse(lanes.isEmpty());
                    assertTrue(Lanes.reach(lanes) <= Palatine.BAND, "reach " + Lanes.reach(lanes));
                }
            }
        }
    }

    @Test
    void spotsCanBeStoodOn()
    {
        for (long seed : SEEDS)
        {
            var region = new PalatineRegion(seed);
            for (var kind : NodeKind.values())
            {
                for (var node : nodes(kind, NODES))
                {
                    var plan = PalatinePlans.get(seed, node);
                    assertFalse(plan.spots.isEmpty(), "no spots at " + node);
                    for (var spot : plan.spots)
                        assertTrue(region.canStand(spot.x(), spot.y(), spot.z()), "can't stand at " + spot + " on " + region.get(spot.x(), spot.y() - 1, spot.z()) + " in " + node);
                }
            }
        }
    }

    @Test
    void stairsClimbOneBlockAStepWithHeadroom()
    {
        for (long seed : SEEDS)
        {
            var region = new PalatineRegion(seed);
            for (var kind : NodeKind.values())
            {
                for (var node : nodes(kind, NODES))
                {
                    for (var flight : PalatinePlans.get(seed, node).flights)
                        checkFlight(region, flight, node);
                }
            }
        }
    }

    private static void checkFlight(PalatineRegion region, CellPlan.Flight flight, NodePos node)
    {
        for (int across = 0; across < flight.width(); across++)
        {
            int beforeX = flight.treadX(-1, across);
            int beforeZ = flight.treadZ(-1, across);
            if (!inCell(node, beforeX, beforeZ) || !inCell(node, flight.treadX(flight.rise(), across), flight.treadZ(flight.rise(), across)))
                continue;
            assertTrue(region.canStand(beforeX, flight.y(), beforeZ), "no floor at the foot of " + flight + " in " + node);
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
            int topX = flight.treadX(flight.rise(), across);
            int topZ = flight.treadZ(flight.rise(), across);
            assertTrue(region.canStand(topX, flight.y() + flight.rise(), topZ), "no floor at the head of " + flight + " in " + node + ": " + region.get(topX, flight.y() + flight.rise() - 1, topZ));
        }
    }

    private static boolean inCell(NodePos node, int x, int z)
    {
        return x >= node.minX() && x <= node.maxX() && z >= node.minZ() && z <= node.maxZ();
    }

    @Test
    void wellsJoinEveryLevelAndMouth()
    {
        for (long seed : SEEDS)
        {
            var region = new PalatineRegion(seed);
            for (var node : nodes(NodeKind.WELL, NODES))
            {
                var plan = PalatinePlans.get(seed, node);
                var start = plan.spots.stream().filter(spot -> spot.kindOf().equals("terrace")).findFirst().orElseThrow();
                var walker = new PalatineWalker(region, node.minX(), node.minZ(), node.maxX(), node.maxZ()).walkFrom(start.x(), start.y(), start.z());
                for (var spot : plan.spots)
                {
                    if (spot.kindOf().equals("terrace") || spot.kindOf().equals("mouth"))
                        assertTrue(walker.reached(spot.x(), spot.y(), spot.z()), "from " + start + " never reached " + spot + " in " + node + " of seed " + seed);
                }
            }
        }
    }

    @Test
    void carceriJoinEveryMouthLandingAndTheFloor()
    {
        for (long seed : SEEDS)
        {
            var region = new PalatineRegion(seed);
            for (var node : nodes(NodeKind.CARCERI, NODES))
            {
                var plan = PalatinePlans.get(seed, node);
                var start = plan.spots.stream().filter(spot -> spot.kindOf().equals("mouth")).findFirst().orElseThrow();
                var walker = new PalatineWalker(region, node.minX(), node.minZ(), node.maxX(), node.maxZ()).walkFrom(start.x(), start.y(), start.z());
                for (var spot : plan.spots)
                {
                    if (spot.kindOf().equals("mouth") || spot.kindOf().equals("landing") || spot.kindOf().equals("floor"))
                        assertTrue(walker.reached(spot.x(), spot.y(), spot.z()), "from " + start + " never reached " + spot + " in " + node + " of seed " + seed);
                }
            }
        }
    }

    @Test
    void carceriFlightsCross()
    {
        for (long seed : SEEDS)
        {
            for (var node : nodes(NodeKind.CARCERI, NODES))
            {
                var plan = PalatinePlans.get(seed, node);
                boolean alongX = plan.flights.stream().anyMatch(flight -> flight.dx() != 0 && inVault(node, flight));
                boolean alongZ = plan.flights.stream().anyMatch(flight -> flight.dz() != 0 && inVault(node, flight));
                long flights = plan.flights.stream().filter(flight -> inVault(node, flight)).count();
                assertTrue(alongX && alongZ && flights >= 16, "only " + flights + " flights in the vault at " + node + " of seed " + seed);
            }
        }
    }

    private static boolean inVault(NodePos node, CellPlan.Flight flight)
    {
        return Math.abs(flight.x() - node.centreX()) <= Carceri.RADIUS && Math.abs(flight.z() - node.centreZ()) <= Carceri.RADIUS;
    }

    @Test
    void hypostylesJoinEveryMouthAndDeck()
    {
        for (long seed : SEEDS)
        {
            var region = new PalatineRegion(seed);
            for (var node : nodes(NodeKind.HYPOSTYLE, NODES))
            {
                var plan = PalatinePlans.get(seed, node);
                var start = plan.spots.stream().filter(spot -> spot.kindOf().equals("mouth")).findFirst().orElseThrow();
                var walker = new PalatineWalker(region, node.minX(), node.minZ(), node.maxX(), node.maxZ()).walkFrom(start.x(), start.y(), start.z());
                for (var spot : plan.spots)
                {
                    if (spot.kindOf().equals("mouth") || spot.kindOf().equals("deck"))
                        assertTrue(walker.reached(spot.x(), spot.y(), spot.z()), "from " + start + " never reached " + spot + " in " + node + " of seed " + seed);
                }
            }
        }
    }

    @Test
    void audiencesJoinEveryMouthTierAndTheSeat()
    {
        for (long seed : SEEDS)
        {
            var region = new PalatineRegion(seed);
            for (var node : nodes(NodeKind.AUDIENCE, NODES / 2))
            {
                var plan = PalatinePlans.get(seed, node);
                var start = plan.spots.stream().filter(spot -> spot.kindOf().equals("mouth")).findFirst().orElseThrow();
                var walker = new PalatineWalker(region, node.minX(), node.minZ(), node.maxX(), node.maxZ()).walkFrom(start.x(), start.y(), start.z());
                assertTrue(plan.spots.stream().anyMatch(spot -> spot.kindOf().equals("seat")), "no seat in " + node + " of seed " + seed);
                for (var spot : plan.spots)
                {
                    if (spot.kindOf().equals("mouth") || spot.kindOf().equals("tier") || spot.kindOf().equals("floor") || spot.kindOf().equals("seat"))
                        assertTrue(walker.reached(spot.x(), spot.y(), spot.z()), "from " + start + " never reached " + spot + " in " + node + " of seed " + seed);
                }
            }
        }
    }

    @Test
    void anAudienceIsTheLargestVolume()
    {
        for (var kind : List.of(NodeKind.WELL, NodeKind.CARCERI, NodeKind.HYPOSTYLE))
        {
            for (var node : nodes(kind, NODES))
            {
                var plan = PalatinePlans.get(SEEDS[0], node);
                long air = plan.boxes.stream().filter(box -> box.material() == PalatineMaterial.AIR && box.mode() == PlanBox.SET).mapToLong(PalatinePlanTest::volume).max().orElse(0);
                var audience = PalatinePlans.get(SEEDS[0], nodes(NodeKind.AUDIENCE, 1).getFirst());
                long hall = audience.boxes.stream().filter(box -> box.material() == PalatineMaterial.AIR && box.mode() == PlanBox.SET).mapToLong(PalatinePlanTest::volume).max().orElse(0);
                assertTrue(hall > air, "a " + kind + " at " + node + " holds " + air + " blocks of air in one box, the Audience " + hall);
            }
        }
    }

    @Test
    void hypostyleDecksStepBetweenTheColumns()
    {
        for (long seed : SEEDS)
        {
            for (var node : nodes(NodeKind.HYPOSTYLE, NODES))
            {
                var plan = PalatinePlans.get(seed, node);
                long levels = plan.spots.stream().filter(spot -> spot.kindOf().equals("deck")).mapToInt(CellPlan.Spot::y).distinct().count();
                boolean alongX = plan.flights.stream().anyMatch(flight -> flight.dx() != 0 && inHall(node, flight));
                boolean alongZ = plan.flights.stream().anyMatch(flight -> flight.dz() != 0 && inHall(node, flight));
                long flights = plan.flights.stream().filter(flight -> inHall(node, flight)).count();
                assertTrue(levels >= 4, "decks on only " + levels + " levels at " + node + " of seed " + seed);
                assertTrue(alongX && alongZ && flights >= 8, "only " + flights + " flights in the hall at " + node + " of seed " + seed);
            }
        }
    }

    private static long volume(PlanBox box)
    {
        return (long) (box.maxX() - box.minX() + 1) * (box.maxY() - box.minY() + 1) * (box.maxZ() - box.minZ() + 1);
    }

    private static boolean inHall(NodePos node, CellPlan.Flight flight)
    {
        return Math.abs(flight.x() - node.centreX()) <= Hypostyle.RADIUS && Math.abs(flight.z() - node.centreZ()) <= Hypostyle.RADIUS;
    }

    @Test
    void galleriesRunOnIntoTheNextCells()
    {
        for (long seed : SEEDS)
        {
            var region = new PalatineRegion(seed);
            for (var kind : NodeKind.values())
            {
                var node = nodes(kind, 1).getFirst();
                for (var lane : Lanes.of(seed, Lane.Axis.X, node.j()))
                {
                    var plan = PalatinePlans.get(seed, node);
                    var start = plan.spots.stream().filter(spot -> spot.kindOf().equals("gallery") && spot.z() == lane.middle()).findFirst().orElseThrow();
                    var walker = new PalatineWalker(region, node.minX() - Palatine.PITCH, node.minZ(), node.maxX() + Palatine.PITCH, node.maxZ()).walkFrom(start.x(), start.y(), start.z());
                    for (int side : new int[] { -1, 1 })
                    {
                        var next = PalatinePlans.get(seed, node.offset(side, 0));
                        boolean reached = next.spots.stream().anyMatch(spot -> spot.z() == lane.middle() && walker.reached(spot.x(), spot.y(), spot.z()));
                        assertTrue(reached, "lane " + lane + " from " + start + " never reaches the cell at " + node.offset(side, 0));
                    }
                }
            }
        }
    }
}
