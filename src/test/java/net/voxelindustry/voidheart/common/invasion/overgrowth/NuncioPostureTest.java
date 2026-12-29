package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.voxelindustry.voidheart.common.invasion.overgrowth.NuncioRules.Move;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NuncioPostureTest
{
    /** Its moves share how it rests, which nothing it is asked may change. */
    @Test
    void itHoldsItselfTheSameHoweverOftenItIsAsked()
    {
        var first = new Vector3f(NuncioPosture.at(Move.STANDS, 0, 40).hand(true).wrist());
        for (int i = 0; i < 1000; i++)
            for (var move : Move.values())
                NuncioPosture.at(move, i % 60, i);
        assertEquals(0, first.distance(NuncioPosture.at(Move.STANDS, 0, 40).hand(true).wrist()), 1.0E-4);
    }

    @Test
    void nothingOfItJumps()
    {
        for (var move : Move.values())
            for (int side = 0; side < 2; side++)
            {
                var last = NuncioPosture.at(move, 0, 0).hand(side == 0).wrist();
                for (float age = 0.25F; age <= move.ends; age += 0.25F)
                {
                    var at = NuncioPosture.at(move, age, age);
                    var wrist = at.hand(side == 0).wrist();
                    assertTrue(wrist.distance(last) < 6, move + " has a hand leap by " + wrist.distance(last) + " at " + age);
                    assertEquals(1, at.hand(side == 0).fingers().length(), 1.0E-3);
                    assertEquals(1, at.hand(side == 0).palm().length(), 1.0E-3);
                    last = wrist;
                }
            }
    }

    @Test
    void everyMoveEndsAsItRests()
    {
        for (var move : new Move[] { Move.GIVES, Move.LAYS, Move.BLESSES, Move.CLAPS, Move.LOBS })
            for (boolean left : new boolean[] { true, false })
                assertEquals(0, NuncioPosture.at(move, move.ends, 0).hand(left).wrist().distance(NuncioPosture.at(Move.STANDS, 0, 0).hand(left).wrist()), 0.05, move + "");
    }

    @Test
    void itsHandsMirrorEachOther()
    {
        var posture = NuncioPosture.at(Move.GIVES, 40, 0);
        assertTrue(posture.hand(true).wrist().x > 0);
        assertEquals(posture.hand(true).wrist().x, -posture.hand(false).wrist().x, 1.5);
        assertEquals(posture.hand(true).palm().x, -posture.hand(false).palm().x, 1.0E-4);
    }

    /** In a blade's reach bowed, over it standing: 3 blocks from an eye 1.6 up. */
    @Test
    void itsHaloComesWithinABladesReachOnlyAsItBows()
    {
        var stands = NuncioPosture.at(Move.STANDS, 0, 0);
        var bows = NuncioPosture.at(Move.LAYS, 30, 0);
        assertFalse(stands.bowed());
        assertTrue(bows.bowed());
        assertTrue(stands.halo(0, 0, 0).y > 45);
        assertTrue(bows.halo(0, 0, 0).y < 32, "it only comes down to " + bows.halo(0, 0, 0).y);
        assertTrue(bows.halo(0, 0, 0).z > 12);
    }

    @Test
    void itsEggsKeepApart()
    {
        for (int seed = 0; seed < 40; seed++)
        {
            var posture = NuncioPosture.at(Move.STANDS, 0, 0);
            for (int slot = 0; slot < NuncioRules.EGGS; slot++)
                assertTrue(posture.egg(seed, slot, 1).distance(posture.egg(seed, (slot + 1) % NuncioRules.EGGS, 1)) > 3.5, "two eggs share a place");
        }
    }

    @Test
    void itFallsEmptyBeforeItsHandsDrop()
    {
        assertEquals(0, NuncioPosture.at(Move.STANDS, 500, 0).emptied());
        assertEquals(1, NuncioPosture.at(Move.FALLS, 36, 0).emptied(), 1.0E-4);
        assertTrue(NuncioPosture.at(Move.FALLS, 36, 0).hand(true).wrist().y > 20);
        assertTrue(NuncioPosture.at(Move.FALLS, 60, 0).hand(true).wrist().y < 4);
        assertEquals(1, NuncioPosture.at(Move.FALLS, 60, 0).left());
        assertEquals(0, NuncioPosture.at(Move.FALLS, Move.FALLS.ends, 0).left(), 1.0E-4);
    }
}
