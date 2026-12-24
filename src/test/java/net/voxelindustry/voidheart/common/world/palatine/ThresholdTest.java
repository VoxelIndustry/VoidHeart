package net.voxelindustry.voidheart.common.world.palatine;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.X;
import static org.assertj.core.api.Assertions.assertThat;

class ThresholdTest
{
    private static final long[] KEYS = { 1234L, 77L, -9001L };
    private static final int AROUND = 9000;
    private static final int CHECKED = 3;
    private static final double EYE = 1.62;

    private static List<Threshold> standing(long key)
    {
        return Threshold.near(key, -AROUND, -AROUND, AROUND, AROUND).stream()
                .filter(threshold -> Math.abs(threshold.hall().centreX()) < AROUND && Math.abs(threshold.hall().centreZ()) < AROUND && threshold.stands(key)).toList();
    }

    /** From the dais the Seat lies open from over its lap to its crown, but for a block or two, and the road runs on in plain sight. */
    @Test
    void framesTheSeatAndTheRoad()
    {
        for (long key : KEYS)
        {
            var region = new PalatineRegion(key);
            long drawn = Threshold.near(key, -AROUND, -AROUND, AROUND, AROUND).stream()
                    .filter(threshold -> Math.abs(threshold.hall().centreX()) < AROUND && Math.abs(threshold.hall().centreZ()) < AROUND).count();
            var standing = standing(key);
            System.out.printf("Key %d: %d thresholds, %d stand%n", key, drawn, standing.size());
            assertThat(standing).as("thresholds of key " + key).isNotEmpty();
            for (var threshold : standing.subList(0, Math.min(CHECKED, standing.size())))
            {
                var spot = threshold.stand();
                String name = "the threshold at " + spot.x() + " " + spot.y() + " " + spot.z() + " of key " + key;
                assertThat(region.canStand(spot.x(), spot.y(), spot.z())).as("standing on the dais of " + name).isTrue();
                double seat = seat(region, threshold);
                double road = road(region, threshold);
                System.out.printf("  %s: road at %d, %d long, Seat %.2f, road %.2f%n", name, threshold.floor(),
                        threshold.processional().along1(threshold.axis()) - threshold.processional().along0(threshold.axis()) + 1, seat, road);
                assertThat(seat).as("how much of the Seat is in sight from " + name).isGreaterThanOrEqualTo(0.9);
                assertThat(road).as("how much of the road is in sight from " + name).isGreaterThanOrEqualTo(0.9);
            }
        }
    }

    /** One walks down from the dais, out of the hall into the halls beyond it, and out through the mouth along the whole road. */
    @Test
    void isWalkedOutOf()
    {
        for (long key : KEYS)
        {
            var region = new PalatineRegion(key);
            for (var threshold : standing(key).stream().limit(CHECKED).toList())
            {
                var spot = threshold.stand();
                String name = "the threshold at " + spot.x() + " " + spot.y() + " " + spot.z() + " of key " + key;
                var hall = threshold.hall();
                int out = 96;
                var walker = new PalatineWalker(region, hall.x0() - out, hall.z0() - out, hall.x1() + out, hall.z1() + out).walkFrom(spot.x(), spot.y(), spot.z());
                int axis = threshold.axis();
                int ways = 0;
                int c0 = hall.across0(axis) - PalatineVolumes.WALL - 2;
                int c1 = hall.across1(axis) + PalatineVolumes.WALL + 2;
                for (int u = hall.along0(axis); u <= hall.along1(axis); u++)
                {
                    for (int c : new int[] { c0, c1 })
                    {
                        if (walker.reached(axis == X ? u : c, threshold.floor(), axis == X ? c : u))
                            ways++;
                    }
                }
                int back = threshold.along(-PalatineVolumes.WALL - 2);
                for (int c = hall.across0(axis); c <= hall.across1(axis); c++)
                {
                    if (walker.reached(axis == X ? back : c, threshold.floor(), axis == X ? c : back))
                        ways++;
                }
                int gaps = 0;
                int end = Threshold.DEPTH + 3 * PalatineVolumes.WALL + threshold.processional().along1(axis) - threshold.processional().along0(axis);
                for (int f = Threshold.DAIS_DEPTH + Threshold.DAIS_RISE + 1; f <= end; f++)
                {
                    int u = threshold.along(f);
                    int c = threshold.middle() + 8;
                    int x = axis == X ? u : c;
                    int z = axis == X ? c : u;
                    if (region.canStand(x, threshold.floor(), z))
                        continue;
                    gaps++;
                    System.out.println("    gap at " + x + " " + threshold.floor() + " " + z + ": " + region.get(x, threshold.floor() - 1, z) + " " + region.get(x, threshold.floor(), z) + " " + region.get(x, threshold.floor() + 1, z)
                            + ", spaces " + PalatineVolumes.scatter(key, x, z, x, z).volumes());
                }
                System.out.printf("  %s: %d blocks across its ways out, %d gaps in its road%n", name, ways, gaps);
                assertThat(walker.reached(axis == X ? threshold.along(Threshold.DEPTH + 40) : threshold.middle() + 8, threshold.floor(),
                        axis == X ? threshold.middle() + 8 : threshold.along(Threshold.DEPTH + 40))).as("walking out onto the road of " + name).isTrue();
                assertThat(ways).as("the ways out of " + name).isPositive();
                assertThat(gaps).as("the gaps in the road of " + name).isZero();
            }
        }
    }

