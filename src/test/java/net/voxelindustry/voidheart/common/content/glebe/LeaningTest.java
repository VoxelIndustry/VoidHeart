package net.voxelindustry.voidheart.common.content.glebe;

import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;

import static net.minecraft.core.BlockPos.asLong;
import static org.assertj.core.api.Assertions.assertThat;

/** How far each plant of a garden bows and which way. */
class LeaningTest
{
    private static final long SPOT = asLong(100, 64, -40);

    @Test
    void whatStandsOnTheSpotDoesNotMove()
    {
        for (int step = 0; step <= Leaning.STEPS; step++)
            assertThat(Leaning.of(SPOT, step, 100, 64, -40)).isNull();
        assertThat(Leaning.of(SPOT, 0, 104, 64, -40)).as("before the first step").isNull();
    }

    @Test
    void everyPlantBowsTowardItWithinAFewDegrees()
    {
        for (int x = -30; x <= 30; x++)
            for (int z = -30; z <= 30; z++)
            {
                var bows = Leaning.of(SPOT, Leaning.STEPS, 100 + x, 64, -40 + z);
                if (x == 0 && z == 0)
                    continue;
                assertThat(bows).as("%s, %s", x, z).isNotNull();
                double far = Math.sqrt(x * x + z * z);
                assertThat((-x * bows.x() - z * bows.z()) / far).isGreaterThan(Math.cos(Math.toRadians(7.1)));
                assertThat(bows.y()).isZero();
            }
    }

    @Test
    void theOnesNearItBowMostAndNoneBowsBackAsItGoesOn()
    {
        assertThat(mean(4, 8)).isGreaterThan(mean(18, 22) * 1.2);
        assertThat(mean(34, 40)).isBetween(0.2, 0.4);
        for (int x = 1; x < 40; x++)
        {
            float before = 0;
            for (int step = 1; step <= Leaning.STEPS; step++)
            {
                var bows = Leaning.of(SPOT, step, 100 + x, 64, -37);
                float amount = bows == null ? 0 : bows.amount();
                assertThat(amount).isBetween(before, 1F);
                before = amount;
            }
        }
    }

    private static double mean(int from, int to)
    {
        double sum = 0;
        int count = 0;
        for (int x = from; x <= to; x++)
            for (int z = -3; z <= 3; z++, count++)
                sum += Leaning.of(SPOT, Leaning.STEPS, 100 + x, 64, -40 + z).amount();
        return sum / count;
    }

    @Test
    void someLagAStep()
    {
        int late = 0;
        for (int x = 0; x < 20; x++)
            for (int z = 0; z < 20; z++)
                if (Leaning.of(SPOT, 1, 103 + x, 64, -37 + z) == null)
                    late++;
        assertThat(late).isBetween(400 / 10, 400 / 4);
    }

    @Test
    void whatAChunkIsToldReadsBackTheSame()
    {
        var told = new LeaningPatches(java.util.List.of(LeaningPatches.STILL, new LeaningPatches.Patch(3, SPOT), LeaningPatches.STILL, new LeaningPatches.Patch(1, asLong(-5, -60, 9))));
        var buffer = Unpooled.buffer();
        LeaningPatches.STREAM_CODEC.encode(buffer, told);
        assertThat(LeaningPatches.STREAM_CODEC.decode(buffer)).isEqualTo(told);
        assertThat(told.at(-3, 7).step()).as("the far half of its chunk along x").isEqualTo(3);
        assertThat(told.at(-3, 8).step()).isEqualTo(1);
        assertThat(told.at(-16, -16).step()).isZero();
    }
}
