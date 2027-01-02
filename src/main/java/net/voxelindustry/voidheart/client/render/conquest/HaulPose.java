package net.voxelindustry.voidheart.client.render.conquest;

import net.voxelindustry.voidheart.common.content.conquest.haul.HaulFold;
import org.joml.Vector3f;

/** A land as its chains have it at one moment. Pure. */
record HaulPose(HaulBend bend, float seconds, float bent, float lift, float cracked, float given)
{
    private static final float SHAKEN = 0.35F, SHAKES_AT = 31;

    static HaulPose of(HaulBend bend, double seconds)
    {
        float bent = (float) HaulFold.bent(seconds);
        float shaken = SHAKEN * (float) (HaulFold.shakes(seconds) * Math.sin(seconds * SHAKES_AT));
        return new HaulPose(bend, (float) seconds, bent, (float) HaulFold.lift(bent) + shaken, (float) HaulFold.cracked(bent), (float) HaulFold.given(seconds));
    }

    boolean gone()
    {
        return given >= 1;
    }

    /** Where a point of the flat land lies, drawn in to its heart as it gives. */
    Vector3f at(float x, float y, float z)
    {
        var at = bend.at(x, y, z, bent, lift);
        return given <= 0 ? at : at.lerp(bend.heart(bent, lift), given * given);
    }
}
