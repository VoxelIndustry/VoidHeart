package net.voxelindustry.voidheart.client.render.overgrowth;

import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.common.invasion.overgrowth.NuncioPosture;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * What a Nuncio is made of, hung on how it holds itself: the pieces of its robe, where its elbows are, and as whole lumps its eggs and the lids over the eyes
 * in its palms. In pixels from its foot, X to its left and Z ahead. Pure.
 */
final class NuncioShape
{
    enum Kind
    {
        SHELL, SEAM, LID, LASH, WHITE, IRIS, PUPIL
    }

    /** A row of robe pieces: how many, how high and how far out they hang from, where they end, how much more lies on the ground and half how wide they are. */
    private record Tier(int many, float up, float out, float low, float far, int train, int half)
    {
        private float falls()
        {
            return Mth.sqrt((up - low) * (up - low) + (far - out) * (far - out));
        }

        private int length()
        {
            return Math.round(falls()) + train;
        }
    }

    private static final Tier[] TIERS =
    {
        new Tier(8, 22, 5.5F, 0.5F, 13, 5, 7),
        new Tier(7, 30, 6, 9, 12, 0, 7),
        new Tier(5, 38, 5, 20, 10.5F, 0, 8),
        new Tier(4, 45, 2.6F, 31, 9.5F, 0, 8)
    };
    /** How far apart along a piece its rows are, in pixels. */
    static final int            STEP = 4;
    /** How much broader than deep it is, how far its pieces belly out as they fall and how far their edges turn in, for their width. */
    private static final float  BROAD = 1.12F, DEEP = 0.9F, BELLS = 1.35F, TURNS_IN = 0.26F;
    /** How far what drags hangs behind one walking and how far all of it stirs, in pixels. */
    private static final float  DRAGS = 6, STIRS = 0.5F;
    /** How flat its robe lies fallen: how much of each piece's length it reaches out, and how high its layers lie, in pixels. */
    private static final float  LIES_OUT = 0.78F, LAYER = 0.55F, RUMPLED = 1.6F;
    /** How long either half of an arm is, in pixels. */
    static final float          ARM = 15.5F;
    /** Half as wide as its eggs are and half as tall, in pixels, and how much narrower toward the top. */
    private static final int[][] EGGS = { { 2, 3 }, { 3, 4 }, { 3, 5 } };
    private static final float  NARROWS = 0.24F;
    /** Half as wide as the eye in a palm is, how far from its middle its lids lie and how far across they go, in pixels. */
    static final int            EYE = 4;
    private static final float  LID_IN = 4.2F, LID_OUT = 5.2F, LID_WIDE = 4.6F;
    /** How far across it its iris goes, and half as wide and as tall as its pupil is, in pixels. */
    private static final float  IRIS = 3.05F, SLIT = 1, TALL = 2.1F;

    /** A row across a piece of robe: its left edge as seen from outside, its middle and its right one. */
    record Row(Vector3f left, Vector3f middle, Vector3f right)
    {
    }

    record Piece(int half, int length, Row[] rows)
    {
    }

    private NuncioShape()
    {
    }

    static int pieces()
    {
        int all = 0;
        for (var tier : TIERS)
            all += tier.many;
        return all;
    }

    /**
     * Every piece of its robe, its lowest row first.
     *
     * @param drags how fast it walks, from 0 to 1
     */
    static List<Piece> robe(NuncioPosture posture, int seed, float drags, float time)
    {
        var pieces = new ArrayList<Piece>(pieces());
        for (int tier = 0; tier < TIERS.length; tier++)
            for (int i = 0; i < TIERS[tier].many; i++)
                pieces.add(piece(posture, TIERS[tier], tier, i, seed, drags, time));
        return pieces;
    }

