package net.voxelindustry.voidheart.common.content.abomination.indwelling;

import org.junit.jupiter.api.Test;

import java.util.List;

import static net.voxelindustry.voidheart.common.content.abomination.indwelling.IndwellingRules.Action.*;
import static org.junit.jupiter.api.Assertions.*;

class IndwellingRulesTest
{
    @Test
    void everyCreatureBites()
    {
        assertEquals(List.of(BITE), IndwellingRules.bar(false, false, false));
    }

    @Test
    void partsAddTheirActionsInOrder()
    {
        assertEquals(List.of(BITE, RAM, SPIT, GATHER), IndwellingRules.bar(true, true, true));
        assertEquals(List.of(BITE, SPIT), IndwellingRules.bar(false, true, false));
    }

    @Test
    void lastSlotAlwaysReturnsAndEmptySlotsDoNothing()
    {
        var bar = IndwellingRules.bar(true, false, false);
        assertEquals(RETURN, IndwellingRules.at(bar, IndwellingRules.RETURN_SLOT));
        assertEquals(RAM, IndwellingRules.at(bar, 1));
        assertNull(IndwellingRules.at(bar, 2));
        assertNull(IndwellingRules.at(bar, -1));
    }

    @Test
    void holdSnapsPastReachOrAcrossLevels()
    {
        assertTrue(IndwellingRules.holds(true, IndwellingRules.REACH));
        assertFalse(IndwellingRules.holds(true, IndwellingRules.REACH + 0.1));
        assertFalse(IndwellingRules.holds(false, 1));
    }
}
