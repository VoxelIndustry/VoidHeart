package net.voxelindustry.voidheart.common.content.conquest.factory;

import net.voxelindustry.voidheart.common.content.abomination.AbominationBalance;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import org.junit.jupiter.api.Test;

import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class LineBalanceTest
{
    @Test
    void theBeatsOfAWorkTakeExactlyItsWholeCost()
    {
        for (var station : Station.values())
            for (var size : FrameSize.values())
            {
                int total = LineBalance.essence(station, size), beats = Math.max(1, station.beats());
                assertThat(IntStream.range(0, beats).map(beat -> LineBalance.share(total, beats, beat)).sum()).isEqualTo(total);
            }
    }

    @Test
    void aSoldierTakesSeveralTimesTheEssenceTheOrganDrawsForOne()
    {
        for (var size : FrameSize.values())
        {
            int whole = LineBalance.essence(Station.PRESS, size) + LineBalance.essence(Station.VAT, size) + LineBalance.essence(Station.KILN, size)
                    + size.slots() * LineBalance.essence(Station.ARMS, size);
            assertThat(whole / (double) AbominationBalance.essence(size)).isBetween(3.0, 4.5);
        }
    }

    @Test
    void aStationsTankHoldsTwoOfItsLargestWorks()
    {
        for (var station : Station.values())
            assertThat(2 * LineBalance.essence(station, FrameSize.LARGE)).isLessThanOrEqualTo(LineBalance.TANK);
        assertThat(LineBalance.bulk(FrameSize.LARGE)).isLessThanOrEqualTo(LineBalance.STACK / 4);
    }
}
