package net.voxelindustry.voidheart.client.render.abysswell;

import net.voxelindustry.voidheart.common.content.abysswell.WellBalance;
import net.voxelindustry.voidheart.common.content.abysswell.WellMaze;
import net.voxelindustry.voidheart.common.content.abysswell.WellSearch.Phase;

import java.util.Arrays;

/**
 * What a well's mirror shows over the abyss, a pixel of the world to a pixel: the maze growing, the light walking it, the astras it leaves, the lines
 * that join them, and the mirror cracking along those and falling into a point. Pure, so it is unit tested and drawn by {@code WellPicturePreview}.
 * <p>
 * Every pixel is straight ARGB, its alpha what it hides of the abyss behind it; see {@code abyss_well.fsh}, which lays it a little way in.
 */
public final class WellPicture
{
    public static final int SIZE = WellMaze.GRID;

    private static final int WALL        = 0x625A80;
    private static final int WALL_FRESH  = 0x9A8FC4;
    private static final int WALL_ALPHA  = 112;
    /** How long a wall pixel shows fresh, and how long a wrong turn takes to dim, in shares of the search. */
    private static final float FRESH     = 0.012F;
    private static final float DIMMING   = 0.02F;
    private static final int TRAIL       = 0xB9B0E6;
    private static final int LIGHT       = 0xF1ECFF;
    private static final int TRAIL_ALPHA = 165;
    private static final int GIVEN_UP    = 34;
    /** How many steps behind the light its trail stays bright. */
    private static final int TAIL        = 16;
    private static final int ASTRA       = 0xFBF8FF;
    private static final int ASTRA_HALO  = 0xB9A4FF;
    private static final int LINE        = 0xCFC2FF;
    /** The mirror's own glass, seen in its shards, and the edges they catch light on. */
    private static final int GLASS       = 0x0B0A14;
    private static final int EDGE        = 0xA79CDC;
    /** How long the mirror cracks before its shards let go. */
    private static final float CRACKING  = 4;
    /** How far to either side of a line its cracks' seeds lie, and how far apart along it, in pixels. */
    private static final double SEED_OUT  = 2.6;
    private static final double SEED_EACH = 6;
    /** How many more seeds break up what lies far from every line. */
    private static final int   LOOSE_SEEDS = 14;

    /** How much smaller a shard is as it reaches the point, and how far it has turned, in radians. */
    private static final double SHRINK = 0.72;
    private static final double TURN   = 0.6;

    private final WellMaze maze;
    private final int[]    shardOf = new int[SIZE * SIZE];
    private final double[][] shards;
    private final int[]    pixels = new int[SIZE * SIZE];
    /** The mirror as it was held, with its cracks and without. */
    private final int[]    still  = new int[SIZE * SIZE];
    private final int[]    bare   = new int[SIZE * SIZE];

    public WellPicture(long seed)
    {
        this(seed, WellMaze.of(seed));
    }

    WellPicture(long seed, WellMaze maze)
    {
        this.maze = maze;
        this.shards = shards(seed);
    }

    public WellMaze maze()
    {
        return maze;
    }

    /** The pixels last painted, top row first. */
    public int[] pixels()
    {
        return pixels;
    }

    /**
     * Paints the mirror.
     *
     * @param share how much of the search is done
     * @param age   ticks since the phase began
     * @param time  ticks of the world, for what twinkles
     * @param power how brightly it burns, below 1 while starved
     */
    public int[] paint(Phase phase, float share, float age, float time, float power)
    {
        Arrays.fill(pixels, 0);
        switch (phase)
        {
            case SEARCHING ->
            {
                maze(share, 1);
                astras(share, time);
                dim(power);
            }
            case FOUND ->
            {
                float fade = Math.clamp(age / WellBalance.FADE_TICKS, 0, 1);
                maze(1, 1 - fade);
                lines(fade);
                astras(1, time);
            }
            case COLLAPSING -> collapse(age, time);
            case DARK -> point(Math.clamp(1 - age / WellBalance.DARK_TICKS * 0.4F, 0.6F, 1));
            default ->
            {
            }
        }
        return pixels;
    }

    private void maze(float share, float shown)
    {
        for (int y = 0; y < SIZE; y++)
        {
            for (int x = 0; x < SIZE; x++)
            {
                float since = share - maze.grown(x, y);
                if (maze.open(x, y) || since < 0)
                    continue;
                float fresh = 1 - Math.min(1, since / FRESH);
                int uneven = (x * 7 + y * 13 + (x ^ y) * 5) % 5 * 9;
                over(x, y, mix(WALL, WALL_FRESH, fresh), (WALL_ALPHA - uneven + 60 * fresh) * shown);
            }
        }
        var steps = maze.steps();
        int head = -1;
        while (head + 1 < steps.size() && steps.get(head + 1).when() <= share)
            head++;
        for (int index = 0; index <= head; index++)
        {
            var step = steps.get(index);
            float alpha = TRAIL_ALPHA;
            if (step.wrong() && share > step.left())
                alpha = Math.max(GIVEN_UP, TRAIL_ALPHA - (TRAIL_ALPHA - GIVEN_UP) * (share - step.left()) / DIMMING);
            float bright = Math.max(0, 1 - (head - index) / (float) TAIL);
            over(step.x(), step.y(), mix(TRAIL, LIGHT, bright * bright), (alpha + (255 - alpha) * bright) * shown);
        }
        if (head >= 0 && head < steps.size() - 1)
            glow(steps.get(head).x(), steps.get(head).y(), LIGHT, 70 * shown);
    }

