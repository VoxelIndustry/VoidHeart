package net.voxelindustry.voidheart.common.world.daedalus;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RegistrarStampTest
{
    private static final double HALF_WIDTH = 0.3;
    /** Facing south, toward +z. */
    private static final float SOUTH = 0;

    @Test
    void theStampFallsOnWhoeverStandsBeforeIt()
    {
        assertTrue(RegistrarStamp.lands(0, 0, 2, SOUTH, HALF_WIDTH));
        assertTrue(RegistrarStamp.lands(0, 0, RegistrarStamp.REACH + HALF_WIDTH - 0.01, SOUTH, HALF_WIDTH), "A foe whose edge is within reach is stamped");
        assertTrue(RegistrarStamp.lands(1, 0, 2, SOUTH, HALF_WIDTH), "A little to one side is still before it");
    }

    @Test
    void theStampMissesWhoeverStandsBesideOrBehindItOrOutOfReach()
    {
        assertFalse(RegistrarStamp.lands(0, 0, -2, SOUTH, HALF_WIDTH), "Behind it");
        assertFalse(RegistrarStamp.lands(2.5, 0, 0.5, SOUTH, HALF_WIDTH), "Beside it");
        assertFalse(RegistrarStamp.lands(0, 0, RegistrarStamp.REACH + HALF_WIDTH + 0.1, SOUTH, HALF_WIDTH), "Beyond its reach");
        assertFalse(RegistrarStamp.lands(0, RegistrarStamp.RISE + 0.1, 2, SOUTH, HALF_WIDTH), "Above it");
        assertFalse(RegistrarStamp.lands(0, -RegistrarStamp.RISE - 0.1, 2, SOUTH, HALF_WIDTH), "Below it");
    }

    @Test
    void theStampFollowsWhereItFaces()
    {
        // Facing west, toward -x
        assertTrue(RegistrarStamp.lands(-2, 0, 0, 90, HALF_WIDTH));
        assertFalse(RegistrarStamp.lands(2, 0, 0, 90, HALF_WIDTH));
    }

    @Test
    void aFoeStandingInsideItIsStamped()
    {
        assertTrue(RegistrarStamp.lands(0.1, 0, -0.1, SOUTH, HALF_WIDTH));
    }

    @Test
    void itFilesIntoTheEmptyDrawerFarthestFromTheStampedPlayer()
    {
        double[][] drawers = { { 0, 0 }, { 10, 0 }, { 0, 20 }, { 5, 5 } };
        assertEquals(2, RegistrarStamp.pick(drawers, new boolean[4], 0, 0));
        assertEquals(1, RegistrarStamp.pick(drawers, new boolean[] { false, false, true, false }, 0, 0), "A full drawer is passed over");
        assertEquals(0, RegistrarStamp.pick(drawers, new boolean[] { false, true, true, false }, 10, 10));
    }

    @Test
    void withEveryDrawerFullItFilesNothing()
    {
        double[][] drawers = { { 0, 0 }, { 10, 0 } };
        assertEquals(-1, RegistrarStamp.pick(drawers, new boolean[] { true, true }, 0, 0));
        assertEquals(-1, RegistrarStamp.pick(new double[0][], new boolean[0], 0, 0), "With no drawer at all it files nothing");
    }

    @Test
    void itKeepsByItsDrawerUnlessAFoeIsNearIt()
    {
        assertFalse(RegistrarStamp.straysFrom(RegistrarStamp.POST - 0.1, -1), "At its post");
        assertTrue(RegistrarStamp.straysFrom(RegistrarStamp.POST + 1, -1), "Strayed with no foe");
        assertTrue(RegistrarStamp.straysFrom(RegistrarStamp.POST + 1, RegistrarStamp.LEASH + 1), "Strayed after a foe beyond its leash");
        assertFalse(RegistrarStamp.straysFrom(RegistrarStamp.POST + 1, RegistrarStamp.LEASH - 1), "After a foe still near the drawer");
        assertTrue(RegistrarStamp.mayChase(RegistrarStamp.LEASH));
        assertFalse(RegistrarStamp.mayChase(RegistrarStamp.LEASH + 0.5));
    }
}
