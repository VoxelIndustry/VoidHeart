package net.voxelindustry.voidheart.client.render.conquest.factory;

import net.minecraft.util.Mth;
import org.joml.Vector3f;

/** An arm of two bones standing at its shoulder, its elbow turned out one way, in blocks from the middle of its station's floor. Pure and unit tested. */
record Limb(Vector3f shoulder, float upper, float lower, Vector3f elbowOut)
{
    /** Where a hand's fingertips are to be, the way they point and how far they are shut, from 0 to 1. */
    record Reach(Vector3f at, Vector3f way, float grip)
    {
    }

    static final float HAND = 0.28F;

    Vector3f[] elbowAndWrist(Reach reach)
    {
        var wrist = new Vector3f(reach.at).sub(reach.way.x * HAND, reach.way.y * HAND, reach.way.z * HAND);
        var way = wrist.sub(shoulder, new Vector3f());
        float far = Math.clamp(way.length(), Math.abs(upper - lower) + 0.02F, upper + lower - 0.01F);
        way.normalize();
        var out = new Vector3f(elbowOut).sub(new Vector3f(way).mul(elbowOut.dot(way))).normalize();
        float along = (upper * upper - lower * lower + far * far) / (2 * far);
        float aside = (float) Math.sqrt(Math.max(0, upper * upper - along * along));
        return new Vector3f[] { new Vector3f(shoulder).add(way.x * along + out.x * aside, way.y * along + out.y * aside, way.z * along + out.z * aside),
                new Vector3f(shoulder).add(way.x * far, way.y * far, way.z * far) };
    }

    /** From one reach to another so many ticks after it set off, swinging up and as far toward the front as it is told of each block between them. */
    static Reach moving(Reach from, Reach to, float since, float up, float front)
    {
        float share = Beat.struck(since), held = Math.clamp(share, 0, 1);
        float arc = from.at.distance(to.at) * Mth.sin(Mth.PI * held);
        return new Reach(new Vector3f(from.at).lerp(to.at, share).add(0, arc * up, arc * front), new Vector3f(from.way).lerp(to.way, held).normalize(),
                Mth.lerp(held, from.grip, to.grip));
    }
}
