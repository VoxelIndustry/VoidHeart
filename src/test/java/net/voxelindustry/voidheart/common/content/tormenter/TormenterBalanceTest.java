package net.voxelindustry.voidheart.common.content.tormenter;

import net.voxelindustry.voidheart.common.energy.engine.EngineFuel;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TormenterBalanceTest
{
    /**
     * Burning a torment's Suffering in an engine must return less than the torment cost, whatever the mob, or a tormenter could feed itself.
     */
    @Test
    void burningWhatATormentGivesNeverPaysForIt()
    {
        for (int health = 1; health <= 2_000; health++)
        {
            double returned = TormenterBalance.sufferingOf(health * 10) * EngineFuel.SUFFERING.density();
            assertThat(returned).as("health " + health).isLessThan(TormenterBalance.TORMENT_COST);
        }
    }

    @Test
    void smallMobsStillGiveSomething()
    {
        assertThat(TormenterBalance.sufferingOf(1)).isEqualTo(1);
    }
}
