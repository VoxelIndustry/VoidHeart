package net.voxelindustry.voidheart.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.voxelindustry.voidheart.common.content.research.Astra;

/**
 * A constellation's astra on the star's face, drawn in whole pixels as the star itself is, in the body of its constellation ({@link AstraForm}). Whatever its
 * body, it fills as the next breakthrough is worked, the insights fed and not yet worked ride its orbit as teal motes, the one being worked drawn in as it is
 * eaten, and the breakthroughs held hang under it as jewels. How hot it burns shows in what it throws off, its colour and its sparks, never as a figure.
 */
final class AstraView
{
    /** The square the astra takes on the map, above its constellation's name. */
    static final int SIZE      = 41;
    /** Where its star sits in that square, from the top. */
    static final int CORE_DROP = 16;
    /** How far from the middle of its star a click or the cursor finds it. */
    static final int REACH     = 15;

    private static final int OUTLINE_RGB = 0x0E0814;
    private static final int HOT_RGB     = 0xFFF4E6;
    private static final int FLAME_RGB   = 0xFFC46A;

    // How long a whirl takes to turn by one arm, faster as it burns
    private static final long[] WHIRL_PERIOD = { 7000, 2600, 900 };

    // The orbit: a dotted ring turning slowly, which the motes ride
    private static final int   ORBIT_DOTS   = 20;
    // A marching orbit's dots go three abreast with a gap after them
    private static final int   MARCH_DOTS   = 32;
    private static final int   MARCH_RANK   = 4;
    private static final int   ORBIT_ALPHA  = 80;
    // Teal and breathing while a click would feed it, as anything the player can act on is
    private static final int   FEED_ALPHA   = 130;
    private static final int   FEED_BREATH  = 80;
    private static final long  FEED_PERIOD  = 2600;
    private static final long  ORBIT_PERIOD = 24000;

    // What it throws out past its body, none while cold, longer and breathing faster as it burns
    private static final int[]  RAY_LENGTH = { 0, 7, 11 };
    private static final long[] RAY_BREATH = { 3200, 1700, 800 };
    private static final int    RAY_ALPHA  = 210;

    // The halo it throws on the dark round it
    private static final int[] HALO_REACH = { 6, 10, 14 };
    private static final int[] HALO_ALPHA = { 12, 22, 32 };

    // Insights fed and not yet worked, riding the orbit
    private static final int   MOTES_SHOWN = 8;
    private static final long  MOTE_PERIOD = 6400;

    // Breakthroughs held, hanging under the orbit: a row of jewels, and past a handful one jewel and the count
    private static final int JEWELS_SHOWN = 5;
    private static final int JEWEL_ROW    = 18;
    private static final int JEWEL_STEP   = 6;

    // Sparks thrown while ablaze
    private static final int  SPARKS       = 7;
    private static final long SPARK_MILLIS = 900;
    private static final int  SPARK_START  = 5;
    private static final int  SPARK_REACH  = 10;

    // The flash of a breakthrough made, and the brightening of a feed
    static final         long FLARE_MILLIS = 700;
    static final         long FEED_MILLIS  = 260;
    private static final int  FLARE_REACH  = 14;

    private AstraView()
    {
    }

