package net.voxelindustry.voidheart.client.render.conquest.portal;

import net.voxelindustry.voidheart.common.content.conquest.haul.HaulFold;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** How the land beyond a portal folds up round its landing as it is hauled. {@code conquest_door.glsl} repeats the rule, so change both together. */
record FarFold(float bent, float cracked, float given)
{
    static final FarFold NONE = new FarFold(0, 0, 0);

    private static final float OVER = 62, ROUND_Z = -3;
    /** Less than over a table, or the landing would roll up under the eyes of whoever stands at it. */
    private static final float SHARE = 0.56F;
    private static final float FARTHEST = 3.1F, SQUASHED = 0.55F;

    static FarFold of(double seconds)
    {
        if (seconds <= 0)
            return NONE;
        double bent = HaulFold.bent(seconds);
        return new FarFold(SHARE * (float) bent, (float) HaulFold.cracked(bent), (float) HaulFold.given(seconds));
    }

    boolean gone()
    {
        return given >= 1;
    }

    private float round()
    {
        return OVER / ((float) Math.PI * bent);
    }

    float turned(float x, float z)
    {
        return bent <= 0 ? 0 : Math.min(FARTHEST, (float) Math.hypot(x, z - ROUND_Z) / round());
    }

    /** Where a place of the flat land lies. Halving the turn keeps it steady at the start, when the ball is huge. */
    Vector3f at(float x, float y, float z)
    {
        if (bent <= 0)
            return new Vector3f(x, y, z);
        float aside = x, along = z - ROUND_Z, away = (float) Math.hypot(aside, along), turned = turned(x, z);
        float round = round(), over = y * (1 - SQUASHED * bent), half = (float) Math.sin(turned / 2);
        float out = away < 0.001F ? 0 : (round - over) * (float) Math.sin(turned) / away;
        float rises = 2 * round * half * half - ROUND_Z * ROUND_Z / (2 * round) + over * (float) Math.cos(turned);
        return new Vector3f(aside * out, rises, ROUND_Z + along * out).lerp(new Vector3f(0, round, ROUND_Z), given * given);
    }

    Quaternionf leans(float x, float z)
    {
        float along = z - ROUND_Z, away = (float) Math.hypot(x, along);
        return away < 0.001F ? new Quaternionf() : new Quaternionf().rotationAxis(turned(x, z), -along / away, 0, x / away);
    }
}
