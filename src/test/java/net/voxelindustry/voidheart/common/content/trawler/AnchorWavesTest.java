package net.voxelindustry.voidheart.common.content.trawler;

import net.minecraft.util.RandomSource;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMob;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;

class AnchorWavesTest
{
    @Test
    void waves_comeAfterTenSecondsThenEveryTwentyFive()
    {
        assertThat(AnchorWaves.due(0, 1)).isZero();
        assertThat(AnchorWaves.due(199, 1)).isZero();
        assertThat(AnchorWaves.due(200, 1)).isEqualTo(1);
        assertThat(AnchorWaves.due(699, 1)).isEqualTo(1);
        assertThat(AnchorWaves.due(700, 1)).isEqualTo(2);
    }

    @Test
    void deeperBubbles_chargeLonger_andDrawMoreWaves()
    {
        assertThat(TrawlBalance.setChargeTicks(1)).isEqualTo(2400);
        assertThat(TrawlBalance.setChargeTicks(5)).isEqualTo(4800);
        assertThat(AnchorWaves.count(1)).isEqualTo(5);
        for (int depth = DungeonAddress.MIN_DIFFICULTY; depth < DungeonAddress.MAX_DIFFICULTY; depth++)
            assertThat(AnchorWaves.count(depth + 1)).isGreaterThan(AnchorWaves.count(depth));
        assertThat(AnchorWaves.due(Integer.MAX_VALUE, 3)).as("never more waves than the charge holds").isEqualTo(AnchorWaves.count(3));
    }

    @Test
    void waves_growLater_andWithEachDefenderPastTheFirst()
    {
        assertThat(AnchorWaves.size(0, 1)).isEqualTo(TrawlBalance.WAVE_SIZE);
        assertThat(AnchorWaves.size(TrawlBalance.WAVE_GROWTH_EVERY, 1)).isEqualTo(TrawlBalance.WAVE_SIZE + 1);
        assertThat(AnchorWaves.size(0, 3)).isEqualTo(TrawlBalance.WAVE_SIZE + 2);
        assertThat(AnchorWaves.size(0, 0)).as("charged by nobody still sends a wave").isEqualTo(TrawlBalance.WAVE_SIZE);
    }

    @ParameterizedTest
    @EnumSource(DungeonTheme.class)
    void waves_bringTheThemesOwnMobs_andTheHeadWithTheLast(DungeonTheme theme)
    {
        var random = RandomSource.create(theme.ordinal());
        for (int depth = DungeonAddress.MIN_DIFFICULTY; depth <= DungeonAddress.MAX_DIFFICULTY; depth++)
        {
            int last = AnchorWaves.count(depth) - 1;
            for (int wave = 0; wave <= last; wave++)
            {
                var arrivals = AnchorWaves.compose(theme, depth, wave, 1, random);
                var head = AnchorWaves.headMob(theme);
                long heads = arrivals.stream().filter(arrival -> arrival.mob() == head).count();
                assertThat(heads).as("%s head mob in wave %s of %s at depth %s", theme, wave, last, depth).isEqualTo(head != null && wave == last ? 1 : 0);
                assertThat(arrivals.size() - heads).isEqualTo(AnchorWaves.size(wave, 1));
                for (var arrival : arrivals)
                {
                    if (arrival.mob() == head)
                        continue;
                    assertThat(arrival.mob().family.livesIn(theme)).as("%s in %s", arrival.mob(), theme).isTrue();
                    assertThat(arrival.mob().minDifficulty).isLessThanOrEqualTo(depth);
                    assertThat(arrival.mob()).isNotIn(DungeonMob.BARNACLE, DungeonMob.SENTINEL_STATUE);
                }
            }
        }
    }

    @Test
    void deeperWaves_bringMoreElites()
    {
        var random = RandomSource.create(7);
        int[] elites = new int[DungeonAddress.MAX_DIFFICULTY + 1];
        for (int depth = DungeonAddress.MIN_DIFFICULTY; depth <= DungeonAddress.MAX_DIFFICULTY; depth++)
        {
            for (int sample = 0; sample < 400; sample++)
            {
                for (var arrival : AnchorWaves.compose(DungeonTheme.CATHEDRAL, depth, 4, 1, random))
                {
                    if (arrival.elite() != null)
                        elites[depth]++;
                }
            }
        }
        assertThat(elites[1]).isZero();
        assertThat(elites[5]).isGreaterThan(elites[3]).isGreaterThan(elites[2]);
    }
}
