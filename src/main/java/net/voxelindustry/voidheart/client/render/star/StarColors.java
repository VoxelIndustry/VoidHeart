package net.voxelindustry.voidheart.client.render.star;

import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/** A star's colours from its darkest to its brightest, as {@code star_mouth.fsh} has them: change both together. */
final class StarColors
{
    private static final int[] COLD = { 0xFF1F0305, 0xFF6B0B08, 0xFFC2290D, 0xFFFF702E };
    private static final int[] EVEN = { 0xFF852605, 0xFFEB7312, 0xFFFFC747, 0xFFFFF7C2 };
    private static final int[] HOT  = { 0xFF142EAD, 0xFF3D85FA, 0xFF9EDBFF, 0xFFF5FCFF };

    static final int AMBER = 0xFFFFC04A;

    private StarColors()
    {
    }

    /**
     * @param value from its darkest, 0, to its brightest, 1
     * @param heat  from cold, -1, to hot, 1
     */
    static int shade(float value, float heat)
    {
        float at = Mth.clamp(value, 0, 1) * 3;
        int low = Math.min((int) at, 2);
        int even = ARGB.srgbLerp(at - low, EVEN[low], EVEN[low + 1]);
        var end = heat > 0 ? HOT : COLD;
        float far = Math.min(1, Math.abs(heat));
        return ARGB.srgbLerp(far * far * (3 - 2 * far), even, ARGB.srgbLerp(at - low, end[low], end[low + 1]));
    }
}