    private static Piece piece(NuncioPosture posture, Tier tier, int row, int i, int seed, float drags, float time)
    {
        int length = tier.length() - Math.round((NuncioPosture.odd(seed, i, 20 + row) + 1) * 1.5F) * (tier.train > 0 ? 0 : 1);
        float falls = tier.falls(), emptied = posture.emptied();
        // Half a piece round from those under it, and no two rows alike
        float round = (i + (row % 2 == 0 ? 0 : 0.5F) + NuncioPosture.odd(seed, i, 30 + row) * 0.12F) * Mth.TWO_PI / tier.many;
        float sin = Mth.sin(round), cos = Mth.cos(round), proud = (i % 2) * 0.5F;
        var rows = new Row[Mth.positiveCeilDiv(length, STEP) + 1];
        for (int at = 0; at < rows.length; at++)
        {
            float along = Math.min(at * STEP, length), share = Math.min(1, along / falls), down = along / length;
            float out = Mth.lerp((float) Math.pow(share, BELLS), tier.out, tier.far) + Math.max(0, along - falls) + proud;
            float up = Mth.lerp(share, tier.up, tier.low);
            // Fallen, each lies out from the middle over the one under it
            float flat = LAYER * (row + 0.5F + (i % 2) * 0.4F) + (1 - down) * RUMPLED + Math.abs(NuncioPosture.odd(seed, i * 7 + at, 40 + row)) * 0.8F;
            out = Mth.lerp(emptied, out, tier.out * 0.4F + along * LIES_OUT);
            up = Mth.lerp(emptied, up, flat);
            float low = Math.max(0, 1 - up / NuncioPosture.SHOULDERS), stirred = STIRS * down * (1 - emptied);
            float x = sin * out * BROAD + Mth.sin(time * 0.045F + i * 1.7F + up * 0.09F) * stirred;
            float ahead = cos * out * DEEP + Mth.sin(time * 0.037F + i * 2.3F + row) * stirred - drags * DRAGS * low * low * (1 - emptied);
            float turned = tier.half * TURNS_IN;
            rows[at] = new Row(over(posture, x - cos * tier.half - sin * turned, up, ahead + sin * tier.half - cos * turned, flat),
                    over(posture, x, up, ahead, flat), over(posture, x + cos * tier.half - sin * turned, up, ahead - sin * tier.half - cos * turned, flat));
        }
        return new Piece(tier.half, length, rows);
    }

    /** Nothing of it goes into the ground, each lying there a little over the last. */
    private static Vector3f over(NuncioPosture posture, float x, float up, float ahead, float flat)
    {
        var at = posture.hung(x, up, ahead);
        at.y = Math.max(at.y, 0.2F + flat * 0.12F);
        return at;
    }

    /** How far out the dark under its robe goes so high up, in pixels. */
    static float core(float up)
    {
        return Mth.lerp(up / NuncioPosture.SHOULDERS, 9.5F, 2.8F);
    }

    /** Where an arm bends between its shoulder and its wrist: outward, down and a little back. */
    static Vector3f elbow(Vector3f shoulder, Vector3f wrist, boolean left)
    {
        var way = new Vector3f(wrist).sub(shoulder);
        float far = way.length();
        var bend = new Vector3f(left ? 1 : -1, -0.55F, -0.5F);
        if (far > 1.0E-3F)
        {
            way.div(far);
            bend.fma(-bend.dot(way), way);
        }
        bend.normalize();
        return new Vector3f(shoulder).lerp(wrist, 0.5F).fma(Mth.sqrt(Math.max(0, ARM * ARM - far * far / 4)), bend);
    }

    static int sizes()
    {
        return EGGS.length;
    }

    /** Which size the egg in a place of its halo is. */
    static int size(int slot)
    {
        return Math.floorMod(slot * 5 + slot / 3, EGGS.length);
    }

    static int half(int size)
    {
        return EGGS[size][0];
    }

    static int tall(int size)
    {
        return EGGS[size][1];
    }

    /** An egg about its middle, a zigzag round it parting if it is ripe. */
    static List<Lumps.Face<Kind>> egg(int size, boolean ripe)
    {
        int half = EGGS[size][0], tall = EGGS[size][1];
        return Lumps.faces(1, -half, -tall, half, tall, (x, y, z) -> egg(half, tall, ripe, x, y, z));
    }

    private static @Nullable Kind egg(int half, int tall, boolean ripe, float x, float y, float z)
    {
        float up = y / tall, wide = half * (1 - NARROWS * up) + 0.12F;
        if ((x * x + z * z) / (wide * wide) + up * up > 1.06F)
            return null;
        if (!ripe)
            return Kind.SHELL;
        int round = Math.floorMod(Mth.floor((float) Math.atan2(x, z) / Mth.TWO_PI * 16), 4);
        return Mth.floor(y) == (round == 0 ? 0 : round == 2 ? 2 : 1) ? Kind.SEAM : Kind.SHELL;
    }

    /** The eye in a palm as far as it shows out of it, facing along Y with what is up toward -Z. */
    static List<Lumps.Face<Kind>> eye()
    {
        return Lumps.faces(1, -EYE, 0, EYE, EYE, (x, y, z) ->
        {
            if (x * x + y * y + z * z > EYE * EYE)
                return null;
            if (Math.abs(x) < SLIT && Math.abs(z) < TALL)
                return Kind.PUPIL;
            return x * x + z * z < IRIS * IRIS ? Kind.IRIS : Kind.WHITE;
        });
    }

    /** One of the lids over the eye in a palm, as it lies shut, facing along Y with what is up toward -Z. */
    static List<Lumps.Face<Kind>> lid(boolean upper)
    {
        return Lumps.faces(1, -6, 0, 6, 6, (x, y, z) ->
        {
            float far = Mth.sqrt(x * x + y * y + z * z), in = upper ? -z : z;
            if (in < 0 || Math.abs(x) > LID_WIDE || far < LID_IN || far > LID_OUT)
                return null;
            return in < 1 ? Kind.LASH : Kind.LID;
        });
    }
}
