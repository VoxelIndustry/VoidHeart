package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PurseCoinsTest
{
    @Test
    void anUnsprungCoinLandsBeforeItSpringsOnItsOwn()
    {
        int snaps = PurseCoins.snapsAt(PurseCoins.HOP);
        assertTrue(snaps - PurseCoins.SPRING > PurseCoins.HOP, "A coin should land before it starts to open on its own");
    }

    @Test
    void aFoeOnItBringsTheSnapForwardButNeverBack()
    {
        int snaps = PurseCoins.snapsAt(PurseCoins.HOP);
        assertEquals(PurseCoins.HOP + 10 + PurseCoins.SPRING, PurseCoins.springs(PurseCoins.HOP + 10, snaps));
        assertEquals(snaps, PurseCoins.springs(snaps - 1, snaps), "A coin about to spring on its own should not wait longer");
    }

    @Test
    void itCatchesAFoeWalkingStraightOverIt()
    {
        assertTrue(PurseCoins.catches(PurseCoins.FASTEST), "A coin should still have a foe at the fastest walk in reach when it snaps");
        assertTrue(PurseCoins.REACH > AlmonerPattern.BITE_REACH, "A purse coin's jaw should reach wider than the Almoner's, as foes walk over it");
    }

    @Test
    void itBitesWithinItsWiderReach()
    {
        assertTrue(AlmonerPattern.bites(0, 0, 0, 0.9, 0, 0, PurseCoins.REACH));
        assertFalse(AlmonerPattern.bites(0, 0, 0, 0.9, 0, 0, AlmonerPattern.BITE_REACH));
        assertFalse(AlmonerPattern.bites(0, 0, 0, 0.7, 0, 0.8, PurseCoins.REACH));
    }
}
