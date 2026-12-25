package net.voxelindustry.voidheart.common.world.palatine;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class PalatineBreathTest
{
    private static final long[] KEYS = { 1L, -77L, 0x5EEDL, 912_345_678_901L };

    @Test
    void wavesRunAwayFromTheSeat()
    {
        for (long key : KEYS)
        {
            double bearing = PalatineSeat.bearing(key);
            var travel = PalatineBreath.travel(key);
            assertThat(travel[0] * Math.sin(bearing) + travel[1] * -Math.cos(bearing)).isCloseTo(-1, within(1e-9));

            // A front at the Seat's side of the halls is further from it a second later
            double front = PalatineBreath.along(key, 400, -250);
            double seconds = (front / PalatineBreath.SPEED);
            assertThat(PalatineBreath.phase(front, seconds)).satisfiesAnyOf(
                    phase -> assertThat(phase).isCloseTo(0, within(1e-9)),
                    phase -> assertThat(phase).isCloseTo(1, within(1e-9)));
            assertThat(PalatineBreath.phase(front + PalatineBreath.SPEED, seconds + 1)).satisfiesAnyOf(
                    phase -> assertThat(phase).isCloseTo(0, within(1e-9)),
                    phase -> assertThat(phase).isCloseTo(1, within(1e-9)));
            // Just ahead of the front the wave is still to come, just behind it has passed
            assertThat(PalatineBreath.phase(front + 10, seconds)).isGreaterThan(0.99);
            assertThat(PalatineBreath.phase(front - 10, seconds)).isLessThan(0.01);
        }
    }

    @Test
    void everyPlaceIsReachedOnceAPeriod()
    {
        for (double along : new double[] { -12_345.5, 0, 77, 40_000 })
        {
            int reached = 0;
            double step = 0.05;
            for (double seconds = 0; seconds < PalatineBreath.PERIOD * 10; seconds += step)
            {
                if (PalatineBreath.reaches(along, seconds, seconds + step))
                    reached++;
            }
            assertThat(reached).as("waves reaching %s in ten periods", along).isEqualTo(10);
        }
    }

    @Test
    void aWaveReachesAPlaceAsItsPhaseTurnsOver()
    {
        double along = 1234;
        double step = 0.05;
        for (double seconds = 0; seconds < PalatineBreath.PERIOD * 3; seconds += step)
        {
            boolean turned = PalatineBreath.phase(along, seconds + step) < PalatineBreath.phase(along, seconds);
            assertThat(PalatineBreath.reaches(along, seconds, seconds + step)).isEqualTo(turned);
        }
    }

    @Test
    void theLightSwellsAtTheFrontAndEbbsAfter()
    {
        assertThat(PalatineBreath.glow(0)).isEqualTo(1);
        assertThat(PalatineBreath.glow(0.5)).isZero();
        assertThat(PalatineBreath.glow(1 - PalatineBreath.SWELL)).isZero();
        assertThat(PalatineBreath.glow(PalatineBreath.EBB)).isZero();
        // It swells quickly and ebbs slowly
        assertThat(PalatineBreath.SWELL).isLessThan(PalatineBreath.EBB / 5);
        double last = PalatineBreath.glow(0.999_999);
        assertThat(last).isCloseTo(1, within(1e-3));
        double before = PalatineBreath.glow(0);
        for (double phase = 0.000_1; phase < 1; phase += 0.000_1)
        {
            double glow = PalatineBreath.glow(phase);
            assertThat(glow).isBetween(0.0, 1.0);
            assertThat(Math.abs(glow - before)).as("the step to %s", phase).isLessThan(0.02);
            before = glow;
        }
    }

    @Test
    void aPlaceFromTheCameraTakesItsPhaseFromTheCamerasAsTheShadersDo()
    {
        long key = KEYS[2];
        var travel = PalatineBreath.travel(key);
        double cameraX = 18_211.3;
        double cameraZ = -4_002.8;
        double seconds = 91_234.05;
        double cameraPhase = PalatineBreath.phase(PalatineBreath.along(key, cameraX, cameraZ), seconds);
        for (double[] offset : new double[][] { { 0, 0 }, { 300, -40 }, { -4096, 2000 }, { 24_000, 0 } })
        {
            double offsetAlong = offset[0] * travel[0] + offset[1] * travel[1];
            double fromCamera = cameraPhase - offsetAlong / PalatineBreath.WAVELENGTH;
            fromCamera -= Math.floor(fromCamera);
            double direct = PalatineBreath.phase(PalatineBreath.along(key, cameraX + offset[0], cameraZ + offset[1]), seconds);
            assertThat(Math.abs(fromCamera - direct) % 1).satisfiesAnyOf(
                    gap -> assertThat(gap).isLessThan(1e-6),
                    gap -> assertThat(gap).isGreaterThan(1 - 1e-6));
        }
    }

    @Test
    void glowingWithinAShareAgreesWithTheGlowAcrossIt()
    {
        for (double share : new double[] { 0, 0.01, 0.05, 0.2 })
        {
            for (double phase = 0; phase < 1; phase += 0.003)
            {
                boolean glows = false;
                for (double at = -share; at <= share; at += 0.000_5)
                {
                    double other = phase + at;
                    if (PalatineBreath.glow(other - Math.floor(other)) > 0)
                        glows = true;
                }
                if (glows)
                    assertThat(PalatineBreath.glowsWithin(phase, share)).as("phase %s within %s", phase, share).isTrue();
            }
        }
        assertThat(PalatineBreath.glowsWithin(0.5, 0.05)).isFalse();
    }
}
