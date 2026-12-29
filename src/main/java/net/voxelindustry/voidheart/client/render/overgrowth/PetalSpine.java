package net.voxelindustry.voidheart.client.render.overgrowth;

import net.minecraft.util.Mth;

/**
 * How a petal of a Monstrance lies: out from its heart along its place in the wheel, then hanging, one at the top nodding forward over it, one at a side
 * bent down toward the ground. One still unrolling lies in a coil at its foot. Worked out in rows along it, in pixels, in the flower's own frame: Y is
 * ahead of it and -Z up. Pure.
 */
final class PetalSpine
{
    /** How far apart its rows are, in pixels. */
    static final int STEP = 4;

    /** How far it leans forward at its foot, how far its end nods at the top of the wheel or falls back at the foot of it, and droops at the sides, in radians. */
    private static final float LEANS = 0.3F, NODS = 0.75F, FALLS = 0.4F, DROOPS = 0.75F;
    /** How far apart two petals' leaning and bending are at most. */
    private static final float ODD = 0.22F;
    /** How tight the innermost turn of its coil is, and how thick the coil lies on itself, in pixels. */
    private static final float COIL = 2.6F, LIES = 1.6F;
    /** How far forward a flinch draws it, in radians. */
    private static final float DRAWS = 0.95F;

    /**
     * Where a row's middle is, which way is across it and which way it faces, both a pixel long.
     */
    record Row(float x, float y, float z, float acrossX, float acrossZ, float faceX, float faceY, float faceZ)
    {
        /** The same with only so much of how far it is off a height, as one lying down. */
        Row flat(float height, float keeps)
        {
            float x = faceX * keeps, z = faceZ * keeps, far = Mth.sqrt(x * x + faceY * faceY + z * z);
            float lies = height + (y - height) * keeps;
            // One on its edge has no way to face but up
            return far < 1.0E-3F ? new Row(this.x, lies, this.z, acrossX, acrossZ, 0, 1, 0) : new Row(this.x, lies, this.z, acrossX, acrossZ, x / far, faceY / far, z / far);
        }
    }

    private PetalSpine()
    {
    }

    /**
     * @param angle    its place in the wheel, from the top round to the right as seen from before it, in radians
     * @param root     how far out its foot is, in pixels, and {@code ahead} how far ahead of the end of the stem
     * @param length   how long it is, in pixels
     * @param odd      what sets it apart from the others, from -1 to 1
     * @param unrolled from 0 to 1
     * @param drawn    how far a blow has it drawn in, from 0 to 1
     * @param sway     how far it sways, in radians
     */
    static Row[] rows(float angle, float root, float ahead, int length, float odd, float unrolled, float drawn, float sway)
    {
        var rows = new Row[Mth.ceil((float) length / STEP) + 1];
        float sin = Mth.sin(angle), cos = Mth.cos(angle);
        float x = sin * root, y = ahead, z = -cos * root, coiled = 0, open = unrolled * length;
        for (int i = 0; i < rows.length; i++)
        {
            float s = Math.min(i * STEP, length), along = s / length, bent = along * along;
            float heading = angle + sin * DROOPS * bent + odd * ODD * along;
            float lift = LEANS + odd * ODD + (1 + cos) / 2 * NODS * bent - (1 - cos) / 2 * FALLS * along + drawn * DRAWS * (1 - along * 0.3F) + sway * along + coiled;
            float outX = Mth.sin(heading), outZ = -Mth.cos(heading), up = Mth.sin(lift), out = Mth.cos(lift);
            rows[i] = new Row(x, y, z, Mth.cos(heading), Mth.sin(heading), -up * outX, out, -up * outZ);
            float step = Math.min(STEP, length - s);
            x += out * outX * step;
            y += up * step;
            z += out * outZ * step;
            if (s + step > open)
                coiled += Math.min(step, s + step - open) / Mth.sqrt(COIL * COIL + LIES * (length - s) / Mth.PI);
        }
        return rows;
    }
}
