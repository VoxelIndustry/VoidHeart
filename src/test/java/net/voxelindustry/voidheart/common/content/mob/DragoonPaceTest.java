package net.voxelindustry.voidheart.common.content.mob;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class DragoonPaceTest
{
    private static final int BEAM = KernacianDragoon.BEAM_COOLDOWN_TICKS;
    private static final int KICK = 40;

    @Test
    void aloneItIsAsItWas()
    {
        assertThat(DragoonPace.speedMultiplier(1)).isEqualTo(1);
        assertThat(DragoonPace.speedMultiplier(0)).isEqualTo(1);
        assertThat(DragoonPace.beamCooldown(BEAM, 1)).isEqualTo(BEAM);
        assertThat(DragoonPace.kickCooldown(KICK, 1)).isEqualTo(KICK);
        assertThat(DragoonPace.fightsParty(1)).isFalse();
    }

    @Test
    void aPartyFindsItQuicker()
    {
        assertThat(DragoonPace.speedMultiplier(2)).isCloseTo(1.1, within(1e-9));
        assertThat(DragoonPace.speedMultiplier(4)).isCloseTo(1.3, within(1e-9));
        assertThat(DragoonPace.speedMultiplier(8)).isEqualTo(DragoonPace.MAX_SPEED);

        int previous = BEAM;
        for (int party = 2; party <= 4; party++)
        {
            int cooldown = DragoonPace.beamCooldown(BEAM, party);
            assertThat(cooldown).isLessThan(previous);
            previous = cooldown;
        }
        assertThat(DragoonPace.beamCooldown(BEAM, 4)).isEqualTo(85);
        assertThat(DragoonPace.kickCooldown(KICK, 4)).isEqualTo(22);
        assertThat(DragoonPace.fightsParty(2)).isTrue();
    }

    @Test
    void cooldownsKeepTheirFloor()
    {
        assertThat(DragoonPace.beamCooldown(BEAM, 20)).isEqualTo(DragoonPace.MIN_BEAM_COOLDOWN);
        assertThat(DragoonPace.kickCooldown(KICK, 20)).isEqualTo(DragoonPace.MIN_KICK_COOLDOWN);
        // A cooldown already under its floor is never lengthened
        assertThat(DragoonPace.kickCooldown(10, 20)).isEqualTo(10);
    }

    @Test
    void theSweepStartsPartWayThroughTheFiring()
    {
        assertThat(DragoonPace.sweepsAt(VoidFireBeam.CHARGE_TICKS + 1)).isFalse();
        assertThat(DragoonPace.sweepsAt(VoidFireBeam.CHARGE_TICKS + DragoonPace.SWEEP_AFTER_TICKS)).isFalse();
        assertThat(DragoonPace.sweepsAt(VoidFireBeam.CHARGE_TICKS + DragoonPace.SWEEP_AFTER_TICKS + 1)).isTrue();
    }

    @Test
    void theSweepTurnsToTheFurthestMarkItCanReach()
    {
        assertThat(DragoonPace.sweepMark(new double[0])).isEqualTo(-1);
        assertThat(DragoonPace.sweepMark(new double[] { 0.3, 1.2, 0.8 })).isEqualTo(1);
        // Behind it is too far round
        assertThat(DragoonPace.sweepMark(new double[] { 0.5, Math.PI })).isEqualTo(0);
        assertThat(DragoonPace.sweepMark(new double[] { Math.PI })).isEqualTo(-1);
    }

    @Test
    void theSweepCrossesTheWholeWidthInItsTime()
    {
        int sweepTicks = VoidFireBeam.FIRE_TICKS - DragoonPace.SWEEP_AFTER_TICKS;
        assertThat(DragoonPace.SWEEP_TURN * sweepTicks).isGreaterThanOrEqualTo(DragoonPace.MAX_SWEEP_ANGLE);
    }
}
