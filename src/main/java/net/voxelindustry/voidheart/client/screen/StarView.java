package net.voxelindustry.voidheart.client.screen;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.ARGB;

import java.util.ArrayList;
import java.util.List;

/**
 * What stands in the eye's place on the star's face: a cold violet star, its rays breathing slowly, and in its light a crown gathering, dark against the
 * core. The crown forms pixel by pixel as the star's face is studied, band first and its points and jewels last, the pixels still to come drawn as a faint
 * flicker with motes drifting in to them, so how far it has come is seen rather than read.
 * <p>
 * Drawn in whole pixels from a few dozen fills a frame: the core as rows of concentric bands, the glow as a handful of stacked rectangles, the rays as
 * tapering runs and the crown from a small mask.
 */
final class StarView
{
    static final int CORE_RADIUS = 11;

    // The core, from its white heart out to its rim
    private static final int[] CORE_BANDS  = { 4, 7, 9, CORE_RADIUS };
    private static final int[] CORE_COLORS = { 0xFFF6EEFF, 0xFFD9BCFF, 0xFFA97CEF, 0xFF6A36BE };
    /** The rim flares this much further while the star is startled. */
    private static final int   FLARE_REACH = 2;

    private static final int   RAY_RGB        = 0xC7A2F6;
    /** How far the rays reach from the middle across and up, at rest and with the repository full. */
    private static final int   RAY_ACROSS     = 24;
    private static final int   RAY_UP         = 17;
    private static final int   RAY_DIAGONAL   = 12;
    private static final float RAY_EMPTY      = 0.7F;
    private static final int   RAY_BASE_ALPHA = 220;
    private static final long  RAY_BREATH     = 3400;
    private static final float RAY_BREATH_DEPTH = 0.14F;

    // The glow, stacked rectangles under everything, a little stronger while an insight waits to be refined
    private static final int   GLOW_RGB      = 0x8E5BE0;
    private static final int   GLOW_LAYERS   = 6;
    private static final int   GLOW_ALPHA    = 16;
    private static final int   GLOW_READY    = 10;
    private static final long  GLOW_BREATH   = 2600;
    private static final int   GLOW_ACROSS   = 30;
    private static final int   GLOW_UP       = 20;

    // The crown, a silhouette in the core with pale jewels, its pixels still to form only flickering
    private static final String[] CROWN = {
            "o.....o.....o",
            "#.....#.....#",
            "##...###...##",
            "###.#####.###",
            "#############",
            "#o##o###o##o#",
            "#############"
    };
    /** When each row of the crown forms, the band first, then the points rising, the jewels last. */
    private static final float[] ROW_FORMS = { 0.84F, 0.66F, 0.52F, 0.36F, 0.04F, 0.16F, 0.04F };
    private static final float   ROW_SPREAD    = 0.14F;
    private static final int     CROWN_RGB     = 0x1A0A2A;
    private static final int     JEWEL_RGB     = 0xF6E2FF;
    private static final int     GHOST_ALPHA   = 96;
    private static final int     GHOST_FLICKER = 56;
    private static final long    GHOST_PERIOD  = 900;
    private static final long    JEWEL_TWINKLE = 1300;

    // Motes gathering into what is still to form
    private static final int     MOTES        = 8;
    private static final long    MOTE_MILLIS  = 1700;
    private static final float   MOTE_REACH   = 15;
    private static final int     MOTE_RGB     = 0xE6CCFF;

    /** The light the star throws on the dark behind it: a wide violet and a nearer, brighter one. In the map's units, as the dark is painted. */
    static final int    LIGHT_WIDE_RGB = 0x4A1C78;
    static final int    LIGHT_NEAR_RGB = 0x7A44C8;

    void addLight(List<ResearchVoid.Light> lights, double reach)
    {
        lights.add(new ResearchVoid.Light(0, 0, reach * 1.25, 0.9, LIGHT_WIDE_RGB));
        lights.add(new ResearchVoid.Light(0, 0, reach * 0.45, 0.7, LIGHT_NEAR_RGB));
    }

