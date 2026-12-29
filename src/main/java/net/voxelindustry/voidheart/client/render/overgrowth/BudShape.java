package net.voxelindustry.voidheart.client.render.overgrowth;

import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.common.invasion.overgrowth.BudPosture;

import java.util.List;

/**
 * A garden's bud as whole lumps two pixels a side, and the faces that show of it, merged into rectangles: an egg shut in three sepals with a groove between
 * them, a third of it swelling wherever something rolls under its husk, and in the end a split opening from its brow over its tip. It stands along Y from
 * where its stem holds it, its brow, the side uppermost once it is lifted, toward -Z. Pure.
 */
final class BudShape
{
    /** How wide a lump is, in pixels. */
    static final int LUMP = 2;
    /** How many steps its husk parts in, and how many places something rolling under it is shown in. */
    static final int PARTS = 5, ROLLS = 12;
    /** How far along it is widest, how wide its foot is for that, and how soon it draws in to its tip: half gives a ball, one a point. */
    private static final float WIDEST = 0.36F, FOOT = 0.42F, TAPERS = 0.85F;
    /** How far what rolls under the husk lifts it, in pixels, and how wide it is for the head's radius. */
    private static final float LIFTS = 2.6F, LIFTS_WIDE = 0.3F;
    /** How far along the sepal of its throat reaches, and how far round it does at its foot, in radians. */
    private static final float THROAT = 0.86F, THROAT_WIDE = 1.15F;
    /** How far the sepal on either side of its brow and the one of its throat lie proud of the third, in pixels. */
    private static final float FIRST_PROUD = 1, THROAT_PROUD = 1.6F;
    /** How deep its grooves are and how deep the split goes, in pixels, how far a step parts it, and the smallest head with grooves in it. */
    private static final float GROOVE = 2, SPLIT = 5, SPLITS = 1.15F, GROOVED_FROM = 6;
    /** How far along the split starts. */
    private static final float SPLIT_FROM = 0.3F;

    enum Kind
    {
        FIRST, SECOND, THROAT_SEPAL, SEAM, SPLIT,
        /** Of a torn sepal, what faced in. */
        INNER
    }

    private BudShape()
    {
    }

    /**
     * @param radius half as wide as it is, in pixels
     * @param roll   where something rolls under its husk, up to {@link #ROLLS}, or below 0 for nowhere
     * @param parted how many of {@link #PARTS} steps it has parted
     */
    static List<Lumps.Face<Kind>> faces(float radius, int roll, int parted)
    {
        int half = Mth.ceil((radius + 4) / LUMP), tall = Mth.ceil((radius * BudPosture.LONG + 4) / LUMP);
        return Lumps.faces(LUMP, -half, 0, half, tall, (x, y, z) -> at(x, y, z, radius, roll, parted));
    }

    // Torn open

    /** Where a full grown one's sepals are cut into the stretches they peel back in, along it, in pixels. */
    static final int[]         CUTS  = { 0, 12, 22, 32, 44 };
    static final int           BANDS = CUTS.length - 1;
    private static final float GROWN = 16;
    /** How thick a sepal is, its outer skin included, in pixels. */
    private static final float SKIN = 2.2F, THICK = 4.5F;
    private static final Kind[] SEPALS = { Kind.FIRST, Kind.SECOND, Kind.THROAT_SEPAL };

    /** One stretch of one of the three sepals of a bud about to open, where it lies while shut. */
    static List<Lumps.Face<Kind>> torn(int sepal, int band)
    {
        return torn(sepal, band, 0, 0);
    }

    /** The first stretch of one without what of it would come up in a hole so wide about its middle once it is peeled back so many degrees. */
    static List<Lumps.Face<Kind>> rooted(int sepal, float peels, float hole)
    {
        return torn(sepal, 0, peels * Mth.DEG_TO_RAD, hole);
    }

    private static List<Lumps.Face<Kind>> torn(int sepal, int band, float peels, float hole)
    {
        int half = Mth.ceil((GROWN + 4) / LUMP);
        float sin = Mth.sin(peels), cos = Mth.cos(peels), outX = Mth.sin(way(sepal)), outZ = -Mth.cos(way(sepal)), hinge = hinge(band);
        return Lumps.faces(LUMP, -half, CUTS[band] / LUMP, half, CUTS[band + 1] / LUMP, (x, y, z) ->
        {
            if (hole > 0)
            {
                float out = x * outX + z * outZ - hinge, across = x * outZ - z * outX;
                if (y * cos - out * sin > HeartLumps.CUP - LUMP && Mth.length(hinge + out * cos + y * sin, across) < hole + LUMP)
                    return null;
            }
            var kind = at(x, y, z, GROWN, -1, PARTS);
            if (kind == null || sepal(x, y, z, GROWN) != SEPALS[sepal])
                return null;
            float in = GROWN * profile(y / (GROWN * BudPosture.LONG)) - Mth.sqrt(x * x + z * z);
            return in > THICK ? null : in > SKIN && !shows(x, y, z) || kind == Kind.SPLIT ? Kind.INNER : SEPALS[sepal];
        });
    }

