package net.voxelindustry.voidheart.client.render.overgrowth;

import net.voxelindustry.voidheart.common.invasion.overgrowth.DaughterRules;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WhorlShapeTest
{
    private interface Each
    {
        void at(int whorl, int petal);
    }

    private static void petals(Each each)
    {
        for (int whorl = 0; whorl < DaughterRules.WHORLS; whorl++)
            for (int petal = 0; petal < WhorlShape.PETALS[whorl]; petal++)
                each.at(whorl, petal);
    }

    private static double out(PetalSpine.Row row)
    {
        return Math.hypot(row.x(), row.z());
    }

    @Test
    void shutItsPetalsCloseOverItsEye()
    {
        petals((whorl, petal) ->
        {
            var rows = WhorlShape.rows(whorl, petal, 0, 0, 0, 1, -1, 0);
            var tip = rows[rows.length - 1];
            // Nearer the middle than half a petal's width, so that those across from one another meet over it
            assertTrue(out(tip) < WhorlShape.HALF[whorl], "petal " + petal + " of whorl " + whorl + " ends " + out(tip) + " pixels out");
            assertTrue(tip.y() > 12, "it ends " + tip.y() + " pixels up, under the top of its eye");
        });
    }

    @Test
    void openTheyCupItAThirdOfTheWayUp()
    {
        petals((whorl, petal) ->
        {
            var rows = WhorlShape.rows(whorl, petal, 1, 0, 0, 1, -1, 0);
            var tip = rows[rows.length - 1];
            assertTrue(tip.y() > rows[0].y() + 4 && tip.y() < 20, "its tip is " + tip.y() + " up");
            assertTrue(out(tip) > out(rows[0]) + 5, "it doesn't open");
            for (var row : rows)
                assertEquals(1, Math.sqrt(row.faceX() * row.faceX() + row.faceY() * row.faceY() + row.faceZ() * row.faceZ()), 1.0E-3);
        });
    }

    @Test
    void flatTheyLieLowAndReachFurthest()
    {
        petals((whorl, petal) ->
        {
            var flat = WhorlShape.rows(whorl, petal, 1, 1, 0, 1, -1, 0);
            var open = WhorlShape.rows(whorl, petal, 1, 0, 0, 1, -1, 0);
            assertTrue(out(flat[flat.length - 1]) > out(open[open.length - 1]));
            assertTrue(flat[flat.length - 1].y() < 8 && flat[flat.length - 1].y() > -1.5, "its tip lies " + flat[flat.length - 1].y() + " up");
        });
    }

    @Test
    void peeledTheyLieOnTheGroundRoundItAndSinkInTheEnd()
    {
        petals((whorl, petal) ->
        {
            var lying = WhorlShape.rows(whorl, petal, 1, 0, 0, 1, 40, 0);
            for (var row : lying)
                assertTrue(row.y() > 0 && row.y() < 2.5 && out(row) > out(WhorlShape.rows(whorl, petal, 1, 0, 0, 1, -1, 0)[0]), "it lies at " + row);
            for (var row : WhorlShape.rows(whorl, petal, 1, 0, 0, 1, DaughterRules.SHEDS, 0))
                assertTrue(row.y() < 0.6, "it is left " + row.y() + " up");
        });
    }
}
