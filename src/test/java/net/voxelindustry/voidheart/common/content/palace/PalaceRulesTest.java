package net.voxelindustry.voidheart.common.content.palace;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PalaceRulesTest
{
    private static final Vec3 EYE = new Vec3(0, 1.6, 0);
    private static final Vec3 NORTH = new Vec3(0, 0, -1);

    @Test
    void gaze_takesInWhatIsAheadWithinRange()
    {
        assertThat(SentinelGaze.takesIn(EYE, NORTH, new Vec3(0, 1.6, -10))).isTrue();
        assertThat(SentinelGaze.takesIn(EYE, NORTH, new Vec3(3, 1, -10))).isTrue();
        assertThat(SentinelGaze.takesIn(EYE, NORTH, new Vec3(0, 1.6, -SentinelGaze.RANGE + 0.5))).isTrue();
    }

    @Test
    void gaze_missesWhatIsBehindBesideOrTooFar()
    {
        assertThat(SentinelGaze.takesIn(EYE, NORTH, new Vec3(0, 1.6, 10))).isFalse();
        assertThat(SentinelGaze.takesIn(EYE, NORTH, new Vec3(10, 1.6, 0))).isFalse();
        // Well off to the side, past the cone's edge
        assertThat(SentinelGaze.takesIn(EYE, NORTH, new Vec3(10, 1.6, -4))).isFalse();
        assertThat(SentinelGaze.takesIn(EYE, NORTH, new Vec3(0, 1.6, -SentinelGaze.RANGE - 1))).isFalse();
    }

    @Test
    void gaze_coneEdgeFollowsItsCosine()
    {
        double angle = Math.acos(SentinelGaze.CONE);
        var inside = new Vec3(Math.sin(angle - 0.05) * 10, 1.6, -Math.cos(angle - 0.05) * 10);
        var outside = new Vec3(Math.sin(angle + 0.05) * 10, 1.6, -Math.cos(angle + 0.05) * 10);
        assertThat(SentinelGaze.takesIn(EYE, NORTH, inside)).isTrue();
        assertThat(SentinelGaze.takesIn(EYE, NORTH, outside)).isFalse();
    }

    @Test
    void shove_sendsEachToTheSideItStoodMoreOn()
    {
        assertThat(PortcullisShove.side(10.7, 10.5, Direction.NORTH)).isEqualTo(1);
        assertThat(PortcullisShove.side(10.2, 10.5, Direction.NORTH)).isEqualTo(-1);
        // A player's half width past the bars' cell, and a hair more
        assertThat(PortcullisShove.landing(10.7, 10.5, Direction.NORTH, 0.6)).isCloseTo(11.35, org.assertj.core.data.Offset.offset(1.0E-9));
        assertThat(PortcullisShove.landing(10.2, 10.5, Direction.NORTH, 0.6)).isCloseTo(9.65, org.assertj.core.data.Offset.offset(1.0E-9));
    }

    @Test
    void shove_rightOnTheLine_goesTheWayIntoTheRoom()
    {
        assertThat(PortcullisShove.side(10.5, 10.5, Direction.SOUTH)).isEqualTo(1);
        assertThat(PortcullisShove.side(10.5, 10.5, Direction.NORTH)).isEqualTo(-1);
        assertThat(PortcullisShove.side(10.5, 10.5, Direction.EAST)).isEqualTo(1);
    }

    @Test
    void shove_otherSide_landsAsFarPastTheBarsTheOtherWay()
    {
        double landing = PortcullisShove.landing(10.7, 10.5, Direction.NORTH, 0.6);
        assertThat(PortcullisShove.otherSide(landing, 10.5)).isCloseTo(9.65, org.assertj.core.data.Offset.offset(1.0E-9));
    }

    @Test
    void trapTile_staysQuietUntilTheGatesHaveRisenAgain()
    {
        int lowerAndRaise = PortcullisHousingBlock.WARNING_TICKS + PortcullisHousingBlock.MOST_ROWS * PortcullisHousingBlock.ROW_TICKS * 2
                + PortcullisHousingBlock.DOWN_TICKS;
        assertThat(PalaceTrapTile.QUIET_TICKS).isGreaterThan(lowerAndRaise);
    }
}
