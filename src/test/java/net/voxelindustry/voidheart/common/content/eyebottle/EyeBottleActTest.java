package net.voxelindustry.voidheart.common.content.eyebottle;

import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EyeBottleActTest
{
    private static final int PICKS = 20_000;

    @Test
    void noActRepeatsAndNoLivelyOneFollowsAnother()
    {
        var random = new Random(7);
        EyeBottleAct last = null;
        for (int i = 0; i < PICKS; i++)
        {
            var act = EyeBottleAct.next(last, random);
            assertNotEquals(last, act);
            if (last != null && last.isLively())
                assertTrue(!act.isLively(), "Lively act " + act + " right after " + last);
            last = act;
        }
    }

    @Test
    void everyActComesUpAndLivelyOnesStayRare()
    {
        var random = new Random(11);
        var counts = new EnumMap<EyeBottleAct, Integer>(EyeBottleAct.class);
        EyeBottleAct last = null;
        for (int i = 0; i < PICKS; i++)
        {
            last = EyeBottleAct.next(last, random);
            counts.merge(last, 1, Integer::sum);
        }

        assertEquals(EyeBottleAct.values().length, counts.size());
        int lively = counts.entrySet().stream().filter(entry -> entry.getKey().isLively()).mapToInt(entry -> entry.getValue()).sum();
        double share = lively / (double) PICKS;
        assertTrue(share > 0.08 && share < 0.25, "Lively share " + share);
    }
}