    /**
     * @param fullness how full the repository is, which lengthens the rays as it opens the eye
     * @param ready    whether an insight can be refined, which makes the glow breathe
     * @param startle  how startled it is now, from 0 to 1, which flares the rim and the rays
     * @param crown    how far the crown has formed, from 0 to 1
     */
    void extract(GuiGraphicsExtractor graphics, int x, int y, float fullness, boolean ready, float startle, float crown, long now)
    {
        extractGlow(graphics, x, y, ready, now);
        extractRays(graphics, x, y, fullness, startle, now);
        extractCore(graphics, x, y, startle);
        extractCrown(graphics, x, y, crown, now);
    }

    private static void extractGlow(GuiGraphicsExtractor graphics, int x, int y, boolean ready, long now)
    {
        float breath = ready ? 0.5F + 0.5F * (float) Math.sin(now * Math.PI * 2 / GLOW_BREATH) : 0;
        int color = ARGB.color((int) (GLOW_ALPHA + GLOW_READY * breath), GLOW_RGB);
        for (int layer = 1; layer <= GLOW_LAYERS; layer++)
        {
            int across = GLOW_ACROSS * layer / GLOW_LAYERS;
            int up = GLOW_UP * layer / GLOW_LAYERS;
            // A cross of two rectangles each layer, so the glow steps out in a soft diamond rather than a box
            graphics.fill(x - across, y - up / 2, x + across + 1, y + up / 2 + 1, color);
            graphics.fill(x - across / 2, y - up, x + across / 2 + 1, y + up + 1, color);
        }
    }

    private static void extractRays(GuiGraphicsExtractor graphics, int x, int y, float fullness, float startle, long now)
    {
        float breath = (float) Math.sin(now * Math.PI * 2 / RAY_BREATH);
        float open = (RAY_EMPTY + (1 - RAY_EMPTY) * fullness) * (1 + startle * 0.35F);
        int across = Math.round(RAY_ACROSS * open * (1 + RAY_BREATH_DEPTH * breath));
        int up = Math.round(RAY_UP * open * (1 + RAY_BREATH_DEPTH * breath));
        // The diagonals breathe against the others, so the star never pulses as one
        int diagonal = Math.round(RAY_DIAGONAL * open * (1 - RAY_BREATH_DEPTH * breath));

        for (int side = -1; side <= 1; side += 2)
        {
            ray(graphics, x, y, side, 0, across);
            ray(graphics, x, y, 0, side, up);
        }
        for (int sx = -1; sx <= 1; sx += 2)
        {
            for (int sy = -1; sy <= 1; sy += 2)
            {
                for (int step = CORE_RADIUS * 2 / 3; step <= diagonal; step++)
                {
                    float fade = 1 - (step - CORE_RADIUS * 2 / 3F) / Math.max(1, diagonal - CORE_RADIUS * 2 / 3F + 1);
                    int px = x + sx * step;
                    int py = y + sy * step;
                    graphics.fill(px, py, px + 1, py + 1, ARGB.color((int) (RAY_BASE_ALPHA * 0.8F * fade), RAY_RGB));
                }
            }
        }
    }

    /** A ray out along one axis: three pixels wide where it leaves the core, one wide beyond, thinning to nothing at its tip. */
    private static void ray(GuiGraphicsExtractor graphics, int x, int y, int dx, int dy, int length)
    {
        int wide = CORE_RADIUS + 3;
        for (int step = CORE_RADIUS - 2; step <= length; step++)
        {
            float fade = 1 - (step - (CORE_RADIUS - 2F)) / Math.max(1, length - CORE_RADIUS + 3F);
            int color = ARGB.color((int) (RAY_BASE_ALPHA * fade * fade), RAY_RGB);
            int px = x + dx * step;
            int py = y + dy * step;
            if (step <= wide)
                graphics.fill(px - Math.abs(dy), py - Math.abs(dx), px + Math.abs(dy) + 1, py + Math.abs(dx) + 1, color);
            else
                graphics.fill(px, py, px + 1, py + 1, color);
        }
    }

