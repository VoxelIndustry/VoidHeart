package net.voxelindustry.voidheart.client.render.star;

import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/**
 * The thread of essence a sluice pours into a star: out of the lip under it, a little round the star and down onto it, two strands wound loosely together with
 * clots running along them, the thicker the more is poured, down to one strand for a trickle. Made of cubes of whole pixels on the mouth's own grid. Pure, so it is unit tested.
 * <p>
 * It grows out of its sluice, and once nothing more comes lets go from the sluice on, so what is left still falls into the star.
 *
 * @param from where it starts and ends, as shares of the way from the lip to the star
 */
public record FeedingThread(float from, float to)
{
    static final FeedingThread NONE = new FeedingThread(1, 1);

    public static final int GROWS   = 18;
    public static final int LETS_GO = 14;

    /** Pixels to a block. */
    public static final int PIXELS = 16;

    // Where it runs, in blocks: out of the lip at the hole's edge, and onto the star so far round from its sluice and so high up it
    private static final float HOLE        = 2.5F;
    private static final float LIP_DEEP    = 0.28F;
    private static final float LANDS_ROUND = 1.3F;
    private static final float LANDS_HIGH  = 0.5F;
    private static final float BENDS_AT    = 0.3F;
    private static final float BENDS_ROUND = 0.75F;

    // Its strands: how many beads to each, how far they stand off its middle in pixels at the lip and at the star, and how they wind
    private static final int   BEADS       = 80;
    private static final int   STRANDS     = 2;
    private static final float WINDS_WIDE  = 2.6F;
    private static final float WINDS_CLOSE = 0.9F;
    private static final float WINDINGS    = 1.8F;
    /** Ticks to a turn of its winding and to a clot's following the last, both whole in a day. */
    private static final int   WIND_TICKS  = 40;
    private static final int   CLOT_TICKS  = 16;
    private static final float CLOTS       = 2.5F;
    private static final float CLOT_SHARE  = 0.16F;
    // By how wide it runs: the pixels across each strand and its clots, how far they stand off their middle beside the usual, and the specks it throws
    private static final int[][] THICK      = { { 1, 0 }, { 1, 1 }, { 2, 1 }, { 3, 2 } };
    private static final int[][] CLOT_THICK = { { 2, 0 }, { 2, 2 }, { 3, 2 }, { 4, 3 } };
    private static final float[] STANDS_OFF = { 0.6F, 1, 1.3F, 1.9F };
    private static final int[]   SPECKS     = { 5, 9, 12, 16 };

    // Where it lands, specks of it thrown about
    private static final int   SPECK_TICKS  = 4;
    private static final float SPECK_SPREAD = 5;

    /** How brightly a bead shows: the plain strand, the deeper one wound with it, and a clot. */
    public enum Shade
    {
        PLAIN,
        DEEP,
        CLOT
    }

    /** A cube of it: its lowest corner in pixels from the middle of the mouth's glass, and its side. */
    public record Bead(int x, int y, int z, int side, Shade shade)
    {
    }

    /**
     * How wide it runs, see {@link net.voxelindustry.voidheart.common.content.star.nursery.SluiceFlow}. A change starts at the sluice and runs down it.
     *
     * @param before how wide it still is past where the change has come to
     * @param come   where that is, as a share of the way from the lip to the star
     */
    public record Girth(int before, int now, float come)
    {
        public static Girth of(int width)
        {
            return new Girth(width, width, 1);
        }

        public static Girth changing(int before, int now, double age)
        {
            return new Girth(before, now, (float) Math.clamp(age / GROWS, 0, 1));
        }

        public boolean changing()
        {
            return come < 1;
        }

        /** The place in the tables of what it is at a share of the way. */
        private int at(float share)
        {
            return Math.clamp(share <= come ? now : before, 1, THICK.length) - 1;
        }
    }

    public static FeedingThread growing(double age)
    {
        return new FeedingThread(0, (float) Math.clamp(age / GROWS, 0, 1));
    }

    /** @param reached how far it had come when nothing more did */
    public static FeedingThread lettingGo(double age, float reached)
    {
        float from = (float) Math.clamp(age / LETS_GO, 0, 1);
        return from >= reached ? NONE : new FeedingThread(from, reached);
    }

    public boolean stands()
    {
        return from < to;
    }

