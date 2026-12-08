package net.voxelindustry.voidheart.common.world.dungeon;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class EliteWardTest
{
    @Test
    void ward_turnsAsideItsChargesThenGives()
    {
        var ward = EliteWard.FULL;
        long now = 1000;
        for (int hit = 0; hit < DungeonBalance.WARD_CHARGES; hit++)
        {
            assertThat(ward.turnsAside(now)).isTrue();
            ward = ward.struck(now);
            now += 10;
        }
        assertThat(ward.turnsAside(now)).isFalse();
    }

    @Test
    void leftAlone_regrowsOneChargeAtATime()
    {
        var spent = new EliteWard(0, 1000);
        assertThat(spent.chargesAt(1000 + DungeonBalance.WARD_REGROWTH_TICKS - 1)).isZero();
        assertThat(spent.chargesAt(1000 + DungeonBalance.WARD_REGROWTH_TICKS)).isEqualTo(1);
        assertThat(spent.chargesAt(1000 + DungeonBalance.WARD_REGROWTH_TICKS * 100L)).isEqualTo(DungeonBalance.WARD_CHARGES);
    }

    @Test
    void beingHit_startsTheRegrowthOver()
    {
        var spent = new EliteWard(0, 1000);
        var hitAgain = spent.struck(1000 + DungeonBalance.WARD_REGROWTH_TICKS - 5);
        assertThat(hitAgain.chargesAt(1000 + DungeonBalance.WARD_REGROWTH_TICKS + 5)).isZero();
    }
}
