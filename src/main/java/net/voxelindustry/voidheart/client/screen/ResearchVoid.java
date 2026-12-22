package net.voxelindustry.voidheart.client.screen;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;

import java.io.IOException;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Bakes what the screen stands on: a slab of voidstone with a torn hole in it, and through the hole a dark that is only lit around what the player has reached.
 */
final class ResearchVoid
{
    record Light(double x, double y, double radius, double strength, int rgb)
    {
    }

    /**
     * The colours of the dark behind one face of the research.
     *
     * @param deep       the unlit dark
     * @param mid        the smoke at its thickest
     * @param smoke      how much of the way to mid the smoke goes
     * @param star       a star's colour, and how often a pixel is one
     * @param rays       how strongly streaks reach out from the middle of the map, 0 for none
     * @param rayRgb     the streaks' colour
     */
    record Tone(int deep, int mid, float smoke, int star, float starChance, float rays, int rayRgb)
    {
    }

    private static final Identifier STONE = Identifier.fromNamespaceAndPath(MODID, "textures/block/voidstone.png");

    /** How much darker the unlit void is at a point, from 0 to 1. */
    interface Shade
    {
        float at(int x, int y);
    }

    private static final float STONE_LIGHT     = 0.42F;
    static final int           LIP_COLOR       = 0xFF4A3860;
    static final int           LIP_SHADE_COLOR = 0xFF08050C;
    static final int           DEEP_COLOR      = 0xFF040208;
    private static final int   MID_COLOR       = 0xFF170E28;
    static final int           LIT_RGB         = 0x3A2858;
    private static final int   STAR_COLOR      = 0xFFB8A8D8;
    private static final float TEAR_DEPTH      = 11;
    static final float         INNER_SHADOW    = 14;
    private static final float STAR_CHANCE     = 0.0022F;
    private static final float SMOKE_SCALE     = 0.022F;
    private static final float LIGHT_EDGE      = 0.16F;
    private static final int   LIGHT_LEVELS    = 4;
    /** How faint a light may get before the baked dark stops adding it. */
    private static final double LIGHT_FLOOR    = 1 / 4096D;
    static final int           LIP_BRIGHT      = 0xFF7A62A8;
    private static final float STONE_SHADOW    = 12;
    /** How dark the floor of the hole gets, and how far above the bottom it is darkest. */
    private static final float FLOOR_SHADOW    = 0.8F;
    private static final int   FLOOR_DARKEST   = 12;
    /** How far flesh can eat into the stone and spill into the hole once it crusts the edge. */
    private static final float CRUST_STONE     = 9;
    private static final float CRUST_HOLE      = 7;

    /** The eye's face: smoke in the dark, stars here and there. */
    static final Tone EYE_TONE  = new Tone(DEEP_COLOR, MID_COLOR, 0.45F, STAR_COLOR, STAR_CHANCE, 0, 0);
    /** The star's face: a blacker dark with bruised smoke, few and colder stars, and streaks drawn in toward the star in the middle. */
    static final Tone STAR_TONE = new Tone(0xFF020104, 0xFF1C0722, 0.6F, 0xFFD6B0F0, 0.0011F, 0.5F, 0x4A1C78);
    /** How many streaks reach round the middle, how quickly they fade going out, and how far from the middle they start. */
    private static final float RAY_COUNT   = 9;
    private static final float RAY_FADE    = 260;
    private static final float RAY_HOLLOW  = 30;

    static final float[][] BAYER = {
            { 0 / 16F, 8 / 16F, 2 / 16F, 10 / 16F },
            { 12 / 16F, 4 / 16F, 14 / 16F, 6 / 16F },
            { 3 / 16F, 11 / 16F, 1 / 16F, 9 / 16F },
            { 15 / 16F, 7 / 16F, 13 / 16F, 5 / 16F }
    };

    private ResearchVoid()
    {
    }

