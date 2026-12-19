package net.voxelindustry.voidheart.common.world.underway;

import net.voxelindustry.voidheart.common.content.underway.SecurityBalance;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonBalance;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * A refit's bonus is capped so that Hard's own half again and a refit's never stack into a blow that kills Protection IV netherite from full health,
 * while every blow on Normal keeps its whole bonus.
 */
class EliteBlowCeilingTest
{
    private static final float HARD = 1.5F;
    private static final double FULL_HEALTH = 20;

    /** The main blow of every unit a refit can raise. */
    private static final float[] REFITTED_BLOWS = {
            SecurityBalance.AUTOMATON_LANCE_DAMAGE,
            SecurityBalance.AUTOMATON_SHOT_DAMAGE,
            SecurityBalance.MANTLET_BASH_DAMAGE,
            SecurityBalance.MANTLET_SHOT_DAMAGE,
            SecurityBalance.CART_RAM_DAMAGE,
            SecurityBalance.GUN_SHOT_DAMAGE,
            SecurityBalance.WELL_SHELL_DAMAGE };

    @Test
    void normalBlows_keepTheirWholeBonus()
    {
        for (float blow : REFITTED_BLOWS)
            assertThat(DungeonBalance.eliteBlow(blow)).as("refit blow of %s on Normal", blow).isCloseTo((float) (blow * DungeonBalance.ELITE_DAMAGE), within(1e-4F));
    }

    @Test
    void hardBlows_leaveNetheriteStanding()
    {
        for (float blow : REFITTED_BLOWS)
            assertThat(UnderwayOutranksDaedalusTest.felt(DungeonBalance.eliteBlow(blow * HARD))).as("refit blow of %s on Hard", blow).isLessThan(FULL_HEALTH);
    }

    @Test
    void hardBlows_stillLandHarderThanUnrefitted()
    {
        for (float blow : REFITTED_BLOWS)
            assertThat(DungeonBalance.eliteBlow(blow * HARD)).as("refit blow of %s on Hard", blow).isGreaterThanOrEqualTo(blow * HARD);
    }

    @Test
    void blowPastTheCeiling_isLeftAsItIs()
    {
        assertThat(DungeonBalance.eliteBlow(80)).isEqualTo(80);
        assertThat(DungeonBalance.eliteBlow(60)).isEqualTo(DungeonBalance.ELITE_BLOW_CEILING);
    }
}
