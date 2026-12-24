package net.voxelindustry.voidheart.common.content.palatine.keeper;

import org.junit.jupiter.api.Test;

import static net.voxelindustry.voidheart.common.content.palatine.keeper.VergerBalance.*;
import static org.junit.jupiter.api.Assertions.*;

class PierTrackTest
{
    /** Two piers 48 apart, 29 tall, on a floor whose feet's height is 0, under a deck, and nothing else. */
    private static final HallGround TWO_PIERS = (x, y, z) -> y < 0 || y >= 29 || (pier(x, z) || pier(x - 48, z));

    private static boolean pier(int x, int z)
    {
        return x >= -3 && x < 3 && z >= -3 && z < 3;
    }

    private static Pier first()
    {
        return Pier.at(TWO_PIERS, 0, 0, 0);
    }

    @Test
    void aPierIsFoundFromItsFloorToItsDeck()
    {
        assertEquals(new Pier(0, 0, 0, 29), first());
        assertEquals(new Pier(48, 0, 0, 29), Pier.at(TWO_PIERS, 48, 0, 1));
        assertNull(Pier.at(TWO_PIERS, 96, 0, 0), "nothing stands there");
        assertNull(Pier.at((x, y, z) -> TWO_PIERS.solid(x, y, z) || x == 6 && y < 9, 0, 0, 0), "a wall beside it leaves no room");
    }

    @Test
    void theWayRoundAPierIsUnbrokenAndClearOfItself()
    {
        var track = first().track();
        double length = track.length();
        System.out.println("VERGER track " + length);
        assertTrue(length > LENGTH + 8, "its head would bite its tail, the way is only " + length);
        double step = 0.5;
        for (double s = 0; s < length; s += step)
        {
            var at = track.at(s);
            double gone = PierCrossing.distance(at, track.at(s + step));
            assertEquals(step, gone, 0.02, "broken at " + s);
            assertEquals(COIL, Math.hypot(at[0], at[2]), 1e-6);
            assertTrue(at[1] >= THICK / 2 && at[1] <= 29 - THICK / 2, "its body leaves the pier at " + at[1]);
            for (double other = s + 14; other < s + length - 14 && other < length; other += step)
                assertTrue(PierCrossing.distance(at, track.at(other)) > THICK, "it runs into itself at " + s + " and " + other);
        }
    }

    @Test
    void itFindsAWayOverToTheNextPierAndLowEnoughToBarIt()
    {
        var from = first().track();
        var to = Pier.at(TWO_PIERS, 48, 0, 0).track();
        for (double along = 0; along < from.length(); along += 10)
        {
            var crossing = PierCrossing.find(TWO_PIERS, from, along, to, BAR_HEIGHT);
            assertNotNull(crossing, "no way over from " + along);
            assertTrue(crossing.leave >= along && crossing.leave < along + from.length());
            assertEquals(0, PierCrossing.distance(crossing.at(0), from.at(crossing.leave)), 1e-6);
            assertEquals(0, PierCrossing.distance(crossing.at(crossing.length()), to.at(crossing.join)), 1e-6);
            assertTrue(crossing.length() < LENGTH - BAR_WRAP, "a long way round, " + crossing.length());
            assertTrue(to.at(crossing.join)[1] < BAR_HEIGHT + 7, "it comes over at " + to.at(crossing.join)[1]);
        }
    }

    @Test
    void aWallBetweenThemLeavesNoWay()
    {
        HallGround walled = (x, y, z) -> TWO_PIERS.solid(x, y, z) || x == 24;
        assertNull(PierCrossing.find(walled, first().track(), 0, Pier.at(TWO_PIERS, 48, 0, 0).track(), BAR_HEIGHT));
    }

    @Test
    void itsBodyFollowsItsHead()
    {
        var from = first().track();
        var to = Pier.at(TWO_PIERS, 48, 0, 0).track();
        var trail = new BodyTrail(LENGTH);
        trail.lie(from, 20);
        var joints = new double[JOINTS][];
        trail.joints(SPACING, joints);
        for (int i = 0; i < JOINTS; i++)
            assertEquals(0, PierCrossing.distance(joints[i], from.at(20 - i * SPACING)), 0.1);

        var crossing = PierCrossing.find(TWO_PIERS, from, 20, to, BAR_HEIGHT);
        for (double s = 20; s < crossing.leave; s += 0.4)
            trail.lead(from.at(s));
        for (double s = 0; s < crossing.length(); s += 0.4)
            trail.lead(crossing.at(s));
        for (double s = 0; s < LENGTH + 4; s += 0.4)
        {
            trail.lead(to.at(crossing.join + s));
            trail.joints(SPACING, joints);
            for (int i = 1; i < JOINTS; i++)
                assertTrue(PierCrossing.distance(joints[i - 1], joints[i]) < SPACING + 0.05 && PierCrossing.distance(joints[i - 1], joints[i]) > SPACING * 0.8,
                        "its body is torn or bunched at joint " + i);
        }
        for (var joint : joints)
            assertEquals(COIL, Math.hypot(joint[0] - 48, joint[2]), 0.05, "all of it should have come over");
    }
}
