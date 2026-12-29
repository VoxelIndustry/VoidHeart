package net.voxelindustry.voidheart.client.render.overgrowth;

import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/**
 * What a petal of a Monstrance is painted with: a creature's own hide laid out in a narrow pointed leaf, dulled as something long worn, veined, and turning
 * crimson toward the heart. Three plants share one, a stretch each. Pure.
 */
final class PetalPaint
{
    /** How much of its own colour a hide loses, and how dark it goes. */
    private static final float DULLS = 0.3F, DARKENS = 0.98F;
    /** How dark a robe's hides go, and how much darker the palest of them. */
    private static final float WORN = 0.94F, PALE_WORN = 0.26F;
    private static final int   CRIMSON = 0xFF7A1830, EDGE = 0xFF34121C, WING_EDGE = 0xFF5A1426;
    /** How far along the crimson reaches, and in how many steps it goes. */
    private static final float REDDENS = 0.62F;
    private static final int   STEPS = 4;
    /** How far along it is widest, and how wide its foot is for that. */
    private static final float WIDEST = 0.38F, FOOT = 0.55F;
    private static final float VEIN = 0.74F, SIDE_VEIN = 0.88F;
    private static final int   VEINS_EVERY = 9;
    /** The largest piece of a hide worth looking for: more only holds more of its seams. */
    private static final int   PATCH_WIDE = 32, PATCH_TALL = 24;
    /** How far from grey a plant has to be not to be taken for one the world tints, and what it is tinted then. */
    private static final int   GREY = 12, LEAF = 0xFF77A04A;

    /** In how many steps a Barren graft takes its colour, from its foot to its tip, and how ragged the edge of what is gone is, for its length. */
    static final int           DULLED = 8;
    /** How wide a piece of an egg's shell is, in pixels, how much of a hide's looks is chalk on it, and how it is speckled. */
    static final int           SHELL = 32;
    private static final float CHALKY = 0.5F, SPECKLED = 0.9F, DAPPLED = 0.78F;
    private static final int   CHALK = 0xFFD2C6AC, SPECK = 0xFF4A3A36;
    private static final float RAGGED = 0.22F;

    /** The palest hide there is, a Suitor's wings before they take another's looks. */
    private static final int[] PALE = { 0xFFE9DFC6, 0xFFE0D4B8, 0xFFD6C8A8, 0xFFF0E8D4, 0xFFDCD0B4 };

    /** What is cut out of a hide. */
    enum Cut
    {
        /** A narrow point, red a long way up. */
        PETAL(WIDEST, FOOT, REDDENS, 0.92F),
        /** A Suitor's wing: round, red at its root alone. */
        WING(0.56F, 0.42F, 0.58F, 0.9F),
        /** A piece of a Nuncio's robe: broad and blunt, its hide seen nearly whole. */
        ROBE(0.72F, 0.62F, 0.16F, 0.5F),
        /** A petal of a daughter garden: broad as a houseleek's, coming to a short point, red at its foot. */
        SCALE(0.6F, 0.5F, 0.4F, 0.85F),
        /** An egg's shell, which has no outline of its own. */
        SHELL(0, 1, 0, 0);

        private final float widest, foot, reddens, reddest;

        Cut(float widest, float foot, float reddens, float reddest)
        {
            this.widest = widest;
            this.foot = foot;
            this.reddens = reddens;
            this.reddest = reddest;
        }

        /** Half as wide as it is a share of the way along, for its widest. */
        float profile(float along)
        {
            if (along < widest)
                return Mth.lerp(Mth.sin(along / widest * Mth.HALF_PI), foot, 1);
            float on = (along - widest) / (1 - widest);
            if (this == SCALE)
                return (float) Math.pow(Math.max(0, 1 - Math.pow(on, 1.7)), 0.85);
            return this == ROBE ? (float) Math.pow(Math.max(0, 1 - Math.pow(on, 2.2)), 0.7) : this == PETAL ? (float) Math.pow(Math.max(0, 1 - Math.pow(on, 1.35)), 0.8) : Mth.sqrt(Math.max(0, 1 - on * on));
        }
    }

    private PetalPaint()
    {
    }

    static int[][] pale()
    {
        var hide = new int[24][32];
        for (int y = 0; y < hide.length; y++)
            for (int x = 0; x < hide[y].length; x++)
                hide[y][x] = PALE[(int) (hash(x, y / 2, 11) * PALE.length)];
        return hide;
    }

    /**
     * The largest whole piece of a creature's skin, which is most often its flank.
     *
     * @param skin its texture, row by row
     */
    static int[][] hide(int[][] skin)
    {
        int tall = skin.length, wide = skin[0].length, best = 0;
        int top = 0, left = 0, rows = 0, columns = 0;
        var above = new int[wide];
        for (int y = 0; y < tall; y++)
        {
            for (int x = 0; x < wide; x++)
                above[x] = ARGB.alpha(skin[y][x]) > 200 ? above[x] + 1 : 0;
            for (int x = 0; x < wide; x++)
            {
                int high = Integer.MAX_VALUE;
                for (int from = x; from >= 0 && above[from] > 0; from--)
                {
                    high = Math.min(high, above[from]);
                    int across = x - from + 1, area = Math.min(across, PATCH_WIDE) * Math.min(high, PATCH_TALL);
                    if (area > best)
                    {
                        best = area;
                        rows = Math.min(high, PATCH_TALL);
                        columns = Math.min(across, PATCH_WIDE);
                        top = y - rows + 1;
                        left = from;
                    }
                }
            }
        }
        if (best == 0)
            return new int[][] { { CRIMSON } };
        var hide = new int[rows][columns];
        for (int y = 0; y < rows; y++)
            System.arraycopy(skin[top + y], left, hide[y], 0, columns);
        return hide;
    }

