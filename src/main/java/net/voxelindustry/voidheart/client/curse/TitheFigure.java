package net.voxelindustry.voidheart.client.curse;

import java.util.ArrayList;
import java.util.List;

/**
 * Horns and claws as chains of boxes {minX, minY, minZ, maxX, maxY, maxZ} in the pixels of the part they grow from; up is -Y and forward -Z.
 */
public final class TitheFigure
{
    public static final int HORN_STYLES = 3;

    private static final float HORN_BASE_X      = 2.5F;
    private static final float HORN_BASE_Y      = -8;
    private static final float HORN_BASE_Z      = -0.5F;
    private static final float HORN_THICK_BASE  = 2;
    private static final float HORN_THICK_TIP   = 0.8F;

    // Each box overruns the next a little, so a chain shows no gaps once projected
    private static final float LINK_OVERLAP = 0.4F;

    private static final float CLAW_THICK  = 0.8F;
    private static final float CLAW_CURL   = 0.35F;
    private static final float CLAW_SPLAY  = 0.3F;

    private TitheFigure()
    {
    }

    public static int hornStyle(long seed)
    {
        return (int) Math.floorMod(seed >>> 7, (long) HORN_STYLES);
    }

    public static List<float[]> horns(long seed, int grown, int segments)
    {
        var boxes = new ArrayList<float[]>();
        int style = hornStyle(seed);
        for (int side = -1; side <= 1; side += 2)
        {
            float x = side * HORN_BASE_X;
            float y = HORN_BASE_Y;
            float z = HORN_BASE_Z;
            for (int i = 0; i < Math.min(grown, segments); i++)
            {
                float t = segments <= 1 ? 0 : i / (float) (segments - 1);
                float thick = HORN_THICK_BASE + (HORN_THICK_TIP - HORN_THICK_BASE) * t;
                boxes.add(box(x, y, z, thick + LINK_OVERLAP, thick + LINK_OVERLAP, thick + LINK_OVERLAP));

                float[] step = hornStep(style, t);
                x += side * step[0];
                y += step[1];
                z += step[2];
            }
        }
        return boxes;
    }

    private static float[] hornStep(int style, float t)
    {
        return switch (style)
        {
            case 0 -> new float[] {0.6F - 1.1F * t, -1.25F, 0.08F};
            case 1 -> new float[] {0.9F - 1.6F * t, -1.0F - 0.3F * t, 0.05F};
            default -> new float[] {0.4F - 0.8F * t, -1.4F, 0};
        };
    }

    public static List<float[]> claws(int length, float minX, float maxX, float maxY, float minZ, float maxZ)
    {
        var boxes = new ArrayList<float[]>();
        if (length <= 0)
            return boxes;
        float middleX = (minX + maxX) / 2;
        float halfSpan = (maxX - minX) / 2 - CLAW_THICK / 2;
        float frontZ = minZ + (maxZ - minZ) * 0.3F;
        for (int claw = -1; claw <= 1; claw++)
        {
            float x = middleX + claw * halfSpan;
            float z = frontZ;
            for (int i = 0; i < length; i++)
            {
                boxes.add(box(x, maxY + i + 0.5F, z, CLAW_THICK, 1 + LINK_OVERLAP, CLAW_THICK));
                x += claw * CLAW_SPLAY;
                z -= CLAW_CURL * (i + 1);
            }
        }
        return boxes;
    }

    private static float[] box(float x, float y, float z, float sizeX, float sizeY, float sizeZ)
    {
        return new float[] {x - sizeX / 2, y - sizeY / 2, z - sizeZ / 2, x + sizeX / 2, y + sizeY / 2, z + sizeZ / 2};
    }
}
