package net.voxelindustry.voidheart.common.invasion;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The tentacle a calling breach lowers, as a chain of chunky segments from its root in the sky tear to its tip, seeded from the breach so every client
 * builds the same one: each a block-edged cube of the rapture's meat, a little wider or narrower and set a little off the line than the last, tapering
 * from the root to the tip, with bone spurs jutting from some and knots swelling others. And how it sways: in two slow waves out of step, more toward the
 * tip while it hangs free, only in its middle once its tip is docked, and probing round in circles while it searches. How it lies
 * once the spire that held it has fallen is {@link TentacleSlump}'s. Pure, so it is unit tested.
 * <p>
 * Along it, s runs from 0 at its root to 1 at its tip.
 */
public final class TentacleShape
{
    public static final int   SEGMENTS    = 64;
    public static final float ROOT_WIDTH  = 14;
    public static final float TIP_WIDTH   = 4;
    // Where it leaves the tear it flares: this much wider at the root, the flare fading over this share of its length
    public static final float FLARE      = 1.5F;
    private static final float FLARE_SPAN = 0.1F;
    // Above the tear it reaches on up the gullet as its throat: this many segments, each this long, narrowing toward the depths to this share of the
    // flare's width
    public static final int   THROAT_SEGMENTS = 16;
    public static final float THROAT_STEP     = 3;
    public static final float THROAT_NARROW   = 0.35F;
    // How much a segment's width and place stray, in its width's share and blocks
    private static final float WIDTH_JITTER = 0.14F;
    private static final float SET_OFF      = 0.6F;
    // The chance a segment juts a spur, swells into a knot, and how many sprites of meat there are
    private static final float SPUR_CHANCE  = 0.3F;
    private static final float KNOT_CHANCE  = 0.12F;
    private static final float KNOT_SWELL   = 1.25F;
    public static final int    MEAT_SPRITES = 8;
    public static final int    SPUR_SPRITES = 4;
    public static final int    KNOT_SPRITES = 2;
    // Swaying: how far at most, hanging free and docked, the two waves' rates in radians a tick and how many fit down its length, and the search's
    // circles, how wide and how fast
    public static final float SWAY_FREE    = 6;
    public static final float SWAY_DOCKED  = 2.5F;
    private static final float WAVE_A_RATE = 0.011F;
    private static final float WAVE_B_RATE = 0.0072F;
    private static final float WAVE_A_FIT  = 1.3F;
    private static final float WAVE_B_FIT  = 0.7F;
    public static final float SEARCH_RADIUS = 3;
    private static final float SEARCH_RATE  = 0.09F;

    /**
     * A segment of it.
     *
     * @param width   its width across, in blocks
     * @param offX    how far it sits off the line, in blocks
     * @param sprite  which sprite of meat it wears, or of knot for a knot
     * @param spur    which way a spur juts from it, as a quarter turn from 0 to 3, or -1 for none
     * @param spurSprite which spur sprite
     */
    public record Segment(float width, float offX, float offZ, int sprite, boolean knot, int spur, int spurSprite)
    {
    }

    private TentacleShape()
    {
    }

    public static List<Segment> segments(long seed)
    {
        var random = new Random(seed * 0x5DEECE66DL + 11);
        var segments = new ArrayList<Segment>(SEGMENTS);
        for (int index = 0; index < SEGMENTS; index++)
        {
            float s = index / (SEGMENTS - 1F);
            float width = ROOT_WIDTH + (TIP_WIDTH - ROOT_WIDTH) * s;
            width *= 1 + FLARE * (float) Math.exp(-s / FLARE_SPAN);
            width *= 1 + (random.nextFloat() * 2 - 1) * WIDTH_JITTER;
            boolean knot = random.nextFloat() < KNOT_CHANCE;
            if (knot)
                width *= KNOT_SWELL;
            float offX = (random.nextFloat() * 2 - 1) * SET_OFF, offZ = (random.nextFloat() * 2 - 1) * SET_OFF;
            int sprite = knot ? random.nextInt(KNOT_SPRITES) : random.nextInt(MEAT_SPRITES);
            int spur = random.nextFloat() < SPUR_CHANCE ? random.nextInt(4) : -1;
            segments.add(new Segment(width, offX, offZ, sprite, knot, spur, random.nextInt(SPUR_SPRITES)));
        }
        return segments;
    }

    /**
     * Its throat, from the tear's mouth up into the gullet's depths, where it comes from: never seen to end, it narrows away from the flare at the mouth
     * and is drawn darker the deeper it goes. It neither sways nor spurs.
     */
    public static List<Segment> throat(long seed)
    {
        var random = new Random(seed * 0x5DEECE66DL + 23);
        var throat = new ArrayList<Segment>(THROAT_SEGMENTS);
        float mouth = ROOT_WIDTH * (1 + FLARE);
        for (int index = 0; index < THROAT_SEGMENTS; index++)
        {
            float depth = index / (THROAT_SEGMENTS - 1F);
            float width = mouth * (1 + (THROAT_NARROW - 1) * depth) * (1 + (random.nextFloat() * 2 - 1) * WIDTH_JITTER);
            float offX = (random.nextFloat() * 2 - 1) * SET_OFF, offZ = (random.nextFloat() * 2 - 1) * SET_OFF;
            boolean knot = random.nextFloat() < KNOT_CHANCE;
            throat.add(new Segment(width, offX, offZ, knot ? random.nextInt(KNOT_SPRITES) : random.nextInt(MEAT_SPRITES), knot, -1, 0));
        }
        return throat;
    }

    /**
     * How far a point along it sways off its line, {x, z} in blocks.
     *
     * @param s        along it, 0 at the root, 1 at the tip
     * @param time     ticks, for the waves
     * @param seed     its breach's, so each sways on its own beat
     * @param docked   whether its tip is held in the spire
     * @param search   how far into its search over the crown, 0 to 1, or a negative number when it isn't searching
     */
    public static float[] sway(float s, double time, long seed, boolean docked, float search)
    {
        double phase = (seed & 0xFFFF) / 65536D * Math.PI * 2;
        float reach = docked ? SWAY_DOCKED * (float) Math.sin(Math.PI * s) : SWAY_FREE * (float) Math.pow(s, 1.5);
        double a = Math.sin(time * WAVE_A_RATE + s * WAVE_A_FIT * Math.PI * 2 + phase);
        double b = Math.cos(time * WAVE_B_RATE + s * WAVE_B_FIT * Math.PI * 2 + phase * 1.7);
        // The two waves together never reach past the sway's reach: 0.7 and 0.3 of each, at most root 1.16 together
        double fit = 1 / Math.sqrt(2 * (0.7 * 0.7 + 0.3 * 0.3));
        float x = (float) (reach * (a * 0.7 + b * 0.3) * fit);
        float z = (float) (reach * (b * 0.7 - a * 0.3) * fit);
        if (search >= 0 && search <= 1 && !docked)
        {
            // The tip feels round over the crown, widest midway through its search, the rest of it following less
            float probe = SEARCH_RADIUS * (float) Math.sin(Math.PI * search) * s * s * s;
            double angle = time * SEARCH_RATE + phase;
            x += (float) (Math.cos(angle) * probe);
            z += (float) (Math.sin(angle) * probe);
        }
        return new float[] { x, z };
    }
}
