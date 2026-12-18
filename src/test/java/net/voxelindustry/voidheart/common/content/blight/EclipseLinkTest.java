package net.voxelindustry.voidheart.common.content.blight;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EclipseLinkTest
{
    @Test
    void struck_holdsEachToTheOneBeforeAndLetsTheOldestGo()
    {
        var link = EclipseLink.NONE.struck(1, 0).struck(2, 5).struck(3, 10);

        assertThat(link.members()).containsExactly(1, 2, 3);
        assertThat(link.struck(4, 12).members()).containsExactly(2, 3, 4);
        assertThat(link.until()).isEqualTo(10 + BlightBalance.LINK_TICKS);
    }

    @Test
    void struck_onAMemberOnlyKeepsItTogether()
    {
        var link = EclipseLink.NONE.struck(1, 0).struck(2, 5).struck(1, 40);

        assertThat(link.members()).containsExactly(1, 2);
        assertThat(link.until()).isEqualTo(40 + BlightBalance.LINK_TICKS);
    }

    @Test
    void holds_needsTwoAndComesApartInTime()
    {
        var one = EclipseLink.NONE.struck(1, 0);
        var two = one.struck(2, 0);

        assertThat(one.holds(1)).isFalse();
        assertThat(two.holds(BlightBalance.LINK_TICKS - 1)).isTrue();
        assertThat(two.holds(BlightBalance.LINK_TICKS)).isFalse();
        assertThat(two.struck(3, BlightBalance.LINK_TICKS + 5).members()).containsExactly(3);
    }

    @Test
    void othersThan_sharesOutToTheRest()
    {
        var link = EclipseLink.NONE.struck(1, 0).struck(2, 0).struck(3, 0);

        assertThat(link.othersThan(2)).containsExactly(1, 3);
        assertThat(EclipseLink.shareOf(8)).isEqualTo(8 * BlightBalance.LINK_SHARE);
        assertThat(link.without(2).members()).containsExactly(1, 3);
    }

    @Test
    void shared_keepsOnlyTheLastFew()
    {
        var link = EclipseLink.NONE.struck(1, 0).struck(2, 0);
        for (int i = 0; i < 10; i++)
            link = link.shared(1, i);

        assertThat(link.shares()).hasSizeLessThanOrEqualTo(6);
        assertThat(link.shares().getLast().at()).isEqualTo(9);
    }

    @Test
    void isStretched_whenAnyTwoStandTooFarApart()
    {
        var near = List.of(Vec3.ZERO, new Vec3(BlightBalance.LINK_BREAK - 1, 0, 0), new Vec3(0, 0, 5));
        var far = List.of(Vec3.ZERO, new Vec3(5, 0, 0), new Vec3(BlightBalance.LINK_BREAK + 6, 0, 0));

        assertThat(EclipseLink.isStretched(near)).isFalse();
        assertThat(EclipseLink.isStretched(far)).isTrue();
    }

    @Test
    void struck_byTheWarpCrossbow_holdsMoreForLonger()
    {
        var link = EclipseLink.NONE;
        for (int id = 1; id <= 6; id++)
            link = link.struck(id, 0, true);

        assertThat(link.members()).containsExactly(2, 3, 4, 5, 6);
        assertThat(link.until()).isEqualTo(BlightBalance.WARP_LINK_TICKS);
        assertThat(link.struck(7, 1).members()).containsExactly(5, 6, 7);
    }

    @Test
    void shareOf_aWarpLinkRunsAKillingBlowOnWhole()
    {
        var voidLink = EclipseLink.NONE.struck(1, 0).struck(2, 0);
        var warpLink = EclipseLink.NONE.struck(1, 0, true).struck(2, 0, true);

        assertThat(voidLink.shareOf(10, 30)).isEqualTo(10 * BlightBalance.LINK_SHARE);
        assertThat(warpLink.shareOf(10, 30)).isEqualTo(40 * BlightBalance.LINK_SHARE);
    }

    @Test
    void cinched_holdsUntilItsMobsAreLetGo()
    {
        var link = EclipseLink.NONE.struck(1, 0, true).struck(2, 0, true);
        long at = BlightBalance.WARP_LINK_TICKS - 5;
        var cinched = link.cinched(at);
        long ends = at + BlightBalance.CINCH_PULL_TICKS + BlightBalance.CINCH_BOUND_TICKS;

        assertThat(link.isCinching(at)).isFalse();
        assertThat(cinched.isCinching(at)).isTrue();
        assertThat(cinched.isCinching(ends - 1)).isTrue();
        assertThat(cinched.isCinching(ends)).isFalse();
        assertThat(cinched.holds(ends - 1)).isTrue();
        assertThat(cinched.struck(3, at + 2, true).isCinching(at + 2)).isTrue();
    }
}
