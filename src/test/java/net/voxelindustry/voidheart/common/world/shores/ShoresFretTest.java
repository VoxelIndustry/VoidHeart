package net.voxelindustry.voidheart.common.world.shores;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The sea-fret comes once a spell, ten to twenty minutes apart, never with its dominion's Weeping; it forms over the sea, drifts inland, laps the
 * escarpment, then lifts from the escarpment back to the sea, so the strand clears last; it hides most of the land it covers but leaves thin patches, and
 * ridges stand out of it.
 */
class ShoresFretTest
{
    private static final long KEY = ShoresWeeping.key(1234L);
    private static final int  X   = VoidShores.dominionWest(2) + 200;

    @Test
    void comesOnceASpellApartAndNeverWithTheWeeping()
    {
        int came = 0, spells = 400;
        long lastStart = Long.MIN_VALUE;
        for (int dominion = 0; dominion < VoidShores.DOMINIONS; dominion++)
        {
            lastStart = Long.MIN_VALUE;
            for (long spell = 0; spell < spells; spell++)
            {
                var fret = ShoresFret.fret(KEY, dominion, spell);
                if (fret == null)
                    continue;
                came++;
                assertThat(fret[1] - fret[0]).isEqualTo(ShoresFret.LENGTH);
                assertThat(fret[1]).isLessThanOrEqualTo((spell + 1) * ShoresFret.SPELL);
                if (lastStart != Long.MIN_VALUE)
                    assertThat(fret[0] - lastStart).isGreaterThanOrEqualTo(ShoresFret.SPELL - ShoresFret.START_SPREAD);
                lastStart = fret[0];
                for (long time = fret[0]; time < fret[1]; time += 100)
                    assertThat(ShoresWeeping.weeping(KEY, dominion, time)).isFalse();
            }
        }
        // Most spells bring one; those meeting the Weeping stay away
        assertThat(came).isBetween(VoidShores.DOMINIONS * spells / 3, VoidShores.DOMINIONS * spells);
    }

    @Test
    void lastsAboutFourMinutes()
    {
        assertThat(ShoresFret.LENGTH).isBetween(4 * ShoresFret.MINUTE, 5 * ShoresFret.MINUTE);
        // The front drifts from the sea to the escarpment in two to three minutes
        assertThat(ShoresFret.DRIFTING).isBetween(2 * ShoresFret.MINUTE, 3 * ShoresFret.MINUTE);
    }

    @Test
    void formsOverTheSeaDriftsInlandAndClearsTheStrandLast()
    {
        var forming = new ShoresFret.Bank(ShoresFret.FORM / 2.0, 7, 1);
        assertThat(columnShare(forming, -70)).isGreaterThan(0);
        assertThat(columnShare(forming, 30)).isZero();

        var drifting = new ShoresFret.Bank(ShoresFret.FORM + ShoresFret.DRIFTING / 2.0, 7, 1);
        double front = drifting.front();
        assertThat(front).isBetween(150.0, 330.0);
        assertThat(columnShare(drifting, 40)).isGreaterThan(0.5F);
        assertThat(columnShare(drifting, front + ShoresFret.TONGUE + ShoresFret.TONGUE_FINE + 1)).isZero();

        var held = new ShoresFret.Bank(ShoresFret.LIFTS_AT - 1, 7, 1);
        assertThat(columnShare(held, 400)).isGreaterThan(0.5F);
        assertThat(columnShare(held, ShoresTerrain.ESCARP_TOP + 4)).isZero();

        var lifting = new ShoresFret.Bank(ShoresFret.LIFTS_AT + (ShoresFret.LENGTH - ShoresFret.LIFTS_AT) * 0.6, 7, 1);
        assertThat(columnShare(lifting, 400)).isZero();
        assertThat(columnShare(lifting, 20)).isGreaterThan(0.5F);

        var gone = new ShoresFret.Bank(ShoresFret.LENGTH, 7, 1);
        assertThat(columnShare(gone, 20)).isZero();
    }

