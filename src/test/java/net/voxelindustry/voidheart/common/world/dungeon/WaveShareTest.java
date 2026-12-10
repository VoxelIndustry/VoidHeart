package net.voxelindustry.voidheart.common.world.dungeon;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class WaveShareTest
{
    @Test
    void aShare_takesItsPartOfTheWave()
    {
        assertThat(WaveShare.pick(WaveShare.loose(20), 0.25, 1)).hasSize(5);
        assertThat(WaveShare.pick(WaveShare.loose(20), 0.5, 1)).hasSize(10);
        assertThat(WaveShare.pick(WaveShare.loose(20), 1, 1)).containsExactlyElementsOf(WaveShare.loose(20));
    }

    @Test
    void aShare_isNeverLessThanOne()
    {
        assertThat(WaveShare.pick(WaveShare.loose(2), 0.25, 7)).hasSize(1);
        assertThat(WaveShare.pick(List.of(), 0.25, 7)).isEmpty();
    }

    @Test
    void placementsMadeTogether_comeWholeOrNotAtAll()
    {
        // Three pairs and four loose ones
        var groups = List.of(0, 0, 1, 2, 2, 3, 4, 4, 5, 6);
        for (long seed = 0; seed < 200; seed++)
        {
            var picked = new HashSet<>(WaveShare.pick(groups, 0.25, seed));
            for (int a = 0; a < groups.size(); a++)
                for (int b = 0; b < groups.size(); b++)
                    if (groups.get(a).equals(groups.get(b)))
                        assertThat(picked.contains(a)).isEqualTo(picked.contains(b));
            assertThat(picked.size()).isBetween(3, 4);
        }
    }

    @Test
    void theSameSeed_picksTheSame_andOthersDiffer()
    {
        assertThat(WaveShare.pick(WaveShare.loose(40), 0.25, 3)).isEqualTo(WaveShare.pick(WaveShare.loose(40), 0.25, 3));
        var seen = new HashSet<List<Integer>>();
        for (long seed = 0; seed < 20; seed++)
            seen.add(WaveShare.pick(WaveShare.loose(40), 0.25, seed));
        assertThat(seen.size()).isGreaterThan(10);
    }
}