    private void astras(float share, float time)
    {
        int index = 0;
        for (var astra : maze.astras())
        {
            index++;
            if (astra.when() > share)
                continue;
            // It flares as it kindles, then twinkles, no two together
            float flare = Math.max(0, 1 - (share - astra.when()) * WellBalance.SEARCH_TICKS / 16F);
            float twinkle = 0.85F + 0.15F * (float) Math.sin(time * 0.11 + index * 2.4);
            star(astra.x(), astra.y(), twinkle, flare);
        }
    }

    private void star(int x, int y, float twinkle, float flare)
    {
        glow(x, y, ASTRA_HALO, 90 * twinkle + 120 * flare);
        for (int side = 0; side < 4; side++)
        {
            int dx = side == 0 ? 1 : side == 1 ? -1 : 0;
            int dy = side == 2 ? 1 : side == 3 ? -1 : 0;
            over(x + dx, y + dy, mix(ASTRA_HALO, ASTRA, 0.6F), 235 * twinkle);
            over(x + 2 * dx, y + 2 * dy, ASTRA_HALO, 110 * twinkle + 140 * flare);
            if (flare > 0.3F)
                over(x + 3 * dx, y + 3 * dy, ASTRA_HALO, 200 * flare);
        }
        over(x, y, ASTRA, 255);
    }

    /** A soft round of light two pixels out. */
    private void glow(int x, int y, int color, float alpha)
    {
        for (int dy = -2; dy <= 2; dy++)
        {
            for (int dx = -2; dx <= 2; dx++)
            {
                int far = dx * dx + dy * dy;
                if (far > 0 && far <= 5)
                    over(x + dx, y + dy, color, alpha * (far == 1 ? 1 : far == 2 ? 0.6F : 0.3F));
            }
        }
    }

    /** The lines from astra to astra, drawn on in order as {@code drawn} goes from 0 to 1. */
    private void lines(float drawn)
    {
        var astras = maze.astras();
        float reach = drawn * (astras.size() - 1);
        for (int index = 0; index + 1 < astras.size(); index++)
        {
            float part = Math.clamp(reach - index, 0, 1);
            if (part <= 0)
                break;
            var a = astras.get(index);
            var b = astras.get(index + 1);
            int length = Math.max(Math.abs(b.x() - a.x()), Math.abs(b.y() - a.y()));
            for (int at = 0; at <= length * part; at++)
                over(Math.round(a.x() + (b.x() - a.x()) * at / (float) length), Math.round(a.y() + (b.y() - a.y()) * at / (float) length), LINE, 215);
        }
    }

    /** The shards' middles, laid in pairs to either side of each line so the cracks between them run along it. */
    private double[][] shards(long seed)
    {
        var random = new java.util.SplittableRandom(seed ^ 0x5AA2D5L);
        var middles = new java.util.ArrayList<double[]>();
        var astras = maze.astras();
        for (int index = 0; index + 1 < astras.size(); index++)
        {
            var a = astras.get(index);
            var b = astras.get(index + 1);
            double dx = b.x() - a.x(), dy = b.y() - a.y(), length = Math.hypot(dx, dy);
            dx /= length;
            dy /= length;
            int pairs = Math.max(1, (int) Math.round(length / SEED_EACH));
            for (int pair = 0; pair < pairs; pair++)
            {
                double along = length * (pair + 0.5) / pairs;
                middles.add(new double[] { a.x() + dx * along - dy * SEED_OUT, a.y() + dy * along + dx * SEED_OUT });
                middles.add(new double[] { a.x() + dx * along + dy * SEED_OUT, a.y() + dy * along - dx * SEED_OUT });
            }
        }
        for (int loose = 0; loose < LOOSE_SEEDS; loose++)
            middles.add(new double[] { random.nextDouble() * SIZE, random.nextDouble() * SIZE });
        for (int at = 0; at < shardOf.length; at++)
        {
            double best = Double.MAX_VALUE;
            for (int shard = 0; shard < middles.size(); shard++)
            {
                double far = Math.hypot(middles.get(shard)[0] - at % SIZE, middles.get(shard)[1] - at / SIZE);
                if (far < best)
                {
                    best = far;
                    shardOf[at] = shard;
                }
            }
        }
        return middles.toArray(double[][]::new);
    }

    int shardOf(int x, int y)
    {
        return shardOf[x + y * SIZE];
    }

    private boolean cracked(int x, int y)
    {
        int shard = shardOf(x, y);
        return x + 1 < SIZE && shardOf(x + 1, y) != shard || y + 1 < SIZE && shardOf(x, y + 1) != shard;
    }

