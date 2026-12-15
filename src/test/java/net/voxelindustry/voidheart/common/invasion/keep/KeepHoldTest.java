package net.voxelindustry.voidheart.common.invasion.keep;

import net.voxelindustry.voidheart.common.invasion.keep.army.KeepGarrison;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class KeepHoldTest
{
    /** A relay's round, every ten ticks, offering as much as it carries. */
    private static final int ROUND = 10;
    private static final int OFFER = 250;

    @Test
    void nothingPoursWithNobodyInTheChamber()
    {
        var hold = new KeepHold();
        assertThat(hold.room(100)).isZero();
        assertThat(hold.pay(OFFER, 100)).isZero();
        hold.hold(100);
        assertThat(hold.pay(OFFER, 100)).isPositive();
        // Gone a second, it takes no more
        assertThat(hold.pay(OFFER, 100 + KeepBalance.HELD_FRESH + 1)).isZero();
    }

    @Test
    void aFullFeedPoursForThreeMinutes()
    {
        var hold = new KeepHold();
        long now = 0;
        while (hold.step(now) == KeepHold.Step.NONE && now < 20 * 60 * 10)
        {
            hold.hold(now);
            if (now % ROUND == 0)
                hold.pay(OFFER, now);
            now++;
        }
        assertThat(hold.isClosing()).isTrue();
        assertThat(now / 20.0).isBetween(170.0, 185.0);
    }

    @Test
    void anEmptyChamberUnwindsTheSutureAfterItsGrace()
    {
        var hold = new KeepHold();
        hold.hold(0);
        hold.force(KeepBalance.SUTURE_COST / 2);
        long now = 1;
        for (; now <= KeepBalance.EMPTY_GRACE; now++)
            assertThat(hold.step(now)).isEqualTo(KeepHold.Step.NONE);
        assertThat(hold.paid()).isEqualTo(KeepBalance.SUTURE_COST / 2);
        var step = KeepHold.Step.NONE;
        long started = now;
        for (; step != KeepHold.Step.UNWOUND && now < started + KeepBalance.UNWIND_TICKS + 1; now++)
            step = hold.step(now);
        assertThat(step).isEqualTo(KeepHold.Step.UNWOUND);
        assertThat(hold.paid()).isZero();
        // A new attempt, so the waves of the one undone are told from the next
        assertThat(hold.attempt()).isEqualTo(1);
        var saved = KeepHold.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, hold).getOrThrow();
        assertThat(KeepHold.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, saved).getOrThrow().attempt()).isEqualTo(1);
        assertThat(now - started).isLessThanOrEqualTo(KeepBalance.UNWIND_TICKS / 2 + 1);
    }

    @Test
    void comingBackBeforeTheGraceKeepsWhatWasPaid()
    {
        var hold = new KeepHold();
        hold.hold(0);
        hold.force(1000);
        for (long now = 1; now < KeepBalance.EMPTY_GRACE; now++)
            hold.step(now);
        hold.hold(KeepBalance.EMPTY_GRACE);
        for (long now = KeepBalance.EMPTY_GRACE; now < KeepBalance.EMPTY_GRACE * 2; now++)
            hold.step(now);
        assertThat(hold.paid()).isEqualTo(1000);
    }

    @Test
    void wavesClimbOnlyWhileItPours()
    {
        var hold = new KeepHold();
        hold.hold(0);
        assertThat(hold.waveDue(0, 0)).isFalse();
        hold.pay(OFFER, 0);
        assertThat(hold.waveDue(KeepBalance.WAVE_LEAD - 1, 0)).isFalse();
        hold.hold(KeepBalance.WAVE_LEAD);
        assertThat(hold.waveDue(KeepBalance.WAVE_LEAD, 0)).isTrue();
        assertThat(hold.waveDue(KeepBalance.WAVE_LEAD, KeepBalance.WAVE_MOST)).isFalse();
        assertThat(hold.sendWave(KeepBalance.WAVE_LEAD, KeepBalance.WAVE_MOST - 2)).hasSize(2);
        assertThat(hold.waveDue(KeepBalance.WAVE_LEAD + 1, 0)).isFalse();
    }

    @Test
    void anAttemptAfterAnUnwindWaitsItsLeadForItsFirstWave()
    {
        var hold = new KeepHold();
        hold.hold(0);
        hold.pay(OFFER, 0);
        hold.hold(KeepBalance.WAVE_LEAD);
        hold.sendWave(KeepBalance.WAVE_LEAD, 0);
        long now = KeepBalance.WAVE_LEAD;
        while (hold.step(++now) != KeepHold.Step.UNWOUND)
            assertThat(now).isLessThan(KeepBalance.WAVE_LEAD + KeepBalance.EMPTY_GRACE + KeepBalance.UNWIND_TICKS + 2);
        long resumed = now + 1;
        hold.hold(resumed);
        hold.pay(OFFER, resumed);
        hold.hold(resumed + KeepBalance.WAVE_LEAD - 1);
        assertThat(hold.waveDue(resumed + KeepBalance.WAVE_LEAD - 1, 0)).isFalse();
        assertThat(hold.waveDue(resumed + KeepBalance.WAVE_LEAD, 0)).isTrue();
    }

    @Test
    void wavesGrowAndKnightsLeadTheLaterOnes()
    {
        assertThat(KeepHold.wave(0)).hasSize(KeepBalance.WAVE_FIRST).doesNotContain(KeepGarrison.Troop.KNIGHT);
        assertThat(KeepHold.wave(2)).first().isEqualTo(KeepGarrison.Troop.KNIGHT);
        int last = 0;
        for (int number = 0; number < 20; number++)
        {
            assertThat(KeepHold.wave(number).size()).isGreaterThanOrEqualTo(last).isLessThanOrEqualTo(KeepBalance.WAVE_LARGEST);
            last = KeepHold.wave(number).size();
        }
    }

    @Test
    void paidItClosesOnTime()
    {
        var hold = new KeepHold();
        hold.force(KeepBalance.SUTURE_COST);
        assertThat(hold.step(50)).isEqualTo(KeepHold.Step.CLOSING);
        assertThat(hold.room(50)).isZero();
        assertThat(hold.step(50 + KeepBalance.CLOSE_TICKS - 1)).isEqualTo(KeepHold.Step.NONE);
        assertThat(hold.step(50 + KeepBalance.CLOSE_TICKS)).isEqualTo(KeepHold.Step.CLOSED);
    }

    @Test
    void theClosingPlaysInOrder()
    {
        assertThat(KeepHold.turning(0)).isEqualTo(1);
        assertThat(KeepHold.turning(KeepBalance.BANDS_STOP)).isZero();
        assertThat(KeepHold.shut(KeepBalance.BANDS_STOP)).isZero();
        assertThat(KeepHold.shut(KeepBalance.SLIT_SHUT)).isEqualTo(1);
        assertThat(KeepHold.fallen(KeepBalance.SLIT_SHUT)).isZero();
        assertThat(KeepHold.fallen(KeepBalance.BANDS_LAND)).isEqualTo(1);
        assertThat(KeepBalance.BANDS_LAND).isLessThan(KeepBalance.CLOSE_TICKS);
    }

    @ParameterizedTest
    @ValueSource(longs = { 0, 1, 2, 3, 77, 1234567 })
    void theChamberCracksOpenAboveAndNeverBelow(long seed)
    {
        var cracks = KeepHold.cracks(seed);
        assertThat(cracks).isNotEmpty();
        assertThat(cracks).allSatisfy(at ->
        {
            assertThat(Math.abs(at[0])).isLessThanOrEqualTo(KeepPlan.KEEP_HALF);
            assertThat(Math.abs(at[2])).isLessThanOrEqualTo(KeepPlan.KEEP_HALF);
            assertThat(at[1]).isGreaterThanOrEqualTo(KeepPlan.CHAMBER_FEET);
        });
        // The roof opens over the chamber, not only at its edge
        assertThat(cracks).anyMatch(at -> at[1] == KeepPlan.KEEP_ROOF && Math.abs(at[0]) < KeepPlan.KEEP_HALF && Math.abs(at[2]) < KeepPlan.KEEP_HALF);
        assertThat(KeepHold.cracks(seed)).usingRecursiveFieldByFieldElementComparator().containsExactlyElementsOf(cracks);
    }

    @ParameterizedTest
    @ValueSource(ints = { 0, 1, 2, 3 })
    void theClimbIsWalkedStopByStopFromTheDoorToTheTear(int turns)
    {
        var plan = KeepPlan.of(seedTurned(turns));
        var climb = plan.climb();
        for (var stop : climb)
        {
            assertThat(KeepBlock.of(plan.code(stop[0], stop[1] - 1, stop[2])).isSolid()).as("footing at %s", (Object) stop).isTrue();
            assertThat(open(plan, stop[0], stop[1], stop[2]) && open(plan, stop[0], stop[1] + 1, stop[2])).as("room at %s", (Object) stop).isTrue();
        }
        for (int at = 1; at < climb.size(); at++)
            assertThat(new KeepWalker(plan, climb.get(at - 1)).reaches(climb.get(at))).as("from stop %d to %d", at - 1, at).isTrue();
        var top = climb.getLast();
        assertThat(KeepPlan.inChamber(top[0], top[1], top[2])).isTrue();
        assertThat(KeepPlan.inChamber(top[0], top[1] - KeepPlan.LEVEL_PITCH, top[2])).isFalse();
    }

    private static long seedTurned(int turns)
    {
        for (long seed = 0; ; seed++)
        {
            if (KeepPlan.of(seed).turns() == turns)
                return seed;
        }
    }

    private static boolean open(KeepPlan plan, int x, int y, int z)
    {
        var block = KeepBlock.of(plan.code(x, y, z));
        return block == KeepBlock.NONE || block == KeepBlock.AIR;
    }
}
