package net.voxelindustry.voidheart.client.render.overgrowth;

import net.minecraft.util.Mth;

import java.util.List;

/**
 * What a Monstrance has at its heart, as whole lumps: the green cup its stem widens into with the dark its rings stand in on it, the ball of its eye and the
 * two lids over that. All of it faces along Y, what is up toward -Z. Pure.
 */
final class HeartLumps
{
    enum Kind
    {
        CUP, THROAT, WHITE, RIM, IRIS, PUPIL, LID, LASH, HOLE
    }

    /** How deep its cup is and how far its dark reaches ahead of the end of its stem, in pixels. */
    static final int CUP = 4, THROAT = 8;
    /** How far across its ball its iris and what rims it go, from its middle, in radians. */
    private static final float IRIS = 0.8F, RIM = 0.94F;
    /** Half as wide as its pupil is, in pixels, and how much of its iris it is tall. */
    private static final float SLIT = 1.1F, TALL = 0.8F;
    /** From how far over its ball its lids lie to how far, in pixels, and how much of them is their dark edge. */
    private static final float LID_IN = 0.8F, LID_OUT = 2.6F, LASHES = 1.1F;

    private HeartLumps()
    {
    }

    /** @param radius half as wide as its dark is, in pixels */
    /** How much further out than the hole its dark lining goes, in pixels. */
    private static final float LINED = 1.5F;

    static List<Lumps.Face<Kind>> cup(int radius)
    {
        return cup(radius, 0);
    }

    /** @param hollow half as wide as the hole is that its eye has left in it, in pixels */
    static List<Lumps.Face<Kind>> cup(int radius, int hollow)
    {
        int half = radius / 2 + 2;
        return Lumps.faces(2, -half, 0, half, THROAT / 2, (x, y, z) ->
        {
            float far = Mth.sqrt(x * x + z * z);
            if (hollow > 0 && y >= CUP && far < hollow)
                return null;
            if (hollow > 0 && y >= CUP / 2F && far < hollow + LINED)
                return Kind.HOLE;
            // Its back reaches as far as the dark it holds, which would show through it
            if (y < CUP)
                return far <= Math.max(Mth.lerp(y / CUP, 4, radius * 0.7F), hollow > 0 ? hollow + LINED + 2 : 0) ? Kind.CUP : null;
            return far <= radius - (y < CUP + 2 ? 1.5F : 0) ? Kind.THROAT : null;
        });
    }

    /** Its eye, about the middle of its ball. */
    static List<Lumps.Face<Kind>> ball(int radius)
    {
        return ball(radius, -radius - 1);
    }

    /** @param cupped up to where along it a cup holds it, in pixels from its middle */
    static List<Lumps.Face<Kind>> ball(int radius, float cupped)
    {
        return Lumps.faces(1, -radius - 1, -radius - 1, radius + 1, radius + 1, (x, y, z) ->
        {
            float far = Mth.sqrt(x * x + y * y + z * z);
            if (far > radius)
                return null;
            if (y < cupped)
                return Kind.CUP;
            float over = (float) Math.acos(Math.clamp(y / far, -1, 1));
            if (Math.abs(x) < SLIT && y > 0 && Math.abs(z) < Mth.sin(IRIS) * radius * TALL)
                return Kind.PUPIL;
            return over < IRIS ? Kind.IRIS : over < RIM ? Kind.RIM : Kind.WHITE;
        });
    }

    /** One lid as it lies shut, about the same middle: the two meet over the middle of its eye. */
    static List<Lumps.Face<Kind>> lid(int radius, boolean upper)
    {
        int half = radius + 4;
        return Lumps.faces(1, -half, -half, half, half, (x, y, z) ->
        {
            float far = Mth.sqrt(x * x + y * y + z * z);
            float in = upper ? -z : z;
            if (in < 0 || y < -radius * 0.25F || far < radius + LID_IN || far > radius + LID_OUT)
                return null;
            return in < LASHES && y > 0 ? Kind.LASH : Kind.LID;
        });
    }
}
