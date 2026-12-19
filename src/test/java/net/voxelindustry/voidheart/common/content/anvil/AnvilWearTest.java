package net.voxelindustry.voidheart.common.content.anvil;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AnvilWearTest
{
    @Test
    void seethingSteelOutlastsArrogantIronWhichOutlastsIron()
    {
        assertThat(AnvilWear.lifetimeFactor(AnvilWear.ARROGANT_IRON_RESILIENCE)).isEqualTo(2F);
        assertThat(AnvilWear.lifetimeFactor(AnvilWear.SEETHING_STEEL_RESILIENCE)).isEqualTo(4F);
    }

    @Test
    void aRollUnderTheResilienceIsShruggedOff()
    {
        assertThat(AnvilWear.wears(0.5F, 0.49F)).isFalse();
        assertThat(AnvilWear.wears(0.5F, 0.5F)).isTrue();
        assertThat(AnvilWear.wears(0F, 0F)).isTrue();
    }

    @Test
    void aShareOfWearingBlowsLandsAsTheResilienceSays()
    {
        int worn = 0;
        for (int i = 0; i < 1000; i++)
            if (AnvilWear.wears(AnvilWear.SEETHING_STEEL_RESILIENCE, i / 1000F))
                worn++;
        assertThat(worn).isEqualTo(250);
    }
}