    /**
     * The slab alone, with the hole left clear but for the shadow its torn edge casts, so that the map can be drawn under it and pan beneath its edge.
     * The floor of the hole darkens too, from floorTop down, so what is panned under the readouts sinks into the dark rather than fights them.
     */
    static void bakeSlab(Minecraft minecraft, Identifier target, int width, int height, int left, int right, int floorTop, boolean crusted, long seed)
    {
        var stone = readStone(minecraft);
        var image = new NativeImage(width, height, false);
        for (int y = 0; y < height; y++)
        {
            int edgeLeft = edgeLeft(y, left, seed);
            int edgeRight = edgeRight(y, right, seed);
            for (int x = 0; x < width; x++)
            {
                int crust = crusted ? crustAt(x, y, x < edgeLeft || x >= edgeRight ? Math.min(Math.abs(x - edgeLeft), Math.abs(x - edgeRight)) : -Math.min(x - edgeLeft, edgeRight - 1 - x), seed) : 0;
                if (crust != 0)
                    image.setPixel(x, y, crust);
                else if (x < edgeLeft || x >= edgeRight)
                    image.setPixel(x, y, stoneAt(stone, x, y, Math.min(Math.abs(x - edgeLeft), Math.abs(x - edgeRight)), seed));
                else
                {
                    float wall = Math.min(x - edgeLeft, edgeRight - 1 - x);
                    float shadow = wall < INNER_SHADOW ? (1 - wall / INNER_SHADOW) * 0.85F : 0;
                    float floor = Math.clamp((y - floorTop) / (float) Math.max(1, height - FLOOR_DARKEST - floorTop), 0, 1) * FLOOR_SHADOW;
                    shadow = Math.max(shadow, floor);
                    image.setPixel(x, y, ARGB.color((int) (shadow * 255), DEEP_COLOR));
                }
            }
        }
        if (stone != null)
            stone.close();
        upload(minecraft, target, image);
    }

    /**
     * The dark seen through the hole, painted in the map's own units so that it pans with the map: its smoke and stars stay where they are among the
     * researches, and its light stays around them.
     *
     * @param minX where the painted dark starts, in the map's units
     */
    static void bakeDepths(Minecraft minecraft, Identifier target, int minX, int minY, int width, int height, List<Light> lights, long seed)
    {
        bakeDepths(minecraft, target, minX, minY, width, height, lights, seed, EYE_TONE);
    }

    static void bakeDepths(Minecraft minecraft, Identifier target, int minX, int minY, int width, int height, List<Light> lights, long seed, Tone tone)
    {
        var image = new NativeImage(Math.max(1, width), Math.max(1, height), false);
        var pixels = depths(minX, minY, width, height, lights, seed, tone);
        for (int y = 0; y < height; y++)
        {
            for (int x = 0; x < width; x++)
                image.setPixel(x, y, pixels[y * width + x]);
        }
        upload(minecraft, target, image);
    }

    /**
     * The colours {@link #bakeDepths} paints, row by row. Each light is only summed over the box it still reaches, since the dark covers every place the map
     * can pan to and a research reached lights it: summing every light at every pixel grew with the player's progress until opening the screen stalled.
     */
    static int[] depths(int minX, int minY, int width, int height, List<Light> lights, long seed)
    {
        return depths(minX, minY, width, height, lights, seed, EYE_TONE);
    }

