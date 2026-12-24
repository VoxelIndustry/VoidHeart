package net.voxelindustry.voidheart.client.model.mob;

import net.voxelindustry.voidheart.common.content.palatine.keeper.PierTrack;
import net.voxelindustry.voidheart.common.content.palatine.keeper.VergerBalance;
import org.joml.Matrix3f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VergerPoseTest
{
    /** What a direction in a segment comes to in the world, as the model turns it and the game draws the model. */
    private static Vector3f drawn(VergerPose pose, int segment, float x, float y, float z)
    {
        var turn = pose.turns[segment];
        var at = new Matrix3f().rotationZYX(turn.z, turn.y, turn.x).transform(new Vector3f(x, y, z));
        return new Vector3f(at.x, -at.y, -at.z);
    }

    @Test
    void coiledItFacesTheWayItGoesWithItsBackOutward()
    {
        var pose = new VergerPose();
        var track = new PierTrack(0, 0, 2.4, 26.6);
        for (int i = 0; i < VergerBalance.JOINTS; i++)
        {
            var at = track.at(150 - i * VergerBalance.SPACING);
            pose.joints[i].set((float) at[0], (float) at[1], (float) at[2]);
        }
        pose.lay(Float.NaN, Float.NaN);
        for (int i = 1; i <= VergerPose.SEGMENTS; i++)
        {
            var place = pose.places[i];
            assertEquals(VergerBalance.COIL, Math.hypot(place.x, place.z), 0.3, "segment " + i + " is off its coil");
            var heading = track.heading(150 - (i - 0.5) * 3);
            assertTrue(drawn(pose, i, 0, 0, -1).dot((float) heading[0], (float) heading[1], (float) heading[2]) > 0.8, "segment " + i + " faces away from its way");
            var out = new Vector3f(place.x, 0, place.z).normalize();
            assertTrue(drawn(pose, i, 0, -1, 0).dot(out) > 0.9, "the back of segment " + i + " should be turned out, it is " + drawn(pose, i, 0, -1, 0));
        }
    }

    @Test
    void offItsPierItsBackIsUp()
    {
        var pose = new VergerPose();
        for (int i = 0; i < VergerBalance.JOINTS; i++)
        {
            pose.joints[i].set(100 - i * 4, 3, 12);
            pose.gapes[i] = 1;
        }
        pose.lay(Float.NaN, Float.NaN);
        for (int i = 0; i <= VergerPose.SEGMENTS; i++)
        {
            assertTrue(drawn(pose, i, 0, 0, -1).x > 0.99, "it should face the way it goes");
            assertTrue(drawn(pose, i, 0, -1, 0).y > 0.99, "its back should be up");
            assertEquals(1, pose.open[i], 1e-6);
        }
    }
}
