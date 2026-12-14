package net.voxelindustry.voidheart.common.energy.distil;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class DistillRungTest
{
    @Test
    void theLadderRunsFromStillnessDownToContravoid()
    {
        assertThat(DistillRung.ofBand(0)).isEqualTo(DistillRung.STILLNESS);
        assertThat(DistillRung.ofBand(5)).isEqualTo(DistillRung.CONTRAVOID);
        assertThat(DistillRung.ofBand(6)).isNull();
        assertThat(DistillRung.ofBand(-1)).isNull();
        assertThat(DistillRung.STILLNESS.above()).isNull();
        assertThat(DistillRung.CONTRAVOID.above()).isEqualTo(DistillRung.VOID);
        assertThat(DistillRung.OFFERING.above()).isEqualTo(DistillRung.SUFFERING);
    }

    @Test
    void totalsFromVoidEnergyAloneMatchTheBrief()
    {
        assertThat(DistillRung.STILLNESS.totalEnergy()).isEqualTo(2);
        assertThat(DistillRung.FIERY.totalEnergy()).isEqualTo(6);
        assertThat(DistillRung.SUFFERING.totalEnergy()).isEqualTo(16);
        assertThat(DistillRung.OFFERING.totalEnergy()).isEqualTo(24);
        assertThat(DistillRung.VOID.totalEnergy()).isEqualTo(32);
        assertThat(DistillRung.CONTRAVOID.totalEnergy()).isEqualTo(608);
    }

    @Test
    void theRarerTheRungTheDearer()
    {
        var rungs = DistillRung.values();
        for (int i = 1; i < rungs.length; i++)
            assertThat(rungs[i].totalEnergy()).as(rungs[i].name()).isGreaterThan(rungs[i - 1].totalEnergy());
    }

    @Test
    void coilsSetTheCapAndTheContravoidBandsCountDouble()
    {
        assertThat(DistillRung.FIERY.cap(0)).isZero();
        assertThat(DistillRung.FIERY.cap(3)).isEqualTo(48);
        assertThat(DistillRung.FIERY.cap(8)).isEqualTo(128);
        assertThat(DistillRung.FIERY.cap(12)).isEqualTo(128);
        assertThat(DistillRung.CONTRAVOID.cap(8)).isEqualTo(256);
    }

    @Test
    void fullBandsMakeWhatTheBriefSays()
    {
        double[] perSecond = {1_280, 640, 256, 320, 320, 10};
        for (var rung : DistillRung.values())
        {
            var band = new DistillStep.Band(rung, 8, DistillPace.STEADY, 1, 1);
            assertThat(band.maxUnits() * 20).as(rung.name()).isCloseTo(perSecond[rung.band()], within(1e-9));
        }
    }

    @Test
    void onlyContravoidTaints()
    {
        for (var rung : DistillRung.values())
            assertThat(rung.tainting()).as(rung.name()).isEqualTo(rung == DistillRung.CONTRAVOID);
    }
}