    /** Whether a lump is on the outside of a shut one, however far in its middle lies. */
    private static boolean shows(float x, float y, float z)
    {
        return at(x + LUMP, y, z, GROWN, -1, PARTS) == null || at(x - LUMP, y, z, GROWN, -1, PARTS) == null
                || at(x, y, z + LUMP, GROWN, -1, PARTS) == null || at(x, y, z - LUMP, GROWN, -1, PARTS) == null;
    }

    /** Which way out from its middle a sepal lies, from its brow round to the right, in radians. */
    static float way(int sepal)
    {
        return new float[] { 1, -1, Mth.PI }[sepal];
    }

    /** How far out the inside of a sepal lies at a stretch's foot, in pixels: it peels back about there. */
    static float hinge(int band)
    {
        return Math.max(2, GROWN * profile(Math.max(1, CUTS[band]) / (GROWN * BudPosture.LONG)) - THICK);
    }

    /** Whose of the three a place is. */
    private static Kind sepal(float x, float y, float z, float radius)
    {
        float under = Mth.PI - Math.abs((float) Math.atan2(x, -z));
        return under < throat(y / (radius * BudPosture.LONG)) ? Kind.THROAT_SEPAL : x > middle(y) ? Kind.FIRST : Kind.SECOND;
    }

    private static float throat(float along)
    {
        return along >= THROAT ? 0 : THROAT_WIDE * (1 - (float) Math.pow(along / THROAT, 1.7));
    }

    /** The seam over its brow wanders a lump to either side, never quite in the middle. */
    private static float middle(float y)
    {
        return 1 + LUMP * Math.round(1.1F * Mth.sin(y / 7.5F + 0.6F));
    }

    /** How wide it is a share of the way along, for its widest. */
    static float profile(float along)
    {
        if (along < 0 || along >= 1)
            return 0;
        if (along < WIDEST)
        {
            float back = 1 - along / WIDEST;
            return Mth.sqrt(1 - (1 - FOOT * FOOT) * back * back);
        }
        float on = (along - WIDEST) / (1 - WIDEST);
        return (float) Math.pow(1 - on * on, TAPERS);
    }

    private static Kind at(float x, float y, float z, float radius, int roll, int parted)
    {
        float length = radius * BudPosture.LONG, along = y / length;
        float far = Mth.sqrt(x * x + z * z);
        if (far > radius + LIFTS + LUMP || along >= 1)
            return null;
        float wide = radius * profile(along);
        // From its brow, round to either side
        float round = (float) Math.atan2(x, -z);
        float under = Mth.PI - Math.abs(round);
        float reach = throat(along);
        boolean throat = under < reach;
        float middle = middle(y);
        boolean seam = !throat && Math.abs(x - middle) < 1.01F || along < THROAT && Math.abs(under - reach) * Math.max(far, 1) < 1.25F;
        var kind = sepal(x, y, z, radius);

        if (radius >= GROOVED_FROM)
            wide += (throat ? THROAT_PROUD : kind == Kind.FIRST ? FIRST_PROUD : 0) * Math.min(1, (1 - along) * 6);

        float cut = 0;
        if (parted > 0 && !throat && along > SPLIT_FROM && (z < 0 || along > 0.7F))
        {
            // Widest over its face, running out to a point on its brow
            float opens = parted * SPLITS * Mth.sin(Mth.HALF_PI * Math.min(1, (along - SPLIT_FROM) / 0.4F));
            if (Math.abs(x - 1) < opens)
            {
                kind = Kind.SPLIT;
                cut = SPLIT;
            }
        }
        if (cut == 0 && seam)
        {
            kind = Kind.SEAM;
            cut = radius < GROOVED_FROM ? 0 : GROOVE;
        }
        if (cut > 0)
            wide = Math.min(wide, radius * profile((y + cut) / length)) - (along > 0.75F ? 0 : cut);
        else if (roll >= 0)
        {
            float to = Mth.lerp((float) roll / (ROLLS - 1), -2.7F, 2.7F);
            float aside = Math.abs(Mth.wrapDegrees((round - to) * Mth.RAD_TO_DEG)) * Mth.DEG_TO_RAD * wide, on = (along - 0.45F) * length;
            float spread = LIFTS_WIDE * radius;
            // It comes up from under it and goes back down there
            float lifts = LIFTS * Math.min(1, Math.min(roll + 1, ROLLS - roll) / 3F);
            wide += lifts * (float) Math.exp(-(aside * aside + on * on) / (2 * spread * spread));
        }
        return far <= wide ? kind : null;
    }
}
