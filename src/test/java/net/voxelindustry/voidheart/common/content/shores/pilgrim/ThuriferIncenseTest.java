package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ThuriferIncenseTest
{
    private static final long SEED = 17;

    @Test
    void itRollsOutFromTheThrone()
    {
        for (int dominion = 0; dominion < VoidShores.DOMINIONS; dominion++)
        {
            var citadel = ShoresPlan.of(42).citadel(dominion);
            int[] hall = citadel.hall();
            double[] throne = citadel.stations().getFirst();
            double[] from = ThuriferIncense.source(hall[0], hall[2], hall[3]);
            assertEquals(throne[0], from[0], 1e-9, "The bank should roll out from the throne's station across the hall");
            assertEquals(throne[2], from[1], 1e-9, "The bank should roll out from the throne's station along the hall");
        }
    }

    @Test
    void itFillsMoreOfTheHallAtEveryRuneAndNeverDrawsBack()
    {
        int[] hall = ShoresPlan.of(42).citadel(0).hall();
        int previous = -1;
        for (int broken = 0; broken < PilgrimRunes.RUNES; broken++)
        {
            int smoky = 0;
            for (int x = hall[0]; x <= hall[3]; x++)
                for (int z = hall[2]; z <= hall[5]; z++)
                {
                    double here = inside(hall, x, z, broken);
                    if (broken > 0)
                        assertTrue(here > inside(hall, x, z, broken - 1), "A place should only sink deeper into the bank as runes break");
                    if (here > 0)
                        smoky++;
                }
            assertTrue(smoky > previous, "Each rune should lay smoke over more of the floor, at " + broken);
            previous = smoky;
        }
    }

    @Test
    void itStartsRoundTheDaisAndLeavesTheWayInClear()
    {
        int[] hall = ShoresPlan.of(42).citadel(0).hall();
        double[] from = ThuriferIncense.source(hall[0], hall[2], hall[3]);
        assertTrue(inside(hall, from[0], from[1], 0) > 0, "The throne should stand in smoke as the Thurifer wakes");
        assertTrue(inside(hall, from[0], from[1] + 20, 0) < 0, "The nave should be clear as the Thurifer wakes");
        int last = PilgrimRunes.RUNES - 1;
        for (int x = hall[0]; x <= hall[3]; x++)
            for (int z = hall[5] - 2; z <= hall[5]; z++)
                assertTrue(inside(hall, x + 0.5, z + 0.5, last) < 0, "The floor by the way in should stay clear at the last rune, at " + x + ", " + z);
    }

    @Test
    void itRunsOnAheadAlongTheWalls()
    {
        int[] hall = ShoresPlan.of(42).citadel(0).hall();
        double middle = (hall[0] + hall[3] + 1) / 2.0;
        assertEquals(ThuriferIncense.WALL_LEAD, ThuriferIncense.lead(hall[0], hall[0], hall[3]), 1e-9, "The bank should run furthest ahead at a wall");
        assertEquals(0, ThuriferIncense.lead(middle, hall[0], hall[3]), 1e-9, "The bank should take no lead in the middle of the nave");
        assertTrue(ThuriferIncense.lead(hall[0] + 2, hall[0], hall[3]) > ThuriferIncense.lead(hall[0] + 4, hall[0], hall[3]),
                "The lead should fall away from the wall");
    }

    @Test
    void itsFrontWandersWithinItsBounds()
    {
        double low = 0, high = 0;
        for (int i = 0; i < 4000; i++)
        {
            double noise = ThuriferIncense.noise(i * 0.37, i * 0.73 % 50, SEED);
            assertTrue(noise >= -1 && noise <= 1, "The front's wandering should stay within its bounds");
            low = Math.min(low, noise);
            high = Math.max(high, noise);
        }
        assertTrue(low < -0.5 && high > 0.5, "The front should wander both ways");
        assertEquals(ThuriferIncense.noise(3.3, 7.1, SEED), ThuriferIncense.noise(3.3, 7.1, SEED), "The front should lie the same for every client");
    }

    private static double inside(int[] hall, double x, double z, int broken)
    {
        return ThuriferIncense.inside(x, z, hall[0], hall[2], hall[3], ThuriferIncense.reach(broken), SEED);
    }
}