    @Test
    void hidesMostOfTheLandItCoversButLeavesThinPatches()
    {
        var bank = new ShoresFret.Bank(ShoresFret.LIFTS_AT - 1, 99, 1);
        var field = new ShoresFret.Field(new ShoresFret.Bank[] { null, null, bank, null, null, null, null, null });
        var plan = ShoresPlan.of(1234L);
        int hidden = 0, columns = 0;
        for (int x = VoidShores.dominionWest(2) + 40; x < VoidShores.dominionWest(3) - 40; x += 3)
            for (int inland = ShoresTerrain.TIDE; inland < ShoresTerrain.MUSTERS; inland += 3)
            {
                int top = ShoresTerrain.top(plan, x, -inland);
                if (top == ShoresTerrain.NONE)
                    continue;
                columns++;
                // A player's eyes, standing on the land
                if (field.hides(x + 0.5, top + 1 + 1.62, -inland + 0.5))
                    hidden++;
            }
        double share = hidden / (double) columns;
        assertThat(share).isBetween(0.7, 0.97);
    }

    @Test
    void ridgesStandOutOfIt()
    {
        var bank = new ShoresFret.Bank(ShoresFret.LIFTS_AT - 1, 99, 1);
        for (int inland = 0; inland < ShoresTerrain.WAY; inland += 10)
        {
            double top = bank.top(X, inland);
            double over = top - ShoresTerrain.baseline(inland);
            assertThat(over).isBetween(ShoresFret.THICK - ShoresFret.TOP_WANDER, ShoresFret.THICK + ShoresFret.TOP_WANDER);
            // Fifteen blocks over the land's rise is clear, as a ridge's crest is
            assertThat(bank.at(X, ShoresTerrain.baseline(inland) + 15, inland)).isZero();
        }
    }

    @Test
    void reviewCallsStopsAndCalmsIt()
    {
        long now = 100_000;
        var called = ShoresFret.call(now, 0.5);
        var bank = ShoresFret.bank(KEY, 2, now, called[0], called[1], 0);
        assertThat(bank).isNotNull();
        assertThat(bank.elapsed()).isCloseTo(ShoresFret.LENGTH * 0.5, org.assertj.core.data.Offset.offset(1.0));

        var stop = ShoresFret.stop(KEY, 2, now, called[0], called[1], 0);
        var stopping = ShoresFret.bank(KEY, 2, now + ShoresFret.FADE / 2.0, stop[0], stop[1], 0);
        assertThat(stopping).isNotNull();
        assertThat(stopping.fade()).isBetween(0.4F, 0.6F);
        assertThat(ShoresFret.bank(KEY, 2, stop[1] + 1, stop[0], stop[1], 0)).isNull();

        // Calm holds the clock's fret off, and one stopped as calm hides it, even on the tick it starts, stays stopped once calm ends
        for (long spell = 0; spell < 40; spell++)
        {
            var fret = ShoresFret.fret(KEY, 2, spell);
            if (fret == null)
                continue;
            long mid = (fret[0] + fret[1]) / 2;
            assertThat(ShoresFret.bank(KEY, 2, mid, 0, 0, 0)).isNotNull();
            assertThat(ShoresFret.bank(KEY, 2, mid, 0, 0, mid + 1)).isNull();
            for (long at : new long[] { fret[0], mid })
            {
                var hidden = ShoresFret.stop(KEY, 2, at, 0, 0, mid + 1);
                assertThat(ShoresFret.bank(KEY, 2, mid + 2, hidden[0], hidden[1], mid + 1)).as("stopped at %d", at).isNull();
            }
            return;
        }
    }

    @Test
    void blendsAcrossABorderWithoutAWall()
    {
        var bank = new ShoresFret.Bank(ShoresFret.LIFTS_AT - 1, 99, 1);
        var field = new ShoresFret.Field(new ShoresFret.Bank[] { null, null, bank, null, null, null, null, null });
        int border = VoidShores.dominionWest(3);
        float last = field.column(border - ShoresFret.BLEND - 1, -60);
        for (double x = border - ShoresFret.BLEND; x <= border + ShoresFret.BLEND + 1; x += 1)
        {
            float here = field.column(x, -60);
            assertThat(Math.abs(here - last)).isLessThan(0.1F);
            last = here;
        }
        assertThat(field.column(border + ShoresFret.BLEND + 2, -60)).isZero();
    }

    private static float columnShare(ShoresFret.Bank bank, double inland)
    {
        float most = 0;
        for (int dx = 0; dx < 64; dx += 4)
            most = Math.max(most, bank.column(X + dx, inland));
        return most;
    }
}
