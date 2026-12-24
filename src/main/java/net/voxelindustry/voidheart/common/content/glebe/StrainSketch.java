package net.voxelindustry.voidheart.common.content.glebe;

import java.util.SplittableRandom;

/**
 * A strain drawn as a small plant, from its expressed genes alone: its habit gives the shape, its feed the green and its trim, its spread the reach of its shoots,
 * its yield the marks it ripens with and its temper its thorns or hooks. Each pixel is one of the screen's two-unit blocks, outlined dark. The same genome
 * always draws the same plant.
 */
public final class StrainSketch
{
    public static final int SIZE = 16;

    public static final int OUTLINE = 0xFF0C0610;
    public static final int GROUND  = 0xFF2A1F17;

    /** How many of a plant's colours are its greens, its trim after them. */
    private static final int GREENS = 3;

    private StrainSketch()
    {
    }

    /** A seed from the expressed alleles' names, which stay the same from run to run as enum hashes need not. */
    static long seed(Genome genome)
    {
        long seed = 17;
        for (var locus : Locus.values())
            seed = seed * 31 + genome.expressed(locus).name().hashCode();
        return seed;
    }

    /** ARGB per pixel, row by row; 0 is empty. */
    public static int[][] draw(Genome genome)
    {
        var pixels = new int[SIZE][SIZE];
        var random = new SplittableRandom(seed(genome));
        int[] body = bodyColours(genome.expressed(Locus.FEED));

        for (int x = 0; x < SIZE; x++)
            pixels[SIZE - 1][x] = GROUND;

        switch (genome.expressed(Locus.HABIT).kind())
        {
            case CARPET -> carpet(pixels, body, random);
            case CREEPER -> creeper(pixels, body, random);
            case STALK -> stalk(pixels, body, random, false);
            case CANOPY -> stalk(pixels, body, random, true);
            case ROOT -> root(pixels, body, random);
            default -> carpet(pixels, body, random);
        }
        shoots(pixels, body, genome.expressed(Locus.SPREAD), random);
        trim(pixels, body);
        temper(pixels, genome.expressed(Locus.TEMPER), random);
        ripen(pixels, genome.expressed(Locus.YIELD), random);
        outline(pixels);
        return pixels;
    }

    /** A plant's dark, middle and light green and the trim of its leaves, by what feeds it, as its leaves in the world are painted. */
    public static int[] bodyColours(Allele feed)
    {
        return switch (feed.kind())
        {
            case LIGHT -> new int[] { 0xFF3F6B2A, 0xFF5E9638, 0xFF8FBF55, 0xFFE8D66A };
            case WATER -> new int[] { 0xFF24512F, 0xFF367143, 0xFF5A9A62, 0xFF8FE0E6 };
            case DARK -> new int[] { 0xFF1F3F22, 0xFF316033, 0xFF4C8048, 0xFFA884D2 };
            case LEY -> new int[] { 0xFF2A6A28, 0xFF3F9039, 0xFF6DB858, 0xFF7CF5DC };
            case VOID -> new int[] { 0xFF13231B, 0xFF1F382B, 0xFF2F5040, 0xFFA868F6 };
            case SEEP -> new int[] { 0xFF3A4420, 0xFF566329, 0xFF77863A, 0xFFC23A46 };
            case CARRION -> new int[] { 0xFF55592F, 0xFF7C7F48, 0xFFA3A468, 0xFFE6DCC0 };
            case BLOOD -> new int[] { 0xFF1B3A24, 0xFF2A5633, 0xFF40784A, 0xFFB0243A };
            default -> new int[] { 0xFF2C5230, 0xFF3F7038, 0xFF5E9648, 0xFF8FBF60 };
        };
    }

    private static void set(int[][] pixels, int x, int y, int colour)
    {
        if (x >= 0 && x < SIZE && y >= 0 && y < SIZE)
            pixels[y][x] = colour;
    }

    private static int shade(int[] body, double light)
    {
        return body[Math.clamp((int) (light * GREENS), 0, GREENS - 1)];
    }

