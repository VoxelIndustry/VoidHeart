package net.voxelindustry.voidheart.common.content.palatine.keeper;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static net.voxelindustry.voidheart.common.content.palatine.keeper.NightjarBalance.*;
import static org.junit.jupiter.api.Assertions.*;

class NightjarStoopTest
{
    private static final HallGround AIR = (x, y, z) -> false;
    private static final Vec3 FLYER = new Vec3(0.5, 80, 0.5);

    @Test
    void itLinesUpBeforeWhoeverIsHeadingSomewhere()
    {
        var from = new Vec3(0, 100, 0);
        for (var drift : new Vec3[] { new Vec3(0.6, 0, 0), new Vec3(0, 0, -0.6), new Vec3(-0.5, 0, 0.5) })
        {
            var off = NightjarStoop.lineUp(AIR, FLYER, drift, from);
            assertEquals(LEAD, off.length(), 0.01);
            assertTrue(off.normalize().dot(drift.normalize()) > 0.7, "It should line up ahead of " + drift + ", not at " + off);
        }
    }

    @Test
    void itFindsAWayWithNoStoneInIt()
    {
        // A gallery running along x, no wider than it can turn in
        HallGround gallery = (x, y, z) -> Math.abs(z) > 14 || y < 70 || y > 110;
        var off = NightjarStoop.lineUp(gallery, FLYER, new Vec3(0, 0, 0.5), new Vec3(60, 90, 0));
        var way = off.normalize();
        assertEquals(0, NightjarStoop.stone(gallery, FLYER.add(off), FLYER.subtract(way.scale(PAST / 2))), "Its way through them should be clear, from " + off);
        assertTrue(off.x > 0, "It should come from the side it is on, not " + off);
    }

    @Test
    void itAllowsForWhereAFlyerIsHeading()
    {
        var from = FLYER.add(LEAD, 0, 0);
        var drift = new Vec3(0, 0, 0.5);
        var heading = NightjarStoop.heading(from, FLYER, drift);
        double ticks = LEAD / PASS_SPEED;
        var there = FLYER.add(drift.scale(ticks));
        assertTrue(goesThrough(from, heading, there), "Whoever keeps straight on should be passed through");
        assertFalse(goesThrough(from, heading, FLYER.add(0, -8, 0)), "Whoever dives should be missed");
        assertFalse(goesThrough(from, heading, FLYER.add(0, 8, 0)), "Whoever climbs should be missed");
        assertFalse(goesThrough(from, heading, FLYER.add(0, 0, -12)), "Whoever breaks away from its wings should be missed");
    }

    private static boolean goesThrough(Vec3 from, Vec3 heading, Vec3 body)
    {
        double left = LEAD + PAST;
        for (var at = from; left > 0; at = at.add(heading.scale(PASS_SPEED)), left -= PASS_SPEED)
        {
            if (NightjarStoop.passes(at, heading, PASS_SPEED, body, 0.9))
                return true;
        }
        return false;
    }

    @Test
    void itHangsOnlyFromAVaultWithRoomUnderIt()
    {
        HallGround vault = (x, y, z) -> y >= 120 && y < 124 || y < 70;
        assertEquals(120, NightjarRoost.vaultOver(vault, 5, 80, 5, 60));
        assertEquals(Integer.MIN_VALUE, NightjarRoost.vaultOver(vault, 5, 80, 5, 30));
        assertTrue(NightjarRoost.holds(vault, 5, 120, 5));
        assertFalse(NightjarRoost.holds((x, y, z) -> y == 120, 5, 120, 5), "A vault one block thick should not hold one");
        assertFalse(NightjarRoost.holds((x, y, z) -> vault.solid(x, y, z) || x == 9, 5, 120, 5), "A wall at its wing should keep it off");
        assertFalse(NightjarRoost.holds((x, y, z) -> vault.solid(x, y, z) || y == 113, 5, 120, 5), "A deck under it should keep it off");
    }

    @Test
    void eachPassTakesAThirdAndTheThirdAllOfIt()
    {
        int taken = 0;
        double pull = StolenLift.pull(0), weight = StolenLift.weight(0);
        assertEquals(0, pull);
        assertEquals(1, weight);
        for (int pass = 1; pass <= StolenLift.THIRDS; pass++)
        {
            taken = StolenLift.after(taken);
            assertEquals(pass, taken);
            assertTrue(StolenLift.pull(taken) > pull && StolenLift.weight(taken) > weight && StolenLift.mountPull(taken) > StolenLift.mountPull(taken - 1));
            pull = StolenLift.pull(taken);
            weight = StolenLift.weight(taken);
        }
        assertEquals(StolenLift.THIRDS, StolenLift.after(taken));
    }

    @Test
    void touchingDownForAMomentDoesntStartAFlightOver()
    {
        var flight = FlightWatch.Flight.NONE;
        for (int tick = 0; tick < 100; tick++)
            flight = flight.tick(true);
        for (int tick = 1; tick < FlightWatch.LANDED_TICKS; tick++)
            flight = flight.tick(false);
        assertEquals(100, flight.aloft());
        assertEquals(101, flight.tick(true).aloft());
        assertEquals(FlightWatch.Flight.NONE, flight.tick(false));
        assertEquals(FlightWatch.Flight.NONE, FlightWatch.Flight.NONE.tick(false));
    }
}
