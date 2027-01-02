package net.voxelindustry.voidheart.client.body.farhand;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class HandMotionTest
{
    @Test
    void risesOutOfAStainAlreadyThereAndSinksBeforeItDries()
    {
        assertThat(HandMotion.out(0, -1)).isZero();
        assertThat(HandMotion.out(HandMotion.RISE, -1)).isEqualTo(1);
        for (float age = 0.5F; age < HandMotion.RISE; age += 0.5F)
            assertThat(HandMotion.stain(age, -1)).as("at %s", age).isGreaterThanOrEqualTo(HandMotion.out(age, -1));
        for (float letGo = 0; letGo < 20; letGo += 0.5F)
        {
            if (HandMotion.out(40, letGo) > 0)
                assertThat(HandMotion.stain(40, letGo)).as("let go %s ago", letGo).isGreaterThan(0.5F);
            if (HandMotion.gone(letGo))
                assertThat(HandMotion.stain(40, letGo) + HandMotion.out(40, letGo)).as("let go %s ago", letGo).isZero();
        }
        assertThat(HandMotion.gone(-1)).isFalse();
        assertThat(HandMotion.gone(20)).isTrue();
    }

    @Test
    void aKnockDrawsBackThenStrikesAndComesToRest()
    {
        assertThat(HandMotion.knock(0)).isZero();
        assertThat(HandMotion.knock(1)).isZero();
        assertThat(HandMotion.knock(0.35F)).isNegative();
        assertThat(HandMotion.knock(0.65F)).isPositive();
        float last = 0;
        for (float swing = 0; swing <= 1; swing += 0.01F)
        {
            assertThat(Math.abs(HandMotion.knock(swing) - last)).as("at %s", swing).isLessThan(0.1F);
            last = HandMotion.knock(swing);
        }
    }
}
