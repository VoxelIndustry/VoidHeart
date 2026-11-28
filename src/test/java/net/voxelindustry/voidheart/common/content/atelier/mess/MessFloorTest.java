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
        int together = 0;
        for (int x = 0; x < 10; x++)
            if (MessFloor.vent(x, 0, 0) == MessFloor.Vent.JET)
                together++;
        assertThat(together).isLessThan(10);
    }
}
