package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.voxelindustry.voidheart.common.invasion.overgrowth.NuncioRules.Move;
import net.voxelindustry.voidheart.common.invasion.overgrowth.NuncioRules.Rests;
import net.voxelindustry.voidheart.common.invasion.overgrowth.NuncioRules.Sight;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NuncioRulesTest
{
    private static Rests rested()
    {
        var rests = new Rests();
        for (int i = 0; i < 1000; i++)
            rests.tick();
        return rests;
    }

    /** Seen, a player, so far off. */
    private static Sight sight(double beside, int kept, int eggs, int room, boolean creature)
    {
        return new Sight(true, true, true, beside, kept, eggs, room, creature);
    }

    @Test
    void aFullHaloIsGivenBeforeAnythingElse()
    {
        assertEquals(Move.GIVES, NuncioRules.next(sight(1, 0, NuncioRules.EGGS, 16, true), rested()));
        assertNotEquals(Move.GIVES, NuncioRules.next(sight(1, 0, NuncioRules.EGGS - 1, 16, true), rested()));
        assertNotEquals(Move.GIVES, NuncioRules.next(sight(1, 0, NuncioRules.EGGS, 0, true), rested()), "with no room for a brood");
        assertEquals(Move.STANDS, NuncioRules.next(new Sight(false, false, false, Double.MAX_VALUE, 0, NuncioRules.EGGS, 16, false), rested()), "to nobody");
    }

    @Test
    void itClapsNearAndBlessesFurtherOff()
    {
        assertEquals(Move.CLAPS, NuncioRules.next(sight(1, 0, 4, 16, true), rested()));
        assertEquals(Move.BLESSES, NuncioRules.next(sight(9, 0, 4, 16, true), rested()));
        assertEquals(Move.LAYS, NuncioRules.next(sight(NuncioRules.BLESSES_AT + 1, 0, 4, 16, true), rested()));
        assertEquals(Move.STANDS, NuncioRules.next(sight(NuncioRules.BLESSES_AT + 1, 0, 4, 16, false), rested()));
    }

    @Test
    void itRestsAfterEachMove()
    {
        var rests = rested();
        rests.after(Move.CLAPS);
        assertEquals(Move.BLESSES, NuncioRules.next(sight(1, 0, 4, 16, true), rests));
        rests.after(Move.BLESSES);
        assertEquals(Move.LAYS, NuncioRules.next(sight(1, 0, 4, 16, true), rests));
        rests.after(Move.LAYS);
        assertEquals(Move.STANDS, NuncioRules.next(sight(1, 0, 4, 16, true), rests));
        for (int i = 0; i < 400; i++)
            rests.tick();
        assertEquals(Move.CLAPS, NuncioRules.next(sight(1, 0, 4, 16, true), rests));
    }

    @Test
    void keptFromItsFoeItLobsAndUnseenItMends()
    {
        assertEquals(Move.LOBS, NuncioRules.next(sight(9, NuncioRules.KEPT, 4, 16, false), rested()));
        assertNotEquals(Move.LOBS, NuncioRules.next(sight(9, NuncioRules.KEPT, 0, 16, false), rested()), "with no eggs left");
        assertFalse(NuncioRules.mends(true, true, NuncioRules.KEPT, 0));
        assertTrue(NuncioRules.mends(true, false, NuncioRules.KEPT, 0));
        assertFalse(NuncioRules.mends(true, false, NuncioRules.KEPT - 1, 0));
        assertTrue(NuncioRules.mends(false, false, 0, NuncioRules.CALM));
        assertFalse(NuncioRules.mends(false, false, 0, NuncioRules.CALM - 1));
    }

    @Test
    void aClapReachesOnlyWhatIsBeforeIt()
    {
        assertTrue(NuncioRules.claps(0, 0, 2, 0.3));
        assertTrue(NuncioRules.claps(1.5, 0.5, 3, 0.3));
        assertFalse(NuncioRules.claps(0, 0, -1, 0.3), "behind it");
        assertFalse(NuncioRules.claps(0, 0, 4.5, 0.3), "out of reach");
        assertFalse(NuncioRules.claps(3, 0, 2, 0.3), "to its side");
        assertFalse(NuncioRules.claps(0, 4, 2, 0.3), "over it");
    }

    @Test
    void itSeesOnlyWhereItsPalmsFace()
    {
        assertTrue(NuncioRules.faces(0));
        assertTrue(NuncioRules.faces(-NuncioRules.ASIDE));
        assertFalse(NuncioRules.faces(90));
        assertFalse(NuncioRules.faces(180));
    }

    @Test
    void theBroodIsHeldToItsMost()
    {
        assertEquals(NuncioRules.BROOD, NuncioRules.room(0));
        assertEquals(0, NuncioRules.room(NuncioRules.BROOD));
        assertEquals(0, NuncioRules.room(NuncioRules.BROOD + 3));
        assertTrue(NuncioRules.EGGS <= NuncioRules.BROOD, "a whole halo finds room");
        assertTrue(NuncioRules.twin(4) >= 6);
        assertTrue(NuncioRules.twin(500) <= 20);
        assertTrue(NuncioRules.twin(30) < 30);
    }

    @Test
    void everyMoveIsToldBeforeItTells()
    {
        for (var move : new Move[] { Move.GIVES, Move.LAYS, Move.BLESSES, Move.CLAPS, Move.LOBS })
        {
            assertTrue(move.tells >= 14, move + " is told for only " + move.tells);
            assertTrue(move.ends > move.tells, move + " ends before it tells");
        }
    }

    @Test
    void eggsRipenOfAgeOrAllAtOnce()
    {
        assertFalse(NuncioRules.ripe(100, 3));
        assertTrue(NuncioRules.ripe(NuncioRules.RIPENS, 3));
        assertTrue(NuncioRules.ripe(NuncioRules.SWELLS, NuncioRules.EGGS));
        assertFalse(NuncioRules.ripe(NuncioRules.SWELLS - 1, NuncioRules.EGGS), "one still swelling");
    }
}
