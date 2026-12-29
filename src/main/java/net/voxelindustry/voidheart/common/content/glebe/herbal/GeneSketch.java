package net.voxelindustry.voidheart.common.content.glebe.herbal;

import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.BuiltInAllele;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.StrainSketch;
import net.voxelindustry.voidheart.common.content.glebe.WildStock;

/**
 * One gene drawn as the Herbal's pages show it. A habit or a spread is a plain strain with it; a feed, a yield or a temper a round bush, large enough to
 * show its colours, what it bears or what it does; a rivalry stands beside another strain and does to it what it does; a steadiness is a row of three, as
 * alike as it keeps them. Pure, and unit tested.
 */
public final class GeneSketch
{
    private static final int   SIZE  = StrainSketch.SIZE;
    private static final int[] OWN   = { 0xFF2C5230, 0xFF3F7038, 0xFF5E9648 };
    private static final int[] RIVAL = { 0xFF4A4A2E, 0xFF76744A, 0xFFA8A472 };
    private static final int[] GOLD  = { 0xFF5C4420, 0xFF9A7A34, 0xFFF4D670 };
    private static final int[] ROSE  = { 0xFF4E2230, 0xFF9A4A5C, 0xFFEF8A98 };
    private static final int   STONE = 0xFFB4ABBE;
    private static final int   BOND  = 0xFFE8A0B0;
    private static final int   HOOK  = 0xFFD8586A;

    /** The bush, from this row down: how many pixels in from either side each of its rows starts. */
    private static final int   BUSH_TOP    = 6;
    private static final int[] BUSH_INSET  = { 6, 4, 3, 2, 2, 2, 3, 5, 6 };
    /** Where a yield hangs in the bush, two pixels square. */
    private static final int[][] BORNE     = { { 4, 9 }, { 8, 7 }, { 11, 9 }, { 7, 11 } };

    private static final int VEIL_EDGE   = 0xFF6A5A86;
    private static final int VEIL_FILL   = 0xFF2C233C;
    private static final int VEIL_GROUND = 0xFF1C1626;

    private GeneSketch()
    {
    }

    /** ARGB per pixel, row by row; 0 is empty. */
    public static int[][] draw(Allele gene)
    {
        return switch (gene.locus)
        {
            case RIVALRY -> rivalry(gene.kind());
            case STEADINESS -> steadiness(gene.kind());
            case FEED -> bush(StrainSketch.bodyColours(gene));
            case YIELD -> bearing(StrainSketch.yieldColour(gene));
            case TEMPER -> tempered(gene);
            default -> StrainSketch.draw(WildStock.PLAIN.with(gene.locus, gene, true).with(gene.locus, gene, false));
        };
    }

    /** The dark shape of a sketch, for something not met yet: what it is can be guessed at, not read. */
    public static int[][] veil(int[][] sketch)
    {
        var pixels = new int[SIZE][SIZE];
        for (int y = 0; y < SIZE; y++)
            for (int x = 0; x < SIZE; x++)
                pixels[y][x] = switch (sketch[y][x])
                {
                    case 0 -> 0;
                    case StrainSketch.OUTLINE -> VEIL_EDGE;
                    case StrainSketch.GROUND -> VEIL_GROUND;
                    default -> VEIL_FILL;
                };
        return pixels;
    }

    private static int[][] bush(int[] body)
    {
        var pixels = leaves(body);
        StrainSketch.outline(pixels);
        return pixels;
    }

    /** The bush lit from over its left, a leaf here and there a tone off. */
    private static int[][] leaves(int[] body)
    {
        var pixels = ground();
        for (int row = 0; row < BUSH_INSET.length; row++)
            for (int x = BUSH_INSET[row]; x < SIZE - BUSH_INSET[row]; x++)
            {
                int tone = row + x / 3 + (x * 7 + row * 11) % 5 - 2;
                int colour = tone < 4 ? 2 : tone < 9 ? 1 : 0;
                // A feed's own trim on the leaves the light falls on, when its colours hold one
                if (body.length > 3 && (tone < 2 || tone < 9 && (x * 3 + row * 5) % 7 == 0))
                    colour = 3;
                pixels[BUSH_TOP + row][x] = body[colour];
            }
        return pixels;
    }

    private static int[][] bearing(int colour)
    {
        var pixels = leaves(OWN);
        if (colour != 0)
            for (var at : BORNE)
                for (int i = 0; i < 4; i++)
                    pixels[at[1] + i / 2][at[0] + i % 2] = colour;
        StrainSketch.outline(pixels);
        return pixels;
    }

