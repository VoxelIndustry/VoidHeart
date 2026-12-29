package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AlmonerPatternTest
{
    /** A player's walking pace in blocks a tick, and how wide they stand. */
    private static final double WALK   = 0.215;
    private static final double PLAYER = 0.6;
    /** How long a player is given to see a coin open before moving off it. */
    private static final int    REACT  = 8;

    @Test
    void theFirstCoinFallsUnderItsTargetAndTheRestRoundThem()
    {
        for (int step = 0; step < PilgrimRunes.STEPS; step++)
        {
            for (long seed = 0; seed < 200; seed++)
            {
                var coins = AlmonerPattern.scatter(seed, step);
                assertThat(coins.getFirst()).containsExactly(0, 0);
                for (int i = 1; i < coins.size(); i++)
                {
                    double reach = Math.hypot(coins.get(i)[0], coins.get(i)[1]);
                    assertThat(reach).as("seed %d step %d coin %d", seed, step, i)
                            .isBetween(AlmonerPattern.NEAR - 1e-9, AlmonerPattern.far(step) + 1e-9);
                }
            }
        }
    }

    @Test
    void everyHandfulIsWholeAndGrowsWithItsPattern()
    {
        for (int step = 0; step < PilgrimRunes.STEPS; step++)
            for (long seed = 0; seed < 200; seed++)
                assertThat(AlmonerPattern.scatter(seed, step)).as("seed %d step %d", seed, step).hasSize(AlmonerPattern.coins(step));
        assertThat(AlmonerPattern.coins(1)).isGreaterThan(AlmonerPattern.coins(0));
        assertThat(AlmonerPattern.coins(2)).isGreaterThan(AlmonerPattern.coins(1));
    }

    @Test
    void aPlayerFitsBetweenAnyTwoJaws()
    {
        assertThat(AlmonerPattern.SPACING - 2 * AlmonerPattern.BITE_REACH).isGreaterThanOrEqualTo(PLAYER);
        for (int step = 0; step < PilgrimRunes.STEPS; step++)
        {
            for (long seed = 0; seed < 200; seed++)
            {
                var coins = AlmonerPattern.scatter(seed, step);
                for (int a = 0; a < coins.size(); a++)
                    for (int b = a + 1; b < coins.size(); b++)
                        assertThat(Math.hypot(coins.get(a)[0] - coins.get(b)[0], coins.get(a)[1] - coins.get(b)[1]))
                                .as("seed %d step %d coins %d and %d", seed, step, a, b).isGreaterThanOrEqualTo(AlmonerPattern.SPACING);
            }
        }
    }

    @Test
    void itLiesShutUntilItOpensThenSlamsShut()
    {
        int flight = AlmonerPattern.flight(2);
        int snaps = AlmonerPattern.snapsAt(flight);
        assertThat(AlmonerPattern.open(0, flight)).isZero();
        assertThat(AlmonerPattern.open(flight, flight)).isZero();
        assertThat(AlmonerPattern.open(snaps - AlmonerPattern.OPENS, flight)).isZero();
        float last = 0;
        for (int age = snaps - AlmonerPattern.OPENS + 1; age < snaps; age++)
        {
            float open = AlmonerPattern.open(age, flight);
            assertThat(open).as("age %d", age).isGreaterThan(last);
            last = open;
        }
        assertThat(AlmonerPattern.open(snaps - 0.01F, flight)).isCloseTo(AlmonerPattern.GAPE, org.assertj.core.data.Offset.offset(0.01F));
        assertThat(AlmonerPattern.open(snaps + AlmonerPattern.SNAP, flight)).isZero();
        assertThat(AlmonerPattern.life(flight, true)).isGreaterThan(AlmonerPattern.life(flight, false));
    }

    @Test
    void aPlayerWhoSeesItOpenWalksOutOfItsJawInTime()
    {
        double out = AlmonerPattern.BITE_REACH + 0.01;
        assertThat((AlmonerPattern.OPENS - REACT) * WALK).isGreaterThan(out);
    }

    @Test
    void itsJawTakesOnlyWhoeverStandsOnIt()
    {
        assertThat(AlmonerPattern.bites(0, 64, 0, 0.3, 64, 0.3)).isTrue();
        assertThat(AlmonerPattern.bites(0, 64, 0, AlmonerPattern.BITE_REACH + 0.05, 64, 0)).isFalse();
        // Jumping clear over it as it snaps, or on a slab over it
        assertThat(AlmonerPattern.bites(0, 64, 0, 0, 65.2, 0)).isFalse();
        assertThat(AlmonerPattern.bites(0, 64, 0, 0, 63, 0)).isFalse();
    }

    @Test
    void itsThrowRunsFromThePurseToWhereItLands()
    {
        int flight = AlmonerPattern.flight(0);
        assertThat(AlmonerPattern.thrown(0, flight)).isZero();
        assertThat(AlmonerPattern.thrown(flight, flight)).isEqualTo(1);
        assertThat(AlmonerPattern.thrown(flight * 3, flight)).isEqualTo(1);
        assertThat(AlmonerPattern.flight(4)).isGreaterThan(AlmonerPattern.flight(0));
        assertThat(AlmonerPattern.arc(4)).isGreaterThan(AlmonerPattern.arc(1));
    }

    @Test
    void coinsScatteredAtItsSideStillOpenInSight()
    {
        assertThat(AlmonerPattern.SCATTER_RADII).hasSameSizeAs(AlmonerPattern.SCATTER_COINS);
        assertThat(AlmonerPattern.SCATTER_LIES).isGreaterThanOrEqualTo(AlmonerPattern.OPENS + REACT);
        // Jaws a spacing apart never close on the same feet
        assertThat(AlmonerPattern.SCATTER_SPACING).isGreaterThanOrEqualTo(2 * AlmonerPattern.BITE_REACH);
        for (double radius : AlmonerPattern.SCATTER_RADII)
            assertThat(radius).isLessThan(PilgrimRunes.BESIDE);
    }
}
