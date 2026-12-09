package net.voxelindustry.voidheart.client.render.carving;

/**
 * How brightly each pixel of a whole carving's lines glows, from 0 for its dark groove to 1 for fully lit, as the temple mosaic's cracks and veins glow.
 * <p>
 * At rest each stretch of line holds its own faint light, some more than others, and slow pulses run out along the lines from the maze's heart. When the
 * carving becomes whole, the light first runs out from the heart, flaring where it passes. The Shores mosaic's eyes glow the same way, steadier and brighter,
 * each eye one stretch.
 */
public final class CarvingGlow
{
    /**
     * @param restLeast the least a stretch glows at rest
     * @param restMost  the most
     * @param pulse     how much a passing pulse adds at its crest
     */
    public record Look(float restLeast, float restMost, float pulse)
    {
    }

    /** The Daedalus's maze lines: faint and uneven, so the light reads as running through stone. */
    public static final Look LINES = new Look(0.1F, 0.32F, 0.4F);
    /** The Shores mosaic's eyes: always open, the pulse from the chained throne passing through them in turn. */
    public static final Look EYES = new Look(0.55F, 0.72F, 0.28F);

    /** Stretches of line share their rest glow over squares this many pixels wide, the maze's own pitch. */
    static final int STRETCH = 4;
    static final float PULSE_RATE = 0.05F;
    static final float PULSE_WAVE = 0.12F;
    /** Raises the pulse's wave, so it passes as a narrow band rather than a swell. */
    static final int PULSE_SHARPNESS = 6;
    /** How fast, in pixels a tick, the first light runs out from the heart, and how many pixels behind its front its flare fades over. */
    static final float WAKE_SPEED = 0.9F;
    static final float WAKE_TRAIL = 10;

    private CarvingGlow()
    {
    }

    /**
     * @param time  in ticks
     * @param since ticks since the carving became whole, or {@link Float#POSITIVE_INFINITY} if it was whole when first seen
     */
    public static float amount(int u, int v, float heartU, float heartV, double time, float since, long seed)
    {
        return amount(u, v, heartU, heartV, time, since, seed, LINES);
    }

    public static float amount(int u, int v, float heartU, float heartV, double time, float since, long seed, Look look)
    {
        float distance = (float) Math.hypot(u + 0.5 - heartU, v + 0.5 - heartV);
        float rest = look.restLeast() + (look.restMost() - look.restLeast()) * hash(Math.floorDiv(u, STRETCH), Math.floorDiv(v, STRETCH), seed);
        float wave = Math.max(0, (float) Math.sin(time * PULSE_RATE - distance * PULSE_WAVE));
        float glow = Math.min(1, rest + look.pulse() * (float) Math.pow(wave, PULSE_SHARPNESS));
        if (Float.isInfinite(since))
            return glow;

        float front = since * WAKE_SPEED;
        if (distance > front)
            return 0;
        float flare = Math.max(0, 1 - (front - distance) / WAKE_TRAIL);
        return Math.max(glow, flare);
    }

    /** A value in [0, 1] for a stretch of line. */
    static float hash(int x, int y, long seed)
    {
        long hash = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (y * 0xC2B2AE3D27D4EB4FL);
        hash = (hash ^ (hash >>> 30)) * 0xBF58476D1CE4E5B9L;
        hash = (hash ^ (hash >>> 27)) * 0x94D049BB133111EBL;
        hash ^= hash >>> 31;
        return (float) ((hash >>> 40) * 0x1.0p-24);
    }
}
