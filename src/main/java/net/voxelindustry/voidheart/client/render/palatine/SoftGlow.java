package net.voxelindustry.voidheart.client.render.palatine;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/** Round glows facing the camera, for {@code VoidHeartRenderTypes.GLOW}: lit in rings, each fading smoothly into the next. */
public final class SoftGlow
{
    private static final int SIDES = 24;

    private SoftGlow()
    {
    }

    /**
     * A glow round a place given from the camera, as rings from its middle out.
     *
     * @param radii    each ring's radius, the innermost first, 0 for a glow filled to its middle
     * @param strength each ring's strength, 0 to 1
     */
    public static void draw(PoseStack.Pose pose, VertexConsumer buffer, double x, double y, double z, float[] radii, float[] strength, int color)
    {
        double length = Math.sqrt(x * x + y * y + z * z);
        if (length < 1.0E-3)
            return;
        // Across the sight and up it, worked out from where it lies, so it faces the eye wherever the camera turns
        double flat = Math.sqrt(x * x + z * z);
        double rx = flat < 1.0E-4 ? 1 : -z / flat;
        double rz = flat < 1.0E-4 ? 0 : x / flat;
        double ux = -y * rz / length;
        double uy = (x * rz - z * rx) / length;
        double uz = y * rx / length;
        for (int ring = 1; ring < radii.length; ring++)
        {
            int in = tinted(color, strength[ring - 1]);
            int out = tinted(color, strength[ring]);
            for (int side = 0; side < SIDES; side++)
            {
                float a = side * Mth.TWO_PI / SIDES;
                float b = (side + 1) * Mth.TWO_PI / SIDES;
                vertex(pose, buffer, x, y, z, rx, rz, ux, uy, uz, a, radii[ring - 1], in);
                vertex(pose, buffer, x, y, z, rx, rz, ux, uy, uz, a, radii[ring], out);
                vertex(pose, buffer, x, y, z, rx, rz, ux, uy, uz, b, radii[ring], out);
                vertex(pose, buffer, x, y, z, rx, rz, ux, uy, uz, b, radii[ring - 1], in);
            }
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, double x, double y, double z, double rx, double rz, double ux, double uy, double uz,
                               float angle, float radius, int color)
    {
        double across = Mth.cos(angle) * radius;
        double up = Mth.sin(angle) * radius;
        buffer.addVertex(pose, (float) (x + rx * across + ux * up), (float) (y + uy * up), (float) (z + rz * across + uz * up)).setColor(color);
    }

    private static int tinted(int color, float strength)
    {
        return ARGB.color(Mth.clamp(Math.round(strength * 255), 0, 255), ARGB.red(color), ARGB.green(color), ARGB.blue(color));
    }
}