    /** What the window it is asked for changes nothing of what is scattered round a threshold. */
    @Test
    void isTheSameWhateverTheWindow()
    {
        for (long key : KEYS)
        {
            var hall = standing(key).getFirst().hall();
            var narrow = PalatineVolumes.scatter(key, hall.x0(), hall.z0(), hall.x1(), hall.z1());
            var wide = PalatineVolumes.scatter(key, hall.x0() - 1500, hall.z0() - 1500, hall.x1() + 1500, hall.z1() + 1500);
            assertThat(narrow.volumes()).isEqualTo(wide.volumes().stream().filter(v -> v.meets(hall.x0(), hall.z0(), hall.x1(), hall.z1(), 0)).toList());
        }
    }

    private static double seat(PalatineRegion region, Threshold threshold)
    {
        var hidden = new ArrayList<String>();
        int all = 0;
        var spot = threshold.stand();
        for (int up = 75; up <= 320; up += 35)
        {
            for (int across = -60; across <= 60; across += 20)
            {
                all++;
                var hit = cast(region, threshold, spot, PalatineSeat.DISTANCE, across * PalatineSeat.UNIT, up * PalatineSeat.UNIT, PalatineSeat.DISTANCE);
                if (!hit.missed())
                    hidden.add(up + "/" + across + " by " + hit.material() + " at " + (int) hit.distance() + " (" + hit.x() + " " + hit.y() + " " + hit.z() + ")");
            }
        }
        if (!hidden.isEmpty())
            System.out.println("    Seat hidden: " + hidden.subList(0, Math.min(6, hidden.size())));
        return 1 - (double) hidden.size() / all;
    }

    private static double road(PalatineRegion region, Threshold threshold)
    {
        int seen = 0;
        int all = 0;
        var spot = threshold.stand();
        for (int f = Threshold.DEPTH + 16; f < Threshold.DEPTH + 900; f += 32)
        {
            for (int p = -24; p <= 24; p += 12)
            {
                all++;
                var hit = cast(region, threshold, spot, f - Threshold.STAND, p, threshold.floor() - 0.5, 1200);
                if (!hit.missed() && hit.y() == threshold.floor() - 1)
                    seen++;
            }
        }
        return (double) seen / all;
    }

    private static PalatineRays.Hit cast(PalatineRegion region, Threshold threshold, CellPlan.Spot spot, double ahead, double across, double y, double max)
    {
        double a = threshold.sense() * ahead;
        double h = y - spot.y() - EYE;
        double length = Math.sqrt(a * a + across * across + h * h);
        double dx = (threshold.axis() == X ? a : across) / length;
        double dz = (threshold.axis() == X ? across : a) / length;
        return PalatineRays.cast(region, spot.x() + 0.5, spot.y() + EYE, spot.z() + 0.5, dx, h / length, dz, max);
    }
}
