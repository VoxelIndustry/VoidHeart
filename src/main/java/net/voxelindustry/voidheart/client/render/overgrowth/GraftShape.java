package net.voxelindustry.voidheart.client.render.overgrowth;

import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * A Barren graft as whole pixels: linen wound round the stem and tied, the cut it shows between the turns, and the pale stunted shoot standing out of that.
 * About the middle of the stem at the height of the cut, Y up and Z out of the side it is on. Pure.
 */
final class GraftShape
{
    enum Kind
    {
        LINEN, BARK, LEAF, BUD, CUT, PITH
    }

    /** How much further it can have grown, and how many of its turns of linen can be torn off. */
    static final int GROWN = 4, TORN = 2;
    /** Where each turn of its linen starts and how wide it is, those torn off first at the front, in pixels from the cut. */
    private static final int[][] TURNS = { { 5, 2 }, { -7, 2 }, { 2, 2 }, { -4, 2 } };
    /** How long its shoot is as it is made and how much longer at each step, how far it leans out and how far it wanders. */
    private static final float LONG = 13, LONGER = 2, UP = 0.82F, OUT = 0.57F, WANDERS = 1.5F;
    private static final float THICK = 1.25F, THIN = 0.72F;
    /** How far up it each pair of its leaves stands, for its first length, and how far a pair stands out. */
    private static final float[] LEAVES = { 5, 8.5F, 12, 15.5F, 19 };
    private static final float   LEAF = 4.4F, BUD = 1.35F;

    private GraftShape()
    {
    }

    /**
     * @param half  half as wide as the stem is at the cut, in pixels
     * @param grown from 0 to {@link #GROWN}
     * @param torn  from 0 to {@link #TORN}
     */
    static List<Lumps.Face<Kind>> of(float half, int grown, int torn)
    {
        int ring = Mth.ceil(half);
        float length = LONG + grown * LONGER;
        int side = ring + Mth.ceil(length * OUT) + 5;
        return Lumps.faces(1, -side, -14, side, Mth.ceil(length * UP) + 5, (x, y, z) ->
        {
            var bound = bound(x, y, z, ring, torn);
            return bound != null ? bound : shoot(x, y, z - ring, length);
        });
    }

    private static @Nullable Kind bound(float x, float y, float z, int ring, int torn)
    {
        float far = Math.max(Math.abs(x), Math.abs(z));
        if (far < ring)
            return null;
        if (far < ring + 1)
        {
            // Wound on a slant, a pixel lower at the back
            float level = y + (z < -ring / 3F ? 1 : 0);
            for (int turn = torn; turn < TURNS.length; turn++)
                if (level > TURNS[turn][0] && level < TURNS[turn][0] + TURNS[turn][1])
                    return Kind.LINEN;
            if (z > ring && Math.abs(x) < 3 && Math.abs(y) < 2)
                return Math.abs(x) < 2 && Math.abs(y) < 1 ? Kind.CUT : Kind.PITH;
        }
        // The knot at one side of the front, and its two ends
        if (far < ring + 2 && z > ring && x > 0)
        {
            if (Math.abs(x - 2.5F) < 1 && y > -4 && y < -2)
                return Kind.LINEN;
            if (Math.abs(x - 1.5F) < 0.6F && y > -9 && y < -4 || Math.abs(x - 3.5F) < 0.6F && y > -12 && y < -4)
                return Kind.LINEN;
        }
        return null;
    }

    private static @Nullable Kind shoot(float x, float y, float z, float length)
    {
        if (z < 0)
            return null;
        float at = Math.clamp(y * UP + z * OUT, 0, length);
        float dx = x - wander(at), dy = y - at * UP, dz = z - at * OUT;
        float off = dx * dx + dy * dy + dz * dz, thick = Mth.lerp(at / length, THICK, THIN);
        if (at >= length - 1.5F && off < BUD * BUD)
            return Kind.BUD;
        if (off < thick * thick)
            return Kind.BARK;
        for (int i = 0; i < LEAVES.length && LEAVES[i] < length - 2; i++)
        {
            // Pairs by turns to both sides, and up and out
            float from = LEAVES[i], lx = x - wander(from), ly = y - from * UP, lz = z - from * OUT, along = i % 2 == 0 ? Math.abs(lx) : Math.abs(ly * 0.5F - lz * 0.86F);
            float across = i % 2 == 0 ? lz : lx, over = i % 2 == 0 ? ly - along * 0.4F : ly * 0.86F + lz * 0.5F - along * 0.3F;
            float reach = LEAF - i * 0.25F;
            if (along > 0.4F && along < reach && Math.abs(over) < 0.55F && Math.abs(across) < 1.6F * Mth.sin(along / reach * Mth.PI) + 0.2F)
                return Kind.LEAF;
        }
        return null;
    }

    private static float wander(float at)
    {
        return Mth.sin(at * 0.42F) * WANDERS * Math.min(1, at / 6);
    }
}
