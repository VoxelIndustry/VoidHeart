package net.voxelindustry.voidheart.common.content.palatine.keeper;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StolenLiftTest
{
    @Test
    void eachPassTakesAThird()
    {
        assertEquals(1, StolenLift.after(0));
        assertEquals(2, StolenLift.after(1));
        assertEquals(StolenLift.THIRDS, StolenLift.after(2));
        assertEquals(StolenLift.THIRDS, StolenLift.after(StolenLift.THIRDS));
    }

    @Test
    void aMountKeepsWhatItLostUnderAnotherRider()
    {
        assertEquals(1, StolenLift.carried(1, 0));
        assertEquals(StolenLift.THIRDS, StolenLift.carried(1, 2));
        assertEquals(StolenLift.THIRDS, StolenLift.carried(StolenLift.THIRDS, 0));
    }
}
