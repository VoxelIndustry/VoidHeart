package net.voxelindustry.voidheart.common.content.glebe;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.SplittableRandom;

import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static net.voxelindustry.voidheart.common.content.glebe.GlebeField.at;
import static org.assertj.core.api.Assertions.assertThat;

class GlebeVoidDrawTest
{
    private static final Genome VOID_STRAIN = Genome.pure(CARPET, RUNNER, VOID, NOTHING, INERT, YIELDS, FIXED);

    @Test
    void aDrawMetNearlyWholeCountsAsFed()
    {
        var account = new VoidDrawAccount();
        for (int tick = 0; tick < GlebeBalance.STEP_TICKS; tick++)
            account.record(4, tick == 0 ? 0 : 4);
        assertThat(account.met(false)).isTrue();
    }

    @Test
    void aDrawMetByHalfLeavesItsCellsUnfed()
    {
        var account = new VoidDrawAccount();
        for (int tick = 0; tick < GlebeBalance.STEP_TICKS; tick++)
            account.record(4, 2);
        assertThat(account.met(true)).isFalse();
    }

    @Test
    void withNothingAskedWhatThePlaceCouldGiveDecides()
    {
        var account = new VoidDrawAccount();
        assertThat(account.met(true)).isTrue();
        assertThat(account.met(false)).isFalse();
    }

    @Test
    void aPocketIsPaidOneEssencePerCellGrowingItsTicks()
    {
        assertThat(VoidDrawAccount.due(GlebeBalance.POCKET_VOID_TICKS - 1)).isZero();
        assertThat(VoidDrawAccount.due(GlebeBalance.POCKET_VOID_TICKS * 3L + 7)).isEqualTo(3);
    }

    @Test
    void aPouringCellAsksLessThanAGrowingOneAndARipeOneNothing()
    {
        assertThat(GlebeVoidDraw.asks(aged(0), false, 0)).isEqualTo(GlebeBalance.VOID_DRAW_PER_CELL);
        assertThat(GlebeVoidDraw.asks(aged(GlebeBalance.RIPE_STEPS), true, 0)).isEqualTo(GlebeBalance.VOID_DRAW_POURING).isLessThan(GlebeBalance.VOID_DRAW_PER_CELL);
        assertThat(GlebeVoidDraw.asks(aged(GlebeBalance.RIPE_STEPS), false, 0)).isZero();
        assertThat(GlebeVoidDraw.asks(aged(GlebeBalance.GROWN_STEPS), false, 0)).isEqualTo(GlebeBalance.VOID_DRAW_PER_CELL);
        assertThat(GlebeVoidDraw.asks(aged(GlebeBalance.GROWN_STEPS), false, 9)).as("left to the bloom it is part of").isZero();
    }

    private static Glebe.Cell aged(int age)
    {
        long cell = at(0, 0);
        return Glebe.restore(2, 2, List.of(new Glebe.SavedLineage(1, 256)), List.of(new Glebe.SavedPlanting(1, 1, VOID_STRAIN)),
                List.of(new Glebe.SavedCell(cell, 1, age))).cell(cell);
    }

    @Test
    void aQuickenedCellRipensAboutHalfAgainAsFast()
    {
        int plain = 0;
        int quick = 0;
        for (long seed = 0; seed < 32; seed++)
        {
            plain += stepsToRipe(false, seed);
            quick += stepsToRipe(true, seed);
        }
        assertThat(plain / 32).isEqualTo(GlebeBalance.RIPE_STEPS);
        assertThat(quick / 32.0).isBetween(GlebeBalance.RIPE_STEPS / 1.5 - 1.5, GlebeBalance.RIPE_STEPS / 1.5 + 1.5);
    }

    @Test
    void anUnfedCellIsNeverQuickened()
    {
        var field = new GlebeField(1, 1);
        field.feed = (position, allele) -> false;
        field.quicken = (position, allele) -> true;
        var glebe = new Glebe();
        glebe.plant(VOID_STRAIN, at(0, 0));
        var random = new SplittableRandom(1);
        for (int step = 0; step < 40; step++)
            GlebeTest.round(glebe, field, random);
        assertThat(glebe.cell(at(0, 0)).age()).isZero();
    }

    private static int stepsToRipe(boolean quickened, long seed)
    {
        // One cell of ground, so the planting only ripens
        var field = new GlebeField(1, 1);
        field.quicken = (position, allele) -> quickened;
        var glebe = new Glebe();
        glebe.plant(VOID_STRAIN, at(0, 0));
        var random = new SplittableRandom(seed);
        for (int step = 1; step <= 100; step++)
        {
            GlebeTest.round(glebe, field, random);
            if (glebe.cell(at(0, 0)).stage() == Glebe.Stage.RIPE)
                return step;
        }
        return Integer.MAX_VALUE;
    }
}
