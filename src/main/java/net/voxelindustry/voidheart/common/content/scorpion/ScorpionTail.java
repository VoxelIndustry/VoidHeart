package net.voxelindustry.voidheart.common.content.scorpion;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Arrays;

import static net.voxelindustry.voidheart.common.content.scorpion.ScorpionBalance.*;

/**
 * How a scorpion's tail bends: seven plates and the sting, each bent on from the one before in one upright plane that turns about the tail's root. It rests
 * curled over its riders, and reaches a point as an even arc over their heads, its plates sliding apart on their rods when the point is far. Places are
 * from the middle of its feet as {@link ScorpionFrame} lies them, +x to its left, +y up and +z ahead. Pure and unit tested.
 */
public final class ScorpionTail
{
    public static final int LINKS = 7;

    /** Where the tail leaves the body, how long each plate is and how long the sting, in blocks. */
    public static final Vec3   ROOT  = new Vec3(0, HIP_UP + 7 / 16.0, -50 / 16.0);
    public static final double LINK  = 12 / 16.0;
    public static final double STING = 25 / 16.0;

    /** How far its plates slide apart at most, and how much longer than the straight way to a point its arc is. */
    private static final double STRETCH = 2.5, SLACK = 1.9;
    private static final double TIGHTEST = 0.85;
    private static final float  AIM_SWING = 0.6F;

    /**
     * @param yaw        how far the plane it bends in is turned about its root, in radians
     * @param bends      how far each plate bends on from the one before, the first from straight back, upward
     * @param stretch    how far apart its plates are, 1 when closed
     * @param stingPitch how far the sting bends on from the last plate, in the tail's plane, and {@code stingYaw} out of it
     */
    public record Pose(float yaw, float[] bends, float stretch, float stingPitch, float stingYaw)
    {
        public Pose toward(Pose other, float share)
        {
            var between = new float[LINKS];
            for (int link = 0; link < LINKS; link++)
                between[link] = Mth.lerp(share, bends[link], other.bends[link]);
            return new Pose(Mth.lerp(share, yaw, other.yaw), between, Mth.lerp(share, stretch, other.stretch), Mth.lerp(share, stingPitch, other.stingPitch),
                    Mth.lerp(share, stingYaw, other.stingYaw));
        }

        private float raised()
        {
            float sum = 0;
            for (float bend : bends)
                sum += bend;
            return sum;
        }
    }

    public static final Pose REST   = new Pose(0, new float[] { 0.6F, 0.5F, 0.4F, 0.25F, 0.45F, 0.5F, 0.4F }, 1, 0.45F, 0);
    /** Drawn back and tightened, about to sting. */
    public static final Pose COCKED = new Pose(0, new float[] { 0.25F, 0.45F, 0.45F, 0.4F, 0.6F, 0.7F, 0.6F }, 1, 0.3F, 0);
    /** Rolled up on its own root, as it folds. */
    public static final Pose FOLDED = new Pose(0, new float[] { 1.35F, 0.8F, 0.8F, 0.8F, 0.85F, 0.85F, 0.9F }, 1, 0.8F, 0);

    private ScorpionTail()
    {
    }

    private static Vec3 way(double yaw, double pitch)
    {
        return new Vec3(Math.cos(pitch) * Math.sin(yaw), Math.sin(pitch), -Math.cos(pitch) * Math.cos(yaw));
    }

    /** Where the sting is jointed on. */
    public static Vec3 joint(Pose pose)
    {
        var at = ROOT;
        float pitch = 0;
        for (float bend : pose.bends)
        {
            pitch += bend;
            at = at.add(way(pose.yaw, pitch).scale(LINK * pose.stretch));
        }
        return at;
    }

    /** Which way the sting points, a unit vector. */
    public static Vec3 pointing(Pose pose)
    {
        // Turned as the model's parts are, whose y and z run the other way
        var way = new Vector3f(0, 0, 1)
                .rotate(new Quaternionf().rotationYXZ(pose.stingYaw, pose.stingPitch, 0))
                .rotate(new Quaternionf().rotationYXZ(pose.yaw, pose.raised(), 0));
        return new Vec3(way.x, -way.y, -way.z);
    }

    public static Vec3 tip(Pose pose)
    {
        return joint(pose).add(pointing(pose).scale(STING));
    }

    /** The tail with its sting's tip on a point, or as near it as it goes. */
    public static Pose reaching(Vec3 point)
    {
        var way = point.subtract(ROOT);
        double level = Math.hypot(way.x, way.z);
        // Over its own back to what is ahead, and straight out to what is behind
        boolean ahead = way.z > 0;
        double back = ahead ? -level : level;
        float yaw = level < 1e-4 ? 0 : (float) (ahead ? Math.atan2(-way.x, way.z) : Math.atan2(way.x, -way.z));
        double far = way.length();
        double stretch = Mth.clamp((far * SLACK - STING) / (LINKS * LINK), 1, STRETCH);

        double loose = 0, tight = TIGHTEST;
        for (int i = 0; i < 40; i++)
        {
            double middle = (loose + tight) / 2;
            if (arc(middle, stretch).length() > far)
                loose = middle;
            else
                tight = middle;
        }
        double bend = (loose + tight) / 2;
        var arc = arc(bend, stretch);
        double first = Math.atan2(way.y, back) - Math.atan2(arc.y, arc.x);
        first = Mth.positiveModulo(first + Math.PI / 2, 2 * Math.PI) - Math.PI / 2;
        var bends = new float[LINKS];
        Arrays.fill(bends, (float) bend);
        bends[0] = (float) first;
        return new Pose(yaw, bends, (float) stretch, (float) bend, 0);
    }

    /** Where a tail bent evenly ends from its root, its first plate lying straight back. */
    private static Vec3 arc(double bend, double stretch)
    {
        double back = 0, up = 0;
        for (int link = 0; link <= LINKS; link++)
        {
            double length = link == LINKS ? STING : LINK * stretch;
            back += Math.cos(link * bend) * length;
            up += Math.sin(link * bend) * length;
        }
        return new Vec3(back, up, 0);
    }

    /** The tail at rest but swung some way round to where it aims, its sting pointing exactly there, a unit vector. */
    public static Pose aiming(Vec3 way)
    {
        float yaw = Mth.clamp((float) Math.atan2(-way.x, way.z), -AIM_SWING, AIM_SWING);
        var own = new Vector3f((float) way.x, (float) -way.y, (float) -way.z)
                .rotate(new Quaternionf().rotationYXZ(yaw, REST.raised(), 0).conjugate());
        return new Pose(yaw, REST.bends, 1, (float) Math.asin(Mth.clamp(-own.y, -1, 1)), (float) Math.atan2(own.x, own.z));
    }
}
