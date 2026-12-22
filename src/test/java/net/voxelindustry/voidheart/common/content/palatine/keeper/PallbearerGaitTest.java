package net.voxelindustry.voidheart.common.content.palatine.keeper;

import org.junit.jupiter.api.Test;

import static net.voxelindustry.voidheart.common.content.palatine.keeper.PallbearerBalance.*;
import static org.junit.jupiter.api.Assertions.*;

class PallbearerGaitTest
{
    private static final PallbearerGait.Footing FLAT = (x, y, z) -> new double[] { x, 0, z };

    /** Walks it so many ticks, turning, checking every tick that it is borne and that its bones span to every foot. */
    private static int walk(double speed, double turn, int ticks, PallbearerGait.Footing footing)
    {
        var gait = new PallbearerGait();
        double x = 0, z = 0, yaw = 30;
        gait.stand(x, 0, z, yaw, footing);
        int landings = 0;
        for (int tick = 0; tick < ticks; tick++)
        {
            yaw += turn;
            double moveX = -Math.sin(Math.toRadians(yaw)) * speed, moveZ = Math.cos(Math.toRadians(yaw)) * speed;
            x += moveX;
            z += moveZ;
            gait.tick(x, gait.ground(), z, yaw, moveX, moveZ, footing);
            int standing = 0;
            for (int leg = 0; leg < PallbearerGait.LEGS; leg++)
            {
                if (gait.stands(leg))
                    standing++;
                if (gait.landed(leg))
                    landings++;
                var hip = PallbearerGait.hip(leg, x, z, yaw);
                double reach = Math.hypot(gait.x(leg) - hip[0], gait.z(leg) - hip[1]);
                double far = Math.hypot(reach, gait.ground() + STAND_HEIGHT - gait.y(leg));
                assertTrue(far < (THIGH + SHIN) * 0.98, "leg " + leg + " stretched to " + far + " at tick " + tick);
            }
            assertTrue(standing >= 2, "only " + standing + " feet bear it at tick " + tick);
        }
        return landings;
    }

    @Test
    void twoFeetAlwaysBearItAndNoLegIsOverstretched()
    {
        assertTrue(walk(PROCESSION_SPEED, 0, 2000, FLAT) > 40);
        assertTrue(walk(HUNT_SPEED, 0, 2000, FLAT) > 100);
        assertTrue(walk(PROCESSION_SPEED, PROCESSION_TURN, 2000, FLAT) > 40);
        assertTrue(walk(HUNT_SPEED, HUNT_TURN, 2000, FLAT) > 100);
        assertTrue(walk(0, HUNT_TURN, 1000, FLAT) > 40);
    }

    @Test
    void itClimbsAFlightAStepAtATime()
    {
        assertTrue(walk(PROCESSION_SPEED, 0, 1200, (x, y, z) -> new double[] { x, Math.floor(Math.max(0, z) / 2), z }) > 20);
    }

    @Test
    void standingStillItKeepsItsFeet()
    {
        assertEquals(0, walk(0, 0, 200, FLAT));
    }

    @Test
    void aFootTakenForAStrikeIsLeftWhereItIsPutAndStepsBackOnceGiven()
    {
        var gait = new PallbearerGait();
        gait.stand(0, 0, 0, 0, FLAT);
        gait.hold(PallbearerGait.FRONT_LEFT, 5, 3, 12);
        gait.tick(0, 0, 0, 0, 0, 0, FLAT);
        assertEquals(12, gait.z(PallbearerGait.FRONT_LEFT));
        assertFalse(gait.stands(PallbearerGait.FRONT_LEFT));
        gait.release(0, 0, 0, 0, FLAT);
        for (int tick = 0; tick < 20; tick++)
            gait.tick(0, 0, 0, 0, 0, 0, FLAT);
        assertTrue(gait.stands(PallbearerGait.FRONT_LEFT));
        assertEquals(0, gait.lag(PallbearerGait.FRONT_LEFT, 0, 0, 0), 1e-6);
    }

    @Test
    void itsLeftIsOnTheLeftOfTheWayItFaces()
    {
        // Yaw 0 faces +z, with +x on the left
        assertTrue(PallbearerGait.rest(PallbearerGait.FRONT_LEFT, 0, 0, 0)[0] > 0);
        assertTrue(PallbearerGait.rest(PallbearerGait.FRONT_LEFT, 0, 0, 0)[1] > 0);
    }

    @Test
    void aLimbsBonesKeepTheirLengthsAndItsJointStandsOverTheHip()
    {
        for (double reach = 1; reach < 14; reach += 1)
        {
            for (double drop = 4; drop < 16; drop += 1)
            {
                var bend = LimbBend.of(reach, drop, THIGH, SHIN);
                assertEquals(THIGH, Math.hypot(bend.out(), bend.up()), 1e-6);
                assertEquals(SHIN, Math.hypot(bend.reach() - bend.out(), bend.drop() + bend.up()), 1e-6);
                if (drop >= KNEEL_HEIGHT)
                    assertTrue(bend.out() > 0, "bent inward at " + reach + ", " + drop);
            }
        }
        var standing = LimbBend.of(4.5, STAND_HEIGHT, THIGH, SHIN);
        assertTrue(standing.up() > 0, "its knee stands under its hip");
        assertEquals(4.5, standing.reach(), 1e-6);
    }

    @Test
    void aCarefulStepIsNeverHeard()
    {
        assertFalse(HallNoise.step(true, false).carries(0));
        assertFalse(HallNoise.step(true, true).carries(0));
        assertTrue(HallNoise.step(false, false).carries(17 * 17));
        assertFalse(HallNoise.step(false, false).carries(19 * 19));
        assertTrue(HallNoise.step(false, true).carries(30 * 30));
    }
}
