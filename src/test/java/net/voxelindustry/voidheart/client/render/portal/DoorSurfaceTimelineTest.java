package net.voxelindustry.voidheart.client.render.portal;

import net.voxelindustry.voidheart.client.render.portal.PortalSurfaceTimeline.Look;
import net.voxelindustry.voidheart.client.render.portal.PortalSurfaceTimeline.Phase;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DoorSurfaceTimelineTest
{
    @Test
    void opening_startsBlank_andEndsOpen()
    {
        assertThat(DoorSurfaceTimeline.at(Phase.OPENING, 0)).isEqualTo(new Look(0, 0, 0, 0));
        assertThat(DoorSurfaceTimeline.at(Phase.OPENING, DoorSurfaceTimeline.length(Phase.OPENING))).isEqualTo(Look.OPEN);
    }

    @Test
    void opening_isQuickerThanAPortals()
    {
        assertThat(DoorSurfaceTimeline.length(Phase.OPENING)).isLessThan(PortalSurfaceTimeline.length(Phase.OPENING) / 2);
        assertThat(DoorSurfaceTimeline.length(Phase.OPENING)).isLessThanOrEqualTo(20);
    }

    @Test
    void opening_showsTheFarSideOnlyOnceTheVoidHasRisen()
    {
        for (float ticks = 0; ticks <= DoorSurfaceTimeline.length(Phase.OPENING); ticks += 0.5F)
        {
            var look = DoorSurfaceTimeline.at(Phase.OPENING, ticks);
            if (look.sight() > 0)
                assertThat(look.spread()).isGreaterThanOrEqualTo(DoorSurfaceTimeline.SIGHT_FROM);
            if (look.spread() > 0)
                assertThat(look.rim()).isGreaterThan(0);
        }
    }

    @Test
    void draining_startsOpen_andEndsBlank()
    {
        assertThat(DoorSurfaceTimeline.at(Phase.DRAINING, 0)).isEqualTo(Look.OPEN);
        var end = DoorSurfaceTimeline.at(Phase.DRAINING, DoorSurfaceTimeline.length(Phase.DRAINING));
        assertThat(end.rim()).isZero();
        assertThat(end.spread()).isZero();
        assertThat(end.sight()).isZero();
        assertThat(DoorSurfaceTimeline.over(Phase.DRAINING, DoorSurfaceTimeline.length(Phase.DRAINING))).isTrue();
    }

    @Test
    void tearing_isAPortals()
    {
        assertThat(DoorSurfaceTimeline.length(Phase.TEARING)).isEqualTo(PortalSurfaceTimeline.length(Phase.TEARING));
        assertThat(DoorSurfaceTimeline.at(Phase.TEARING, 7)).isEqualTo(PortalSurfaceTimeline.at(Phase.TEARING, 7));
    }

    @Test
    void open_neverEnds()
    {
        assertThat(DoorSurfaceTimeline.over(Phase.OPEN, 1e6F)).isFalse();
    }
}
