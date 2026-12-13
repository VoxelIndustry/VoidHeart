package net.voxelindustry.voidheart.common.energy.storage;

import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

class CellDischargeTest
{
    @Test
    void anUnpoweredCellGivesUpToItsRate()
    {
        assertThat(CellDischarge.rate(CrystalHabit.NONE, false, 1_000, 64)).isEqualTo(64);
        assertThat(CellDischarge.rate(CrystalHabit.NONE, false, 20, 64)).isEqualTo(20);
    }

    @Test
    void aCellCharging_idling_holdingOrBurstingGivesNothingAsStoredEnergy()
    {
        assertThat(CellDischarge.rate(CrystalHabit.NONE, true, 1_000, 64)).isZero();
        assertThat(CellDischarge.rate(CrystalHabit.NONE, false, 0, 64)).isZero();
        assertThat(CellDischarge.rate(CrystalHabit.STILL, false, 1_000, 64)).isZero();
        assertThat(CellDischarge.rate(CrystalHabit.SEARING, false, 1_000, 64)).isZero();
    }

    @Test
    void aDrawIsSharedEvenlyAndNeverPastACellsRoom()
    {
        assertThat(CellDischarge.split(new long[] { 64, 64, 64, 0 }, 90)).containsExactly(30, 30, 30, 0);
        assertThat(CellDischarge.split(new long[] { 10, 64, 64 }, 120)).containsExactly(10, 55, 55);
        assertThat(CellDischarge.split(new long[] { 10, 20 }, 500)).containsExactly(10, 20);
        assertThat(Arrays.stream(CellDischarge.split(new long[] { 64, 64, 64 }, 7)).sum()).isEqualTo(7);
        assertThat(CellDischarge.split(new long[] { 64 }, 0)).containsExactly(0);
    }
}
