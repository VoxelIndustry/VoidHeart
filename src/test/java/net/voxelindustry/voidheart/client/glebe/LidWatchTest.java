package net.voxelindustry.voidheart.client.glebe;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** When an eye of a Teeming harvest opens, shuts and turns. */
class LidWatchTest
{
    private static final int EYES = 2000;

    /** One that opens, as wide as any. */
    private static LidWatch waking(long after)
    {
        for (long seed = after; seed < after + EYES; seed++)
        {
            var watch = new LidWatch(seed);
            for (int tick = 0; tick < 40; tick++)
                watch.tick(true, false, 0, 0, 0);
            if (watch.rows(4) == 3)
            {
                var fresh = new LidWatch(seed);
                return fresh;
            }
        }
        throw new AssertionError("Not one of " + EYES + " eyes opened wide");
    }

    private static int opensAfter(LidWatch watch, boolean near, boolean stared, int side)
    {
        for (int tick = 1; tick <= 400; tick++)
        {
            watch.tick(near, stared, side, 0, 0);
            if (watch.rows(4) > 0)
                return tick;
        }
        return -1;
    }

    @Test
    void nobodyNearLeavesItShut()
    {
        assertThat(opensAfter(waking(1), false, false, 0)).isEqualTo(-1);
    }

    @Test
    void itOpensAMomentAfterSomeoneComes()
    {
        var watch = waking(1);
        assertThat(opensAfter(watch, true, false, 0)).isBetween(LidWatch.WAITS_LEAST, LidWatch.WAITS_MOST + LidWatch.LIFTS);
        for (int tick = 0; tick < LidWatch.LIFTS; tick++)
            watch.tick(true, false, 0, 0, 0);
        assertThat(watch.rows(4)).isEqualTo(3);
        assertThat(watch.rows(3)).isEqualTo(2);
    }

    @Test
    void staredAtItShutsAndStaysSoAWhile()
    {
        var watch = waking(1);
        for (int tick = 0; tick < 40; tick++)
            watch.tick(true, false, 0, 0, 0);
        for (int tick = 0; tick < LidWatch.DROPS; tick++)
            watch.tick(true, true, 0, 0, 0);
        assertThat(watch.rows(4)).isZero();
        assertThat(opensAfter(watch, true, false, 0)).isGreaterThanOrEqualTo(LidWatch.SHY);
    }

    @Test
    void itShutsBeforeItLooksOutOfAnotherSide()
    {
        var watch = waking(1);
        for (int tick = 0; tick < 40; tick++)
            watch.tick(true, false, 0, 0, 0);
        int last = watch.side();
        boolean turned = false;
        for (int tick = 0; tick < 40; tick++)
        {
            int before = watch.rows(4);
            watch.tick(true, false, 3, 0, 0);
            if (watch.side() != last)
            {
                assertThat(before).as("rows open as it turned").isZero();
                turned = true;
            }
            last = watch.side();
        }
        assertThat(turned).isTrue();
        assertThat(last).isEqualTo(3);
        assertThat(watch.rows(4)).isEqualTo(3);
    }

    @Test
    void itLooksWhereTheyAreInJumps()
    {
        var watch = waking(1);
        for (int tick = 0; tick < 40; tick++)
            watch.tick(true, false, 0, -1, 0);
        int left = watch.picture(3);
        watch.tick(true, false, 0, 1, 0);
        int changed = 0, right = left;
        for (int tick = 0; tick < 21; tick++)
        {
            watch.tick(true, false, 0, 1, 0);
            if (watch.picture(3) != right && watch.rows(3) == 2)
            {
                right = watch.picture(3);
                changed++;
            }
        }
        assertThat(right).isEqualTo(left + 2);
        assertThat(changed).as("jumps").isEqualTo(1);
    }

    /** Every picture it asks for is one the sheet has. */
    @Test
    void aboutOneInFiveNeverOpensAndNoneOpenTogether()
    {
        int sleeping = 0;
        var opened = new java.util.TreeSet<Integer>();
        for (long seed = 0; seed < EYES; seed++)
        {
            var watch = new LidWatch(seed);
            int after = -1;
            for (int tick = 0; tick < 300; tick++)
            {
                watch.tick(true, false, 0, (float) Math.sin(tick * 0.1) * 2, (float) Math.cos(tick * 0.07) * 2);
                if (after < 0 && watch.rows(4) > 0)
                    after = tick;
                assertThat(watch.picture(4)).isBetween(-1, 7);
                assertThat(watch.picture(3)).isBetween(-1, 5);
                assertThat(watch.picture(4) < 0).isEqualTo(watch.rows(4) == 0);
            }
            if (after < 0)
                sleeping++;
            else
                opened.add(after);
        }
        assertThat(sleeping).isBetween(EYES / LidWatch.SLEEPERS * 8 / 10, EYES / LidWatch.SLEEPERS * 12 / 10);
        assertThat(opened).hasSizeGreaterThan(8);
    }
}
