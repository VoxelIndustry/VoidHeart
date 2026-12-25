package net.voxelindustry.voidheart.common.world.palatine;

import net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Volume;
import net.voxelindustry.voidheart.common.world.palatine.VolumePlan.Fate;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DescentTest
{
    private static final long[] SEEDS = { 1234L, 77L, -9001L };
    private static final int REACH = 2048;

    private static List<Volume> wells(long seed)
    {
        var wells = new ArrayList<Volume>();
        for (var v : PalatineVolumes.scatter(seed, -REACH, -REACH, REACH, REACH).volumes())
        {
            if (HallInterior.kindOf(seed, v) == HallInterior.Kind.DESCENT)
                wells.add(v);
        }
        return wells;
    }

    /**
     * Its runs climb back up a block a step with room over each tread, from a landing at each foot onto one at each top, the first onto the lowest tier,
     * the last from a landing at the abyss's top with a door in the wall behind it, a socket over that; and a fair share of the wells drawn find room for it.
     */
    @Test
    void windsDownToTheAbyss()
    {
        int drawn = 0;
        int placed = 0;
        int walked = 0;
        for (long seed : SEEDS)
        {
            var region = new PalatineRegion(seed);
            for (var well : wells(seed))
            {
                drawn++;
                var descent = HallInterior.of(seed, well, null);
                if (descent == null)
                    continue;
                placed++;
                if (PalatineReach.fate(seed, well) == Fate.LEFT_OUT)
                    continue;
                String name = "the descent in the well at " + well.centreX() + " " + well.centreZ() + " of seed " + seed;
                assertThat(descent.flights).as(name).isNotEmpty();
                int lowest = Integer.MAX_VALUE;
                int highest = Integer.MIN_VALUE;
                for (var stair : descent.flights)
                {
                    var way = stair.way();
                    lowest = Math.min(lowest, stair.y0());
                    highest = Math.max(highest, stair.y0() + stair.rise());
                    for (int across = way.strip(); across < way.strip() + HallWays.WIDTH; across++)
                    {
                        int before = way.foot() - way.sense();
                        assertThat(region.canStand(x(way, before, across), stair.y0(), z(way, before, across))).as("the foot of a run of " + name).isTrue();
                        for (int tread = 0; tread < stair.rise(); tread++)
                        {
                            int along = way.foot() + way.sense() * tread;
                            int y = stair.y0() + tread;
                            assertThat(region.get(x(way, along, across), y, z(way, along, across)).isStair()).as("tread %d of a run of %s", tread, name).isTrue();
                            for (int above = 1; above <= (tread == stair.rise() - 1 ? 2 : 3); above++)
                                assertThat(region.isAir(x(way, along, across), y + above, z(way, along, across))).as("room over tread %d of %s", tread, name).isTrue();
                        }
                        int land = way.foot() + way.sense() * stair.rise();
                        assertThat(region.canStand(x(way, land, across), stair.y0() + stair.rise(), z(way, land, across))).as("the landing over a run of " + name).isTrue();
                    }
                }
                assertThat(lowest).as("the foot of " + name).isEqualTo(Palatine.ABYSS_TOP);
                assertThat(highest).as("the head of " + name).isEqualTo(region.seed() == seed ? highestTier(seed, well) : highest);
                var end = descent.spots.stream().filter(spot -> spot.kindOf().equals("descent")).findFirst().orElseThrow();
                assertThat(region.canStand(end.x(), end.y(), end.z())).as("the last landing of " + name).isTrue();
                int sockets = 0;
                int dark = 0;
                for (int x = end.x() - 8; x <= end.x() + 8; x++)
                {
                    for (int z = end.z() - 8; z <= end.z() + 8; z++)
                    {
                        if (region.get(x, end.y() + Descent.SOCKET_UP, z) == PalatineMaterial.SOCKET)
                            sockets++;
                        for (int up = 0; up < Descent.DOOR; up++)
                        {
                            if (region.get(x, end.y() + up, z) == PalatineMaterial.PASSAGE)
                                dark++;
                        }
                    }
                }
                assertThat(sockets).as("the socket over the last landing of " + name).isEqualTo(1);
                assertThat(dark).as("the door off the last landing of " + name).isEqualTo(3 * Descent.DOOR);
                assertThat(reachesDoor(region, end)).as("the way through the door off the last landing of " + name).isTrue();
                System.out.printf("Seed %d: %s, %d runs from %d down to %d%n", seed, name, descent.flights.size(), highest, lowest);
                walked++;
            }
        }
        System.out.printf("%d of %d wells drawn hold a descent%n", placed, drawn);
        assertThat(walked).as("descents walked").isPositive();
        assertThat(placed).as("descents placed of %d", drawn).isGreaterThanOrEqualTo(drawn / 3);
    }

    /** Whether one can walk straight from the last landing's middle into the dark of its door. */
    private static boolean reachesDoor(PalatineRegion region, CellPlan.Spot end)
    {
        for (int[] way : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } })
        {
            for (int step = 1; step < 8; step++)
            {
                int x = end.x() + way[0] * step, z = end.z() + way[1] * step;
                if (region.get(x, end.y(), z) == PalatineMaterial.PASSAGE)
                    return true;
                if (!region.canStand(x, end.y(), z))
                    break;
            }
        }
        return false;
    }

    /** The height of the lowest tier, which the descent starts from. */
    private static int highestTier(long seed, Volume well)
    {
        int lowest = Integer.MAX_VALUE;
        for (var v : PalatineVolumes.scatter(seed, well.x0(), well.z0(), well.x1(), well.z1()).volumes())
        {
            if (v.kind() == PalatineVolumes.Kind.TIER && v.x0() == well.x0() && v.z0() == well.z0() && v.x1() == well.x1() && v.z1() == well.z1())
                lowest = Math.min(lowest, v.y0());
        }
        return lowest;
    }

    private static int x(VolumePlan.Way way, int along, int across)
    {
        return way.axis() == PalatineVolumes.X ? along : across;
    }

    private static int z(VolumePlan.Way way, int along, int across)
    {
        return way.axis() == PalatineVolumes.X ? across : along;
    }
}
