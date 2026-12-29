package net.voxelindustry.voidheart.client.render.overgrowth;

import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.common.invasion.overgrowth.DaughterRules;

/**
 * How the petals of a daughter garden's flower lie: three whorls of them round its eye, the outermost first, cupped as a houseleek's when it is open, closed
 * over the eye when it is shut, and flat on the ground just before it snaps. Rows as {@link PetalSpine}'s, in pixels, Y up. Pure.
 */
final class WhorlShape
{
    /** How many petals each whorl has, how long they are and half as wide, and how far out and up their feet are, in pixels. */
    static final int[]           PETALS = { 11, 9, 7 }, LONG = { 20, 16, 12 }, HALF = { 5, 5, 4 };
    private static final float[] ROOT = { 7, 6.6F, 6.2F }, UP = { 1.5F, 3, 4.5F };
    /** How steeply each whorl's petals rise at the foot and how much further by their tips, in radians: open, shut, and flat. */
    private static final float[] OPEN = { 0.22F, 0.55F, 0.86F }, OPEN_CURL = { 0.62F, 0.62F, 0.5F };
    private static final float[] SHUT = { 1.1F, 1.15F, 1.25F }, SHUT_CURL = { 1.65F, 1.75F, 2 };
    private static final float[] FLAT = { -0.03F, 0.05F, 0.12F }, FLAT_CURL = { -0.06F, -0.1F, -0.12F };
    /** How far apart two petals' rising is, and how far each next one of a whorl stands off the last, in radians. */
    private static final float   ODD = 0.05F, LAPS = 0.045F;
    /** How far out one that was peeled off lies, how high and how much higher the next, in pixels, and how long it falls and takes to go, in ticks. */
    private static final float   THROWN = 9, LIES = 0.5F, LIES_MORE = 0.07F, FALLS = 14, GOES = 24;

    private WhorlShape()
    {
    }

    /**
     * @param open  how far it is open, {@code flat} and {@code shut} how far it lies flat or is snapped shut whatever that is, from 0 to 1
     * @param grown how far the whorl has grown out
     * @param shed  for how long the whorl has been off, or below 0 while it is there
     */
    static PetalSpine.Row[] rows(int whorl, int petal, float open, float flat, float shut, float grown, float shed, float sway)
    {
        float odd = odd(whorl, petal), laps = petal % 2 * LAPS + odd * ODD;
        float lift = blend(OPEN[whorl], FLAT[whorl], SHUT[whorl], open, flat, shut) + laps + sway;
        float curl = blend(OPEN_CURL[whorl], FLAT_CURL[whorl], SHUT_CURL[whorl], open, flat, shut);
        float fallen = shed < 0 ? 0 : Mth.smoothstep(Math.min(1, shed / (FALLS * (1 + odd * 0.3F))));
        var rows = lie(whorl, angle(whorl, petal), ROOT[whorl], UP[whorl], lift, curl, grown);
        if (fallen <= 0)
            return rows;
        float sinks = Mth.clamp((shed - (DaughterRules.SHEDS - GOES)) / GOES, 0, 1);
        var lying = lie(whorl, angle(whorl, petal) + odd * 0.5F, ROOT[whorl] + THROWN * (1 + odd * 0.35F), LIES + (petal + whorl * 3) * LIES_MORE - sinks * 2, 0, 0, grown);
        for (int i = 0; i < rows.length; i++)
            rows[i] = between(rows[i], lying[i], fallen);
        return rows;
    }

    static float angle(int whorl, int petal)
    {
        // Each whorl's stand between those of the one outside it
        return (petal + whorl * 0.5F + odd(whorl, petal) * 0.12F) * Mth.TWO_PI / PETALS[whorl] + whorl * 0.4F;
    }

    /** What sets a petal apart, from -1 to 1. */
    static float odd(int whorl, int petal)
    {
        return Mth.sin(petal * 12.9898F + whorl * 78.233F);
    }

    private static float blend(float open, float flat, float shut, float opened, float flattened, float snapped)
    {
        return Mth.lerp(snapped, Mth.lerp(flattened, Mth.lerp(opened, shut, open), flat), shut);
    }

    private static PetalSpine.Row[] lie(int whorl, float angle, float root, float up, float lift, float curl, float grown)
    {
        int length = LONG[whorl];
        var rows = new PetalSpine.Row[Mth.ceil((float) length / PetalSpine.STEP) + 1];
        float outX = Mth.sin(angle), outZ = -Mth.cos(angle), x = outX * root, y = up, z = outZ * root;
        for (int i = 0; i < rows.length; i++)
        {
            float s = Math.min(i * PetalSpine.STEP, length), at = lift + curl * s / length, rises = Mth.sin(at), out = Mth.cos(at);
            rows[i] = new PetalSpine.Row(x, y, z, Mth.cos(angle), Mth.sin(angle), -rises * outX, out, -rises * outZ);
            float step = Math.min(PetalSpine.STEP, length - s) * grown;
            x += out * outX * step;
            y += rises * step;
            z += out * outZ * step;
        }
        return rows;
    }

    private static PetalSpine.Row between(PetalSpine.Row from, PetalSpine.Row to, float share)
    {
        float faceX = Mth.lerp(share, from.faceX(), to.faceX()), faceY = Mth.lerp(share, from.faceY(), to.faceY()), faceZ = Mth.lerp(share, from.faceZ(), to.faceZ());
        float far = Math.max(1.0E-3F, Mth.sqrt(faceX * faceX + faceY * faceY + faceZ * faceZ));
        // It drops faster and faster, and is thrown out at once
        float drops = share * share;
        return new PetalSpine.Row(Mth.lerp(share, from.x(), to.x()), Mth.lerp(drops, from.y(), to.y()), Mth.lerp(share, from.z(), to.z()), Mth.lerp(share, from.acrossX(), to.acrossX()),
                Mth.lerp(share, from.acrossZ(), to.acrossZ()), faceX / far, faceY / far, faceZ / far);
    }
}
