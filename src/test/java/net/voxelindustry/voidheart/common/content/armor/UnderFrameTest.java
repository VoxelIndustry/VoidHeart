package net.voxelindustry.voidheart.common.content.armor;

import net.voxelindustry.voidheart.common.content.armor.UnderFrame.Seat;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class UnderFrameTest
{
    private static UnderFrame all(Seat seat)
    {
        return new UnderFrame(seat, seat, seat, seat);
    }

    private static final ArmorLoad SIGHTS = new ArmorLoad(0, true, true, false, false, false, false, false, false);

    @Test
    void bareArmourLendsNothing()
    {
        var bare = UnderFrame.NONE;
        assertThat(bare.any()).isFalse();
        assertThat(ArmorDrain.perTick(SIGHTS, bare)).isEqualTo(ArmorDrain.perTick(SIGHTS));
        assertThat(bare.platingDrainPerPoint()).isEqualTo(ArmorBalance.PLATING_DRAIN_PER_POINT);
        assertThat(bare.walkShare()).isEqualTo(1);
        assertThat(bare.limpSlow()).isEqualTo(ArmorBalance.LIMP_SLOW);
        assertThat(bare.limpSprints()).isFalse();
        assertThat(bare.walkersGait()).isFalse();
        assertThat(bare.strideReach()).isZero();
    }

    @Test
    void chthonianHelmetRunsTheSightsForLess()
    {
        var helmet = new UnderFrame(Seat.CHTHONIAN, Seat.NONE, Seat.NONE, Seat.NONE);
        long bare = ArmorDrain.perTick(SIGHTS);
        long linked = ArmorDrain.perTick(SIGHTS, helmet);
        assertThat(bare - linked).isEqualTo(ArmorBalance.NIGHT_VISION_DRAIN + ArmorBalance.SPECTRAL_DRAIN / 2);
    }

    @Test
    void chthonianChestplateLinesThePlating()
    {
        var chest = new UnderFrame(Seat.NONE, Seat.CHTHONIAN, Seat.NONE, Seat.NONE);
        assertThat(ArmorDrain.platingCost(4, chest)).isLessThan(ArmorDrain.platingCost(4));
        // The same charge pays for more of a blow
        assertThat(ArmorDrain.platingTaken(30, 3, 9_000, chest)).isGreaterThan(ArmorDrain.platingTaken(30, 3, 9_000));
    }

    @Test
    void eachLimbPieceCarriesHalfTheUnderframe()
    {
        var leggings = new UnderFrame(Seat.NONE, Seat.NONE, Seat.CHTHONIAN, Seat.NONE);
        var both = new UnderFrame(Seat.NONE, Seat.NONE, Seat.CHTHONIAN, Seat.FIRMAMENT);
        assertThat(ArmorDrain.walking(10, true, both)).isCloseTo(ArmorDrain.walking(10, true) * (1 - ArmorBalance.UNDERFRAME_WALK_CUT), within(1e-9));
        assertThat(leggings.walkShare()).isCloseTo(1 - ArmorBalance.UNDERFRAME_WALK_CUT / 2, within(1e-9));
        assertThat(both.limpSlow()).isCloseTo(ArmorBalance.UNDERFRAME_LIMP_SLOW, within(1e-9));
        assertThat(leggings.limpSlow()).isBetween(ArmorBalance.UNDERFRAME_LIMP_SLOW, ArmorBalance.LIMP_SLOW);
        assertThat(leggings.limpSprints()).isFalse();
        assertThat(both.limpSprints()).isTrue();
    }

    @Test
    void fullChthonianSetWalksAsAWalker()
    {
        assertThat(all(Seat.CHTHONIAN).walkersGait()).isTrue();
        assertThat(new UnderFrame(Seat.CHTHONIAN, Seat.CHTHONIAN, Seat.CHTHONIAN, Seat.NONE).walkersGait()).isFalse();
        // Firmament counts as Chthonian
        assertThat(new UnderFrame(Seat.FIRMAMENT, Seat.CHTHONIAN, Seat.FIRMAMENT, Seat.CHTHONIAN).walkersGait()).isTrue();
    }

    @Test
    void firmamentKeepsChthoniansGiftsAndAddsItsOwn()
    {
        var firm = all(Seat.FIRMAMENT);
        var chthonian = all(Seat.CHTHONIAN);
        assertThat(firm.platingDrainPerPoint()).isEqualTo(chthonian.platingDrainPerPoint());
        assertThat(firm.walkShare()).isEqualTo(chthonian.walkShare());
        assertThat(firm.clearSight()).isTrue();
        assertThat(firm.keptCharge()).isTrue();
        assertThat(firm.heartline()).isTrue();
        assertThat(chthonian.clearSight() || chthonian.keptCharge() || chthonian.heartline()).isFalse();
        assertThat(chthonian.strideReach()).isZero();
    }

    @Test
    void tideStrideWadesARisingTideButNeverHighWater()
    {
        var boots = new UnderFrame(Seat.NONE, Seat.NONE, Seat.CHTHONIAN, Seat.FIRMAMENT);
        var both = new UnderFrame(Seat.NONE, Seat.NONE, Seat.FIRMAMENT, Seat.FIRMAMENT);
        assertThat(both.wades(0.9F)).isTrue();
        assertThat(both.wades(1)).isFalse();
        assertThat(boots.wades(0.3F)).isTrue();
        assertThat(boots.wades(0.6F)).isFalse();
        assertThat(all(Seat.CHTHONIAN).wades(0.01F)).isFalse();
    }

    @Test
    void sortieLastsLongerOverAChthonianHelmet()
    {
        var stats = new ArmorStats(1, true, true, 0, false);
        assertThat(stats.sortieMinutes(new UnderFrame(Seat.CHTHONIAN, Seat.NONE, Seat.NONE, Seat.NONE))).isGreaterThanOrEqualTo(stats.sortieMinutes());
    }
}
