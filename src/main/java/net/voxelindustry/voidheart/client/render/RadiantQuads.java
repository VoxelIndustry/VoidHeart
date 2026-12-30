package net.voxelindustry.voidheart.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import org.joml.Vector3f;

/**
 * Textured quads for {@link VoidHeartRenderTypes#radiant} and {@link VoidHeartRenderTypes#tint}, gathered while collecting and written out later in the
 * frame, when the geometry is built.
 */
public final class RadiantQuads
{
    private final FloatArrayList vertices = new FloatArrayList();
    private final IntArrayList   colors   = new IntArrayList();

    public void ribbon(Vector3f start, Vector3f end, Vector3f startSide, Vector3f endSide, float startHalf, float endHalf, float u0, float u1, int startColor,
                int endColor)
    {
        if (ARGB.alpha(startColor) == 0 && ARGB.alpha(endColor) == 0)
            return;
        vertex(start.x - startSide.x * startHalf, start.y - startSide.y * startHalf, start.z - startSide.z * startHalf, u0, 0, startColor);
        vertex(start.x + startSide.x * startHalf, start.y + startSide.y * startHalf, start.z + startSide.z * startHalf, u0, 1, startColor);
        vertex(end.x + endSide.x * endHalf, end.y + endSide.y * endHalf, end.z + endSide.z * endHalf, u1, 1, endColor);
        vertex(end.x - endSide.x * endHalf, end.y - endSide.y * endHalf, end.z - endSide.z * endHalf, u1, 0, endColor);
    }

    /**
     * A quad of four corners in order, its texture sampled at one point only, so its color comes from its vertices alone.
     */
    public void quad(Vector3f a, Vector3f b, Vector3f c, Vector3f d, float u, float v, int colorA, int colorB, int colorC, int colorD)
    {
        if (ARGB.alpha(colorA) == 0 && ARGB.alpha(colorB) == 0 && ARGB.alpha(colorC) == 0 && ARGB.alpha(colorD) == 0)
            return;
        vertex(a.x, a.y, a.z, u, v, colorA);
        vertex(b.x, b.y, b.z, u, v, colorB);
        vertex(c.x, c.y, c.z, u, v, colorC);
        vertex(d.x, d.y, d.z, u, v, colorD);
    }

    private void vertex(float x, float y, float z, float u, float v, int color)
    {
        vertices.add(x);
        vertices.add(y);
        vertices.add(z);
        vertices.add(u);
        vertices.add(v);
        colors.add(color);
    }

    public void submit(OrderedSubmitNodeCollector collector, PoseStack poseStack, RenderType type)
    {
        if (!colors.isEmpty())
            collector.submitCustomGeometry(poseStack, type, this::emit);
    }

    private void emit(PoseStack.Pose pose, VertexConsumer buffer)
    {
        for (int i = 0; i < colors.size(); i++)
        {
            int at = i * 5;
            buffer.addVertex(pose, vertices.getFloat(at), vertices.getFloat(at + 1), vertices.getFloat(at + 2))
                    .setColor(colors.getInt(i))
                    .setUv(vertices.getFloat(at + 3), vertices.getFloat(at + 4))
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(LightCoordsUtil.FULL_BRIGHT)
                    .setNormal(pose, 0, 1, 0);
        }
    }
}