    /** The mirror cracks from the first astra to the last, then its shards let go, the nearest the middle first, and are drawn in turning and shrinking. */
    private void collapse(float age, float time)
    {
        // The mirror as it was held, its glass now showing
        lines(1);
        astras(1, time);
        for (int at = 0; at < pixels.length; at++)
        {
            int x = at % SIZE;
            int y = SIZE - 1 - at / SIZE;
            int held = pixels[at];
            float alpha = (held >>> 24) / 255F;
            int glass = mix(GLASS, EDGE, 0.05F + shardOf(x, y) % 5 * 0.03F);
            int color = mix(glass, held & 0xFFFFFF, alpha);
            float cracks = Math.clamp(age / CRACKING * 1.4F - y / (float) SIZE * 0.4F, 0, 1);
            bare[at] = 0xFF000000 | color;
            if (cracked(x, y))
                color = mix(color, EDGE, cracks * 0.75F);
            still[at] = 0xFF000000 | color;
        }
        float falling = Math.max(0, age - CRACKING) / (WellBalance.COLLAPSE_TICKS - CRACKING);
        if (falling <= 0)
        {
            System.arraycopy(still, 0, pixels, 0, pixels.length);
            return;
        }
        Arrays.fill(pixels, 0);
        double middle = (SIZE - 1) / 2.0;
        for (int shard = 0; shard < shards.length; shard++)
        {
            double cx = shards[shard][0], cy = shards[shard][1];
            double far = Math.hypot(cx - middle, cy - middle) / (SIZE * 0.7);
            double gone = Math.clamp((falling - far * 0.35) / 0.65, 0, 1);
            gone *= gone;
            double size = 1 - gone * SHRINK;
            if (gone >= 0.97)
                continue;
            double turn = gone * (shard % 2 == 0 ? TURN : -TURN);
            double cos = Math.cos(turn), sin = Math.sin(turn);
            double atX = cx + (middle - cx) * gone, atY = cy + (middle - cy) * gone;
            int reach = (int) Math.ceil(12 * size) + 1;
            for (int y = Math.max(0, (int) atY - reach); y <= Math.min(SIZE - 1, (int) atY + reach); y++)
            {
                for (int x = Math.max(0, (int) atX - reach); x <= Math.min(SIZE - 1, (int) atX + reach); x++)
                {
                    int from = source(x - atX, y - atY, cx, cy, cos / size, sin / size, shard);
                    if (from < 0)
                        continue;
                    // Each shard catches light on its upper edges, worked out where it now lies so they stay a pixel wide
                    boolean edge = source(x + 1 - atX, y - atY, cx, cy, cos / size, sin / size, shard) < 0
                                   || source(x - atX, y + 1 - atY, cx, cy, cos / size, sin / size, shard) < 0;
                    pixels[x + (SIZE - 1 - y) * SIZE] = edge ? 0xFF000000 | mix(bare[from] & 0xFFFFFF, EDGE, 0.7F) : bare[from];
                }
            }
        }
        point(falling);
    }

    /** The pixel of the held mirror a shard shows this far from its middle, or -1 past its edge. */
    private int source(double dx, double dy, double cx, double cy, double cos, double sin, int shard)
    {
        int x = (int) Math.round(cx + dx * cos - dy * sin);
        int y = (int) Math.round(cy + dx * sin + dy * cos);
        return x < 0 || y < 0 || x >= SIZE || y >= SIZE || shardOf(x, y) != shard ? -1 : x + (SIZE - 1 - y) * SIZE;
    }

    /** The point everything is drawn into. */
    private void point(float bright)
    {
        int middle = SIZE / 2;
        glow(middle, middle, ASTRA_HALO, 200 * bright);
        over(middle, middle, ASTRA, 255 * bright);
    }

    private void dim(float power)
    {
        if (power >= 1)
            return;
        for (int at = 0; at < pixels.length; at++)
            pixels[at] = Math.round((pixels[at] >>> 24) * power) << 24 | pixels[at] & 0xFFFFFF;
    }

    /** Lays a colour over a pixel, y counted up from the bottom. */
    private void over(int x, int y, int color, float alpha)
    {
        if (x < 0 || y < 0 || x >= SIZE || y >= SIZE || alpha <= 0)
            return;
        int at = x + (SIZE - 1 - y) * SIZE;
        int under = pixels[at];
        float a = Math.min(1, alpha / 255);
        float b = (under >>> 24) / 255F * (1 - a);
        float sum = a + b;
        pixels[at] = Math.round(sum * 255) << 24 | mix(under & 0xFFFFFF, color, a / sum);
    }

    private static int mix(int from, int to, float share)
    {
        float s = Math.clamp(share, 0, 1);
        int r = Math.round((from >> 16 & 255) + ((to >> 16 & 255) - (from >> 16 & 255)) * s);
        int g = Math.round((from >> 8 & 255) + ((to >> 8 & 255) - (from >> 8 & 255)) * s);
        int b = Math.round((from & 255) + ((to & 255) - (from & 255)) * s);
        return r << 16 | g << 8 | b;
    }
}
