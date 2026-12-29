package net.voxelindustry.voidheart.client.render.overgrowth;

import net.voxelindustry.voidheart.common.invasion.overgrowth.NuncioPosture;
import net.voxelindustry.voidheart.common.invasion.overgrowth.NuncioRules.Move;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NuncioShapeTest
{
    @Test
    void itsRobeKeepsOverTheGroundThroughEveryMove()
    {
        for (var move : Move.values())
            for (int age = 0; age <= move.ends; age += 4)
                for (var piece : NuncioShape.robe(NuncioPosture.at(move, age, age), 77, 1, age))
                    for (var row : piece.rows())
                        for (var at : new Vector3f[] { row.left(), row.middle(), row.right() })
                        {
                            assertTrue(at.isFinite(), move + " tears it at " + age);
                            assertTrue(at.y > 0.1F, move + " has it " + at.y + " into the ground at " + age);
                            assertTrue(Math.hypot(at.x, at.z) < 40, move + " flings it out to " + at);
                        }
    }

    @Test
    void itReachesTheGroundAndNoHigherThanItsNeck()
    {
        var robe = NuncioShape.robe(NuncioPosture.at(Move.STANDS, 0, 0), 3, 0, 0);
        assertEquals(NuncioShape.pieces(), robe.size());
        float low = 99, high = 0;
        for (var piece : robe)
            for (var row : piece.rows())
            {
                low = Math.min(low, row.middle().y);
                high = Math.max(high, row.middle().y);
            }
        assertTrue(low < 1.5F, "it hangs " + low + " over the ground");
        assertTrue(high <= NuncioPosture.NECK);
    }

    @Test
    void theDarkUnderItStaysUnderIt()
    {
        for (int up = 3; up < 40; up++)
        {
            double out = 0;
            for (var piece : NuncioShape.robe(NuncioPosture.at(Move.STANDS, 0, 0), 3, 0, 0))
                for (var row : piece.rows())
                    if (Math.abs(row.middle().y - up) < 2)
                        out = Math.max(out, Math.hypot(row.middle().x, row.middle().z));
            assertTrue(out > NuncioShape.core(up), "the dark shows through " + up + " up");
        }
    }

    @Test
    void itsArmsReachItsHands()
    {
        for (var move : Move.values())
            for (int age = 0; age <= Math.min(38, move.ends); age++)
                for (boolean left : new boolean[] { true, false })
                {
                    var posture = NuncioPosture.at(move, age, age);
                    var shoulder = posture.shoulder(left);
                    var wrist = posture.hand(left).wrist();
                    var elbow = NuncioShape.elbow(shoulder, wrist, left);
                    assertTrue(shoulder.distance(wrist) < NuncioShape.ARM * 2 + 6, move + " stretches an arm to " + shoulder.distance(wrist) + " at " + age);
                    assertEquals(shoulder.distance(elbow), elbow.distance(wrist), 0.1);
                }
    }

    @Test
    void aRipeEggIsTheSameEggWithASeamAllRoundIt()
    {
        for (int size = 0; size < NuncioShape.sizes(); size++)
        {
            assertTrue(NuncioShape.egg(size, false).stream().allMatch(face -> face.kind() == NuncioShape.Kind.SHELL));
            var ways = new java.util.HashSet<String>();
            for (var face : NuncioShape.egg(size, true))
                if (face.kind() == NuncioShape.Kind.SEAM && face.axis() != 1)
                    ways.add(face.axis() + "" + face.positive());
            assertEquals(4, ways.size(), "its seam doesn't go round");
        }
    }

    @Test
    void itsLidsCoverItsEye()
    {
        for (var face : NuncioShape.eye())
            assertTrue(face.axis() != 1 || !face.positive() || face.plane() <= NuncioShape.EYE);
        assertTrue(NuncioShape.eye().stream().anyMatch(face -> face.kind() == NuncioShape.Kind.PUPIL));
        assertFalse(NuncioShape.lid(true).isEmpty());
        assertEquals(NuncioShape.lid(true).size(), NuncioShape.lid(false).size(), 4);
    }
}
