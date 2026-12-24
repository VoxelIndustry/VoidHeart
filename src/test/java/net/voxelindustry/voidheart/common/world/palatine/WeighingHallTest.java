package net.voxelindustry.voidheart.common.world.palatine;

import net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Volume;
import net.voxelindustry.voidheart.common.world.palatine.VolumePlan.Fate;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class WeighingHallTest
{
    private static final long[] SEEDS = { 1234L, 77L, -9001L };
    private static final int REACH = 1280;

    private static List<Volume> halls(long seed)
    {
        var halls = new ArrayList<Volume>();
        for (var v : PalatineVolumes.scatter(seed, -REACH, -REACH, REACH, REACH).volumes())
        {
            if (HallInterior.kindOf(seed, v) == HallInterior.Kind.WEIGHING)
                halls.add(v);
        }
        return halls;
    }

    /** Some halls drawn to hold a balance find room for it, among the spaces crossing them; a hall that finds none holds another interior. */
    @Test
    void someFindRoom()
    {
        int drawn = 0;
        int placed = 0;
        for (long seed : SEEDS)
        {
            for (var hall : halls(seed))
            {
                drawn++;
                var interior = HallInterior.of(seed, hall, null);
                if (interior != null && interior.kind == HallInterior.Kind.WEIGHING)
                    placed++;
            }
        }
        System.out.printf("%d of %d weighing halls hold a balance%n", placed, drawn);
        assertThat(placed).as("balances placed of %d", drawn).isGreaterThanOrEqualTo((int) Math.ceil(drawn * 0.15));
    }

    /** The flight up to the low pan climbs a block a step with room over it, both pans stand, the bridge out to the high one leaves a tier, and the dais holds its socket. */
    @Test
    void itsPansAreReached()
    {
        int reached = 0;
        for (long seed : SEEDS)
        {
            var region = new PalatineRegion(seed);
            for (var hall : halls(seed))
            {
                var balance = HallInterior.of(seed, hall, null);
                if (balance == null || balance.kind != HallInterior.Kind.WEIGHING || PalatineReach.fate(seed, hall) == Fate.LEFT_OUT)
                    continue;
                String name = "the balance in the hall at " + hall.centreX() + " " + hall.centreZ() + " of seed " + seed;
                assertThat(balance.flights).as(name).hasSize(1);
                var stair = balance.flights.getFirst();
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
                    int land = way.foot() + way.sense() * stair.rise();
                    assertThat(region.canStand(way.axis() == PalatineVolumes.X ? land : across, stair.y0() + stair.rise(), way.axis() == PalatineVolumes.X ? across : land))
                            .as("the low pan past the flight up " + name).isTrue();
                }
                var low = spot(balance, "weighing");
                var high = spot(balance, "pan");
                var bridge = spot(balance, "bridge");
                assertThat(region.canStand(low.x(), low.y(), low.z())).as("the low pan of " + name).isTrue();
                assertThat(region.canStand(high.x(), high.y(), high.z())).as("the high pan of " + name).isTrue();
                assertThat(region.canStand(bridge.x(), bridge.y(), bridge.z())).as("the bridge to the high pan of " + name).isTrue();
                assertThat(high.y()).as("the high pan of " + name + " over the low").isGreaterThan(low.y());
                int sockets = 0;
                for (int x = low.x() - 12; x <= low.x() + 12; x++)
                {
                    for (int z = low.z() - 12; z <= low.z() + 12; z++)
                    {
                        if (region.get(x, low.y(), z) == PalatineMaterial.SOCKET)
                            sockets++;
                    }
                }
                assertThat(sockets).as("the socket on the dais of " + name).isEqualTo(1);
                var pans = balance.balance;
                assertThat(pans).as("the pans of " + name).isNotNull();
                assertThat(region.get(pans.x(), pans.y(), pans.z())).as("the socket of " + name).isEqualTo(PalatineMaterial.SOCKET);
                assertThat(pans.isHighPan(high.x(), high.y() - 1, high.z()) && pans.isHighPan(pans.panX() + pans.radius(), pans.panY() - 1, pans.panZ())).as("the high pan of " + name).isTrue();
                assertThat(pans.isHighPan(low.x(), low.y() - 1, low.z())).as("the low pan taken for the high one of " + name).isFalse();
                assertThat(pans.radius()).as("the pans of " + name).isLessThan(Balance.REACH);
                assertThat(PalatinePlans.get(seed, NodePos.containing(pans.x(), pans.z())).balances).as("the cell of the low pan of " + name).contains(pans);
                assertThat(PalatinePlans.get(seed, NodePos.containing(pans.panX(), pans.panZ())).balances).as("the cell of the high pan of " + name).contains(pans);
                System.out.printf("Seed %d: %s, low pan at %d, high at %d%n", seed, name, low.y(), high.y());
                reached++;
            }
        }
        assertThat(reached).as("balances reached").isPositive();
    }

    private static CellPlan.Spot spot(HallInterior interior, String kind)
    {
        return interior.spots.stream().filter(spot -> spot.kindOf().equals(kind)).findFirst().orElseThrow();
    }
}
