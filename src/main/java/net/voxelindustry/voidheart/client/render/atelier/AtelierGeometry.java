package net.voxelindustry.voidheart.client.render.atelier;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;

/**
 * Textured, world-lit boxes and bent ring links, faces counter-clockwise from outside so culling keeps them. A texture is laid at the game's
 * own scale, a pixel to a sixteenth of a block, repeated a block at a time over faces larger than one.
 */
final class AtelierGeometry
{
    private AtelierGeometry()
    {
    }

    static void box(PoseStack.Pose pose, VertexConsumer buffer, float x0, float y0, float z0, float x1, float y1, float z1, int color, int light)
    {
        box(pose, buffer, x0, y0, z0, x1, y1, z1, color, light, false);
    }

    /**
     * @param centred whether its front and back show the middle of their texture, as a plate whose picture is drawn round its centre; its other
     *                faces start at the texture's corner like any
     */
    static void box(PoseStack.Pose pose, VertexConsumer buffer, float x0, float y0, float z0, float x1, float y1, float z1, int color, int light, boolean centred)
    {
        float dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
        face(pose, buffer, x0, y1, z1, 1, 0, 0, 0, -1, 0, dx, dy, centred, color, light, 0, 0, 1);
        face(pose, buffer, x1, y1, z0, -1, 0, 0, 0, -1, 0, dx, dy, centred, color, light, 0, 0, -1);
        face(pose, buffer, x0, y1, z0, 0, 0, 1, 0, -1, 0, dz, dy, false, color, light, -1, 0, 0);
        face(pose, buffer, x1, y1, z1, 0, 0, -1, 0, -1, 0, dz, dy, false, color, light, 1, 0, 0);
        face(pose, buffer, x0, y1, z0, 1, 0, 0, 0, 0, 1, dx, dz, false, color, light, 0, 1, 0);
        face(pose, buffer, x0, y0, z1, 1, 0, 0, 0, 0, -1, dx, dz, false, color, light, 0, -1, 0);
    }

    /**
     * A face from its top left corner, its right and down edges along {@code u} and {@code v}, cut into tiles a block across at most so the
     * texture repeats rather than stretches.
     */
    private static void face(PoseStack.Pose pose, VertexConsumer buffer, float ax, float ay, float az, float ux, float uy, float uz, float vx, float vy, float vz,
                             float width, float height, boolean centred, int color, int light, float nx, float ny, float nz)
    {
        if (width <= 0 || height <= 0)
            return;
        float shiftU = centred && width < 1 ? (1 - width) / 2 : 0, shiftV = centred && height < 1 ? (1 - height) / 2 : 0;
        for (float u0 = 0; u0 < width - 1.0E-4F; u0 += 1)
        {
            float u1 = Math.min(width, u0 + 1);
            for (float v0 = 0; v0 < height - 1.0E-4F; v0 += 1)
            {
                float v1 = Math.min(height, v0 + 1);
                float sx = ax + ux * u0 + vx * v0, sy = ay + uy * u0 + vy * v0, sz = az + uz * u0 + vz * v0;
                float du = u1 - u0, dv = v1 - v0;
                vertex(pose, buffer, sx, sy, sz, shiftU, shiftV, color, light, nx, ny, nz);
                vertex(pose, buffer, sx + vx * dv, sy + vy * dv, sz + vz * dv, shiftU, shiftV + dv, color, light, nx, ny, nz);
                vertex(pose, buffer, sx + ux * du + vx * dv, sy + uy * du + vy * dv, sz + uz * du + vz * dv, shiftU + du, shiftV + dv, color, light, nx, ny, nz);
                vertex(pose, buffer, sx + ux * du, sy + uy * du, sz + uz * du, shiftU + du, shiftV, color, light, nx, ny, nz);
            }
        }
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
