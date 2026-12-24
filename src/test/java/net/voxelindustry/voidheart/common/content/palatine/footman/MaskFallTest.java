package net.voxelindustry.voidheart.common.content.palatine.footman;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MaskFallTest
{
    @Test
    void theMaskDropsBouncesAndLiesFaceUpBeforeItCrumbles()
    {
        assertEquals(MaskFall.FROM, MaskFall.height(0), 1e-9);
        double before = MaskFall.height(0);
        for (double age = 0; age < FootmanBalance.DEATH_TICKS; age += 0.1)
        {
            double height = MaskFall.height(age);
            assertTrue(height >= MaskFall.LIES - 1e-9 && height <= MaskFall.FROM + 1e-9);
            assertTrue(Math.abs(height - before) < 0.06, "it jumps at " + age);
            before = height;
        }
        double still = MaskFall.still();
        assertTrue(still < FootmanBalance.DEATH_TICKS - FootmanBalance.CRUMBLE_TICKS - 10, "it lies still from " + still);
        assertEquals(MaskFall.LIES, MaskFall.height(still + 1), 1e-9);
        assertEquals(1, MaskFall.tipped(still + 1), 1e-9);
        int strikes = 0;
        for (int age = 0; age < FootmanBalance.DEATH_TICKS; age++)
            if (MaskFall.strikes(age) > 0)
                assertEquals(++strikes, MaskFall.strikes(age));
        assertTrue(strikes >= 2 && strikes <= 5, strikes + " strikes");
    }
}
