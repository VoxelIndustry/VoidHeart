package net.voxelindustry.voidheart.common.world.palatine;

import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class ForgeHallTest
{
    private static final long[] SEEDS = { 1234L, 77L, -9001L };
    private static final int FLOOR = ForgeHall.FLOOR;

    private static int x(int u)
    {
        return ForgeHall.middleX() + u;
    }

    private static int z(int w)
    {
        return ForgeHall.middleZ() + w;
    }

    @Test
    void itIsTheSameWhateverTheKey()
    {
        assertThat(VolumePlan.cell(SEEDS[0], PalatineReserve.FORGE).boxes).isEqualTo(VolumePlan.cell(SEEDS[1], PalatineReserve.FORGE).boxes).isNotEmpty();
    }

    /** Whoever comes in walks to the anvil, to the hearth's kerb, into every niche and back into the dark of the door, and nowhere out of the hall. */
    @Test
    void isWalkedFromItsDoorAndShut()
    {
        var region = new PalatineRegion(SEEDS[0]);
        assertThat(region.canStand(x(0), FLOOR, z(ForgeHall.STAND_Z))).isTrue();
        Set<Long> seen = new HashSet<>();
        var open = new ArrayDeque<int[]>();
        open.add(new int[] { 0, ForgeHall.STAND_Z });
        boolean out = false;
        while (!open.isEmpty())
        {
            int[] at = open.poll();
            if (!seen.add((long) at[0] << 32 | at[1] & 0xFFFFFFFFL))
                continue;
            assertThat(Math.abs(at[0])).as("how far the floor runs at " + at[1]).isLessThanOrEqualTo(ForgeHall.HALF + 3);
            for (int[] way : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } })
            {
                int u = at[0] + way[0], w = at[1] + way[1];
                out |= region.get(x(u), FLOOR, z(w)) == PalatineMaterial.PASSAGE && region.get(x(u), FLOOR + 1, z(w)) == PalatineMaterial.PASSAGE;
                if (region.canStand(x(u), FLOOR, z(w)))
                    open.add(new int[] { u, w });
            }
        }
        assertThat(out).as("the door back").isTrue();
        assertThat(seen).contains(key(0, ForgeHall.ANVIL_Z + 3), key(0, ForgeHall.ANVIL_Z - 3), key(ForgeHall.HEARTH_HALF, -ForgeHall.HALF), key(-ForgeHall.HALF + 1, 5));
        // Shut on every side but the flue over its hearth
        for (int u = -ForgeHall.HALF - 1; u <= ForgeHall.HALF + 1; u++)
        {
            for (int y = 0; y < ForgeHall.TALL; y++)
            {
                for (int side = -1; side <= 1; side += 2)
                {
                    assertThat(region.get(x(side * (ForgeHall.HALF + 4)), FLOOR + y, z(u)).isGround()).isTrue();
                    assertThat(region.get(x(u), FLOOR + y, z(ForgeHall.HALF + 4)).isGround()).isTrue();
                }
            }
        }
    }

    private static long key(int u, int w)
    {
        return (long) u << 32 | w & 0xFFFFFFFFL;
    }

    /** Its fire burns on its coals, and there is a good deal of it. */
    @Test
    void theHearthBurns()
    {
        var region = new PalatineRegion(SEEDS[0]);
        int fires = 0;
        for (int u = -ForgeHall.HEARTH_HALF; u <= ForgeHall.HEARTH_HALF; u++)
        {
            for (int w = -ForgeHall.HALF - ForgeHall.HEARTH_DEEP; w < -ForgeHall.HALF - 1; w++)
            {
                assertThat(region.get(x(u), FLOOR, z(w))).isEqualTo(PalatineMaterial.COALS);
                boolean burns = region.get(x(u), FLOOR + 1, z(w)) == PalatineMaterial.FIRE;
                assertThat(burns).isEqualTo(ForgeHall.burns(u, w));
                fires += burns ? 1 : 0;
            }
        }
        assertThat(fires).isBetween(30, 80);
        assertThat(region.get(x(0), FLOOR + 1, z(ForgeHall.ANVIL_Z))).isEqualTo(PalatineMaterial.METAL);
    }

    /** The light it throws hangs in the open, less of it the further from the hearth. */
    @Test
    void theGlowHangsInTheOpen()
    {
        var region = new PalatineRegion(SEEDS[0]);
        int last = 15;
        assertThat(ForgeHall.glow()).hasSizeGreaterThan(20);
        for (int[] at : ForgeHall.glow())
        {
            assertThat(region.get(x(at[0]), FLOOR + at[1], z(at[2]))).as("at " + at[0] + ", " + at[2]).isEqualTo(PalatineMaterial.AIR);
            assertThat(ForgeHall.holds(x(at[0]) + 0.5, FLOOR + at[1], z(at[2]) + 0.5)).isTrue();
            assertThat(at[3]).isBetween(1, 15);
            if (at[0] == 0)
            {
                assertThat(at[3]).isLessThanOrEqualTo(last);
                last = at[3];
            }
        }
    }

    /** Nothing of the halls comes near the land kept for it, and the halls go on as far as that. */
    /** Whoever stands in a niche of its walls is in it, but what is worked along its floor stops short of them. */
    @Test
    void itsNichesAreInItButOffItsFloor()
    {
        double far = x(0) + ForgeHall.HALF + 2.4;
        assertThat(ForgeHall.holds(far, FLOOR, z(0) + 0.5)).isTrue();
        assertThat(ForgeHall.isFloor(far, FLOOR, z(0) + 0.5)).isFalse();
        assertThat(ForgeHall.isFloor(x(0) + 0.5, FLOOR, z(0) + 0.5)).isTrue();
        assertThat(ForgeHall.holds(far + 1, FLOOR, z(0) + 0.5)).isFalse();
    }

    @Test
    void theHallsEndBeforeIt()
    {
        int from = PalatineReserve.EDGE - 1024;
        for (long seed : SEEDS)
        {
            var scattered = PalatineVolumes.scatter(seed, from, -1024, PalatineReserve.EDGE + 2048, 1024).volumes();
            assertThat(scattered).isNotEmpty().allMatch(v -> v.x1() < PalatineReserve.EDGE - 32);
            assertThat(scattered.stream().mapToInt(PalatineVolumes.Volume::x1).max().orElseThrow()).isGreaterThan(PalatineReserve.EDGE - 400);
            var last = NodePos.containing(PalatineReserve.EDGE - 1, 0);
            for (var box : VolumePlan.cell(seed, last).boxes)
                assertThat(box.maxX()).isLessThan(PalatineReserve.EDGE);
            assertThat(VolumePlan.cell(seed, new NodePos(last.i() + 1, 0)).boxes).isEmpty();
        }
    }
}