    /**
     * What of it there is to draw.
     *
     * @param corner which sluice it comes from, see {@link net.voxelindustry.voidheart.common.content.star.nursery.NurseryLayout#corner}
     * @param radius the star's, in blocks
     * @param middle how high the star's middle hangs from the glass, below 0
     */
    public List<Bead> beads(int corner, float radius, float middle, double time, Girth girth)
    {
        var beads = new ArrayList<Bead>();
        if (!stands())
            return beads;
        float round = corner * Mth.HALF_PI + Mth.HALF_PI / 2;
        // Clear of the star by a pixel, or its own pixels would hide the last of it
        float land = radius + 1F / PIXELS;
        float level = Mth.sqrt(1 - LANDS_HIGH * LANDS_HIGH) * land;
        var start = around(round, HOLE, -LIP_DEEP);
        var bend = around(round + BENDS_ROUND, Mth.lerp(BENDS_AT, HOLE, level), -LIP_DEEP);
        var end = around(round + LANDS_ROUND, level, middle + LANDS_HIGH * land);
        float turn = (float) (time % WIND_TICKS / WIND_TICKS), run = (float) (time % CLOT_TICKS / CLOT_TICKS);
        for (int strand = 0; strand < STRANDS; strand++)
        {
            Bead last = null;
            for (int bead = 0; bead < BEADS; bead++)
            {
                float share = bead / (BEADS - 1F);
                if (share < from || share > to)
                    continue;
                int wide = girth.at(share);
                if (THICK[wide][strand] == 0)
                {
                    last = null;
                    continue;
                }
                boolean clot = Mth.positiveModulo(share * CLOTS - run + strand * 0.5F, 1) < CLOT_SHARE;
                float wound = (share * WINDINGS - turn + strand / (float) STRANDS) * Mth.TWO_PI;
                float off = Mth.lerp(share, WINDS_WIDE, WINDS_CLOSE) * STANDS_OFF[wide] / PIXELS;
                float x = curve(start[0], bend[0], end[0], share), y = curve(start[1], bend[1], end[1], share), z = curve(start[2], bend[2], end[2], share);
                // It runs mostly level, so its strands wind up and across that
                float away = Math.max(1.0E-3F, Mth.sqrt(x * x + z * z));
                x += -z / away * Mth.cos(wound) * off;
                z += x / away * Mth.cos(wound) * off;
                y += Mth.sin(wound) * off;
                int side = (clot ? CLOT_THICK : THICK)[wide][strand];
                var made = bead(x, Math.min(y, -1F / PIXELS - side / 2F / PIXELS), z, side, clot ? Shade.CLOT : strand == 0 ? Shade.PLAIN : Shade.DEEP);
                if (!made.equals(last))
                    beads.add(made);
                last = made;
            }
        }
        if (to >= 1)
            specks(beads, SPECKS[girth.at(1)], corner, end, middle, land, (long) (time / SPECK_TICKS));
        return beads;
    }

    private static void specks(List<Bead> beads, int specks, int corner, float[] end, float middle, float land, long beat)
    {
        for (int speck = 0; speck < specks; speck++)
        {
            // Off where it lands, brought back onto the star
            var at = new float[3];
            for (int axis = 0; axis < 3; axis++)
                at[axis] = end[axis] - (axis == 1 ? middle : 0) + (chance(speck, beat, corner * 3 + axis) * 2 - 1) * SPECK_SPREAD / PIXELS;
            float scale = land / Math.max(1.0E-3F, Mth.sqrt(at[0] * at[0] + at[1] * at[1] + at[2] * at[2]));
            beads.add(bead(at[0] * scale, at[1] * scale + middle, at[2] * scale, 1, speck % 3 == 0 ? Shade.CLOT : Shade.PLAIN));
        }
    }

    private static Bead bead(float x, float y, float z, int side, Shade shade)
    {
        float half = side / 2F;
        return new Bead(Math.round(x * PIXELS - half), Math.round(y * PIXELS - half), Math.round(z * PIXELS - half), side, shade);
    }

    private static float[] around(float angle, float out, float high)
    {
        return new float[] { Mth.cos(angle) * out, high, Mth.sin(angle) * out };
    }

    private static float curve(float start, float bend, float end, float share)
    {
        float left = 1 - share;
        return left * left * start + 2 * left * share * bend + share * share * end;
    }

    private static float chance(int which, long seed, int salt)
    {
        long mixed = (which * 0x9E3779B97F4A7C15L ^ seed * 0xC2B2AE3D27D4EB4FL) + salt * 0x165667B19E3779F9L;
        mixed = (mixed ^ mixed >>> 31) * 0xBF58476D1CE4E5B9L;
        return (mixed >>> 40) / (float) (1 << 24);
    }
}
