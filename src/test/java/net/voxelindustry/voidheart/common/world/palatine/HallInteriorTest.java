package net.voxelindustry.voidheart.common.world.palatine;

import net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Volume;
import net.voxelindustry.voidheart.common.world.palatine.VolumePlan.Fate;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class HallInteriorTest
{
    private static final long[] SEEDS = { 1234L, 77L, -9001L };
    /** The area searched round the middle, this far each way, and further for the courts, which are fewer. */
    private static final int REACH = 640;
    private static final int COURT_REACH = 1280;
    /** The least share of the halls drawn to hold an interior that find room for it. */
    private static final double FILLED = 0.9;
    /** The least share of the courts drawn to hold the seat that find room for it. */
    private static final double SEATED = 0.6;
    private static final List<HallInterior.Kind> KINDS = List.of(HallInterior.Kind.CARCERI, HallInterior.Kind.HYPOSTYLE, HallInterior.Kind.AUDIENCE,
            HallInterior.Kind.WEIGHING, HallInterior.Kind.LAMPADARIUM, HallInterior.Kind.SLEEPERS, HallInterior.Kind.STELES, HallInterior.Kind.STAND, HallInterior.Kind.SKIRMISH);

    /** The halls or courts scattered round the middle drawn to hold an interior of this kind. */
    private static List<Volume> halls(long seed, HallInterior.Kind kind)
    {
        var halls = new ArrayList<Volume>();
        int reach = kind == HallInterior.Kind.AUDIENCE || kind == HallInterior.Kind.STELES || kind == HallInterior.Kind.STAND ? COURT_REACH : REACH;
        for (var v : PalatineVolumes.scatter(seed, -reach, -reach, reach, reach).volumes())
        {
            if (HallInterior.kindOf(seed, v) == kind)
                halls.add(v);
        }
        return halls;
    }

    @Test
    void mostHallsFindRoomForTheirInterior()
    {
        Map<HallInterior.Kind, int[]> counts = new EnumMap<>(HallInterior.Kind.class);
        for (long seed : SEEDS)
        {
            for (var kind : KINDS)
            {
                for (var hall : halls(seed, kind))
                {
                    var count = counts.computeIfAbsent(kind, key -> new int[2]);
                    count[1]++;
                    if (HallInterior.of(seed, hall, null) != null)
                        count[0]++;
                }
            }
        }
        counts.forEach((kind, count) -> System.out.printf("%d of %d %s halls filled%n", count[0], count[1], kind));
        assertThat(counts).containsKeys(KINDS.toArray(HallInterior.Kind[]::new));
        int filled = 0;
        int drawn = 0;
        for (var kind : List.of(HallInterior.Kind.CARCERI, HallInterior.Kind.HYPOSTYLE))
        {
            filled += counts.get(kind)[0];
            drawn += counts.get(kind)[1];
        }
        assertThat(filled).as("halls filled of %d", drawn).isGreaterThanOrEqualTo((int) Math.ceil(drawn * FILLED));
        var seated = counts.get(HallInterior.Kind.AUDIENCE);
        assertThat(seated[0]).as("courts seated of %d", seated[1]).isGreaterThanOrEqualTo((int) Math.ceil(seated[1] * SEATED));
    }

    @Test
    void reachEveryTier()
    {
        for (long seed : SEEDS)
        {
            for (var kind : KINDS)
            {
                if (!kind.ledges())
                    continue;
                for (var hall : halls(seed, kind))
                {
                    var interior = HallInterior.of(seed, hall, null);
                    if (interior == null)
                        continue;
                    var site = HallInterior.Site.of(HallInterior.around(seed, hall), hall);
                    assertThat(site).isNotNull();
                    assertThat(interior.joined).as("%s at %d %d", kind, hall.centreX(), hall.centreZ()).containsAll(site.tiers.values());
                    assertThat(interior.flights).as("%s at %d %d", kind, hall.centreX(), hall.centreZ()).isNotEmpty();
                }
            }
        }
    }

    /** A region's plan and the plan round a hall alone lay the same interior in it, so deciding and laying agree. */
    @Test
    void areTheSameWhateverPlanTheyAreWorkedOutIn()
    {
        for (long seed : SEEDS)
        {
            var field = PalatineVolumes.scatter(seed, -REACH, -REACH, REACH, REACH);
            var whole = new VolumePlan(seed, false, -REACH, -REACH, REACH, REACH, VolumePlan.settle(field, v -> Fate.KEPT), field.lightwells(), field.rifts());
            whole.prepare();
            int compared = 0;
            for (var kind : KINDS)
            {
                for (var hall : halls(seed, kind))
                {
                    if (!whole.covers(hall, HallInterior.MARGIN))
                        continue;
                    // Not through the cache, which the tests running beside this one fill with the same halls
                    var inWhole = HallInterior.work(seed, hall, whole);
                    var alone = HallInterior.work(seed, hall, null);
                    String name = kind + " at " + hall.centreX() + " " + hall.centreZ();
                    if (inWhole == null || alone == null)
                    {
                        assertThat(inWhole).as(name).isNull();
                        assertThat(alone).as(name).isNull();
                        continue;
                    }
                    assertThat(inWhole.solid).as(name).isEqualTo(alone.solid);
                    assertThat(inWhole.decks).as(name).isEqualTo(alone.decks);
                    assertThat(inWhole.detail).as(name).isEqualTo(alone.detail);
                    assertThat(inWhole.flights).as(name).isEqualTo(alone.flights);
                    assertThat(inWhole.spots).as(name).isEqualTo(alone.spots);
                    assertThat(inWhole.joined).as(name).isEqualTo(alone.joined);
                    assertThat(inWhole.wrecks).as(name).isEqualTo(alone.wrecks);
                    assertThat(inWhole.ruins).as(name).isEqualTo(alone.ruins);
                    compared++;
                }
            }
            assertThat(compared).as("interiors compared for seed %d", seed).isPositive();
        }
    }

    /** The seat's flight climbs its dais a block a step with headroom, one stands before the seat at its top, and sockets line it. */
    @Test
    void theSeatIsClimbedAndStoodBefore()
    {
        int seated = 0;
        for (long seed : SEEDS)
        {
            var region = new PalatineRegion(seed);
            for (var court : halls(seed, HallInterior.Kind.AUDIENCE))
            {
                var audience = HallInterior.of(seed, court, null);
                if (audience == null || PalatineReach.fate(seed, court) == Fate.LEFT_OUT)
                    continue;
                String name = "the seat in the court at " + court.centreX() + " " + court.centreZ() + " of seed " + seed;
                var seat = audience.spots.stream().filter(spot -> spot.kindOf().equals("seat")).findFirst().orElseThrow();
                assertThat(region.canStand(seat.x(), seat.y(), seat.z())).as("standing before " + name + " at " + seat).isTrue();
                assertThat(audience.flights).as(name).hasSize(1);
                var stair = audience.flights.getFirst();
                var way = stair.way();
                for (int across = way.strip(); across < way.strip() + HallWays.WIDTH; across++)
                {
                    int before = way.foot() - way.sense();
                    assertThat(region.canStand(way.axis() == PalatineVolumes.X ? before : across, stair.y0(), way.axis() == PalatineVolumes.X ? across : before))
                            .as("the foot of the flight up " + name).isTrue();
                    for (int tread = 0; tread < stair.rise(); tread++)
                    {
                        int along = way.foot() + way.sense() * tread;
                        int x = way.axis() == PalatineVolumes.X ? along : across;
                        int z = way.axis() == PalatineVolumes.X ? across : along;
                        int y = stair.y0() + tread;
                        assertThat(region.get(x, y, z).isStair()).as("tread %d up %s", tread, name).isTrue();
                        for (int above = 1; above <= (tread == stair.rise() - 1 ? 2 : 3); above++)
                            assertThat(region.isAir(x, y + above, z)).as("room over tread %d up %s", tread, name).isTrue();
                    }
                }
                int x0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE, y1 = Integer.MIN_VALUE;
                for (var box : audience.solid)
                {
                    x0 = Math.min(x0, box.minX());
                    z0 = Math.min(z0, box.minZ());
                    x1 = Math.max(x1, box.maxX());
                    z1 = Math.max(z1, box.maxZ());
                    y1 = Math.max(y1, box.maxY());
                }
                int sockets = 0;
                for (int x = x0; x <= x1; x++)
                {
                    for (int z = z0; z <= z1; z++)
                    {
                        for (int y = court.y0(); y <= y1; y++)
                        {
                            if (region.get(x, y, z) == PalatineMaterial.SOCKET)
                                sockets++;
                        }
                    }
                }
                assertThat(sockets).as("sockets round " + name).isGreaterThanOrEqualTo(20);
                seated++;
            }
        }
        assertThat(seated).as("seats climbed").isPositive();
    }
}