    /**
     * @param form     the body its constellation gives it
     * @param x        the middle of the astra's body
     * @param y        likewise
     * @param rgb      its constellation's colour
     * @param flareAge how long ago it last made a breakthrough, in milliseconds, or -1
     * @param feedAge  how long ago it was last fed, in milliseconds, or -1
     * @param canFeed  whether a click would feed it
     */
    static void extract(GuiGraphicsExtractor graphics, Font font, AstraForm form, int x, int y, Astra astra, int rgb, long flareAge, long feedAge, boolean canFeed, long now)
    {
        int burn = astra.burn().ordinal();
        float flare = flareAge >= 0 && flareAge < FLARE_MILLIS ? 1 - flareAge / (float) FLARE_MILLIS : 0;
        float fed = feedAge >= 0 && feedAge < FEED_MILLIS ? 1 - feedAge / (float) FEED_MILLIS : 0;
        // It warms toward white as it burns, so a blazing astra of any constellation reads as hot
        int lit = ARGB.srgbLerp(burn * 0.25F + flare * 0.4F, 0xFF000000 | rgb, 0xFF000000 | HOT_RGB) & 0xFFFFFF;

        extractHalo(graphics, x, y, burn, lit, fed + flare);
        // What passes behind the body is drawn before it, on an orbit seen from the side
        extractOrbit(graphics, form, x, y, rgb, astra.working(), canFeed, true, now);
        extractMotes(graphics, form, x, y, astra, true, now);
        var shape = form.shape(now % WHIRL_PERIOD[burn] / (double) WHIRL_PERIOD[burn]);
        extractThrown(graphics, form, shape, x, y, burn, lit, flare, now);
        if (astra.burn() == Astra.Burn.ABLAZE)
            extractSparks(graphics, form, x, y, lit, now);
        // The body's fill shows only how far the next breakthrough is, in the constellation's own colour: how hot it burns is told round it
        extractBody(graphics, shape, x, y, (float) astra.progress(), rgb, fed + flare);
        if (form == AstraForm.HORNED && burn > 0)
            extractEyes(graphics, x, y, burn, now);
        extractOrbit(graphics, form, x, y, rgb, astra.working(), canFeed, false, now);
        extractMotes(graphics, form, x, y, astra, false, now);
        extractJewels(graphics, font, x, y, astra.held(), rgb, flare);
        if (flare > 0)
            extractFlare(graphics, x, y, flare, lit);
    }

    private static void extractHalo(GuiGraphicsExtractor graphics, int x, int y, int burn, int rgb, float bright)
    {
        int reach = HALO_REACH[burn];
        int color = ARGB.color((int) Math.min(90, HALO_ALPHA[burn] * (1 + bright)), rgb);
        // Stacked discs, so the light thickens toward the middle in whole-pixel steps
        for (int radius = reach; radius > 0; radius -= 4)
        {
            for (int row = -radius; row <= radius; row++)
            {
                int half = (int) Math.floor(Math.sqrt(radius * radius - row * row + 0.5));
                graphics.fill(x - half, y + row, x + half + 1, y + row + 1, color);
            }
        }
    }

    /** A dotted path, brighter while it has insights to work, so even a cold astra reads as a vessel to fill. */
    private static void extractOrbit(GuiGraphicsExtractor graphics, AstraForm form, int x, int y, int rgb, boolean working, boolean canFeed, boolean behind, long now)
    {
        double turn = now % ORBIT_PERIOD / (double) ORBIT_PERIOD;
        float breath = 0.5F + 0.5F * (float) Math.sin(now * Math.PI * 2 / FEED_PERIOD);
        int color = canFeed ? ARGB.color(FEED_ALPHA + Math.round(FEED_BREATH * breath), ResearchScreen.FRONTIER_RGB)
                : ARGB.color(working ? ORBIT_ALPHA + 40 : ORBIT_ALPHA, rgb);
        boolean marching = form == AstraForm.HORNED;
        int dots = marching ? MARCH_DOTS : ORBIT_DOTS;
        for (int dot = 0; dot < dots; dot++)
        {
            double at = turn + dot / (double) dots;
            if (marching && dot % MARCH_RANK == MARCH_RANK - 1 || form.behind(at) != behind)
                continue;
            double[] place = form.orbit(at);
            int px = x + (int) Math.round(place[0]);
            int py = y + (int) Math.round(place[1]);
            graphics.fill(px, py, px + 1, py + 1, color);
        }
    }