    static int[] depths(int minX, int minY, int width, int height, List<Light> lights, long seed, Tone tone)
    {
        int size = Math.max(0, width) * Math.max(0, height);
        var light = new float[size];
        var red = new float[size];
        var green = new float[size];
        var blue = new float[size];
        for (var source : lights)
        {
            double radiusSq = source.radius() * source.radius();
            if (source.strength() <= LIGHT_FLOOR || radiusSq <= 0)
                continue;
            // Past this the light adds less than the floor, far under a step of the light
            double reach = Math.sqrt(radiusSq * Math.log(source.strength() / LIGHT_FLOOR));
            int fromX = Math.max(0, (int) Math.floor(source.x() - reach) - minX);
            int toX = Math.min(width - 1, (int) Math.ceil(source.x() + reach) - minX);
            int fromY = Math.max(0, (int) Math.floor(source.y() - reach) - minY);
            int toY = Math.min(height - 1, (int) Math.ceil(source.y() + reach) - minY);
            if (fromX > toX || fromY > toY)
                continue;

            // The falloff splits into a factor across and one down, so each is worked out once per column and row
            var across = new float[toX - fromX + 1];
            for (int x = fromX; x <= toX; x++)
            {
                double dx = minX + x - source.x();
                across[x - fromX] = (float) Math.exp(-dx * dx / radiusSq);
            }
            int sourceRed = ARGB.red(source.rgb());
            int sourceGreen = ARGB.green(source.rgb());
            int sourceBlue = ARGB.blue(source.rgb());
            for (int y = fromY; y <= toY; y++)
            {
                double dy = minY + y - source.y();
                float down = (float) (source.strength() * Math.exp(-dy * dy / radiusSq));
                int row = y * width;
                for (int x = fromX; x <= toX; x++)
                {
                    float reached = down * across[x - fromX];
                    int at = row + x;
                    light[at] += reached;
                    red[at] += reached * sourceRed;
                    green[at] += reached * sourceGreen;
                    blue[at] += reached * sourceBlue;
                }
            }
        }

        var pixels = new int[size];
        for (int y = 0; y < height; y++)
        {
            for (int x = 0; x < width; x++)
            {
                int at = y * width + x;
                pixels[at] = voidAt(minX + x, minY + y, INNER_SHADOW, 0, light[at], red[at], green[at], blue[at], seed, tone);
            }
        }
        return pixels;
    }

    static NativeImage paint(Minecraft minecraft, int width, int height, int left, int right, List<Light> lights, long seed, Shade shade)
    {
        var stone = readStone(minecraft);
        var image = new NativeImage(width, height, false);

        for (int y = 0; y < height; y++)
        {
            int edgeLeft = edgeLeft(y, left, seed);
            int edgeRight = edgeRight(y, right, seed);
            for (int x = 0; x < width; x++)
            {
                int color;
                if (x < edgeLeft || x >= edgeRight)
                    color = stoneAt(stone, x, y, Math.min(Math.abs(x - edgeLeft), Math.abs(x - edgeRight)), seed);
                else
                {
                    float wall = Math.min(x - edgeLeft, edgeRight - 1 - x);
                    color = voidAt(x, y, wall, shade.at(x, y), lights, seed);
                }
                image.setPixel(x, y, color);
            }
        }

        if (stone != null)
            stone.close();
        return image;
    }

    /**
     * Flesh grown over the torn edge once Maw has come all the way through: lumps that eat a little into the stone and spill a little into the hole, thicker
     * in some places than others. Returns 0 where there is none.
     *
     * @param fromEdge how far into the stone, or negative how far into the hole
     */
    static int crustAt(int x, int y, int fromEdge, long seed)
    {
        float into = CRUST_STONE * (0.35F + 0.65F * smooth(y * 0.06F, 4.2F, seed + 77));
        float out = CRUST_HOLE * smooth(y * 0.09F, 8.8F, seed + 79);
        if (fromEdge > into || -fromEdge > out)
            return 0;
        if (fromEdge > into - 1.5F || -fromEdge > out - 1.5F)
            return MawFlesh.FLESH_DARK;
        int lumpY = Math.floorDiv(y, 5);
        int lumpX = Math.floorDiv(fromEdge + 20, 4);
        float speck = hash(x, y, seed + 81);
        if (speck < 0.1F)
            return MawFlesh.FLESH_SPECK;
        if (speck > 0.93F)
            return MawFlesh.FLESH_SHINE;
        // A seam between two lumps now and then, so the crust reads as heaped rather than striped
        if (Math.floorMod(y, 5) == 0 && hash(lumpX, lumpY, seed + 85) < 0.55F)
            return MawFlesh.FLESH_DARK;
        return MawFlesh.flesh((int) (hash(lumpX, lumpY, seed + 83) * 6));
    }

    static int edgeLeft(int y, int left, long seed)
    {
        return left + tear(y, seed);
    }

    static int edgeRight(int y, int right, long seed)
    {
        return right - tear(y, seed + 91);
    }

