package net.voxelindustry.voidheart.common.content.rune;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PedestalPourTest
{
    @Test
    void essencePoursAtItsRateIntoTheRoomLeft()
    {
        assertThat(PedestalPour.fromEssence(0, 600, 1_000)).isEqualTo(RuneBalance.PEDESTAL_POUR);
        assertThat(PedestalPour.fromEssence(595, 600, 1_000)).isEqualTo(5);
        assertThat(PedestalPour.fromEssence(600, 600, 1_000)).isZero();
    }

    @Test
    void essencePoursNoMoreThanTheTankHolds()
    {
        assertThat(PedestalPour.fromEssence(0, 600, 3)).isEqualTo(3);
        assertThat(PedestalPour.fromEssence(0, 600, 0)).isZero();
    }

    @Test
    void aVoidRunePoursOnlyWhatTheNetworkCanPayFor()
    {
        long perCharge = RuneBalance.PEDESTAL_VOID_PER_CHARGE;
        assertThat(PedestalPour.fromVoid(0, 600, Long.MAX_VALUE)).isEqualTo(RuneBalance.PEDESTAL_POUR);
        assertThat(PedestalPour.fromVoid(0, 600, perCharge * 2 + perCharge / 2)).isEqualTo(2);
        assertThat(PedestalPour.fromVoid(0, 600, perCharge - 1)).isZero();
        assertThat(PedestalPour.fromVoid(599, 600, Long.MAX_VALUE)).isEqualTo(1);
    }
}
