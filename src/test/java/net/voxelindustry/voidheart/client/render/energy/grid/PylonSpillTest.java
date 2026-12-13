package net.voxelindustry.voidheart.client.render.energy.grid;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PylonSpillTest
{
    @Test
    void anOverloadedPylonSpitsSparksAtItsPace()
    {
        var spill = new PylonSpill(7);
        int spat = 0;
        int before = 0;
        for (int tick = 0; tick < 400; tick++)
        {
            spill.tick(true);
            spat += Math.max(0, spill.sparks().size() - before);
            before = spill.sparks().size();
        }
        // Every 3 to 8 ticks, a pair now and then: between about 50 and 175 over 20 seconds
        assertThat(spat).isBetween(400 / PylonSpill.SPARK_EVERY_MAX, (int) (400 / PylonSpill.SPARK_EVERY_MIN * 1.4));
        assertThat(spill.sparks().size()).isLessThanOrEqualTo(8);
    }

    @Test
    void sparksArcOutwardAndFall()
    {
        var spill = new PylonSpill(3);
        while (spill.sparks().isEmpty())
            spill.tick(true);
        var spark = spill.sparks().getFirst();
        var start = spark.at(0);
        var end = spark.at(spark.life());
        float outStart = start.x * start.x + start.z * start.z;
        float outEnd = end.x * end.x + end.z * end.z;
        assertThat(outEnd).isGreaterThan(outStart);
        assertThat(end.y).isLessThan(spark.at(2).y);
        float reach = (float) Math.sqrt(outEnd) - (float) Math.sqrt(outStart);
        assertThat(reach).isBetween(0.2F, 1.2F);
    }

    @Test
    void underItsCapItStopsWithinHalfASecond()
    {
        var spill = new PylonSpill(11);
        for (int tick = 0; tick < 100; tick++)
            spill.tick(true);
        for (int tick = 0; tick < PylonSpill.SPARK_TICKS_MAX; tick++)
            spill.tick(false);
        assertThat(spill.sparks()).isEmpty();
        assertThat(spill.droppedOut()).isFalse();
        assertThat(spill.spent()).isTrue();
    }

    @Test
    void theGlowDropsOutBrieflyEverySecondOrThree()
    {
        var spill = new PylonSpill(5);
        int dropouts = 0;
        int dark = 0;
        boolean was = false;
        for (int tick = 0; tick < 1200; tick++)
        {
            spill.tick(true);
            if (spill.droppedOut())
            {
                dark++;
                if (!was)
                    dropouts++;
            }
            was = spill.droppedOut();
        }
        assertThat(dropouts).isBetween(1200 / PylonSpill.DROPOUT_EVERY_MAX - 2, 1200 / PylonSpill.DROPOUT_EVERY_MIN);
        assertThat(dark).isLessThanOrEqualTo(dropouts * PylonSpill.DROPOUT_TICKS_MAX);
    }

    @Test
    void anIdlePylonNeverSpills()
    {
        var spill = new PylonSpill(1);
        for (int tick = 0; tick < 200; tick++)
            spill.tick(false);
        assertThat(spill.sparks()).isEmpty();
        assertThat(spill.droppedOut()).isFalse();
    }
}
