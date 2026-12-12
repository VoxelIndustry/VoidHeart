package net.voxelindustry.voidheart.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

/**
 * Solid boxes of brain or flesh, for the Cogitant and the Meat Proxy. Their textures are bands 32 pixels wide: the middle of the left half is the top,
 * the middle of the right half the sides, so a box never shows the clear rim the folds were cut from.
 */
final class BrainBoxes
{
    private static final float TOP_U  = 8;
    private static final float SIDE_U = 24;
    private static final float BAND   = 16;
    private static final float WIDTH  = 32;
    /** Texels clear of the rim, centred in each half of a band. */
    private static final float CLEAR  = 10;

    private BrainBoxes()
    {
    }

    /**
     * Each face takes one texel per model pixel from the middle of its half of the band, so no face is stretched; a face wider than the clear
     * middle shrinks the texture evenly on both axes.
     *
     * @param band  which 16 pixel band of the texture to use
     * @param bands how many bands the texture holds
     */
    static void box(PoseStack.Pose pose, VertexConsumer buffer, int light, float x0, float y0, float z0, float x1, float y1, float z1, int band, int bands)
    {
        float height = bands * BAND;
        float midV = band * BAND + BAND / 2;
        float dx = (x1 - x0) * 16;
        float dy = (y1 - y0) * 16;
        float dz = (z1 - z0) * 16;

        float[] top = window(TOP_U, midV, dx, dz, height);
        float[] ns = window(SIDE_U, midV, dx, dy, height);
        float[] we = window(SIDE_U, midV, dz, dy, height);

        SolidQuads.quad(pose, buffer, light, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, top[0], top[1], top[2], top[3], 0, 1, 0);
        SolidQuads.quad(pose, buffer, light, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, top[0], top[1], top[2], top[3], 0, -1, 0);
        SolidQuads.quad(pose, buffer, light, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0, ns[0], ns[1], ns[2], ns[3], 0, 0, -1);
        SolidQuads.quad(pose, buffer, light, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1, ns[0], ns[1], ns[2], ns[3], 0, 0, 1);
        SolidQuads.quad(pose, buffer, light, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1, we[0], we[1], we[2], we[3], -1, 0, 0);
        SolidQuads.quad(pose, buffer, light, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0, we[0], we[1], we[2], we[3], 1, 0, 0);
    }

    /** u0, v0, u1, v1 of a face {@code across} by {@code down} pixels, centred on the given texel. */
    static float[] window(float midU, float midV, float across, float down, float height)
    {
        float scale = Math.min(1, CLEAR / Math.max(across, down));
        float halfU = across * scale / 2;
        float halfV = down * scale / 2;
        return new float[] { (midU - halfU) / WIDTH, (midV - halfV) / height, (midU + halfU) / WIDTH, (midV + halfV) / height };
    }

    /** Swells and shrinks around 1, the brain thinking. */
    static float pulse(float time, float periodTicks, float amplitude, int seed)
    {
        return 1 + amplitude * (float) Math.sin(2 * Math.PI * (time / periodTicks) + seed * 0.37F);
    }
}
