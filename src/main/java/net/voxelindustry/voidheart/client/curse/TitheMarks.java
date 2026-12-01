package net.voxelindustry.voidheart.client.curse;

import java.util.ArrayList;

/**
 * Eyes and a grin lit through the tithe's head. The head's axes come in blocks on the ground per pixel of the head; teeth are sized in ground pixels.
 * The grin follows the Stalking Wraith's in smoky shades: two rows of teeth split by a dark line, a little wider than the face, its corners climbing to the eyes.
 */
public final class TitheMarks
{
    public static final int HALO        = 1;
    public static final int TOOTH_SHADE = 2;
    public static final int TOOTH       = 3;
    public static final int EYE         = 4;

    private static final int HALO_COLOR        = 0x50A97CFF;
    private static final int TOOTH_SHADE_COLOR = 0xFF4B4559;
    private static final int TOOTH_COLOR       = 0xFF6E6781;
    private static final int EYE_COLOR         = 0xFFF2E6FF;

    private static final float EYE_UP    = 1.3F;
    private static final float EYE_APART = 2.5F;

    private static final float GRIN_UP          = -1.9F;
    private static final float CORNER_RISE      = 3.1F;
    private static final int   TOOTH_ROWS       = 2;
    private static final float SHORT_TEETH_PAST = 0.65F;
    private static final float GRIN_STEP        = 0.35F;

    private TitheMarks()
    {
    }

    public static int color(int mark)
    {
        return switch (mark)
        {
            case HALO -> HALO_COLOR;
            case TOOTH_SHADE -> TOOTH_SHADE_COLOR;
            case TOOTH -> TOOTH_COLOR;
            case EYE -> EYE_COLOR;
            default -> 0;
        };
    }

    public static void eyes(TitheCanvas canvas, double centerX, double centerZ, double upX, double upZ, double rightX, double rightZ)
    {
        for (int side = -1; side <= 1; side += 2)
        {
            double x = centerX + upX * EYE_UP + rightX * side * EYE_APART;
            double z = centerZ + upZ * EYE_UP + rightZ * side * EYE_APART;
            int px = pixel(x);
            int pz = pixel(z);
            int stepX = Math.abs(rightX) >= Math.abs(rightZ) ? 1 : 0;
            int stepZ = 1 - stepX;

            for (int i = 0; i <= 1; i++)
            {
                int cx = px + stepX * i;
                int cz = pz + stepZ * i;
                canvas.light(cx - 1, cz, HALO);
                canvas.light(cx + 1, cz, HALO);
                canvas.light(cx, cz - 1, HALO);
                canvas.light(cx, cz + 1, HALO);
            }
            canvas.light(px, pz, EYE);
            canvas.light(px + stepX, pz + stepZ, EYE);
        }
    }

    /**
     * Torn open to {@code halfWidth} head pixels each side of the middle, out of {@code fullWidth}: it grows from the middle and each tooth keeps its height
     * as more come, so the corners climb as it widens.
     */
    public static void grin(TitheCanvas canvas, float halfWidth, float fullWidth, double centerX, double centerZ, double upX, double upZ, double rightX,
                            double rightZ)
    {
        double upLength = Math.sqrt(upX * upX + upZ * upZ);
        double rightLength = Math.sqrt(rightX * rightX + rightZ * rightZ);
        if (halfWidth <= 0 || upLength < 1.0E-9 || rightLength < 1.0E-9)
            return;
        double pixel = 1.0 / TitheCanvas.PIXELS_PER_BLOCK;
        double upUnitX = upX / upLength * pixel;
        double upUnitZ = upZ / upLength * pixel;
        double reach = halfWidth * rightLength / pixel;

        var gap = new ArrayList<int[]>();
        for (double across = -reach; across <= reach; across += GRIN_STEP)
        {
            double share = across * pixel / rightLength / fullWidth;
            double rise = GRIN_UP + CORNER_RISE * share * share;
            double baseX = centerX + upX * rise + rightX / rightLength * across * pixel;
            double baseZ = centerZ + upZ * rise + rightZ / rightLength * across * pixel;
            int rows = Math.abs(share) > SHORT_TEETH_PAST ? 1 : TOOTH_ROWS;
            int mark = Math.floorMod((int) Math.floor(across), 2) == 0 ? TOOTH : TOOTH_SHADE;

            for (int row = 1; row <= rows; row++)
            {
                canvas.light(pixel(baseX + upUnitX * row), pixel(baseZ + upUnitZ * row), mark);
                canvas.light(pixel(baseX - upUnitX * row), pixel(baseZ - upUnitZ * row), mark);
            }
            // Teeth past the head keep shadow around them, so the grin swells the head's outline rather than floating beside it
            canvas.fillDisc(baseX, baseZ, (rows + 1.5) * pixel);
            gap.add(new int[] {pixel(baseX), pixel(baseZ)});
        }
        for (var at : gap)
            canvas.darken(at[0], at[1]);
    }

    private static int pixel(double blocks)
    {
        return (int) Math.floor(blocks * TitheCanvas.PIXELS_PER_BLOCK);
    }
}
