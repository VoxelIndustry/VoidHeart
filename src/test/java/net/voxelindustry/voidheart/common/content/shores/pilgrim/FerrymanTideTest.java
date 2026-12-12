package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class FerrymanTideTest
{
    private static final int WIDTH = 23;

    @Test
    void itOnlyRunsFromTheFirstRuneAndStartsOut()
    {
        assertThat(FerrymanTide.level(FerrymanTide.midst(2, 0), 0)).isZero();
        for (int broken = 1; broken <= 10; broken++)
        {
            assertThat(FerrymanTide.level(0, broken)).as("out as it starts at %d", broken).isZero();
            assertThat(FerrymanTide.level(FerrymanTide.midst(1, broken), broken)).as("coming in").isBetween(0.05F, 0.95F);
            assertThat(FerrymanTide.level(FerrymanTide.midst(2, broken), broken)).as("high").isEqualTo(1);
            assertThat(FerrymanTide.level(FerrymanTide.midst(3, broken), broken)).as("going out").isBetween(0.05F, 0.95F);
            assertThat(FerrymanTide.rising(FerrymanTide.midst(1, broken), broken)).isTrue();
            assertThat(FerrymanTide.falling(FerrymanTide.midst(3, broken), broken)).isTrue();
            // Round and round
            int period = FerrymanTide.period(broken);
            assertThat(FerrymanTide.level(FerrymanTide.midst(2, broken) + period * 3L, broken)).isEqualTo(1);
        }
    }

    @Test
    void eachRuneBringsItHigherAndRoundFaster()
    {
        for (int broken = 2; broken <= 11; broken++)
        {
            assertThat(FerrymanTide.reach(broken)).as("reach at %d", broken).isGreaterThanOrEqualTo(FerrymanTide.reach(broken - 1));
            assertThat(FerrymanTide.period(broken)).as("period at %d", broken).isLessThanOrEqualTo(FerrymanTide.period(broken - 1));
            assertThat(FerrymanTide.period(broken)).isGreaterThanOrEqualTo(FerrymanTide.QUICKEST);
        }
        assertThat(FerrymanTide.reach(FerrymanTide.FULL_AT - 1)).isGreaterThan(FerrymanTide.reach(1));
        assertThat(FerrymanTide.period(FerrymanTide.FULL_AT)).isLessThan(FerrymanTide.period(1));
    }

    @Test
    void itMovesSmoothlyTickToTick()
    {
        for (int broken = 1; broken <= 11; broken++)
            for (long age = 1; age < FerrymanTide.period(broken) * 2L; age++)
                assertThat(Math.abs(FerrymanTide.level(age, broken) - FerrymanTide.level(age - 1, broken))).as("at %d, %d", broken, age).isLessThan(0.05F);
    }

    @Test
    void shortOfItsFullRunesHighWaterLeavesTheAisleDry()
    {
        for (int broken = 1; broken < FerrymanTide.FULL_AT; broken++)
        {
            int period = FerrymanTide.period(broken);
            for (long age = 0; age < period; age++)
                for (int z = 0; z < 64; z++)
                    assertThat(FerrymanTide.covers(age, broken, WIDTH / 2.0, z + 0.5, 0, WIDTH)).as("aisle at %d, %d, %d", broken, age, z).isFalse();
            // and its high water always reaches in past the wall's foot
            long high = FerrymanTide.midst(2, broken);
            for (int z = 0; z < 64; z++)
            {
                assertThat(FerrymanTide.covers(high, broken, 0.5, z + 0.5, 0, WIDTH)).isTrue();
                assertThat(FerrymanTide.covers(high, broken, WIDTH - 0.5, z + 0.5, 0, WIDTH)).isTrue();
            }
        }
    }

    @Test
    void fromItsFullRunesHighWaterCoversTheWholeOpenFloor()
    {
        for (long seed : new long[] { 1, 42, 9001 })
        {
            var plan = ShoresPlan.of(seed);
            for (int dominion = 0; dominion < 8; dominion++)
            {
                var citadel = plan.citadel(dominion);
                if (citadel == null)
                    continue;
                int[] hall = citadel.hall();
                for (int broken = FerrymanTide.FULL_AT; broken <= 10; broken++)
                {
                    int period = FerrymanTide.period(broken);
                    float highFrom = (FerrymanTide.LOW_SHARE + FerrymanTide.RISE_SHARE) * period;
                    float highTo = highFrom + FerrymanTide.HIGH_SHARE * period;
                    for (long age = (long) Math.ceil(highFrom); age < highTo; age += 5)
                        for (int[] cell : citadel.hallFloor())
                            assertThat(FerrymanTide.covers(age, broken, cell[0] + 0.5, cell[1] + 0.5, hall[0], hall[3] + 1))
                                    .as("%d, %d, cell %d %d at %d", seed, dominion, cell[0], cell[1], age).isTrue();
                }
            }
        }
    }

    @Test
    void aBrokenRuneCarriesItOnFromWhereItStood()
    {
        for (int was = 1; was < FerrymanTide.FULL_AT; was++)
        {
            int now = was + 1;
            int period = FerrymanTide.period(was);
            for (long age = 0; age < period; age += 7)
            {
                long started = FerrymanTide.restart(age, was, now);
                double before = FerrymanTide.reach(was) * FerrymanTide.level(age, was);
                double after = FerrymanTide.reach(now) * FerrymanTide.level(started, now);
                assertThat(after).as("front at %d, %d", was, age).isCloseTo(before, within(0.25));
                if (FerrymanTide.level(age, was) <= 0)
                    assertThat(started).as("out, it starts afresh").isZero();
                else if (FerrymanTide.falling(age, was))
                    assertThat(FerrymanTide.falling(started, now)).as("still going out at %d, %d", was, age).isTrue();
                else
                    assertThat(FerrymanTide.rising(started, now)).as("coming on in at %d, %d", was, age).isTrue();
            }
        }
    }

    @Test
    void backwashesRiseNearerTheWallThanWhoeverStandsAtItsEdge()
    {
        var random = new Random(3);
        int broken = 5;
        long high = FerrymanTide.midst(2, broken);
        assertThat(FerrymanTide.reaches(FerrymanTide.midst(0, broken), broken, 2, 10, 0, WIDTH)).as("not with the tide out").isFalse();
        int rose = 0;
        for (int tries = 0; tries < 200; tries++)
        {
            double x = 1 + random.nextDouble() * (WIDTH - 2), z = random.nextDouble() * 60;
            if (!FerrymanTide.reaches(high, broken, x, z, 0, WIDTH))
                continue;
            double[] spot = FerrymanTide.spot(high, broken, x, z, 0, WIDTH, random);
            if (spot == null)
                continue;
            rose++;
            boolean west = x <= WIDTH / 2.0;
            double in = west ? x : WIDTH - x;
            double spotIn = west ? spot[0] : WIDTH - spot[0];
            assertThat(spotIn).as("between them and the wall").isLessThanOrEqualTo(in - FerrymanTide.LEAST + 1.0E-9);
            assertThat(spotIn).as("off the wall").isGreaterThanOrEqualTo(FerrymanTide.INSIDE);
            assertThat(Math.abs(spot[1] - z)).isLessThanOrEqualTo(FerrymanTide.ASIDE);
            assertThat(FerrymanTide.covers(high, broken, spot[0], spot[1], 0, WIDTH)).as("in the tide").isTrue();
        }
        assertThat(rose).isPositive();
        assertThat(FerrymanTide.spot(high, broken, 1, 10, 0, WIDTH, random)).as("no room against the wall").isNull();
    }
}
