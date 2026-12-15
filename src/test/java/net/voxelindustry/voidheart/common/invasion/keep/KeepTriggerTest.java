package net.voxelindustry.voidheart.common.invasion.keep;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class KeepTriggerTest
{
    @Test
    void aQuarterOfTheTaintQualifies()
    {
        assertThat(KeepTrigger.qualifies(0.25)).isTrue();
        assertThat(KeepTrigger.qualifies(0.249)).isFalse();
        assertThat(KeepTrigger.qualifies(1)).isTrue();
        assertThat(KeepTrigger.qualifies(0)).isFalse();
    }

    @Test
    void aQualifyingNodeBreaksAsAKeepHalfTheTime()
    {
        assertThat(KeepTrigger.breaksAsKeep(0.6, 0.49)).isTrue();
        assertThat(KeepTrigger.breaksAsKeep(0.6, 0.5)).isFalse();

        int keeps = 0;
        for (int roll = 0; roll < 1000; roll++)
            keeps += KeepTrigger.breaksAsKeep(0.6, (roll + 0.5) / 1000) ? 1 : 0;
        assertThat(keeps).isEqualTo(500);
    }

    @Test
    void aNodeThatDoesNotQualifyIsAlwaysFlesh()
    {
        for (int roll = 0; roll < 100; roll++)
            assertThat(KeepTrigger.breaksAsKeep(0.2, roll / 100D)).isFalse();
    }
}
