package net.voxelindustry.voidheart.common.content.star;

import com.mojang.serialization.JsonOps;
import net.voxelindustry.voidheart.common.content.sin.Sin;
import net.voxelindustry.voidheart.common.content.star.StarTrait.Pull;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class StarTest
{
    private static final Pull HOT     = new Pull(StarTrait.HEAT, 1, 1);
    private static final Pull COLD    = new Pull(StarTrait.HEAT, -1, 1);
    private static final Pull DENSE   = new Pull(StarTrait.WEIGHT, 1, StarBalance.CONTRAVOID_STRENGTH);
    private static final Pull SWOLLEN = new Pull(StarTrait.WEIGHT, -1, 1);
    private static final Pull SERENE  = new Pull(StarTrait.VOICE, -1, 1);

    private long now = 1_000;

    private Star lit()
    {
        var star = new Star();
        star.kindleTo(1, now);
        return star;
    }

    /** Feeds as quietly as it swallows, as two sluices do. */
    private void feed(Star star, int total, Pull... pulls)
    {
        for (int given = 0; given < total; given += 250)
        {
            for (var pull : pulls)
            {
                assertThat(star.feed(pull, 250, now).flared()).isFalse();
                now += 5;
            }
        }
    }

    @Test
    void anUnbrokenBeamLightsIt()
    {
        var star = new Star();
        for (int tick = 1; tick < StarBalance.KINDLING_TICKS; tick++)
            assertThat(star.kindle(true, tick)).isFalse();
        assertThat(star.lit()).isFalse();
        assertThat(star.kindle(true, StarBalance.KINDLING_TICKS)).isTrue();
        assertThat(star.lit()).isTrue();
        assertThat(star.brightness(StarBalance.KINDLING_TICKS)).isEqualTo(1);
        // Once lit it never goes out
        for (int tick = 0; tick < 1_000; tick++)
            star.kindle(false, tick);
        assertThat(star.lit()).isTrue();
        assertThat(star.kindled()).isEqualTo(1);
    }

    @Test
    void aFalteringBeamLosesThreeTimesWhatItGainedDownToAColdSeed()
    {
        var star = new Star();
        for (int tick = 0; tick < 300; tick++)
            star.kindle(true, tick);
        double was = star.kindled();
        star.kindle(false, 300);
        assertThat(was - star.kindled()).isCloseTo((double) StarBalance.FALTER_PACE / StarBalance.KINDLING_TICKS, within(1.0E-9));
        for (int tick = 0; tick < 200; tick++)
            star.kindle(false, tick);
        assertThat(star.kindled()).isZero();
        star.kindle(true, 0);
        assertThat(star.kindled()).isPositive();
    }

    @Test
    void theBeamAsksForMoreTheFurtherItGets()
    {
        assertThat(StarBalance.kindlingEnergy(0)).isEqualTo(StarBalance.KINDLING_ENERGY_MIN);
        assertThat(StarBalance.kindlingEnergy(1)).isEqualTo(StarBalance.KINDLING_ENERGY_MAX);
        assertThat(StarBalance.kindlingFiery(0)).isEqualTo(StarBalance.KINDLING_FIERY_MIN);
        assertThat(StarBalance.kindlingFiery(1)).isEqualTo(StarBalance.KINDLING_FIERY_MAX);
        // Its last stretch takes more than one sluice passes
        assertThat(StarBalance.KINDLING_FIERY_MAX).isGreaterThan(StarBalance.SLUICE_PASSES);
    }

    @Test
    void aSeedTakesNothingButItsBeam()
    {
        var star = new Star();
        assertThat(star.feed(HOT, 100, now).taken()).isZero();
        assertThat(star.feedSin(Sin.PRIDE, 4)).isZero();
        assertThat(star.draw(1, now)).isFalse();
        assertThat(star.brilliance(now)).isZero();
    }

    @Test
    void essencePullsOneTraitToItsEndAndNoFurther()
    {
        var star = lit();
        feed(star, StarBalance.ESSENCE_TO_END + 5_000, HOT);
        assertThat(star.trait(StarTrait.HEAT)).isEqualTo(1);
        assertThat(star.words()).containsExactly("hot");
        assertThat(star.spaceFor(HOT, now)).isZero();
        assertThat(star.spaceFor(COLD, now)).isEqualTo(2 * StarBalance.ESSENCE_TO_END);
    }

    @Test
    void contravoidPullsHarder()
    {
        var star = lit();
        feed(star, StarBalance.ESSENCE_TO_END / StarBalance.CONTRAVOID_STRENGTH, DENSE);
        assertThat(star.trait(StarTrait.WEIGHT)).isCloseTo(1, within(0.02));
        assertThat(star.spaceFor(SWOLLEN, now)).isGreaterThan(StarBalance.ESSENCE_TO_END);
    }

    @Test
    void feedingOneTraitSlackensTheOthersTowardTheMiddle()
    {
        var star = lit();
        feed(star, StarBalance.ESSENCE_TO_END, HOT);
        feed(star, StarBalance.ESSENCE_TO_END, SERENE);
        assertThat(star.trait(StarTrait.VOICE)).isCloseTo(-1, within(0.01));
        assertThat(star.trait(StarTrait.HEAT)).isCloseTo(1 - StarBalance.SLACK, within(0.01));
        // Slack never carries a trait past the middle
        assertThat(star.trait(StarTrait.WEIGHT)).isZero();
    }

    @Test
    void aStarFarOutInAllThreeIsFedOnAllThreeTogetherAndThenStopsEating()
    {
        var star = lit();
        int rounds = 0;
        while (star.spaceFor(HOT, now) + star.spaceFor(DENSE, now) + star.spaceFor(SERENE, now) > 0)
        {
            assertThat(rounds++).as("rounds until it is sated").isLessThan(5_000);
            assertThat(star.feed(HOT, 200, now).flared()).isFalse();
            assertThat(star.feed(SERENE, 200, now).flared()).isFalse();
            assertThat(star.feed(DENSE, 50, now).flared()).isFalse();
            now += 10;
        }
        assertThat(star.words()).containsExactly("hot", "dense", "serene");
    }

    @Test
    void whatItHoldsItKeeps()
    {
        var star = lit();
        feed(star, 48_000, HOT);
        double was = star.trait(StarTrait.HEAT);
        now += 1_000_000;
        assertThat(star.trait(StarTrait.HEAT)).isEqualTo(was);
    }

    @Test
    void twoSluicesFeedItQuietlyAndFourMakeItFlare()
    {
        var quiet = lit();
        for (int tick = 0; tick < 600; tick += 10)
        {
            assertThat(quiet.feed(HOT, 2 * StarBalance.SLUICE_PASSES * 10, now).flared()).isFalse();
            now += 10;
            assertThat(quiet.tremble(now)).isZero();
        }

        var star = lit();
        double warned = 0;
        boolean flared = false;
        double before = 0;
        for (int tick = 0; tick < 600 && !flared; tick += 10)
        {
            warned = Math.max(warned, star.tremble(now));
            before = star.trait(StarTrait.HEAT);
            flared = star.feed(HOT, 4 * StarBalance.SLUICE_PASSES * 10, now).flared();
            now += 10;
        }
        assertThat(flared).isTrue();
        assertThat(warned).as("how far it trembled first").isGreaterThan(0.8);
        assertThat(star.trait(StarTrait.HEAT)).isLessThan(before);
        assertThat(star.shut(now)).isTrue();
        assertThat(star.spaceFor(HOT, now)).isZero();
        assertThat(star.spaceFor(HOT, now + StarBalance.FLARE_TICKS)).isPositive();
    }

    @Test
    void wrathFlaresSooner()
    {
        var calm = lit();
        var wrathful = lit();
        wrathful.feedSin(Sin.WRATH, 64);
        assertThat(calm.feed(HOT, 6_000, now).flared()).isFalse();
        assertThat(wrathful.feed(HOT, 6_000, now).flared()).isTrue();
    }

    @Test
    void allItIsFedMakesItGrowAndNothingShrinksIt()
    {
        var star = lit();
        assertThat(star.size()).isZero();
        for (int sweep = 0; sweep < 14; sweep++)
            feed(star, 2 * StarBalance.ESSENCE_TO_END, sweep % 2 == 0 ? HOT : COLD);
        assertThat(star.size()).isEqualTo(2);
        assertThat(star.fullBrilliance()).isEqualTo(StarBalance.BRILLIANCE * StarBalance.BRILLIANCE_BY_SIZE[2]);
    }

    @Test
    void itBearsTwoSinsAndAThirdEatsTheWeakerAwayFirst()
    {
        var star = lit();
        assertThat(star.feedSin(Sin.PRIDE, 30)).isEqualTo(30);
        assertThat(star.feedSin(Sin.GREED, 10)).isEqualTo(10);
        assertThat(star.step(Sin.PRIDE)).isEqualTo(2);
        assertThat(star.step(Sin.GREED)).isEqualTo(1);

        assertThat(star.feedSin(Sin.SLOTH, 1)).isEqualTo(1);
        assertThat(star.sins()).containsExactly(new Star.Borne(Sin.PRIDE, 30), new Star.Borne(Sin.GREED, 9));
        assertThat(star.feedSin(Sin.SLOTH, 17)).isEqualTo(17);
        assertThat(star.sins()).containsExactly(new Star.Borne(Sin.PRIDE, 30), new Star.Borne(Sin.SLOTH, 8));
        assertThat(star.rulingSin().sin()).isEqualTo(Sin.PRIDE);
    }

    @Test
    void aSinRunsOnlySoDeep()
    {
        var star = lit();
        assertThat(star.feedSin(Sin.PRIDE, 100)).isEqualTo(64);
        assertThat(star.step(Sin.PRIDE)).isEqualTo(3);
        assertThat(star.feedSin(Sin.PRIDE, 1)).isZero();
    }

    @Test
    void saltWashesTheWeakerSinFirst()
    {
        var star = lit();
        star.feedSin(Sin.PRIDE, 20);
        star.feedSin(Sin.GREED, 6);
        assertThat(star.wash(2)).isEqualTo(2);
        assertThat(star.sins()).containsExactly(new Star.Borne(Sin.PRIDE, 20));
        assertThat(star.wash(64)).isEqualTo(5);
        assertThat(star.sins()).isEmpty();
        assertThat(star.wash(1)).isZero();
    }

    @Test
    void brillianceIsSpentAndComesBackByItself()
    {
        var star = lit();
        assertThat(star.draw(StarBalance.BRILLIANCE, now)).isTrue();
        assertThat(star.draw(1, now)).isFalse();
        assertThat(star.brilliance(now + StarBalance.BRILLIANCE_TICKS / 2)).isCloseTo(StarBalance.BRILLIANCE / 2, within(1.0E-6));
        assertThat(star.brightness(now + StarBalance.BRILLIANCE_TICKS * 3L)).isEqualTo(1);
        // Asked of a time already past, as after a clock is set back, it is no less
        assertThat(star.brilliance(now - 500)).isZero();
    }

    @Test
    void greedLendsAndIsPaidBackAtHalfThePace()
    {
        var star = lit();
        star.feedSin(Sin.GREED, 64);
        assertThat(star.draw(StarBalance.BRILLIANCE * 1.25, now)).isTrue();
        assertThat(star.brightness(now)).isZero();
        assertThat(star.draw(StarBalance.BRILLIANCE * 0.3, now)).isFalse();
        int owing = (int) (0.25 * StarBalance.BRILLIANCE_TICKS / StarBalance.DEBT_PACE);
        assertThat(star.brilliance(now + owing)).isCloseTo(0, within(1.0E-6));
        assertThat(star.brilliance(now + owing + StarBalance.BRILLIANCE_TICKS / 2)).isCloseTo(StarBalance.BRILLIANCE / 2, within(1.0E-6));
    }

    @Test
    void itIsSavedWhole()
    {
        var star = lit();
        feed(star, 50_000, HOT);
        star.feedSin(Sin.SLOTH, 12);
        star.draw(400, now);
        var json = Star.CODEC.encodeStart(JsonOps.INSTANCE, star).getOrThrow();
        var read = Star.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertThat(Star.CODEC.encodeStart(JsonOps.INSTANCE, read).getOrThrow()).isEqualTo(json);
        assertThat(read.trait(StarTrait.HEAT)).isEqualTo(star.trait(StarTrait.HEAT));
        assertThat(read.sins()).isEqualTo(star.sins());
        assertThat(read.brilliance(now)).isEqualTo(star.brilliance(now));
    }
}
