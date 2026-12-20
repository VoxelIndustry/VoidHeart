package net.voxelindustry.voidheart.common.world.shores;

import net.voxelindustry.voidheart.common.content.shores.army.TakenOrigin;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import static net.voxelindustry.voidheart.common.world.shores.ShoresFlotsam.*;
import static org.assertj.core.api.Assertions.assertThat;

class ShoresFlotsamTest
{
    private static final long SEED = 1234;

    @Test
    void aFallingTideLeavesTwoToFiveNearSomeoneAlongItsHighestReach()
    {
        for (long tide = 0; tide < 200; tide++)
        {
            int x = (int) (tide * 97 % 3000) - 1500;
            var washed = wash(SEED, tide, x, List.of(), DOMINION_MOST);
            assertThat(washed.size()).isBetween(LEAST, MOST);
            for (var bundle : washed)
            {
                assertThat(bundle.x()).isBetween(x - ALONG, x + ALONG);
                assertThat(bundle.inland()).isBetween(ShoresTide.REACH - SEAWARD_MOST, ShoresTide.REACH - SEAWARD_LEAST);
                assertThat(bundle.z()).isEqualTo(-bundle.inland());
            }
        }
    }

    @Test
    void neverLieNearerThanApartNorWhereOthersAlreadyLie()
    {
        for (long tide = 0; tide < 100; tide++)
        {
            var first = wash(SEED, tide, 0, List.of(), DOMINION_MOST);
            var second = wash(SEED, tide, 30, first, DOMINION_MOST);
            var all = new ArrayList<>(first);
            all.addAll(second);
            for (int a = 0; a < all.size(); a++)
                for (int b = a + 1; b < all.size(); b++)
                    assertThat(Math.abs(all.get(a).x() - all.get(b).x())).isGreaterThanOrEqualTo(APART);
        }
    }

    @Test
    void noMoreThanTheDominionHasRoomFor()
    {
        assertThat(wash(SEED, 3, 0, List.of(), 0)).isEmpty();
        for (long tide = 0; tide < 50; tide++)
            assertThat(wash(SEED, tide, 0, List.of(), 1).size()).isLessThanOrEqualTo(1);
    }

    @Test
    void theSameTideAndPlaceLeaveTheSameAndOthersDiffer()
    {
        assertThat(wash(SEED, 7, 100, List.of(), DOMINION_MOST)).isEqualTo(wash(SEED, 7, 100, List.of(), DOMINION_MOST));
        assertThat(wash(SEED, 7, 100, List.of(), DOMINION_MOST)).isNotEqualTo(wash(SEED, 8, 100, List.of(), DOMINION_MOST));
    }

    @Test
    void everyWorldWashesUpEachInItsOwnShape()
    {
        var kinds = EnumSet.noneOf(Kind.class);
        var origins = EnumSet.noneOf(TakenOrigin.class);
        for (long tide = 0; tide < 400; tide++)
            for (var bundle : wash(SEED, tide, 0, List.of(), DOMINION_MOST))
            {
                kinds.add(bundle.kind());
                origins.add(bundle.origin());
            }
        assertThat(kinds).containsExactlyInAnyOrder(Kind.values());
        assertThat(origins).hasSize(TakenOrigin.values().length);
        assertThat(kindOf(TakenOrigin.OVERWORLD)).isEqualTo(Kind.CRATE);
        assertThat(kindOf(TakenOrigin.DAEDALUS)).isEqualTo(Kind.CASE);
        assertThat(kindOf(TakenOrigin.RIME)).isEqualTo(Kind.BUNDLE);
    }

    @Test
    void eachIsLeftAsTheFallingLinePassesItsSpotTheSeawardOnesLater()
    {
        int falls = ShoresTide.start(ShoresTide.Phase.FALLING);
        int last = -1;
        for (int seaward = SEAWARD_LEAST; seaward <= SEAWARD_MOST; seaward++)
        {
            int inland = ShoresTide.REACH - seaward;
            int at = leftAt(inland);
            assertThat(at).isBetween(1, ShoresTide.FALL);
            assertThat(ShoresTide.covers(falls + at - 1, inland)).isTrue();
            assertThat(ShoresTide.covers(falls + at, inland)).isFalse();
            assertThat(at).isGreaterThan(last);
            last = at;
        }
    }

    @Test
    void theNextRisingTideTakesItBackAsItCoversItsSpot()
    {
        int falls = ShoresTide.start(ShoresTide.Phase.FALLING);
        int inland = ShoresTide.REACH - 3;
        long cycle = 5L * ShoresTide.CYCLE;
        long washed = cycle + falls + leftAt(inland);
        long taken = takenAt(washed, inland);
        long nextRise = cycle + ShoresTide.CYCLE + ShoresTide.start(ShoresTide.Phase.RISING);
        assertThat(taken).isBetween(nextRise, nextRise + ShoresTide.RISE);
        assertThat(ShoresTide.covers(taken, inland)).isTrue();
        assertThat(ShoresTide.covers(taken - 1, inland)).isFalse();
        for (long between = washed; between < taken; between += 200)
            assertThat(ShoresTide.covers(between, inland)).as("lies dry until then").isFalse();
        // Washed up by review while the tide is out, the tide coming in next takes it
        long low = cycle + 100;
        assertThat(takenAt(low, inland)).isBetween(cycle + ShoresTide.start(ShoresTide.Phase.RISING), cycle + ShoresTide.start(ShoresTide.Phase.HIGH));
    }
}
