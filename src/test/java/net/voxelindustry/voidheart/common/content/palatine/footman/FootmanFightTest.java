package net.voxelindustry.voidheart.common.content.palatine.footman;

import net.voxelindustry.voidheart.common.content.palatine.footman.FootmanVolley.Order;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Random;

import static net.voxelindustry.voidheart.common.content.palatine.footman.FootmanBalance.*;
import static org.junit.jupiter.api.Assertions.*;

/** The pure rules of a fight: where those round a foe stand, and when they strike. */
class FootmanFightTest
{
    @Test
    void thoseRoundAFoeSpreadEvenlyAndNoneCrossesAnother()
    {
        var random = new Random(9);
        for (int many = 1; many <= RING; many++)
        {
            for (int n = 0; n < 200; n++)
            {
                double from = random.nextDouble() * 6;
                double[] bearings = random.doubles(many, from, from + 1).toArray();
                double[] places = FootmanRing.places(bearings);
                double[] sorted = Arrays.stream(places).map(place -> ((place % (2 * Math.PI)) + 2 * Math.PI) % (2 * Math.PI)).sorted().toArray();
                for (int k = 1; k < many; k++)
                    assertEquals(2 * Math.PI / many, sorted[k] - sorted[k - 1], 1e-6);
                // In the order they came
                var order = java.util.stream.IntStream.range(0, many).boxed().sorted(java.util.Comparator.comparingDouble(k -> bearings[k])).toList();
                for (int k = 1; k < many; k++)
                {
                    double step = places[order.get(k)] - places[order.get(k - 1)];
                    assertEquals(2 * Math.PI / many, ((step % (2 * Math.PI)) + 2 * Math.PI) % (2 * Math.PI), 1e-6);
                }
            }
        }
    }

    @Test
    void aFullRingStrikesAtOnceThenRests()
    {
        var volley = new FootmanVolley();
        assertEquals(Order.RAISE, volley.tick(6, 6));
        for (int n = 1; n < LAND_TICKS; n++)
            assertEquals(Order.NONE, volley.tick(6, 6));
        assertEquals(Order.LAND, volley.tick(6, 6));
        for (int n = 0; n < REST_TICKS; n++)
            assertEquals(Order.NONE, volley.tick(6, 6));
        assertEquals(Order.RAISE, volley.tick(6, 6));
    }

    @Test
    void theFirstUpWaitForTheRestButNotForever()
    {
        var volley = new FootmanVolley();
        int waited = 0;
        while (volley.tick(2, 6) == Order.NONE)
            waited++;
        assertEquals(PATIENCE - 1, waited);

        volley = new FootmanVolley();
        for (int n = 0; n < 5; n++)
            assertEquals(Order.NONE, volley.tick(2, 4));
        assertEquals(Order.RAISE, volley.tick(4, 4));
    }

    @Test
    void nobodyInReachRaisesNothing()
    {
        var volley = new FootmanVolley();
        for (int n = 0; n < 100; n++)
            assertEquals(Order.NONE, volley.tick(0, 6));
    }
}
