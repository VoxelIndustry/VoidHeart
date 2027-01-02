package net.voxelindustry.voidheart.common.content.conquest.lens;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DominionTableTest
{
    @Test
    void daylightMakesRoomForASecondWarThenAThird()
    {
        assertThat(DominionTable.PLAIN.wars()).isEqualTo(1);
        assertThat(DominionTable.PLAIN.with(7).wars()).isEqualTo(1);
        assertThat(DominionTable.PLAIN.with(8).wars()).isEqualTo(2);
        assertThat(DominionTable.PLAIN.with(99).wars()).isEqualTo(3);
        assertThat(DominionTable.PLAIN.with(99).daylight()).isEqualTo(24);
        assertThat(DominionTable.PLAIN.hasRoom(1)).isFalse();
        assertThat(DominionTable.PLAIN.with(8).hasRoom(1)).isTrue();
        assertThat(DominionTable.PLAIN.with(8).hasRoom(2)).isFalse();
    }

    @Test
    void itShowsTheWarItWasTurnedToWhileThatIsOnAndTheOldestOtherwise()
    {
        var table = DominionTable.PLAIN.with(24);
        assertThat(table.shows(List.of(), 0)).isEqualTo(DominionTable.DRIFT);
        assertThat(table.shows(List.of(3L, 5L), 2)).isEqualTo(3);
        assertThat(table.turnedTo(5).shows(List.of(3L, 5L), 2)).isEqualTo(5);
        assertThat(table.turnedTo(5).shows(List.of(3L), 1)).as("the other one is over").isEqualTo(3);
        assertThat(table.turnedTo(5).with(8).turned()).isEqualTo(5);
    }

    @Test
    void theWorldsAdriftAreOnlyShownWhileThereIsRoomForAnotherWar()
    {
        var table = DominionTable.PLAIN.with(8).turnedTo(DominionTable.DRIFT);
        assertThat(table.shows(List.of(3L), 1)).isEqualTo(DominionTable.DRIFT);
        assertThat(table.shows(List.of(3L, 5L), 2)).isEqualTo(3);
        assertThat(DominionTable.PLAIN.turnedTo(DominionTable.DRIFT).shows(List.of(3L), 1)).as("without daylight").isEqualTo(3);
    }
}
