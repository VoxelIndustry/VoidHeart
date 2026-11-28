package net.voxelindustry.voidheart.common.content.atelier.mess;

import org.junit.jupiter.api.Test;

import java.util.EnumMap;

import static net.voxelindustry.voidheart.common.content.atelier.mess.AtelierBalance.*;
import static org.assertj.core.api.Assertions.assertThat;

class MessFloorTest
{
    /** A landing breaks the tiles under it outright and cracks those round it, out to three blocks. */
    @Test
    void aLandingBreaksTheMiddleAndCracksRoundIt()
    {
        var cracks = MessFloor.landing(10.5, 20.5);
        assertThat(cracks.get(MessFloor.pack(10, 20))).isEqualTo(2);
        assertThat(cracks.get(MessFloor.pack(12, 20))).isEqualTo(1);
        assertThat(cracks.get(MessFloor.pack(13, 20))).isEqualTo(1);
        assertThat(cracks).doesNotContainKey(MessFloor.pack(14, 20));
        assertThat(cracks.values().stream().filter(by -> by == 2).count()).isBetween(1L, 5L);
        assertThat(MessFloor.worsen(MessFloor.CRACKED, 2)).isEqualTo(MessFloor.BROKEN);
    }

    @Test
    void packedTilesComeBackOut()
    {
        for (int x : new int[] { -40000, -3, 0, 7, 123456 })
            for (int z : new int[] { -99999, -1, 0, 5, 65000 })
            {
                long packed = MessFloor.pack(x, z);
                assertThat(MessFloor.unpackX(packed)).isEqualTo(x);
                assertThat(MessFloor.unpackZ(packed)).isEqualTo(z);
            }
    }

    /** Each broken tile hisses for a moment, jets for a second, then rests, on its own beat; and scalds twice in its jet. */
    /** A landing's cracks run out from where it struck within a few ticks, nearer tiles first but for a tick here and there. */
    @Test
    void cracksRunOutFromTheLanding()
    {
        assertThat(MessFloor.crackDelay(0, 0, 0, 0)).isBetween(0, 1);
        assertThat(MessFloor.crackDelay(3, 0, 3, 0)).isBetween(5, 6);
        assertThat(MessFloor.crackDelay(3, 0, 3, 0)).isGreaterThan(MessFloor.crackDelay(1, 0, 1, 0) - 2);
    }

    @Test
    void aVentKnowsHowFarIntoItsPhaseItIs()
    {
        for (long time = 0; time < VENT_PERIOD; time++)
        {
            float progress = MessFloor.phaseProgress(4, 7, time, Long.MAX_VALUE / 2);
            assertThat(progress).isBetween(0F, 1F);
        }
        assertThat(MessFloor.vent(4, 7, 0, VENT_HISS + 1)).isEqualTo(MessFloor.Vent.JET);
        assertThat(MessFloor.phaseProgress(4, 7, 0, VENT_HISS + VENT_JET / 2)).isEqualTo(0.5F);
    }

    /** A landing with the core bare sets every broken tile hissing at once, then jetting, then back to its own beat. */
    @Test
    void aBurstVentsEveryTileTogether()
    {
        assertThat(MessFloor.burst(-1)).isNull();
        assertThat(MessFloor.burst(0)).isEqualTo(MessFloor.Vent.HISS);
        assertThat(MessFloor.burst(VENT_HISS)).isEqualTo(MessFloor.Vent.JET);
        assertThat(MessFloor.burst(VENT_HISS + VENT_JET)).isNull();
        int scalds = 0;
        for (int tick = 0; tick < VENT_HISS + VENT_JET + 10; tick++)
            if (MessFloor.burstScalds(tick))
                scalds++;
        assertThat(scalds).isEqualTo((VENT_JET + VENT_DAMAGE_EVERY - 1) / VENT_DAMAGE_EVERY);
    }

    @Test
    void ventsHissThenJetOnTheirOwnBeats()
    {
        var phases = new EnumMap<MessFloor.Vent, Integer>(MessFloor.Vent.class);
        int scalds = 0, hisses = 0;
        for (long time = 0; time < VENT_PERIOD; time++)
        {
            phases.merge(MessFloor.vent(3, 9, time), 1, Integer::sum);
            if (MessFloor.scalds(3, 9, time))
                scalds++;
            if (MessFloor.startsHiss(3, 9, time))
                hisses++;
        }
        assertThat(phases.get(MessFloor.Vent.HISS)).isEqualTo(VENT_HISS);
        assertThat(phases.get(MessFloor.Vent.JET)).isEqualTo(VENT_JET);
        assertThat(scalds).isEqualTo(VENT_JET / VENT_DAMAGE_EVERY);
        assertThat(hisses).isEqualTo(1);
        // Tiles keep beats of their own: they don't all start hissing on the same tick
        var starts = new java.util.HashSet<Long>();
        for (int x = 0; x < 10; x++)
            for (long time = 0; time < VENT_PERIOD; time++)
                if (MessFloor.startsHiss(x, 0, time))
                {
                    starts.add(time);
                    break;
                }
        assertThat(starts).hasSizeGreaterThan(1);
    }
}
