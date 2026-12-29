package net.voxelindustry.voidheart.common.invasion.overgrowth;

/**
 * How large a pod is for what lies in it, in pixels: half as long as it lies along its sleeper, half as deep, and how high. One that goes about upright is
 * laid on its back along it, any other sinks onto its folded legs. Pure.
 *
 * @param upright whether it lies on its back
 */
public record PodSize(int half, int deep, int high, boolean upright)
{
    /** How much taller than wide what goes about upright is. */
    private static final float UPRIGHT = 2.4F;
    /** How much of its height something on all fours loses as it lies down. */
    public static final float SINKS = 0.45F;
    /** How far its leaves stand off it, in pixels. */
    private static final float CLEAR = 4;

    /** @param width and {@code height} of its sleeper, in blocks */
    public static PodSize of(float width, float height)
    {
        boolean upright = height > width * UPRIGHT;
        float half = upright ? height * 8 + CLEAR : width * 19 + CLEAR, deep = width * (upright ? 9 : 10) + CLEAR, high = upright ? width * 11 + CLEAR : height * 16 * (1 - SINKS) + CLEAR;
        // Whole lumps of two pixels
        return new PodSize(even(half), even(deep), even(high), upright);
    }

    private static int even(float pixels)
    {
        return Math.max(6, Math.round(pixels / 2) * 2);
    }

    /** How wide the box of a shut one is, in blocks. */
    public float across()
    {
        return (half + deep) / 16F;
    }

    public float tall()
    {
        return high / 16F;
    }
}
