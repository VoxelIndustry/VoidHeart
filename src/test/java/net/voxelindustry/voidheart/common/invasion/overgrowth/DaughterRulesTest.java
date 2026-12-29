package net.voxelindustry.voidheart.common.invasion.overgrowth;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DaughterRulesTest
{
    @Test
    void itIsPeeledWhorlByWhorlAndThenItsEye()
    {
        var body = DaughterRules.Body.WHOLE;
        // However hard a blow, one whorl at most comes away
        body = body.struck(500);
        assertEquals(2, body.whorls());
        body = body.struck(39);
        assertEquals(2, body.whorls());
        body = body.struck(1).struck(40);
        assertEquals(0, body.whorls());
        assertFalse(body.cut());
        assertFalse(body.struck(19).cut());
        assertTrue(body.struck(19).struck(1).cut());
    }

    @Test
    void leftAloneAWhorlComesBackEachSpell()
    {
        var body = new DaughterRules.Body(0, 12);
        assertEquals(body, body.mended(0));
        assertEquals(new DaughterRules.Body(1, 0), body.mended(1));
        assertEquals(DaughterRules.Body.WHOLE, body.mended(40));
        assertEquals(DaughterRules.Body.WHOLE, new DaughterRules.Body(3, 25).mended(1));
    }

    @Test
    void itLiesFlatForASecondThenShutsAndOpensAgainBeforeTheNext()
    {
        assertEquals(0, DaughterRules.flat(0));
        assertEquals(1, DaughterRules.flat(DaughterRules.LIES_FLAT - 1));
        assertEquals(0, DaughterRules.shut(DaughterRules.LIES_FLAT - 1));
        assertEquals(1, DaughterRules.shut(DaughterRules.STAYS_SHUT - 1));
        assertEquals(0, DaughterRules.shut(DaughterRules.OPENS_AGAIN));
        assertTrue(DaughterRules.OPENS_AGAIN < DaughterRules.SNAPS_EVERY);
        for (float since = 0.1F; since < DaughterRules.OPENS_AGAIN; since += 0.1F)
            assertTrue(Math.abs(DaughterRules.shut(since) - DaughterRules.shut(since - 0.1F)) < 0.1F, "it jumps at " + since);
    }

    @Test
    void itReachesWhoStandsByItAndNobodyFurther()
    {
        assertTrue(DaughterRules.reaches(2.4, 0, 0.6F));
        assertFalse(DaughterRules.reaches(3, 0, 0.6F));
        assertFalse(DaughterRules.reaches(1, 2.5, 0.6F));
    }

    @Test
    void aDaughterNeverComesFurtherThanANursery()
    {
        var kinds = java.util.stream.IntStream.range(0, 12).mapToObj(i -> new KindTally.Kind("minecraft:kind_" + i, false)).toList();
        assertEquals(OvergrowthStage.EDEN, new KindTally(kinds).stage());
        assertEquals(OvergrowthStage.NURSERY, new KindTally(kinds, OvergrowthStage.NURSERY).stage());
        assertEquals(OvergrowthStage.BLOOM, new KindTally(List.of(), OvergrowthStage.NURSERY).stage());
    }

    @Test
    void itIsSmallerWithEachWhorlGone()
    {
        for (int whorls = 1; whorls <= DaughterRules.WHORLS; whorls++)
        {
            assertTrue(DaughterRules.across(whorls) > DaughterRules.across(whorls - 1));
            assertTrue(DaughterRules.tall(whorls) > DaughterRules.tall(whorls - 1));
        }
        assertEquals(1, DaughterRules.swollen(DaughterRules.SWELLS));
    }
}
