package net.voxelindustry.voidheart.common.content.palatine.keeper;

import org.junit.jupiter.api.Test;

import static net.voxelindustry.voidheart.common.content.palatine.keeper.GisantBalance.*;
import static org.junit.jupiter.api.Assertions.*;

class GisantStationsTest
{
    private static final HallGround FLAT = (x, y, z) -> y < 0;

    @Test
    void theyStandStraightAcross()
    {
        var places = GisantStations.across(FLAT, 0.5, 0, 0.5, 9, 0.5);
        assertNotNull(places);
        assertEquals(0.5 + STATION, places[0], 1e-6);
        assertEquals(0.5, places[2], 1e-6);
        assertEquals(1, places[0] + places[3], 1e-6);
        assertEquals(1, places[2] + places[5], 1e-6);
        assertEquals(0, places[1]);
    }

    /** With a wall close by one side of their foe the two turn along it. */
    @Test
    void aWallTurnsThem()
    {
        HallGround walled = (x, y, z) -> y < 0 || x > 2;
        var places = GisantStations.across(walled, 0.5, 0, 0.5, -8, 0.5);
        assertNotNull(places);
        assertTrue(places[0] < 1.5 && places[3] < 1.5);
        assertEquals(STATION * 2, Math.hypot(places[0] - places[3], places[2] - places[5]), 1e-6);
        HallGround corridor = (x, y, z) -> y < 0 || Math.abs(x) > 2 || Math.abs(z) > 4;
        assertNull(GisantStations.across(corridor, 0.5, 0, 0.5, -8, 0.5));
    }

    /** Somebody in a recess of a wall is come at from before it, by two far enough apart to stand. */
    @Test
    void aRecessIsStoodBefore()
    {
        HallGround recess = (x, y, z) -> y < 0 || x < 0 && (Math.abs(z) > 1 || y > 2);
        assertNull(GisantStations.across(recess, -0.5, 0, 0.5, 8, 0.5));
        var places = GisantStations.beside(recess, -0.5, 0, 0.5, 8, 0.5);
        assertNotNull(places);
        assertTrue(places[0] > 1 && places[3] > 1, "they should stand before the wall");
        assertTrue(Math.hypot(places[0] - places[3], places[2] - places[5]) > WIDTH, "they should not stand in one another");
        assertNull(GisantStations.beside((x, y, z) -> y < 0 || Math.abs(z) > 1 || y > 2, -20, 0, 0.5, 8, 0.5), "a narrow way has no room for either");
    }

    @Test
    void noFootingWhereAnythingStandsInItsBreadthOrOverIt()
    {
        assertEquals(0, GisantStations.footing(FLAT, 0.5, 0, 0.5));
        assertTrue(Double.isNaN(GisantStations.footing((x, y, z) -> y < 0 || y == 6 && x == 1, 0.5, 0, 0.5)));
        assertTrue(Double.isNaN(GisantStations.footing((x, y, z) -> y < 0 && x < 1, 0.5, 0, 0.5)));
        assertTrue(Double.isNaN(GisantStations.footing(new HallGround()
        {
            @Override
            public boolean solid(int x, int y, int z)
            {
                return y < 0;
            }

            @Override
            public boolean barred(int x, int y, int z)
            {
                return x == 1;
            }
        }, 0.5, 0, 0.5)), "it should set no foot on salt");
    }

    /** From anywhere round its foe it comes to its place, never through them, a pillar in the way or not. */
    @Test
    void itWalksRoundItsFoe()
    {
        HallGround pillar = (x, y, z) -> y < 0 || x >= -2 && x <= -1 && z >= 6 && z <= 7;
        for (var ground : new HallGround[] { FLAT, pillar })
        {
            for (int bearing = 0; bearing < 16; bearing++)
            {
                double x = 0.5 + Math.cos(bearing * Math.PI / 8) * 11, z = 0.5 + Math.sin(bearing * Math.PI / 8) * 11, y = 0;
                double toX = 0.5 + STATION, toZ = 0.5;
                int ticks = 0;
                while (Math.hypot(toX - x, toZ - z) > STATION_NEAR && ticks++ < 200)
                {
                    var toward = GisantStations.round(x, z, 0.5, 0.5, toX, toZ);
                    var step = GisantStations.step(ground, x, y, z, toward[0], toward[1], STRIDE);
                    assertNotNull(step, "stuck at " + x + " " + z);
                    x = step[0];
                    y = step[1];
                    z = step[2];
                    assertTrue(Math.hypot(x - 0.5, z - 0.5) > 3, "it walks through its foe from " + bearing);
                }
                assertTrue(ticks < 200, "it never comes to its place from " + bearing);
            }
        }
    }
}
