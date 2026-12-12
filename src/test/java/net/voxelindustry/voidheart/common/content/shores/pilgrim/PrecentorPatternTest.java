package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.voxelindustry.voidheart.common.content.shores.pilgrim.PrecentorPattern.Echo;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;

class PrecentorPatternTest
{
    private static final int FIGHTS = 200;
    private static final int MOVES  = 60;

    @Test
    void everyEchoPacksAndUnpacks()
    {
        for (var first : Echo.values())
        {
            byte alone = PrecentorPattern.encode(first, null);
            assertThat(alone).isNotEqualTo(Pilgrim.RESTING);
            assertThat(PrecentorPattern.first(alone)).isEqualTo(first);
            assertThat(PrecentorPattern.second(alone)).isNull();
            for (var second : Echo.values())
            {
                byte both = PrecentorPattern.encode(first, second);
                assertThat(both).isPositive();
                assertThat(PrecentorPattern.first(both)).isEqualTo(first);
                assertThat(PrecentorPattern.second(both)).isEqualTo(second);
                assertThat(PrecentorPattern.does(both, first) && PrecentorPattern.does(both, second)).isTrue();
            }
        }
        assertThat(PrecentorPattern.first(Pilgrim.RESTING)).isNull();
    }

    @Test
    void eachFightOrdersAllSixTheFirstTwoFromTwoPilgrims()
    {
        var firsts = EnumSet.noneOf(Echo.class);
        for (long seed = 0; seed < FIGHTS; seed++)
        {
            var order = PrecentorPattern.order(seed);
            assertThat(EnumSet.copyOf(order)).isEqualTo(EnumSet.allOf(Echo.class));
            assertThat(order.get(0).whose()).isNotEqualTo(order.get(1).whose());
            firsts.add(order.getFirst());
        }
        assertThat(firsts).as("any echo may open a fight").isEqualTo(EnumSet.allOf(Echo.class));
    }

    @Test
    void atFirstItAlternatesTwo()
    {
        var order = PrecentorPattern.order(7);
        byte last = Pilgrim.RESTING;
        for (int move = 0; move < MOVES; move++)
        {
            byte next = PrecentorPattern.pick(order, 0, last, move);
            assertThat(PrecentorPattern.second(next)).isNull();
            assertThat(PrecentorPattern.first(next)).isEqualTo(order.get(move % 2));
            last = next;
        }
    }

    @Test
    void thenAnyOfFourNeverTheSameTwiceRunning()
    {
        for (long seed = 0; seed < 20; seed++)
        {
            var order = PrecentorPattern.order(seed);
            var seen = new HashSet<Echo>();
            byte last = PrecentorPattern.encode(order.get(0), null);
            for (int move = 0; move < MOVES; move++)
            {
                byte next = PrecentorPattern.pick(order, 1, last, seed * MOVES + move);
                var echo = PrecentorPattern.first(next);
                assertThat(PrecentorPattern.second(next)).isNull();
                assertThat(order.subList(0, 4)).contains(echo);
                assertThat(echo).isNotEqualTo(PrecentorPattern.first(last));
                seen.add(echo);
                last = next;
            }
            assertThat(seen).hasSize(4);
        }
    }

    @Test
    void atItsLastTwoAtOnceFromTwoPilgrims()
    {
        for (long seed = 0; seed < 20; seed++)
        {
            var order = PrecentorPattern.order(seed);
            var seen = EnumSet.noneOf(Echo.class);
            byte last = PrecentorPattern.encode(order.get(1), null);
            for (int move = 0; move < MOVES; move++)
            {
                byte next = PrecentorPattern.pick(order, PrecentorPattern.MIXED_FROM, last, seed * MOVES + move);
                var first = PrecentorPattern.first(next);
                var second = PrecentorPattern.second(next);
                assertThat(second).isNotNull();
                assertThat(first.whose()).isNotEqualTo(second.whose());
                assertThat(Arrays.asList(first, second)).as("never the same two running").isNotEqualTo(Arrays.asList(PrecentorPattern.first(last), PrecentorPattern.second(last)));
                assertThat(PrecentorPattern.echoStep(next, PrecentorPattern.MIXED_FROM)).isEqualTo(PrecentorPattern.MIXED_STEP);
                seen.add(first);
                seen.add(second);
                last = next;
            }
            assertThat(seen).isEqualTo(EnumSet.allOf(Echo.class));
        }
    }

    @Test
    void oneEchoIsDoneAtItsOwnStep()
    {
        byte alone = PrecentorPattern.encode(Echo.HYMN, null);
        for (int step = 0; step < PilgrimRunes.STEPS; step++)
            assertThat(PrecentorPattern.echoStep(alone, step)).isEqualTo(step);
    }
}
