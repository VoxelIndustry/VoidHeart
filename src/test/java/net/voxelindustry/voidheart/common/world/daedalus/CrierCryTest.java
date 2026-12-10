package net.voxelindustry.voidheart.common.world.daedalus;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class CrierCryTest
{
    private static final double BODY = 0.3;

    /** A mouth at the origin facing +x. */
    private static boolean caught(double x, double y, double z)
    {
        return CrierCry.inCone(0, 0, 0, 1, 0, CrierCry.HORN_REACH, x, y, z, BODY);
    }

    @Test
    void catchesWhatStandsAheadWithinReach()
    {
        assertThat(caught(1, 0, 0)).isTrue();
        assertThat(caught(4.5, 0, 0)).isTrue();
        assertThat(caught(CrierCry.HORN_REACH + BODY - 0.05, 0, 0)).isTrue();
        assertThat(caught(CrierCry.HORN_REACH + BODY + 0.05, 0, 0)).isFalse();
    }

    @Test
    void sparesWhatStandsBehindOrBesideTheMouth()
    {
        assertThat(caught(-2, 0, 0)).isFalse();
        assertThat(caught(0, 0, 2)).isFalse();
        assertThat(caught(-0.5, 0, 1.5)).isFalse();
    }

    @Test
    void widensAsItRuns()
    {
        double tan = Math.tan(Math.toRadians(CrierCry.HALF_ANGLE_DEGREES));
        // One block out it is narrow, four blocks out it is wide
        assertThat(caught(1, 0, tan + BODY - 0.05)).isTrue();
        assertThat(caught(1, 0, tan + BODY + 0.05)).isFalse();
        assertThat(caught(4, 0, 4 * tan + BODY - 0.05)).isTrue();
        assertThat(caught(4, 0, 4 * tan + BODY + 0.05)).isFalse();
    }

    @Test
    void catchesWhatStandsOnTheMouthWhateverWayItFaces()
    {
        assertThat(caught(-0.5, 0, 0.3)).isTrue();
    }

    @Test
    void sparesWhatStandsFarAboveOrBelow()
    {
        assertThat(caught(2, CrierCry.VERTICAL - 0.1, 0)).isTrue();
        assertThat(caught(2, CrierCry.VERTICAL + 0.1, 0)).isFalse();
        assertThat(caught(2, -CrierCry.VERTICAL - 0.1, 0)).isFalse();
    }

    @Test
    void facesAnyWayAlongTheFloor()
    {
        // Facing -z
        assertThat(CrierCry.inCone(0, 0, 0, 0, -1, CrierCry.OWN_REACH, 0, 0, -5.5, BODY)).isTrue();
        assertThat(CrierCry.inCone(0, 0, 0, 0, -1, CrierCry.OWN_REACH, 0, 0, 5.5, BODY)).isFalse();
    }

    @Test
    void hornsCryWithinReach()
    {
        assertThat(CrierCry.inReach(CrierCry.REACH * CrierCry.REACH)).isTrue();
        assertThat(CrierCry.inReach(CrierCry.REACH * CrierCry.REACH + 1)).isFalse();
    }

    @Test
    void shovesAwayFromTheMouthLessenedByResistance()
    {
        var off = CrierCry.shove(0, 0, 1, 0, 3, 4, 0);
        assertThat(off[0]).isCloseTo(0.6 * CrierCry.SHOVE_SPEED, within(1e-9));
        assertThat(off[2]).isCloseTo(0.8 * CrierCry.SHOVE_SPEED, within(1e-9));
        assertThat(off[1]).isCloseTo(CrierCry.SHOVE_LIFT, within(1e-9));

        var half = CrierCry.shove(0, 0, 1, 0, 3, 4, 0.5);
        assertThat(half[0]).isCloseTo(0.3 * CrierCry.SHOVE_SPEED, within(1e-9));

        var immune = CrierCry.shove(0, 0, 1, 0, 3, 4, 1);
        assertThat(immune).containsExactly(0, 0, 0);

        var onTheMouth = CrierCry.shove(0, 0, 0, -1, 0, 0, 0);
        assertThat(onTheMouth[2]).isCloseTo(-CrierCry.SHOVE_SPEED, within(1e-9));
    }

    @Test
    void everythingTheConeCatches_liesWithinItsExtent()
    {
        double halfWidth = 0.3;
        double extent = CrierCry.extent(CrierCry.OWN_REACH, halfWidth);
        // Facing between the axes, as a turned Crier may
        double dirX = 0.8, dirZ = 0.6;
        for (double x = -12; x <= 12; x += 0.1)
        {
            for (double z = -12; z <= 12; z += 0.1)
            {
                if (CrierCry.inCone(0, 0, 0, dirX, dirZ, CrierCry.OWN_REACH, x, 0, z, halfWidth))
                    assertThat(Math.max(Math.abs(x), Math.abs(z)) - halfWidth).as("caught at " + x + ", " + z).isLessThanOrEqualTo(extent);
            }
        }
        // The case a search reaching only the cone's length missed: six blocks out and four and a half aside
        assertThat(CrierCry.inCone(0, 0, 0, dirX, dirZ, CrierCry.OWN_REACH, 7.5, 0, 0, halfWidth)).isTrue();
        assertThat(extent).isGreaterThan(7.5);
    }
}
