package net.voxelindustry.voidheart.client.render.portal;

import net.voxelindustry.voidheart.client.render.portal.PortalSurfaceTimeline.Look;
import net.voxelindustry.voidheart.client.render.portal.PortalSurfaceTimeline.Phase;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PortalSurfaceTimelineTest
{
    @Test
    void opening_startsEmpty_endsOpen_inOrder()
    {
        assertThat(PortalSurfaceTimeline.at(Phase.OPENING, 0)).isEqualTo(new Look(0, 0, 0, 0));
        assertThat(PortalSurfaceTimeline.at(Phase.OPENING, PortalSurfaceTimeline.length(Phase.OPENING))).isEqualTo(Look.OPEN);

        Look previous = PortalSurfaceTimeline.at(Phase.OPENING, 0);
        for (float tick = 0.5F; tick <= PortalSurfaceTimeline.length(Phase.OPENING); tick += 0.5F)
        {
            var look = PortalSurfaceTimeline.at(Phase.OPENING, tick);
            assertThat(look.rim()).isGreaterThanOrEqualTo(previous.rim());
            assertThat(look.spread()).isGreaterThanOrEqualTo(previous.spread());
            assertThat(look.sight()).isGreaterThanOrEqualTo(previous.sight());
            // The rim leads the void and the void leads the far side
            assertThat(look.spread()).isLessThanOrEqualTo(look.rim());
            assertThat(look.sight()).isLessThanOrEqualTo(look.spread());
            previous = look;
        }
    }

    @Test
    void draining_endsWithNothing_rimLast()
    {
        assertThat(PortalSurfaceTimeline.at(Phase.DRAINING, 0)).isEqualTo(Look.OPEN);
        assertThat(PortalSurfaceTimeline.at(Phase.DRAINING, PortalSurfaceTimeline.length(Phase.DRAINING))).isEqualTo(new Look(0, 0, 0, 0));
        for (float tick = 0; tick <= PortalSurfaceTimeline.length(Phase.DRAINING); tick += 0.5F)
        {
            var look = PortalSurfaceTimeline.at(Phase.DRAINING, tick);
            assertThat(look.sight()).isLessThanOrEqualTo(look.spread());
            assertThat(look.spread()).isLessThanOrEqualTo(look.rim());
        }
    }

    @Test
    void tearing_hidesTheFarSideFirst_andEndsTorn()
    {
        assertThat(PortalSurfaceTimeline.at(Phase.TEARING, PortalSurfaceTimeline.TEAR_SIGHT_TICKS).sight()).isZero();
        var end = PortalSurfaceTimeline.at(Phase.TEARING, PortalSurfaceTimeline.length(Phase.TEARING));
        assertThat(end.tear()).isEqualTo(1);
        assertThat(end.rim()).isZero();
        assertThat(PortalSurfaceTimeline.over(Phase.TEARING, PortalSurfaceTimeline.TEAR_TICKS)).isTrue();
        assertThat(PortalSurfaceTimeline.over(Phase.OPEN, 1e9F)).isFalse();
    }
}
