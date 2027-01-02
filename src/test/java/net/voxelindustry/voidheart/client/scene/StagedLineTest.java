package net.voxelindustry.voidheart.client.scene;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.content.conquest.factory.HungBody;
import net.voxelindustry.voidheart.common.content.conquest.factory.Station;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class StagedLineTest
{
    private static final List<Station> STATIONS = List.of(Station.PRESS, Station.VAT, Station.ARMS, Station.ARMOURY, Station.KILN);
    private static final int           KILN     = STATIONS.size() - 1;
    private static final StagedLine    LINE     = new StagedLine(BlockPos.ZERO, Direction.NORTH, STATIONS, SoldierScenes.SOLDIER, List.of(), 260);

    @Test
    void itsRailRunsThroughEveryStationInTurn()
    {
        assertThat(LINE.path().whole()).isTrue();
        assertThat(LINE.path().stops()).extracting(stop -> stop.station()).containsExactlyElementsOf(STATIONS);
        assertThat(LINE.path().stops()).extracting(stop -> stop.foot()).containsExactlyElementsOf(IntStream.range(0, STATIONS.size()).mapToObj(LINE::foot).toList());
    }

    @Test
    void theFirstBodyIsWorkedOnInEveryStationOneAfterAnother()
    {
        int before = 0;
        for (int station = 0; station < STATIONS.size(); station++)
        {
            assertThat(LINE.comesInto(station)).as("the beat it comes into the %s", STATIONS.get(station)).isGreaterThan(before);
            before = LINE.doneWith(station);
            assertThat(before).as("the beat it is done with the %s", STATIONS.get(station)).isGreaterThan(LINE.comesInto(station) + 1).isLessThan(LINE.last());
        }
    }

    @Test
    void noTwoBodiesEverHangInOnePlace()
    {
        for (int beat = 0; beat <= LINE.last(); beat++)
            assertThat(LINE.after(beat)).as("the bodies on beat %s", beat).extracting(HungBody::at).doesNotHaveDuplicates();
    }

    @Test
    void itsKilnLetsTheFirstOutAsItIsDoneWithIt()
    {
        int done = LINE.doneWith(KILN);

        assertThat(LINE.lastFired(done - 1)).isEqualTo(-1);
        assertThat(LINE.lastFired(done)).isEqualTo(done);
        assertThat(LINE.lastFired(LINE.last())).isGreaterThan(done);
    }

    @Test
    void itsArmouryArmsOneBodyAtATime()
    {
        int armoury = STATIONS.indexOf(Station.ARMOURY);

        assertThat(LINE.armed(LINE.comesInto(armoury))).isZero();
        assertThat(LINE.armed(LINE.doneWith(armoury))).isEqualTo(1);
        for (int beat = 1; beat <= LINE.last(); beat++)
            assertThat(LINE.armed(beat)).isBetween(LINE.armed(beat - 1), LINE.armed(beat - 1) + 1);
    }

    @Test
    void askedForMoreThanItWasRunItStandsAsItEnded()
    {
        assertThat(LINE.after(LINE.last() + 40)).isEqualTo(LINE.after(LINE.last()));
        assertThat(LINE.after(-3)).isEqualTo(LINE.after(0));
    }
}
