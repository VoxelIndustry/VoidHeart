package net.voxelindustry.voidheart.common.content.underway.security;

import net.voxelindustry.voidheart.common.content.underway.SecurityBalance;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class KickRulesTest
{
    @Test
    void whatBuildersCarryFallsToOneKickAndHarderBlocksTakeMore()
    {
        assertThat(KickRules.kicks(0)).as("glass, leaves").isEqualTo(1);
        assertThat(KickRules.kicks(2)).as("cobblestone, planks").isEqualTo(1);
        assertThat(KickRules.kicks(3.5F)).as("cobbled deepslate").isEqualTo(2);
        assertThat(KickRules.kicks(50)).as("obsidian").isEqualTo(SecurityBalance.KICKS_MOST);
    }

    @Test
    void cracksSpreadWithEachKick()
    {
        int last = -1;
        for (int kicked = 1; kicked < SecurityBalance.KICKS_MOST; kicked++)
        {
            int cracks = KickRules.cracks(kicked, SecurityBalance.KICKS_MOST);
            assertThat(cracks).isGreaterThan(last).isBetween(0, 9);
            last = cracks;
        }
    }

    @Test
    void theFootIsDrawnBackBeforeItLandsAndComesHome()
    {
        float lands = SecurityBalance.KICK_WIND_TICKS / (float) SecurityBalance.KICK_TICKS;
        assertThat(KickRules.swing(0)).isZero();
        assertThat(KickRules.swing(lands * 0.7F)).as("drawn back").isLessThan(-0.9F);
        assertThat(KickRules.swing(lands)).as("out as the wall goes").isEqualTo(1);
        assertThat(KickRules.swing(1)).isZero();
        // Never a jump of more than the drive itself
        for (float at = 0; at < 1; at += 0.01F)
            assertThat(Math.abs(KickRules.swing(at + 0.01F) - KickRules.swing(at))).isLessThan(0.2F);
    }
}
