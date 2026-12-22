package net.voxelindustry.voidheart.common.content.glebe;

import org.junit.jupiter.api.Test;

import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class HeadStrikeTest
{
    @Test
    void onlyAnArmedStrainHasAStrike()
    {
        assertThat(HeadStrike.of(Genome.pure(CARPET, RUNNER, LIGHT, SPORES, THORNED, YIELDS, FIXED), false)).isNull();
        assertThat(HeadStrike.of(Genome.pure(CARPET, RUNNER, LIGHT, ARMED, THORNED, YIELDS, FIXED), false)).isEqualTo(new HeadStrike(CARPET, THORNED, false));
        assertThat(HeadStrike.of(Genome.pure(STALK, RUNNER, LIGHT, ARMED, HUNGRY, YIELDS, FIXED), true)).isEqualTo(new HeadStrike(STALK, HUNGRY, true));
        // Carried hidden, the gene arms nothing
        assertThat(HeadStrike.of(Genome.carrying(new Allele[] { CARPET, RUNNER, LIGHT, NOTHING, INERT, YIELDS, FIXED }, ARMED), false)).isNull();
    }

    @Test
    void eachTemperDoesItsOwnThingAlone()
    {
        for (var temper : Allele.of(Locus.TEMPER))
        {
            var strike = new HeadStrike(CARPET, temper, false);
            assertThat(strike.harm(false) > 0).as(temper + " harms").isEqualTo(temper == THORNED || temper == HUNGRY);
            assertThat(strike.rootTicks(false) > 0).as(temper + " roots").isEqualTo(temper == SNARING);
            assertThat(strike.lullTicks() > 0).as(temper + " lulls").isEqualTo(temper == SOPORIFIC);
            assertThat(strike.push() > 0).as(temper + " throws").isEqualTo(temper == INERT);
            assertThat(strike.mend() > 0).as(temper + " mends").isEqualTo(temper == NOURISHING);
        }
    }

    @Test
    void aGreatPlantStrikesHarderAndFurther()
    {
        var plain = new HeadStrike(STALK, THORNED, false);
        var great = new HeadStrike(STALK, THORNED, true);
        assertThat(great.harm(false)).isEqualTo(plain.harm(false) * GlebeBalance.GREAT_STRENGTH);
        assertThat(great.reach()).isEqualTo(plain.reach() * GlebeBalance.GREAT_REACH);
    }

    /** Shown on its way first, it lands within a quarter of a second, a stalk's later the further it flies and never past its longest. */
    @Test
    void aStrikeLandsAsItIsSeenToArrive()
    {
        for (var habit : Allele.of(Locus.HABIT))
            for (boolean great : new boolean[] { false, true })
            {
                var strike = new HeadStrike(habit, THORNED, great);
                for (double distance = 0; distance <= strike.reach() + 1; distance += 0.25)
                    assertThat(strike.landsAfter(distance)).as(habit + " from " + distance).isBetween(habit == ROOT ? 0 : 1, 5);
            }
        var stalk = new HeadStrike(STALK, THORNED, false);
        assertThat(stalk.landsAfter(1)).isEqualTo(1);
        assertThat(stalk.landsAfter(6)).isEqualTo(2);
        assertThat(stalk.landsAfter(12)).isEqualTo(3);
    }

    @Test
    void everyHabitReachesItsOwnWay()
    {
        for (var habit : Allele.of(Locus.HABIT))
        {
            var strike = new HeadStrike(habit, THORNED, false);
            assertThat(strike.reach()).as(habit + " reaches").isPositive();
            assertThat(strike.drop() > 0).as(habit + " drops").isEqualTo(habit == CANOPY);
            assertThat(strike.bursts()).as(habit + " bursts").isEqualTo(habit == CANOPY);
            // A root's thicket rises before foes whatever its temper
            assertThat(new HeadStrike(habit, NOURISHING, false).seeksWounded()).as(habit + " seeks the wounded").isEqualTo(habit != ROOT);
            assertThat(strike.seeksWounded()).isFalse();
        }
        // A pod reaches the ground its canopy hangs over
        assertThat(new HeadStrike(CANOPY, THORNED, false).drop()).isGreaterThanOrEqualTo(LevelGlebeGround.CANOPY_HEIGHT - 1);
    }

    @Test
    void aBossTakesLittleAndIsNeverHeldOrDevoured()
    {
        assertThat(new HeadStrike(STALK, THORNED, false).harm(true)).isCloseTo(GlebeBalance.STRIKE_THORNED * GlebeBalance.STRIKE_BOSS_SHARE, within(1e-4F));
        assertThat(new HeadStrike(CARPET, SNARING, true).rootTicks(true)).isZero();
        assertThat(new HeadStrike(CARPET, HUNGRY, true).devours(1, 300, true)).isFalse();
    }

    @Test
    void onlyAHungryStrikeDevoursAndOnlyWhatIsNearlyDead()
    {
        var hungry = new HeadStrike(CARPET, HUNGRY, false);
        assertThat(hungry.devours(1.9F, 20, false)).isTrue();
        assertThat(hungry.devours(0, 20, false)).isTrue();
        assertThat(hungry.devours(2, 20, false)).isFalse();
        assertThat(new HeadStrike(CARPET, THORNED, false).devours(0, 20, false)).isFalse();
    }
}