    /** Rows of concentric bands, each row one fill per band and side, so the circle steps cleanly in whole pixels. */
    private static void extractCore(GuiGraphicsExtractor graphics, int x, int y, float startle)
    {
        int flare = Math.round(startle * FLARE_REACH);
        for (int band = CORE_BANDS.length - 1; band >= 0; band--)
        {
            int radius = CORE_BANDS[band] + (band == CORE_BANDS.length - 1 ? flare : 0);
            for (int row = -radius; row <= radius; row++)
            {
                int half = (int) Math.floor(Math.sqrt(radius * radius - row * row + radius * 0.8));
                graphics.fill(x - half, y + row, x + half + 1, y + row + 1, CORE_COLORS[band]);
            }
        }
    }

    private static void extractCrown(GuiGraphicsExtractor graphics, int x, int y, float crown, long now)
    {
        int width = CROWN[0].length();
        int left = x - width / 2;
        int top = y - CROWN.length / 2 - 1;
        var unformed = new ArrayList<int[]>();
        for (int row = 0; row < CROWN.length; row++)
        {
            for (int column = 0; column < width; column++)
            {
                char cell = CROWN[row].charAt(column);
                if (cell == '.')
                    continue;
                int px = left + column;
                int py = top + row;
                boolean jewel = cell == 'o';
                if (formedAt(row, column) <= crown)
                {
                    int color = jewel ? ARGB.color(twinkle(row, column, now), JEWEL_RGB) : 0xFF000000 | CROWN_RGB;
                    graphics.fill(px, py, px + 1, py + 1, color);
                    continue;
                }
                unformed.add(new int[] { px, py });
                // Still to form: only a flicker of where it will be
                float flicker = 0.5F + 0.5F * (float) Math.sin(now * Math.PI * 2 / GHOST_PERIOD + row * 1.7 + column * 2.3);
                graphics.fill(px, py, px + 1, py + 1, ARGB.color((int) (GHOST_ALPHA + GHOST_FLICKER * flicker), CROWN_RGB));
            }
        }
        extractMotes(graphics, unformed, now);
    }

    /** When a pixel of the crown forms, from 0 to 1, by its row and a little at random so a row fills unevenly. */
    static float formedAt(int row, int column)
    {
        return ROW_FORMS[row] + ROW_SPREAD * ResearchVoid.hash(column, row, 0x5EA1L);
    }

    private static int twinkle(int row, int column, long now)
    {
        return (int) (170 + 85 * (0.5F + 0.5F * Math.sin(now * Math.PI * 2 / JEWEL_TWINKLE + row * 2.1 + column)));
    }

    /** Motes spiralling in to the pixels still to form, each fading in as it arrives. */
    private static void extractMotes(GuiGraphicsExtractor graphics, List<int[]> unformed, long now)
    {
        if (unformed.isEmpty())
            return;
        for (int mote = 0; mote < MOTES; mote++)
        {
            long cycle = (now + mote * MOTE_MILLIS / MOTES) / MOTE_MILLIS;
            float along = ((now + mote * MOTE_MILLIS / MOTES) % MOTE_MILLIS) / (float) MOTE_MILLIS;
            var target = unformed.get((int) (ResearchVoid.hash((int) cycle, mote, 0x6C0FL) * unformed.size()));
            double angle = ResearchVoid.hash(mote, (int) cycle, 0x6C11L) * Math.PI * 2 + along * 2.4;
            float reach = MOTE_REACH * (1 - along);
            int px = (int) Math.round(target[0] + Math.cos(angle) * reach);
            int py = (int) Math.round(target[1] + Math.sin(angle) * reach * 0.7);
            graphics.fill(px, py, px + 1, py + 1, ARGB.color((int) (210 * along), MOTE_RGB));
        }
    }
}