    /** Three plants' colours, a stretch each with ragged ends, out of whatever pixels their textures have. */
    static int[][] plants(List<int[][]> textures)
    {
        int stretch = 26, wide = 32;
        var hide = new int[stretch * textures.size()][wide];
        var colors = textures.stream().map(PetalPaint::colors).toList();
        for (int y = 0; y < hide.length; y++)
            for (int x = 0; x < wide; x++)
            {
                int whose = Math.clamp(Math.floorDiv(y + (int) ((hash(x / 2, y / 6, 3) - 0.5F) * 10), stretch), 0, textures.size() - 1);
                var of = colors.get(whose);
                hide[y][x] = of.get((int) (hash(x / 2, y / 3, whose) * of.size()));
            }
        return hide;
    }

    private static List<Integer> colors(int[][] texture)
    {
        var colors = new ArrayList<Integer>();
        boolean grey = true;
        for (var row : texture)
            for (int color : row)
                if (ARGB.alpha(color) > 200)
                {
                    colors.add(color);
                    int high = Math.max(ARGB.red(color), Math.max(ARGB.green(color), ARGB.blue(color))), low = Math.min(ARGB.red(color), Math.min(ARGB.green(color), ARGB.blue(color)));
                    grey &= high - low < GREY;
                }
        if (colors.isEmpty())
            return List.of(LEAF);
        if (grey)
            colors.replaceAll(color -> ARGB.multiply(color, LEAF));
        return colors;
    }

    /**
     * @param half   half as wide as the picture and the petal at its widest, in pixels
     * @param length how long it is, row 0 at its foot
     * @param seed   what sets this one apart
     * @param dull   how much of its colour is gone, up to {@link #DULLED}
     * @return row by row, clear around it
     */
    static int[][] paint(int[][] hide, Cut cut, int half, int length, int seed, int dull)
    {
        if (cut == Cut.SHELL)
            return shell(hide);
        var image = new int[length][half * 2];
        for (int y = 0; y < length; y++)
        {
            // Its outline goes in steps of two pixels, with a bite out of it here and there
            float along = (y / 2 * 2 + 1F) / length;
            for (int side = -1; side <= 1; side += 2)
            {
                int wide = Math.max(1, Math.round(half * cut.profile(along)) - (hash(y / 4, side, seed) > 0.82F && along > 0.3F ? 1 : 0));
                for (int out = 0; out < wide; out++)
                {
                    int x = side < 0 ? half - 1 - out : half + out;
                    image[y][x] = color(hide, cut, x, y, out, out == wide - 1 || y >= length - 1, along, seed, dull);
                }
            }
        }
        return image;
    }

    /** A hide gone to chalk, dappled and freckled as a bird's egg is. */
    private static int[][] shell(int[][] hide)
    {
        var image = new int[SHELL][SHELL];
        for (int y = 0; y < SHELL; y++)
            for (int x = 0; x < SHELL; x++)
            {
                int color = ARGB.linearLerp(CHALKY, ARGB.opaque(hide[mirrored(y, hide.length)][mirrored(x, hide[0].length)]), CHALK);
                if (hash(x / 2, y / 2, 71) > DAPPLED)
                    color = ARGB.scaleRGB(color, VEIN);
                image[y][x] = hash(x, y, 73) > SPECKLED ? ARGB.linearLerp(0.6F, color, SPECK) : color;
            }
        return image;
    }

    private static int color(int[][] hide, Cut cut, int x, int y, int out, boolean edge, float along, int seed, int dull)
    {
        int color = hide[mirrored(y + Math.floorMod(seed, 7), hide.length)][mirrored(x + Math.floorMod(seed / 7, 5), hide[0].length)];
        int grey = (ARGB.red(color) + ARGB.green(color) + ARGB.blue(color)) / 3;
        color = ARGB.scaleRGB(ARGB.opaque(ARGB.linearLerp(DULLS, color, ARGB.color(grey, grey, grey))), cut == Cut.ROBE ? WORN - PALE_WORN * grey / 255F : DARKENS);
        float red = 1 - along / cut.reddens + (hash(x / 2, y / 2, seed) - 0.5F) * 0.3F;
        color = ARGB.linearLerp(Math.clamp(Math.round(red * STEPS) / (float) STEPS, 0, cut.reddest), color, CRIMSON);
        if (dull > 0 && along + (hash(x / 2, y / 2, seed + 5) - 0.5F) * RAGGED < dull * (1 + RAGGED) / DULLED - RAGGED / 2)
            color = Dulling.grey(color);
        if (out == 0)
            color = ARGB.scaleRGB(color, VEIN);
        else if (Math.floorMod(y - out, VEINS_EVERY) == 0)
            color = ARGB.scaleRGB(color, SIDE_VEIN);
        return edge ? ARGB.linearLerp(0.72F, color, cut == Cut.WING ? WING_EDGE : EDGE) : color;
    }

    private static int mirrored(int at, int size)
    {
        int turn = Math.floorMod(at, size * 2);
        return turn < size ? turn : size * 2 - 1 - turn;
    }

    private static float hash(int x, int y, int salt)
    {
        int hashed = x * 374761393 + y * 668265263 + salt * 1274126177;
        hashed = (hashed ^ hashed >>> 13) * 1103515245;
        return ((hashed ^ hashed >>> 16) & 0xFFFF) / 65536F;
    }
}
