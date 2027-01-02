package net.voxelindustry.voidheart.client.render.conquest;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class FrontRowTest
{
    private static final int NAMES = 18, NONE = -1;

    @Test
    void aSingleWarHasNoGlobeAndStillLeavesRoomForTheWorldsAdrift()
    {
        var row = FrontRow.of(List.of(4L), true, 150, 427, 240);
        assertThat(row.wars()).isEmpty();
        assertThat(row.driftAcross()).isEqualTo(150);
        assertThat(row.at(150, FrontRow.DOWN, NAMES, NONE)).isEqualTo(NONE);
    }

    @Test
    void everyWarIsFoundUnderItsGlobeAndItsName()
    {
        for (boolean drift : new boolean[] { false, true })
        {
            var wars = List.of(4L, 9L, 2L);
            var row = FrontRow.of(wars, drift, 150, 427, 240);
            for (long war : wars)
            {
                assertThat(row.at(row.across(war), FrontRow.DOWN, NAMES, NONE)).isEqualTo(war);
                assertThat(row.at(row.across(war) + 20, FrontRow.DOWN + FrontRow.RADIUS + NAMES - 1, NAMES, NONE)).isEqualTo(war);
            }
            assertThat(row.at(row.across(4), 200, NAMES, NONE)).isEqualTo(NONE);
            assertThat(row.at(row.driftAcross(), FrontRow.DOWN, NAMES, NONE)).isEqualTo(NONE);
        }
    }

    @Test
    void theWidestRowKeepsInItsRoom()
    {
        var row = FrontRow.of(List.of(4L, 9L, 2L), false, 110, 427, 240);
        assertThat(row.across(4) - row.apart() / 2).isNotNegative();
        assertThat(row.across(2) + row.apart() / 2).isLessThanOrEqualTo(220);
        assertThat(FrontRow.of(List.of(4L, 9L, 2L), false, 220, 640, 360).apart()).as("wider where there is room").isGreaterThan(row.apart());
    }

    @Test
    void theRowLiesEvenlyAboutTheMiddleOfItsRoom()
    {
        var row = FrontRow.of(List.of(4L, 9L), false, 150, 427, 240);
        assertThat((row.across(4) + row.across(9)) / 2).isEqualTo(150);
        assertThat(row.across(9) - row.across(4)).isEqualTo(row.apart());
        assertThat(FrontRow.of(List.of(4L, 9L), true, 150, 427, 240).across(9)).isEqualTo(150);
    }
}