    static void upload(Minecraft minecraft, Identifier target, NativeImage image)
    {
        var textures = minecraft.getTextureManager();
        textures.release(target);
        var texture = new DynamicTexture(() -> "Research void", image);
        texture.upload();
        textures.register(target, texture);
    }

    static NativeImage readStone(Minecraft minecraft)
    {
        try (var stream = minecraft.getResourceManager().getResourceOrThrow(STONE).open())
        {
            return NativeImage.read(stream);
        }
        catch (IOException exception)
        {
            return null;
        }
    }

    private static int tear(int y, long seed)
    {
        return Math.round((smooth(y * 0.07F, 3.1F, seed) * 0.7F + smooth(y * 0.31F, 7.7F, seed) * 0.3F) * TEAR_DEPTH);
    }

    static int stoneAt(NativeImage stone, int x, int y, int fromEdge, long seed)
    {
        if (fromEdge <= 1)
            return hash(x, y, seed) > 0.72F ? LIP_BRIGHT : LIP_COLOR;
        if (fromEdge == 2)
            return LIP_SHADE_COLOR;
        if (stone == null)
            return 0xFF120D18;

        float shade = STONE_LIGHT * Math.min(1, 0.45F + 0.55F * fromEdge / STONE_SHADOW);
        int texel = stone.getPixel(x % stone.getWidth(), y % stone.getWidth());
        return ARGB.color(255,
                (int) (ARGB.red(texel) * shade),
                (int) (ARGB.green(texel) * shade),
                (int) (ARGB.blue(texel) * shade));
    }

    static int voidAt(int x, int y, float wall, float dark, List<Light> lights, long seed)
    {
        float light = 0;
        float red = 0;
        float green = 0;
        float blue = 0;
        for (var source : lights)
        {
            double dx = x - source.x();
            double dy = y - source.y();
            float reached = (float) (source.strength() * Math.exp(-(dx * dx + dy * dy) / (source.radius() * source.radius())));
            light += reached;
            red += reached * ARGB.red(source.rgb());
            green += reached * ARGB.green(source.rgb());
            blue += reached * ARGB.blue(source.rgb());
        }
        return voidAt(x, y, wall, dark, light, red, green, blue, seed);
    }

    /**
     * @param light how much light reaches the point
     * @param red   the light's red summed by how much each source gives, and likewise green and blue
     */
    static int voidAt(int x, int y, float wall, float dark, float light, float red, float green, float blue, long seed)
    {
        return voidAt(x, y, wall, dark, light, red, green, blue, seed, EYE_TONE);
    }

    static int voidAt(int x, int y, float wall, float dark, float light, float red, float green, float blue, long seed, Tone tone)
    {
        // A dither cell keyed to the map rather than the texture, so the light's steps do not shimmer as the map pans
        int cellX = Math.floorMod(x, 4);
        int cellY = Math.floorMod(y, 4);
        // Each island lights the dark in its own hue, and they mix where they meet
        int litColor = light > 0 ? ARGB.color(255, (int) (red / light), (int) (green / light), (int) (blue / light)) : 0xFF000000 | LIT_RGB;
        float streak = tone.rays() > 0 ? rayAt(x, y, seed) * tone.rays() : 0;
        // Stepped and dithered, so the light stops at an edge rather than fading into everything
        light = light < LIGHT_EDGE ? 0 : (float) Math.floor(Math.min(1, light) * LIGHT_LEVELS + BAYER[cellY][cellX]) / LIGHT_LEVELS;

        float warpX = smooth(x * SMOKE_SCALE, y * SMOKE_SCALE, seed) * 3;
        float smoke = smooth(x * SMOKE_SCALE * 1.7F + warpX, y * SMOKE_SCALE * 1.7F, seed + 17) * 0.65F
                + smooth(x * SMOKE_SCALE * 4.1F, y * SMOKE_SCALE * 4.1F + warpX, seed + 43) * 0.35F;

        int color = ARGB.srgbLerp(tone.smoke() * smoke + 0.1F, tone.deep(), tone.mid());
        if (dark > 0)
            color = ARGB.srgbLerp(dark, color, tone.deep());
        // Streaks are stepped like the light, so they read as lines of it rather than a haze
        if (streak > 0)
            color = ARGB.srgbLerp((float) Math.floor(streak * LIGHT_LEVELS + BAYER[cellY][cellX]) / LIGHT_LEVELS * (0.4F + 0.6F * smoke), color, 0xFF000000 | tone.rayRgb());
        color = ARGB.srgbLerp(light * (0.5F + 0.5F * smoke), color, litColor);

        if (hash(x, y, seed) < tone.starChance())
            color = ARGB.srgbLerp((light > 0 ? 0.55F : 0.14F) * (0.4F + hash(y, x, seed) * 0.6F), color, tone.star());

        if (wall < INNER_SHADOW)
            color = ARGB.srgbLerp((1 - wall / INNER_SHADOW) * 0.85F, color, tone.deep());
        return color;
    }

