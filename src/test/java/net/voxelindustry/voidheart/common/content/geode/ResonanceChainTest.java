package net.voxelindustry.voidheart.common.content.geode;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static net.voxelindustry.voidheart.common.content.geode.ResonanceChain.pack;
import static org.assertj.core.api.Assertions.assertThat;

class ResonanceChainTest
{
    @Test
    void pack_roundTripsNegativeAndPositive()
    {
        long packed = pack(-1234, 77, 98765);
        assertThat(ResonanceChain.x(packed)).isEqualTo(-1234);
        assertThat(ResonanceChain.y(packed)).isEqualTo(77);
        assertThat(ResonanceChain.z(packed)).isEqualTo(98765);
    }

    @Test
    void spread_setsOffEachCrystalInReachOneDelayAfterTheLast()
    {
        long a = pack(0, 0, 0);
        long b = pack(3, 0, 0);
        long c = pack(6, 0, 0);
        long far = pack(10, 0, 0);
        var when = ResonanceChain.spread(Set.of(a, b, c, far), a);
        assertThat(when).containsEntry(a, 0).containsEntry(b, ResonanceChain.DELAY_TICKS).containsEntry(c, 2 * ResonanceChain.DELAY_TICKS);
        assertThat(when).doesNotContainKey(far);
    }

    @Test
    void spread_takesTheShortestWay()
    {
        long a = pack(0, 0, 0);
        long near = pack(2, 2, 0);
        long viaNear = pack(4, 4, 0);
        var when = ResonanceChain.spread(Set.of(a, near, viaNear), a);
        assertThat(when.get(viaNear)).isEqualTo(2 * ResonanceChain.DELAY_TICKS);
    }

    @Test
    void spread_fromACrystalNotThere_setsOffNothing()
    {
        assertThat(ResonanceChain.spread(Set.of(pack(0, 0, 0)), pack(1, 0, 0))).isEmpty();
    }

    @Test
    void reachAndDisturbance_matchTheBrief()
    {
        assertThat(ResonanceChain.inReach(3, 0, 0)).isTrue();
        assertThat(ResonanceChain.inReach(3, 1, 0)).isFalse();
        assertThat(ResonanceChain.disturbs(4, 0, 0)).isTrue();
        assertThat(ResonanceChain.disturbs(3, 3, 0)).isFalse();
    }
}
