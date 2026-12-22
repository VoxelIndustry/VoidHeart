package net.voxelindustry.voidheart.common.content.palatine.keeper;

import org.junit.jupiter.api.Test;

import static net.voxelindustry.voidheart.common.content.palatine.keeper.VergerBalance.*;
import static org.junit.jupiter.api.Assertions.*;

class VergerNeckTest
{
    private static final Pier PIER = new Pier(0, 0, 0, 29);

    private static double[][] coiled(double along)
    {
        var trail = new BodyTrail(LENGTH);
        trail.lie(PIER.track(), along);
        var joints = new double[JOINTS][];
        trail.joints(SPACING, joints);
        return joints;
    }

    @Test
    void windingOnItComesToReachWhoeverIsNear()
    {
        double furthest = 0;
        for (int side = 0; side < 8; side++)
        {
            for (double off = 8; off <= 18; off += 5)
            {
                double angle = side * Math.PI / 4;
                var goal = new double[] { Math.cos(angle) * off, 2, Math.sin(angle) * off };
                double wound = 0;
                while (wound < PIER.track().length() && VergerNeck.reach(coiled(wound), 0, 0, goal, REACH_JOINTS) == 0)
                    wound += PROWL_SPEED;
                furthest = Math.max(furthest, wound);
                assertTrue(wound < PIER.track().length(), "it never reaches " + off + " blocks off at " + side);
            }
        }
        System.out.println("VERGER winds up to " + furthest + " blocks before it can strike");
    }

    @Test
    void itReachesWithoutTearingNorGoingThroughItsPier()
    {
        var goal = new double[] { 14, 2, 3 };
        for (double along = 0; along < PIER.track().length(); along += 1)
        {
            int holding = VergerNeck.reach(coiled(along), 0, 0, goal, REACH_JOINTS);
            if (holding == 0)
                continue;
            for (double out = 0; out <= 1; out += 0.1)
            {
                var joints = coiled(along);
                var before = coiled(along);
                VergerNeck.lay(joints, holding, 0, 0, VergerNeck.curve(joints, holding, goal, new double[] { 0.6, -0.8, 0 }), out);
                for (int i = holding; i < JOINTS; i++)
                    assertArrayEquals(before[i], joints[i], "what holds the pier stays there");
                for (int i = 0; i < holding; i++)
                {
                    assertTrue(Math.hypot(joints[i][0], joints[i][2]) > COIL - 1.2, "it goes into its pier at " + out + ", " + Math.hypot(joints[i][0], joints[i][2]));
                    assertTrue(PierCrossing.distance(joints[i], joints[i + 1]) < SPACING * 1.5, "its neck is torn at " + out + " from " + along);
                }
            }
            var joints = coiled(along);
            VergerNeck.lay(joints, holding, 0, 0, VergerNeck.curve(joints, holding, goal, new double[] { 0.6, -0.8, 0 }), 1);
            assertEquals(0, PierCrossing.distance(joints[0], goal), 1e-6, "its mask comes to where it reaches for");
        }
    }
}