    /** Trims every other of the plant's light leaves with nothing over them, and a few under those, so its green still tells its shape. */
    private static void trim(int[][] pixels, int[] body)
    {
        for (int x = 0; x < SIZE; x++)
        {
            int top = topOf(pixels, x);
            for (int y = top; y < SIZE - 1; y++)
                if (pixels[y][x] == body[2] && (y == top ? x % 2 == 0 : (x * 5 + y * 3) % 7 == 0))
                    pixels[y][x] = body[GREENS];
        }
    }

    private static void carpet(int[][] pixels, int[] body, SplittableRandom random)
    {
        for (int x = 2; x < SIZE - 2; x++)
        {
            int height = 2 + random.nextInt(3) - (x < 4 || x > SIZE - 5 ? 1 : 0);
            for (int dy = 1; dy <= height; dy++)
                set(pixels, x, SIZE - 1 - dy, shade(body, dy / (double) (height + 1) + random.nextDouble() * 0.3));
        }
    }

    private static void creeper(int[][] pixels, int[] body, SplittableRandom random)
    {
        for (int vine = 0; vine < 3; vine++)
        {
            int x = 3 + vine * 4 + random.nextInt(2);
            int top = 2 + random.nextInt(5);
            for (int y = SIZE - 2; y >= top; y--)
            {
                int sway = (y + vine) % 4 < 2 ? 0 : 1;
                set(pixels, x + sway, y, shade(body, 0.4 + random.nextDouble() * 0.5));
                if (random.nextInt(4) == 0)
                    set(pixels, x + sway + (random.nextBoolean() ? 1 : -1), y, body[2]);
            }
        }
    }

    private static void stalk(int[][] pixels, int[] body, SplittableRandom random, boolean canopy)
    {
        int x = SIZE / 2 - 1;
        int top = canopy ? 5 : 2;
        for (int y = SIZE - 2; y >= top; y--)
        {
            set(pixels, x, y, body[1]);
            set(pixels, x + 1, y, body[0]);
        }
        if (canopy)
        {
            for (int y = 1; y <= 5; y++)
            {
                int half = Math.min(7, 2 + y + random.nextInt(2));
                for (int dx = -half; dx <= half; dx++)
                    set(pixels, x + dx, y, shade(body, 0.3 + (5 - y) * 0.12 + random.nextDouble() * 0.2));
            }
        }
        else
        {
            // A leaf two pixels long to either side in turn, dipping at its tip
            for (int y = 3; y < SIZE - 3; y += 3)
            {
                set(pixels, x + (y % 2 == 0 ? -1 : 2), y, body[1]);
                set(pixels, x + (y % 2 == 0 ? -2 : 3), y, body[2]);
            }
        }
    }

    private static void root(int[][] pixels, int[] body, SplittableRandom random)
    {
        for (int x = 0; x < SIZE; x++)
            for (int y = SIZE - 5; y < SIZE; y++)
                set(pixels, x, y, GROUND);
        int cx = SIZE / 2;
        for (int y = SIZE - 4; y < SIZE; y++)
            for (int x = cx - 3; x <= cx + 2; x++)
                if (Math.abs(x - cx + 0.5) + Math.abs(y - (SIZE - 2)) * 1.2 < 3.6)
                    set(pixels, x, y, shade(body, 0.3 + random.nextDouble() * 0.6));
        for (int y = SIZE - 5; y >= SIZE - 9; y--)
            set(pixels, cx, y, body[1]);
        set(pixels, cx - 1, SIZE - 9, body[2]);
        set(pixels, cx + 1, SIZE - 10, body[2]);
    }

