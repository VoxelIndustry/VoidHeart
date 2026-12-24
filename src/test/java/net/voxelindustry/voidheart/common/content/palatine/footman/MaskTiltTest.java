package net.voxelindustry.voidheart.common.content.palatine.footman;

import net.voxelindustry.voidheart.common.content.palatine.footman.MaskTilt.Kind;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class MaskTiltTest
{
    @Test
    void theMaskGoesOverHoldsAndSpringsBackInShrinkingBounces()
    {
        var random = new Random(4);
        for (int n = 0; n < 500; n++)
        {
            for (var kind : Kind.values())
            {
                int seed = MaskTilt.seed(kind, random.nextInt());
                var cock = MaskTilt.of(seed);
                assertNotEquals(0, seed);
                assertEquals(kind, cock.kind());
                assertEquals(0, cock.rolled(0), 1e-6);
                assertEquals(1, cock.amount(cock.goes()), 1e-4);
                assertEquals(0, cock.amount(cock.settled()), 1e-4);
                double last = 1;
                int bounces = 0;
                for (int age = cock.goes() + 1; age <= cock.settled(); age++)
                {
                    int bounce = cock.bounce(age);
                    if (bounce == 0)
                        continue;
                    assertEquals(++bounces, bounce);
                    double out = cock.amount(age);
                    assertTrue(Math.abs(out) < last && Math.abs(out) > 0.05, "bounce " + bounce + " goes to " + out + " after " + last);
                    assertEquals(bounce % 2 == 1, out < 0, "each bounce turns back from the other side");
                    last = Math.abs(out);
                }
                assertEquals(MaskTilt.BOUNCES, bounces);
            }
        }
    }

    @Test
    void theMaskNeverJumps()
    {
        for (var kind : Kind.values())
        {
            var cock = MaskTilt.of(MaskTilt.seed(kind, 77));
            float before = cock.amount(0);
            for (float age = 0; age <= cock.settled() + 5; age += 0.05F)
            {
                float now = cock.amount(age);
                assertTrue(Math.abs(now - before) < 0.08, kind + " jumps at " + age);
                before = now;
            }
        }
    }

    @Test
    void noTwoOfARankMoveAlikeAndALookGivesTimeToGetOutOfSight()
    {
        var seen = new HashSet<String>();
        int left = 0;
        for (int n = 0; n < 64; n++)
        {
            var cock = MaskTilt.of(MaskTilt.seed(Kind.LOOK, n * 7919));
            seen.add(cock.side() + " " + cock.roll() + " " + cock.delay() + " " + cock.hold());
            left += cock.side() < 0 ? 1 : 0;
            assertTrue(cock.roll() >= 40 && cock.roll() <= 75);
            assertTrue(cock.settled() >= 45 && cock.settled() <= 85, "a look lasts " + cock.settled());
        }
        assertTrue(seen.size() > 58, seen.size() + " of 64 differ");
        assertTrue(left > 16 && left < 48, left + " of 64 tilt left");
    }

    @Test
    void aBlowsMaskIsLetGoAsTheGlaiveComesDown()
    {
        var cock = MaskTilt.of(MaskTilt.seed(Kind.BLOW, 5));
        assertTrue(cock.goes() < FootmanBalance.LAND_TICKS && cock.goes() > FootmanBalance.LAND_TICKS - 4);
    }
}