    /** What the body throws off as it burns, nothing while cold. */
    private static void extractThrown(GuiGraphicsExtractor graphics, AstraForm form, AstraForm.Shape shape, int x, int y, int burn, int rgb, float flare, long now)
    {
        float breath = 0.5F + 0.5F * (float) Math.sin(now * Math.PI * 2 / RAY_BREATH[burn]);
        int length = Math.round(RAY_LENGTH[burn] + breath * burn * 2 + flare * 5);
        if (length <= 0)
            return;
        // Never down: what it holds hangs below it, where it would run through the jewels
        switch (form)
        {
            case STAR ->
            {
                ray(graphics, x - AstraForm.BODY_REACH, y, -1, 0, length, RAY_ALPHA, rgb);
                ray(graphics, x + AstraForm.BODY_REACH, y, 1, 0, length, RAY_ALPHA, rgb);
                ray(graphics, x, y - AstraForm.BODY_REACH, 0, -1, length, RAY_ALPHA, rgb);
            }
            case WHIRL ->
            {
                for (int[] cell : shape.thrown())
                {
                    float past = (float) Math.sqrt(cell[0] * cell[0] + cell[1] * cell[1]) - AstraForm.BODY_REACH;
                    float fade = 1 - past / length;
                    if (fade > 0)
                        graphics.fill(x + cell[0], y + cell[1], x + cell[0] + 1, y + cell[1] + 1, ARGB.color((int) (RAY_ALPHA * fade), rgb));
                }
            }
            case HORNED ->
            {
                // A tongue of flame on each horn, leaning out, its tip licking to and fro
                for (int[] horn : AstraForm.HORNS)
                {
                    int out = Integer.signum(horn[0]);
                    int height = Math.max(2, length * 2 / 3);
                    for (int step = 0; step < height; step++)
                    {
                        float up = step / (float) height;
                        int lick = (int) Math.round(Math.sin(now / 90D + horn[0] + step * 0.9) * up * 1.4);
                        int wide = up < 0.4F + burn * 0.1F ? 2 : 1;
                        int px = x + horn[0] - (out > 0 ? 1 : 0) + lick;
                        int py = y + horn[1] - step;
                        graphics.fill(px, py, px + wide, py + 1, ARGB.color((int) (255 * (1 - up * 0.6F)), ARGB.srgbLerp(up, 0xFF000000 | FLAME_RGB, 0xFF000000 | rgb) & 0xFFFFFF));
                    }
                }
            }
            case RISEN ->
            {
                // A shaft up from its tip, wider and flanked as it burns harder
                ray(graphics, x, y - AstraForm.TIP, 0, -1, length, RAY_ALPHA, rgb);
                for (int beside = 1; beside <= burn; beside++)
                {
                    ray(graphics, x - beside, y - AstraForm.TIP + beside, 0, -1, length - beside * 2, RAY_ALPHA / (beside + 1), rgb);
                    ray(graphics, x + beside, y - AstraForm.TIP + beside, 0, -1, length - beside * 2, RAY_ALPHA / (beside + 1), rgb);
                }
            }
        }
    }

    /** From past a point outward, thinning to nothing. */
    private static void ray(GuiGraphicsExtractor graphics, int x, int y, int dx, int dy, int length, int alpha, int rgb)
    {
        for (int step = 1; step <= length; step++)
        {
            float fade = 1 - (step - 1) / (float) length;
            int px = x + dx * step;
            int py = y + dy * step;
            graphics.fill(px, py, px + 1, py + 1, ARGB.color((int) (alpha * fade), rgb));
        }
    }

    private static void extractEyes(GuiGraphicsExtractor graphics, int x, int y, int burn, long now)
    {
        float breath = 0.5F + 0.5F * (float) Math.sin(now * Math.PI * 2 / RAY_BREATH[burn]);
        // Solid, so the dark round the head never greys them: ember while kindled, near white ablaze
        int color = 0xFF000000 | ARGB.srgbLerp(0.35F * breath, 0xFF000000 | (burn == 1 ? FLAME_RGB : HOT_RGB), 0xFF000000 | (burn == 1 ? HOT_RGB : FLAME_RGB)) & 0xFFFFFF;
        for (int[] eye : AstraForm.EYES)
            graphics.fill(x + eye[0], y + eye[1], x + eye[0] + 1, y + eye[1] + 1, color);
    }

