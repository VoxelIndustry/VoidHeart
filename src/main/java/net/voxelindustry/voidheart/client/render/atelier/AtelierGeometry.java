package net.voxelindustry.voidheart.client.render.atelier;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;

/** Textured, world-lit boxes and bent ring links, faces counter-clockwise from outside so culling keeps them, a texture spanning a block. */
final class AtelierGeometry
{
    private AtelierGeometry()
    {
    }

    static void box(PoseStack.Pose pose, VertexConsumer buffer, float x0, float y0, float z0, float x1, float y1, float z1, int color, int light)
    {
        box(pose, buffer, x0, y0, z0, x1, y1, z1, color, light, false);
    }

    /** @param whole whether each face shows its whole texture however small it is, as a plate whose picture must not be cut */
    static void box(PoseStack.Pose pose, VertexConsumer buffer, float x0, float y0, float z0, float x1, float y1, float z1, int color, int light, boolean whole)
    {
        float dx = whole ? 1 : Math.min(1, x1 - x0), dy = whole ? 1 : Math.min(1, y1 - y0), dz = whole ? 1 : Math.min(1, z1 - z0);
        quad(pose, buffer, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1, dx, dy, color, light, 0, 0, 1);
        quad(pose, buffer, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0, dx, dy, color, light, 0, 0, -1);
        quad(pose, buffer, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1, dz, dy, color, light, -1, 0, 0);
        quad(pose, buffer, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0, dz, dy, color, light, 1, 0, 0);
        quad(pose, buffer, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, dx, dz, color, light, 0, 1, 0);
        quad(pose, buffer, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, dx, dz, color, light, 0, -1, 0);
    }

    /** One link of a ring lying in the plane of x and y, between two angles, from {@code z0} to {@code z1}. */
    static void link(PoseStack.Pose pose, VertexConsumer buffer, float from, float to, float radius, float half, float z0, float z1, int color, int light)
    {
        float in = radius - half, out = radius + half;
        float sx0 = Mth.cos(from) * in, sy0 = Mth.sin(from) * in, sx1 = Mth.cos(from) * out, sy1 = Mth.sin(from) * out;
        float ex0 = Mth.cos(to) * in, ey0 = Mth.sin(to) * in, ex1 = Mth.cos(to) * out, ey1 = Mth.sin(to) * out;
        float mid = (from + to) / 2;
        float nx = Mth.cos(mid), ny = Mth.sin(mid);
        float u = Math.min(1, (to - from) * radius), v = Math.min(1, 2 * half), w = Math.min(1, z1 - z0);
        turned(pose, buffer, ex1, ey1, z1, ex1, ey1, z0, sx1, sy1, z0, sx1, sy1, z1, u, w, color, light, nx, ny, 0);
        turned(pose, buffer, sx0, sy0, z1, sx0, sy0, z0, ex0, ey0, z0, ex0, ey0, z1, u, w, color, light, -nx, -ny, 0);
        turned(pose, buffer, sx1, sy1, z1, sx0, sy0, z1, ex0, ey0, z1, ex1, ey1, z1, v, u, color, light, 0, 0, 1);
        turned(pose, buffer, ex1, ey1, z0, ex0, ey0, z0, sx0, sy0, z0, sx1, sy1, z0, v, u, color, light, 0, 0, -1);
        turned(pose, buffer, sx0, sy0, z1, sx1, sy1, z1, sx1, sy1, z0, sx0, sy0, z0, v, w, color, light, Mth.sin(from), -Mth.cos(from), 0);
        turned(pose, buffer, ex1, ey1, z1, ex0, ey0, z1, ex0, ey0, z0, ex1, ey1, z0, v, w, color, light, -Mth.sin(to), Mth.cos(to), 0);
    }

    /** A face whose corners are listed clockwise from outside, as the links' are, given out the other way round. */
    private static void turned(PoseStack.Pose pose, VertexConsumer buffer, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz,
                               float dx, float dy, float dz, float uMax, float vMax, int color, int light, float nx, float ny, float nz)
    {
        quad(pose, buffer, ax, ay, az, dx, dy, dz, cx, cy, cz, bx, by, bz, uMax, vMax, color, light, nx, ny, nz);
    }

    /** Corners from the top left, counter-clockwise seen from outside. */
    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz,
                             float dx, float dy, float dz, float uMax, float vMax, int color, int light, float nx, float ny, float nz)
    {
        vertex(pose, buffer, ax, ay, az, 0, 0, color, light, nx, ny, nz);
        vertex(pose, buffer, bx, by, bz, 0, vMax, color, light, nx, ny, nz);
        vertex(pose, buffer, cx, cy, cz, uMax, vMax, color, light, nx, ny, nz);
        vertex(pose, buffer, dx, dy, dz, uMax, 0, color, light, nx, ny, nz);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int color, int light, float nx, float ny, float nz)
    {
        buffer.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
