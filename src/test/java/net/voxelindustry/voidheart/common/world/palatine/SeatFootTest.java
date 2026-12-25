package net.voxelindustry.voidheart.common.world.palatine;

import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class SeatFootTest
{
    private static final int FLOOR = SeatFoot.FLOOR;

    /** A key for each way the Seat may lie. */
    private static long[] keys()
    {
        long[] keys = new long[4];
        for (int quarter = 0; quarter < 4; quarter++)
        {
            long seed = 1;
            while (PalatineSeat.quarter(Palatine.key(seed)) != quarter)
                seed++;
            keys[quarter] = Palatine.key(seed);
        }
        return keys;
    }

    private static int x(int quarter, int u, int w)
    {
        return SeatFoot.middleX() + (int) SeatFoot.x(quarter, u, w);
    }

    private static int z(int quarter, int u, int w)
    {
        return SeatFoot.middleZ() + (int) SeatFoot.z(quarter, u, w);
    }

    /** Whoever arrives faces the Seat with the way back behind them, whichever way it lies. */
    @Test
    void itIsTurnedToTheSeat()
    {
        for (long key : keys())
        {
            int quarter = PalatineSeat.quarter(key);
            double bearing = PalatineSeat.bearing(key);
            assertThat(SeatFoot.x(quarter, 0, -1)).isEqualTo(Math.round(Math.sin(bearing)));
            assertThat(SeatFoot.z(quarter, 0, -1)).isEqualTo(-Math.round(Math.cos(bearing)));
            var region = new PalatineRegion(key);
            assertThat(region.canStand(x(quarter, 0, SeatFoot.STAND), FLOOR, z(quarter, 0, SeatFoot.STAND))).isTrue();
            assertThat(region.get(x(quarter, 0, SeatFoot.DOOR), FLOOR, z(quarter, 0, SeatFoot.DOOR))).isEqualTo(PalatineMaterial.PASSAGE);
            assertThat(region.get(x(quarter, 0, SeatFoot.DOOR + 1), FLOOR, z(quarter, 0, SeatFoot.DOOR + 1))).isEqualTo(PalatineMaterial.METAL);
        }
    }

    /** Its floor is whole to a kerb all round, and a walk from the way back reaches the dais, both sides of every pier and nothing past the kerb. */
    @Test
    void isWalkedToItsKerb()
    {
        for (long key : keys())
        {
            int quarter = PalatineSeat.quarter(key);
            var region = new PalatineRegion(key);
            Set<Long> seen = new HashSet<>();
            var open = new ArrayDeque<int[]>();
            open.add(new int[] { 0, SeatFoot.STAND });
            while (!open.isEmpty())
            {
                int[] at = open.poll();
                if (!seen.add(key(at[0], at[1])))
                    continue;
                assertThat(SeatFoot.floor(at[0], at[1], 0)).as("on the floor at %d, %d", at[0], at[1]).isTrue();
                for (int[] way : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } })
                {
                    int u = at[0] + way[0], w = at[1] + way[1];
                    if (region.canStand(x(quarter, u, w), FLOOR, z(quarter, u, w)))
                        open.add(new int[] { u, w });
                }
            }
            assertThat(seen).contains(key(0, -SeatFoot.HALF + 2), key(SeatFoot.HALF - 2, 0), key(-60, 60), key(SeatFoot.DAIS + 2, 0));
            for (int[] pier : SeatFoot.piers())
            {
                int out = SeatFoot.PIER_HALF + 1;
                assertThat(seen).contains(key(pier[0], pier[1] + out), key(pier[0], pier[1] - out), key(pier[0] + (pier[0] > 0 ? -out : out), pier[1]));
                assertThat(seen).doesNotContain(key(pier[0], pier[1]));
            }
            assertThat(seen.size()).isGreaterThan(19_000);
        }
    }

    /** Its dais is climbed by stairs from all four sides. */
    @Test
    void theDaisIsClimbed()
    {
        for (long key : keys())
        {
            int quarter = PalatineSeat.quarter(key);
            var region = new PalatineRegion(key);
            for (int[] way : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } })
            {
                int out = SeatFoot.DAIS + 1;
                int inX = (int) SeatFoot.x(quarter, -way[0], -way[1]), inZ = (int) SeatFoot.z(quarter, -way[0], -way[1]);
                assertThat(region.get(x(quarter, way[0] * out, way[1] * out), FLOOR, z(quarter, way[0] * out, way[1] * out))).isEqualTo(PalatineMaterial.stair(inX, inZ));
            }
            assertThat(region.get(x(quarter, 0, 0), FLOOR, z(quarter, 0, 0))).isEqualTo(PalatineMaterial.SOCKET);
            assertThat(region.canStand(x(quarter, 3, 3), FLOOR + 1, z(quarter, 3, 3))).isTrue();
        }
    }

    private static long key(int u, int w)
    {
        return (long) u << 32 | w & 0xFFFFFFFFL;
    }
}