    private static int[][] tempered(Allele temper)
    {
        if (temper == Allele.INERT)
            return bush(OWN);
        int colour = StrainSketch.temperColour(temper);
        if (temper.kind() == null)
            return bearing(colour);
        var pixels = leaves(OWN);
        switch (temper.kind())
        {
            // Spines out of it on every side
            case THORNED -> mark(pixels, colour, 1, 9, 0, 8, 14, 9, 15, 8, 4, 6, 3, 5, 11, 6, 12, 5, 7, 5, 7, 4, 1, 12, 14, 12, 6, 9, 10, 10);
            // A loop laid on the ground to either side
            case SNARING -> mark(pixels, colour, 5, 14, 4, 14, 3, 14, 2, 14, 1, 14, 0, 13, 0, 12, 1, 11, 2, 12, 10, 14, 11, 14, 12, 14, 13, 14, 14, 14, 15, 13, 15, 12,
                    14, 11, 13, 12);
            // Its breath rising off it
            case SOPORIFIC -> mark(pixels, colour, 7, 9, 8, 9, 9, 8, 7, 4, 8, 4, 9, 4, 10, 3, 10, 2, 11, 1, 12, 1, 13, 1);
            // A heart
            case NOURISHING -> mark(pixels, colour, 6, 8, 9, 8, 5, 9, 6, 9, 7, 9, 8, 9, 9, 9, 10, 9, 5, 10, 6, 10, 7, 10, 8, 10, 9, 10, 10, 10, 6, 11, 7, 11, 8, 11, 9,
                    11, 7, 12, 8, 12);
            // Jaws open across it
            case HUNGRY ->
            {
                for (int x = 3; x < SIZE - 3; x++)
                    for (int y = 9; y < 12; y++)
                        pixels[y][x] = y == 10 || x % 2 == y / 10 ? 0xFF3A0E1C : 0xFFF2E4D4;
                mark(pixels, colour, 4, 8, 6, 8, 8, 8, 10, 8, 5, 12, 7, 12, 9, 12, 11, 12);
            }
            default ->
            {
            }
        }
        StrainSketch.outline(pixels);
        return pixels;
    }

    /** Sets pixels given as x then y in turn. */
    private static void mark(int[][] pixels, int colour, int... at)
    {
        for (int i = 0; i < at.length; i += 2)
            pixels[at[i + 1]][at[i]] = colour;
    }

    private static int[][] rivalry(BuiltInAllele gene)
    {
        var pixels = ground();
        switch (gene)
        {
            case HOLDS ->
            {
                plant(pixels, 3, 7, OWN);
                plant(pixels, 12, 7, RIVAL);
                for (int y = SIZE - 7; y < SIZE - 1; y++)
                    pixels[y][7] = pixels[y][8] = (y + SIZE) % 3 == 0 ? RIVAL[1] : STONE;
            }
            case SYMBIONT ->
            {
                plant(pixels, 4, 7, OWN);
                plant(pixels, 11, 7, RIVAL);
                for (int x = 5; x <= 10; x++)
                    pixels[x == 5 || x == 10 ? 6 : 5][x] = BOND;
                pixels[SIZE - 4][7] = pixels[SIZE - 5][8] = BOND;
            }
            case OVERGROWS ->
            {
                plant(pixels, 12, 3, RIVAL);
                plant(pixels, 4, 11, OWN);
                for (int x = 5; x <= 13; x++)
                {
                    pixels[4 + (x > 10 ? 1 : 0)][x] = OWN[2];
                    pixels[5 + (x > 10 ? 1 : 0)][x] = OWN[1];
                }
            }
            case PARASITIC ->
            {
                plant(pixels, 11, 11, RIVAL);
                plant(pixels, 3, 5, OWN);
                for (int x = 4; x <= 10; x++)
                    pixels[SIZE - 6 - (x > 6 ? 1 : 0)][x] = HOOK;
                pixels[SIZE - 6][10] = HOOK;
            }
            case null, default ->
            {
                plant(pixels, 3, 3, OWN);
                plant(pixels, 10, 11, RIVAL);
                for (int x = 5; x <= 9; x++)
                    pixels[SIZE - 3][x] = RIVAL[x % 2 == 0 ? 2 : 1];
            }
        }
        StrainSketch.outline(pixels);
        return pixels;
    }

    private static int[][] steadiness(BuiltInAllele gene)
    {
        var pixels = ground();
        if (gene == BuiltInAllele.TEEMING)
        {
            // As many as there is ground for, no two of a height
            for (int i = 0; i < 5; i++)
                plant(pixels, 2 + 3 * i, 4 + i * 5 % 7, i % 2 == 0 ? OWN : i == 1 ? ROSE : GOLD);
            StrainSketch.outline(pixels);
            return pixels;
        }
        if (gene == BuiltInAllele.BARREN)
        {
            // Alone, with the ground bare to either side
            plant(pixels, 7, 9, ROSE);
            StrainSketch.outline(pixels);
            return pixels;
        }
        boolean wild = gene == BuiltInAllele.WILD;
        plant(pixels, 2, wild ? 9 : 6, wild ? GOLD : OWN);
        plant(pixels, 7, wild ? 4 : 6, OWN);
        plant(pixels, 13, 6, gene == BuiltInAllele.FIXED ? OWN : wild ? ROSE : GOLD);
        StrainSketch.outline(pixels);
        return pixels;
    }

    private static int[][] ground()
    {
        var pixels = new int[SIZE][SIZE];
        for (int x = 0; x < SIZE; x++)
            pixels[SIZE - 1][x] = StrainSketch.GROUND;
        return pixels;
    }

    /** A stem of this height with leaves in turn to either side and a pale tip. */
    private static void plant(int[][] pixels, int x, int height, int[] colours)
    {
        for (int up = 0; up < height; up++)
        {
            int y = SIZE - 2 - up;
            pixels[y][x] = up == height - 1 ? colours[2] : colours[1];
            int leaf = x + (up / 2 % 2 == 0 ? 1 : -1);
            if (up % 2 == 1 && leaf >= 0 && leaf < SIZE)
                pixels[y][leaf] = up > height / 2 ? colours[2] : colours[0];
        }
    }
}
