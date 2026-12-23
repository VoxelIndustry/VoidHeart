package net.voxelindustry.voidheart.common.world.palatine;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ReliquaryTest
{
    private static final long[] SEEDS = { 1234L, 77L, -9001L };
    /** The cells searched round the middle, this many each way. */
    private static final int CELLS = 3;

    private record Found(NodePos node, CellPlan.Spot spot, CellPlan.Flight flight)
    {
    }

    /** Every reliquary laid in the cells round the middle, by the spot on its dais and the flight up to it. */
    private static List<Found> reliquaries(long seed)
    {
        var found = new ArrayList<Found>();
        for (int j = -CELLS; j <= CELLS; j++)
        {
            for (int i = -CELLS; i <= CELLS; i++)
            {
                var node = new NodePos(i, j);
                var plan = PalatinePlans.get(seed, node);
                for (var spot : plan.spots)
                {
                    if (!spot.kindOf().equals("reliquary"))
                        continue;
                    // Its flight climbs to the row before the spot, the dais's top straight on past its last tread
                    var flight = plan.flights.stream().filter(f -> f.rise() == Reliquary.STEPS && f.width() == 2 * Reliquary.HALF + 1
                            && f.y() + Reliquary.STEPS == spot.y()
                            && Math.abs(f.treadX(Reliquary.STEPS, Reliquary.HALF) - spot.x()) + Math.abs(f.treadZ(Reliquary.STEPS, Reliquary.HALF) - spot.z()) <= 1)
                            .findFirst().orElse(null);
                    found.add(new Found(node, spot, flight));
                }
            }
        }
        return found;
    }

    @Test
    void standInBaysWithTheirStepsCaseAndNiche()
    {
        int all = 0;
        for (long seed : SEEDS)
        {
            var region = new PalatineRegion(seed);
            var found = reliquaries(seed);
            int cells = (2 * CELLS + 1) * (2 * CELLS + 1);
            System.out.printf("Seed %d: %d reliquaries over %d cells%n", seed, found.size(), cells);
            all += found.size();
            for (var reliquary : found)
            {
                var spot = reliquary.spot();
                String where = "the reliquary at " + spot + " in " + reliquary.node();
                assertThat(reliquary.flight()).as("the flight up " + where).isNotNull();
                assertThat(region.canStand(spot.x(), spot.y(), spot.z())).as("standing on the dais of " + where).isTrue();
                var flight = reliquary.flight();
                // Toward the back wall from the spot: the plinth, the case on it, then the niche with its socket
                int dx = flight.dx();
                int dz = flight.dz();
                assertThat(region.get(spot.x() + 2 * dx, spot.y(), spot.z() + 2 * dz)).as("the plinth of " + where).isEqualTo(PalatineMaterial.METAL);
                assertThat(region.get(spot.x() + 3 * dx, spot.y() + 1, spot.z() + 3 * dz)).as("the case of " + where).isEqualTo(PalatineMaterial.GLASS);
                int back = Reliquary.DAIS - 1;
                int nicheX = spot.x() + (back + 1) * dx;
                int nicheZ = spot.z() + (back + 1) * dz;
                for (int y = spot.y(); y < spot.y() + Reliquary.NICHE_HIGH; y++)
                    assertThat(region.isAir(nicheX, y, nicheZ)).as("the niche of " + where + " at height " + (y - spot.y())).isTrue();
                assertThat(region.get(spot.x() + (back + Reliquary.NICHE_DEEP + 1) * dx, spot.y() + 4, spot.z() + (back + Reliquary.NICHE_DEEP + 1) * dz))
                        .as("the socket of " + where).isEqualTo(PalatineMaterial.SOCKET);
                int caseX = spot.x() + 3 * dx;
                int caseZ = spot.z() + 3 * dz;
                var site = PalatinePlans.get(seed, NodePos.containing(caseX, caseZ)).reliquaries.stream().filter(s -> s.x() == caseX && s.z() == caseZ).findFirst().orElse(null);
                assertThat(site).as("the site of " + where).isEqualTo(new Reliquary.Site(caseX, spot.y() + 1, caseZ, -dx, -dz));
                assertThat(region.get(site.socketX(), site.socketY(), site.socketZ())).as("the socket of the site of " + where).isEqualTo(PalatineMaterial.SOCKET);
                assertThat(site.holds(spot.x() + 2 * dx, spot.y(), spot.z() + 2 * dz) && site.holds(site.socketX(), site.socketY(), site.socketZ())).as("the plinth and socket of " + where).isTrue();
                assertThat(site.holds(spot.x(), spot.y() - 1, spot.z())).as("the dais of " + where).isFalse();
                assertThat(site.floor()).as("the floor of " + where).isEqualTo(flight.y());
                // Its steps climb a block a step with room over them, from the bay's floor to the dais
                for (int across = 0; across < flight.width(); across++)
                {
                    assertThat(region.canStand(flight.treadX(-1, across), flight.y(), flight.treadZ(-1, across))).as("the foot of the steps of " + where).isTrue();
                    for (int tread = 0; tread < flight.rise(); tread++)
                    {
                        int x = flight.treadX(tread, across);
                        int z = flight.treadZ(tread, across);
                        assertThat(region.get(x, flight.y() + tread, z).isStair()).as("tread %d of %s", tread, where).isTrue();
                        int clear = tread == flight.rise() - 1 ? 2 : 3;
                        for (int above = 1; above <= clear; above++)
                            assertThat(region.isAir(x, flight.y() + tread + above, z)).as("over tread %d of %s", tread, where).isTrue();
                    }
                    assertThat(region.canStand(flight.treadX(flight.rise(), across), flight.y() + flight.rise(), flight.treadZ(flight.rise(), across)))
                            .as("past the top of the steps of " + where).isTrue();
                }
            }
        }
        assertThat(all).as("reliquaries over every seed").isGreaterThanOrEqualTo(SEEDS.length);
    }

    @Test
    void aWiderContextLaysTheSame()
    {
        for (long seed : SEEDS)
        {
            for (var reliquary : reliquaries(seed).stream().limit(2).toList())
            {
                var node = reliquary.node();
                var cell = VolumePlan.cell(seed, node);
                var wider = VolumePlan.cell(seed, node, VolumePlan.CONTEXT + 384);
                assertThat(cell.spots).as("spots of %s", node).isEqualTo(wider.spots);
                assertThat(cell.flights).as("flights of %s", node).isEqualTo(wider.flights);
                assertThat(cell.boxes).as("boxes of %s", node).isEqualTo(wider.boxes);
            }
        }
    }
}