    /**
     * How strongly a streak reaching out from the middle of the map, at 0, 0, passes this point, from 0 to 1: thin wavering lines round the middle, fading
     * as they go out, none in a hollow round the middle itself.
     */
    static float rayAt(int x, int y, long seed)
    {
        double distance = Math.hypot(x, y);
        if (distance < RAY_HOLLOW)
            return 0;
        // Round the middle in turns, with a slow waver so no streak is ruled straight
        double turn = (Math.atan2(y, x) / (Math.PI * 2) + 0.5) * RAY_COUNT + smooth((float) (distance * 0.012), 5.3F, seed + 101) * 0.6F;
        float across = (float) Math.abs(turn - Math.floor(turn) - 0.5) * 2;
        float width = 0.05F + 0.08F * smooth((float) Math.floor(turn), 2.9F, seed + 103);
        float line = Math.max(0, 1 - (1 - across) / width);
        float fade = (float) Math.exp(-(distance - RAY_HOLLOW) / RAY_FADE);
        float rise = (float) Math.min(1, (distance - RAY_HOLLOW) / RAY_HOLLOW);
        return line * fade * rise;
    }

    static float hash(int x, int y, long seed)
    {
        long h = x * 73856093L ^ y * 19349663L ^ seed * 83492791L;
        h ^= h >>> 13;
        h *= 0x5BD1E995L;
        h ^= h >>> 15;
        return (h & 0xFFFFF) / (float) 0x100000;
    }

    /**
     * How far inside a torn hole in a slab a pixel is, or minus how far outside it. Each edge of the hole's rectangle wavers inward by up to
     * {@code tear} pixels.
     */
    static int tornHoleDepth(int x, int y, int left, int top, int width, int height, int tear, long seed)
    {
        int tornLeft = left + torn(y, tear, seed);
        int tornRight = left + width - torn(y, tear, seed + 91);
        int tornTop = top + torn(x, tear, seed + 17);
        int tornBottom = top + height - torn(x, tear, seed + 29);
        int inX = Math.min(x - tornLeft, tornRight - 1 - x);
        int inY = Math.min(y - tornTop, tornBottom - 1 - y);
        if (inX >= 0 && inY >= 0)
            return Math.min(inX, inY);
        return -Math.max(Math.max(-inX, 0), Math.max(-inY, 0));
    }

    private static int torn(int along, int tear, long seed)
    {
        return Math.round(smooth(along * 0.13F, 3.1F, seed) * tear);
    }

    static float smooth(float x, float y, long seed)
    {
        int cellX = (int) Math.floor(x);
        int cellY = (int) Math.floor(y);
        float tx = fade(x - cellX);
        float ty = fade(y - cellY);
        float top = hash(cellX, cellY, seed) * (1 - tx) + hash(cellX + 1, cellY, seed) * tx;
        float bottom = hash(cellX, cellY + 1, seed) * (1 - tx) + hash(cellX + 1, cellY + 1, seed) * tx;
        return top * (1 - ty) + bottom * ty;
    }

    private static float fade(float t)
    {
        return t * t * (3 - 2 * t);
    }
}
