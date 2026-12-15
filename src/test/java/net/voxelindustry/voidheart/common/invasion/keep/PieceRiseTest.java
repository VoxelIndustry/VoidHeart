package net.voxelindustry.voidheart.common.invasion.keep;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class PieceRiseTest
{
    @Test
    void itCracksThenRisesABlockAtATimeAndLands()
    {
        var rise = new PieceRise(1, 10, 3, false);
        assertThat(rise.phase(0)).isEqualTo(PieceRise.Phase.CRACKING);
        assertThat(rise.below(PieceRise.CRACK / 2F)).isEqualTo(10);
        assertThat(rise.phase(PieceRise.CRACK + 1)).isEqualTo(PieceRise.Phase.RISING);
        assertThat(rise.below(PieceRise.CRACK + PieceRise.TICKS_PER_BLOCK)).isCloseTo(9, within(1e-4F));
        assertThat(rise.below(rise.landsAt())).isZero();
        assertThat(rise.phase(rise.landsAt())).isEqualTo(PieceRise.Phase.SETTLING);
        assertThat(rise.phase(rise.settledAt())).isEqualTo(PieceRise.Phase.LIGHTING);
        assertThat(rise.phase(rise.endsAt())).isEqualTo(PieceRise.Phase.DONE);
    }

    @Test
    void itNeverSinksBackWhileRising()
    {
        var rise = new PieceRise(42, 34, 0, false);
        float previous = Float.MAX_VALUE;
        for (float tick = 0; tick < rise.risenAt(); tick += 0.25F)
        {
            float below = rise.below(tick);
            assertThat(below).isLessThanOrEqualTo(previous);
            previous = below;
        }
    }

    @Test
    void itTakesTenTicksABlockAndStuttersOnlyAFewTicks()
    {
        var rise = new PieceRise(3, 34, 0, false);
        int moving = 34 * PieceRise.TICKS_PER_BLOCK;
        int risen = rise.risenAt() - PieceRise.CRACK;
        assertThat(risen).isBetween(moving, moving + 33 * PieceRise.STUTTER_MAX);
        assertThat(risen).isGreaterThan(moving);
    }

    @Test
    void itLeansALittleThenRightsItself()
    {
        var rise = new PieceRise(5, 20, 0, false);
        float most = 0;
        for (float tick = 0; tick < rise.landsAt(); tick++)
            most = Math.max(most, rise.tilt(tick));
        assertThat(most).isBetween(PieceRise.TILT_MIN * 0.9F, PieceRise.TILT_MAX);
        assertThat(rise.tilt(rise.risenAt() - 0.01F)).isLessThan(0.05F);
    }

    @Test
    void itOvershootsInItsJoltThenStands()
    {
        var rise = new PieceRise(9, 8, 0, false);
        assertThat(rise.below(rise.risenAt() + PieceRise.JOLT / 2F)).isNegative();
        assertThat(rise.below(rise.landsAt())).isZero();
    }

    @Test
    void lampsLightOneByOneAfterTheDustSettles()
    {
        var rise = new PieceRise(2, 5, 4, false);
        assertThat(rise.lampLitAt(0)).isEqualTo(rise.settledAt());
        assertThat(rise.lampLitAt(3) - rise.lampLitAt(2)).isEqualTo(PieceRise.LAMP_GAP);
        assertThat(rise.endsAt()).isEqualTo(rise.lampLitAt(3) + PieceRise.LAMP_GAP);
    }

    @Test
    void aPitOnlyCracksAndOpens()
    {
        var rise = new PieceRise(4, 0, 0, true);
        assertThat(rise.landsAt()).isEqualTo(PieceRise.CRACK);
        assertThat(rise.below(PieceRise.CRACK / 2F)).isZero();
        assertThat(rise.tilt(PieceRise.CRACK + 1)).isZero();
    }

    @Test
    void soilShedsOnlyOffItsFirstBlocks()
    {
        var rise = new PieceRise(6, 12, 0, false);
        assertThat(rise.shedding(PieceRise.CRACK + 1)).isTrue();
        assertThat(rise.shedding(rise.risenAt() - 1)).isFalse();
    }

    @Test
    void aOneBlockPieceStopsSheddingOnceRisen()
    {
        var rise = new PieceRise(6, 1, 0, false);
        assertThat(rise.shedding(PieceRise.CRACK + 1)).isTrue();
        assertThat(rise.shedding(rise.risenAt())).isFalse();
        assertThat(rise.shedding(rise.risenAt() + PieceRise.JOLT / 2F)).isFalse();
    }

    @Test
    void serverAndClientsWorkOutTheSameRise()
    {
        var piece = KeepPlan.of(8).pieces().getFirst();
        assertThat(new PieceRise(8, piece).landsAt()).isEqualTo(new PieceRise(8, piece).landsAt());
    }
}
