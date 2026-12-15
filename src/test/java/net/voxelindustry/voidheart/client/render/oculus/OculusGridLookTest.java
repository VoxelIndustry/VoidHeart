package net.voxelindustry.voidheart.client.render.oculus;

import net.minecraft.util.ARGB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class OculusGridLookTest
{
    @Test
    void anArcInksFromSteelToWhiteAndTurnsAmberOnlyAtItsCap()
    {
        int idle = OculusGridLook.loadColor(0);
        int full = OculusGridLook.loadColor(1);

        assertThat(ARGB.blue(idle)).isGreaterThan(ARGB.red(idle));
        assertThat(ARGB.red(full)).isGreaterThan(ARGB.blue(full));
        assertThat(ARGB.green(OculusGridLook.loadColor(0.9F))).isGreaterThan(240);
        assertThat(ARGB.blue(OculusGridLook.loadColor(0.9F))).isGreaterThan(240);
    }

    @Test
    void motesRunFasterTheMoreAnArcCarriesAndStandStillWhenItCarriesNothing()
    {
        assertThat(OculusGridLook.moteSpeed(0)).isZero();
        assertThat(OculusGridLook.moteSpeed(0.1F)).isGreaterThan(OculusGridLook.MOTE_SPEED_MIN);
        assertThat(OculusGridLook.moteSpeed(0.5F)).isGreaterThan(OculusGridLook.moteSpeed(0.1F));
        assertThat(OculusGridLook.moteSpeed(1)).isEqualTo(OculusGridLook.MOTE_SPEED_MAX, within(1.0E-6F));
    }

    @Test
    void theLoadIsTheShareOfTheCapEitherWay()
    {
        assertThat(OculusGridLook.load(-64, 128)).isEqualTo(0.5F);
        assertThat(OculusGridLook.load(500, 128)).isEqualTo(1);
        assertThat(OculusGridLook.load(10, 0)).isZero();
    }

    @Test
    void aRayPassingOverASegmentComesNearestAboveIt()
    {
        var near = OculusGridLook.nearest(new Vec3(0.5, 2, -3), new Vec3(0, 0, 1), new Vec3(0, 1.9, 0), new Vec3(1, 1.9, 0));

        assertThat(near.distance()).isCloseTo(0.1, within(1.0E-9));
        assertThat(near.point().x).isCloseTo(0.5, within(1.0E-9));
    }

    @Test
    void aRayPastTheEndOfASegmentComesNearestAtThatEnd()
    {
        var near = OculusGridLook.nearest(new Vec3(3, 0, -3), new Vec3(0, 0, 1), new Vec3(0, 0, 0), new Vec3(1, 0, 0));

        assertThat(near.point()).isEqualTo(new Vec3(1, 0, 0));
        assertThat(near.distance()).isCloseTo(2, within(1.0E-9));
    }

    @Test
    void whatLiesBehindTheEyeIsNeverNear()
    {
        var near = OculusGridLook.nearest(new Vec3(0, 0, 0), new Vec3(0, 0, 1), new Vec3(-1, 0, -2), new Vec3(1, 0, -2));

        assertThat(near.distance()).isCloseTo(2, within(1.0E-9));
    }

    @Test
    void aClippedPolylineIsOnlyNearWhereItIsDrawn()
    {
        var points = Arrays.asList(new Vec3(0, 0, 0), new Vec3(1, 0, 0), null, new Vec3(3, 0, 0), new Vec3(4, 0, 0));

        var near = OculusGridLook.nearest(new Vec3(2, 0.5, -3), new Vec3(0, 0, 1), points);

        assertThat(near.distance()).isCloseTo(Math.hypot(1, 0.5), within(1.0E-9));
    }

    @Test
    void aPolylineIsNearestWhereItLooksNearestNotWhereItPassesClosest()
    {
        // Looking along a thread cut into pieces, as the layer cuts them: its near end passes closer to the ray in blocks, but its far end lies
        // nearer the middle of the view
        var from = new Vec3(0.5, 0.02, 0);
        var to = new Vec3(2, 0.021, 0);
        var points = new ArrayList<Vec3>();
        for (int piece = 0; piece <= 15; piece++)
            points.add(from.lerp(to, piece / 15.0));
        var gaze = new Vec3(1, 0, 0);

        var near = OculusGridLook.nearest(Vec3.ZERO, gaze, points);

        assertThat(near.point().x).as("the far end of the thread").isGreaterThan(1.5);
        assertThat(OculusGridLook.angle(Vec3.ZERO, near)).isLessThan(0.012);
    }
}