    private static void extractSparks(GuiGraphicsExtractor graphics, AstraForm form, int x, int y, int rgb, long now)
    {
        for (int spark = 0; spark < SPARKS; spark++)
        {
            long phase = now + spark * SPARK_MILLIS / SPARKS;
            float age = (phase % SPARK_MILLIS) / (float) SPARK_MILLIS;
            // Each flight leaves at its own angle, drawn from which flight it is, so the sparks never fall into a pattern
            long flight = phase / SPARK_MILLIS * 31 + spark * 7;
            double spread = ((flight * 2654435761L) >>> 8) % 1000 / 1000D - 0.5;
            double dx;
            double dy;
            switch (form)
            {
                // Flung off the arms the way they turn
                case WHIRL ->
                {
                    double angle = -Math.PI / 2 + spread * Math.PI * 1.4 + age * 1.2;
                    dx = Math.cos(angle) * (AstraForm.BODY_REACH + age * SPARK_REACH / 2);
                    dy = Math.sin(angle) * (AstraForm.BODY_REACH + age * SPARK_REACH / 2);
                }
                // Embers off the horns
                case HORNED ->
                {
                    int[] horn = AstraForm.HORNS[spark % 2];
                    dx = horn[0] + spread * 8 * age;
                    dy = horn[1] - age * SPARK_REACH;
                }
                // Straight up beside the shaft
                case RISEN ->
                {
                    dx = spread * 14;
                    dy = -SPARK_START - age * SPARK_REACH * 1.4;
                }
                default ->
                {
                    double angle = -Math.PI / 2 + spread * Math.PI * 1.4;
                    dx = Math.cos(angle) * (SPARK_START + age * SPARK_REACH);
                    dy = Math.sin(angle) * (SPARK_START + age * SPARK_REACH);
                }
            }
            int px = x + (int) Math.round(dx);
            int py = y + (int) Math.round(dy);
            int size = age < 0.3F ? 2 : 1;
            graphics.fill(px, py, px + size, py + size, ARGB.color((int) (240 * (1 - age)), rgb));
        }
    }

    /** The body outlined in the dark, its pixels lit in their order as far as the next breakthrough is worked. */
    private static void extractBody(GuiGraphicsExtractor graphics, AstraForm.Shape shape, int x, int y, float progress, int rgb, float bright)
    {
        for (int[] cell : shape.outline())
            graphics.fill(x + cell[0], y + cell[1], x + cell[0] + 1, y + cell[1] + 1, 0xFF000000 | OUTLINE_RGB);

        int[][] cells = shape.cells();
        int filled = Math.round(progress * cells.length);
        int glow = 0xFF000000 | ARGB.srgbLerp(Math.min(1, 0.2F + bright * 0.5F), 0xFF000000 | rgb, 0xFFFFFFFF) & 0xFFFFFF;
        // Solid, so an insight drawn in under the body is hidden by what is still unlit of it too
        int empty = 0xFF000000 | ARGB.srgbLerp(0.55F, 0xFF000000 | rgb, 0xFF000000 | OUTLINE_RGB) & 0xFFFFFF;
        for (int i = 0; i < cells.length; i++)
        {
            int[] cell = cells[i];
            graphics.fill(x + cell[0], y + cell[1], x + cell[0] + 1, y + cell[1] + 1, i < filled ? glow : empty);
        }
        for (int[] cell : shape.heart())
            graphics.fill(x + cell[0], y + cell[1], x + cell[0] + 1, y + cell[1] + 1, glow);
    }

    /** The insight being worked is drawn in from the orbit toward the body as it is eaten; the rest wait their turn on the orbit. */
    private static void extractMotes(GuiGraphicsExtractor graphics, AstraForm form, int x, int y, Astra astra, boolean behind, long now)
    {
        if (!astra.working())
            return;
        int waiting = (int) Math.ceil(astra.fed() - 1E-6);
        int shown = Math.min(MOTES_SHOWN, waiting);
        // What is left of the insight being worked, from 1 as it starts to 0 as it is gone
        double eaten = astra.fed() - Math.floor(astra.fed() - 1E-6);
        double spin = now % MOTE_PERIOD / (double) MOTE_PERIOD;
        for (int mote = 0; mote < shown; mote++)
        {
            double at = spin + mote / (double) shown;
            // The one being worked is drawn in under the body, never across its face
            if ((mote == 0 || form.behind(at)) != behind)
                continue;
            double[] place = form.orbit(at);
            double out = mote == 0 ? 0.25 + 0.75 * eaten : 1;
            int px = x + (int) Math.round(place[0] * out);
            int py = y + (int) Math.round(place[1] * out);
            graphics.fill(px - 1, py - 1, px + 1, py + 1, 0xFF000000 | ResearchScreen.FRONTIER_RGB);
            if (mote == 0)
                graphics.fill(px - 1, py - 1, px, py, 0xFFFFFFFF);
        }
    }

