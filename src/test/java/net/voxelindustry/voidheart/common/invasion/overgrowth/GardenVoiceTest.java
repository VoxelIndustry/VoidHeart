package net.voxelindustry.voidheart.common.invasion.overgrowth;

import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;

/** That a garden never says the same thing twice running, and in time says all of it. */
class GardenVoiceTest
{
    @Test
    void neverTheLineBeforeAndEveryOther()
    {
        for (int last = -1; last < GardenVoice.LINES.size(); last++)
        {
            var said = new HashSet<Integer>();
            for (int rolled = -20; rolled < 20; rolled++)
                said.add(GardenVoice.next(last, rolled));
            assertThat(said).allMatch(line -> line >= 0 && line < GardenVoice.LINES.size()).doesNotContain(last);
            assertThat(said).hasSize(last < 0 ? GardenVoice.LINES.size() : GardenVoice.LINES.size() - 1);
        }
    }
}