    private static void shoots(int[][] pixels, int[] body, Allele spread, SplittableRandom random)
    {
        switch (spread.kind())
        {
            case RUNNER ->
            {
                for (int x = 0; x < 3; x++)
                {
                    set(pixels, x, SIZE - 2, body[1]);
                    set(pixels, SIZE - 1 - x, SIZE - 2, body[1]);
                }
            }
            case SPORE ->
            {
                for (int i = 0; i < 5; i++)
                    set(pixels, 1 + random.nextInt(SIZE - 2), 1 + random.nextInt(5), body[2]);
            }
            case RHIZOME ->
            {
                for (int x = 1; x < SIZE - 1; x++)
                    if (x % 3 != 0)
                        set(pixels, x, SIZE - 1, body[0]);
            }
            case BUD ->
            {
                for (int i = 0; i < 3; i++)
                {
                    int x = 3 + random.nextInt(SIZE - 6);
                    int y = topOf(pixels, x) - 1;
                    set(pixels, x, y, body[2]);
                }
            }
            default ->
            {
            }
        }
    }

    /** The colour a temper marks a strain with, in its sketch and in its spore cloud; an Inert strain's spores are pale. */
    public static int temperColour(Allele temper)
    {
        return switch (temper.kind())
        {
            case THORNED -> 0xFFE6DCC8;
            case SNARING -> 0xFFB47E34;
            case SOPORIFIC -> 0xFF96A4EE;
            case NOURISHING -> 0xFFF2A0B6;
            case HUNGRY -> 0xFFDC4A60;
            case null, default -> temper.brought() != null ? temper.brought().opaque() : 0xFFD0C8A8;
        };
    }

    private static void temper(int[][] pixels, Allele temper, SplittableRandom random)
    {
        if (temper == Allele.INERT)
            return;
        int mark = temperColour(temper);
        for (int i = 0; i < 4; i++)
        {
            int x = 2 + random.nextInt(SIZE - 4);
            int y = topOf(pixels, x);
            if (y < SIZE - 1)
                set(pixels, x + (random.nextBoolean() ? 1 : -1), y, mark);
        }
    }

    /** The colour a yield marks a ripe strain with, or 0 for one that gives nothing. */
    public static int yieldColour(Allele yield)
    {
        return switch (yield.kind())
        {
            case GLOW -> 0xFFF4F0C0;
            case FRUIT -> 0xFFE6A050;
            case SAP -> 0xFFC8A040;
            case ESSENCE -> 0xFF73D1DF;
            case SHADE -> 0xFF060408;
            case SPORES -> 0xFFD0C8A8;
            case ARMED -> 0xFFC8485A;
            case null, default -> yield.brought() != null ? yield.brought().opaque() : 0;
        };
    }

    private static void ripen(int[][] pixels, Allele yield, SplittableRandom random)
    {
        int mark = yieldColour(yield);
        if (mark == 0)
            return;
        for (int i = 0; i < 4; i++)
        {
            int x = 2 + random.nextInt(SIZE - 4);
            int y = topOf(pixels, x);
            if (y < SIZE - 1)
                set(pixels, x, y, mark);
        }
    }

    /** The highest drawn row of a column, or the ground's if it is bare. */
    private static int topOf(int[][] pixels, int x)
    {
        for (int y = 0; y < SIZE - 1; y++)
            if (pixels[y][x] != 0)
                return y;
        return SIZE - 1;
    }

    /** Runs a dark line round whatever is drawn, the ground aside. */
    public static void outline(int[][] pixels)
    {
        var copy = new int[SIZE][];
        for (int y = 0; y < SIZE; y++)
            copy[y] = pixels[y].clone();
        for (int y = 0; y < SIZE; y++)
            for (int x = 0; x < SIZE; x++)
            {
                if (copy[y][x] != 0)
                    continue;
                boolean edge = y + 1 < SIZE && copy[y + 1][x] != 0 && copy[y + 1][x] != GROUND
                        || y > 0 && copy[y - 1][x] != 0 || x > 0 && copy[y][x - 1] != 0 && copy[y][x - 1] != GROUND
                        || x + 1 < SIZE && copy[y][x + 1] != 0 && copy[y][x + 1] != GROUND;
                if (edge)
                    pixels[y][x] = OUTLINE;
            }
    }
}