    /** Diamonds in a row under the orbit, one for each breakthrough held, the newest popping in; past a handful, one diamond and the count. */
    private static void extractJewels(GuiGraphicsExtractor graphics, Font font, int x, int y, int held, int rgb, float flare)
    {
        if (held <= 0)
            return;
        int row = y + JEWEL_ROW;
        if (held > JEWELS_SHOWN)
        {
            var count = Component.literal("×" + held);
            int width = 7 + font.width(count);
            int left = x - width / 2;
            jewel(graphics, left + 2, row, rgb, flare);
            graphics.text(font, count, left + 7, row - 3, 0xFF000000 | ARGB.srgbLerp(0.35F, 0xFF000000 | rgb, 0xFFFFFFFF), true);
            return;
        }
        int left = x - (held - 1) * JEWEL_STEP / 2;
        for (int jewel = 0; jewel < held; jewel++)
            jewel(graphics, left + jewel * JEWEL_STEP, row, rgb, jewel == held - 1 ? flare : 0);
    }

    private static void jewel(GuiGraphicsExtractor graphics, int x, int y, int rgb, float flare)
    {
        int jy = y - Math.round(flare * 3);
        if (flare > 0)
        {
            // The newest is struck white and thrown a ring of its own as it hangs itself up
            int ring = ARGB.color((int) (200 * flare), 0xFFFFFF);
            int r = 5 + Math.round((1 - flare) * 3);
            graphics.fill(x - r, jy, x + r + 1, jy + 1, ring);
            graphics.fill(x, jy - r, x + 1, jy + r + 1, ring);
            rgb = ARGB.srgbLerp(flare * 0.7F, 0xFF000000 | rgb, 0xFFFFFFFF) & 0xFFFFFF;
        }
        int bright = 0xFF000000 | ARGB.srgbLerp(0.3F, 0xFF000000 | rgb, 0xFFFFFFFF) & 0xFFFFFF;
        int deep = 0xFF000000 | ARGB.srgbLerp(0.35F, 0xFF000000 | rgb, 0xFF000000 | OUTLINE_RGB) & 0xFFFFFF;
        graphics.fill(x - 1, jy - 3, x + 2, jy + 4, 0xFF000000 | OUTLINE_RGB);
        graphics.fill(x - 2, jy - 2, x + 3, jy + 3, 0xFF000000 | OUTLINE_RGB);
        graphics.fill(x - 3, jy - 1, x + 4, jy + 2, 0xFF000000 | OUTLINE_RGB);
        graphics.fill(x, jy - 2, x + 1, jy + 3, bright);
        graphics.fill(x - 1, jy - 1, x + 2, jy + 2, bright);
        graphics.fill(x - 2, jy, x + 3, jy + 1, bright);
        // Shaded on its lower right, glinting on its upper left
        graphics.fill(x + 1, jy, x + 3, jy + 1, deep);
        graphics.fill(x, jy + 1, x + 2, jy + 2, deep);
        graphics.fill(x, jy + 2, x + 1, jy + 3, deep);
        graphics.fill(x - 1, jy - 1, x, jy, 0xFFFFFFFF);
    }

    /** A ring thrown out from the body as a breakthrough is made. */
    private static void extractFlare(GuiGraphicsExtractor graphics, int x, int y, float flare, int rgb)
    {
        int radius = Math.round(SPARK_START + (1 - flare) * FLARE_REACH);
        int color = ARGB.color((int) (230 * flare), rgb);
        int dots = 8 + radius * 4;
        for (int dot = 0; dot < dots; dot++)
        {
            double angle = dot * Math.PI * 2 / dots;
            int px = x + (int) Math.round(Math.cos(angle) * radius);
            int py = y + (int) Math.round(Math.sin(angle) * radius);
            graphics.fill(px, py, px + 1, py + 1, color);
        }
    }
}
