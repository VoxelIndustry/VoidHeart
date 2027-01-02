package net.voxelindustry.voidheart.client.render.conquest;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.voxelindustry.voidheart.client.render.energy.GlowDraw;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

final class WarBrush
{
    private static final float AROUND = 0.62F;
    private static final float SUNLIT = 0.34F;

    final LandPlace         place;
    private final Vector3f  corner;
    private final float     away;
    private final @Nullable HaulPose pose;

    /**
     * @param corner of the table's footprint, from the camera
     * @param pose   of the land while it is hauled, which whatever stands on it goes along with
     */
    WarBrush(LandPlace place, Vector3f corner, @Nullable HaulPose pose)
    {
        this(place, corner, pose, corner.length());
    }

    /** @param away how far it is seen from, where that isn't how far the camera stands */
    WarBrush(LandPlace place, Vector3f corner, @Nullable HaulPose pose, float away)
    {
        this.away = away;
        this.place = place;
        this.corner = corner;
        this.pose = pose;
    }

    float away()
    {
        return away;
    }

    Vector3f at(float x, float y, float z)
    {
        if (pose == null)
            return still(x, y, z);
        var lies = pose.at(x, y, z);
        return still(lies.x, lies.y, lies.z);
    }

    /** The same over the table itself, which nothing bends. */
    Vector3f still(float x, float y, float z)
    {
        return new Vector3f(corner.x + place.x() + x * place.cell(), corner.y + y * place.cell(), corner.z + place.z() + z * place.cell());
    }

    void box(PoseStack.Pose pose, VertexConsumer buffer, WarShapes.Box box, float x, float y, float z, float sin, float cos, float grown)
    {
        float bottom = y + box.y() * grown;
        float top = bottom + box.high() * grown;
        var corners = new Vector3f[8];
        for (int corner = 0; corner < 4; corner++)
        {
            float aside = (box.x() + (corner == 1 || corner == 2 ? 0.5F : -0.5F) * box.wide()) * grown;
            float along = (box.z() + (corner >= 2 ? 0.5F : -0.5F) * box.deep()) * grown;
            float atX = x + aside * cos + along * sin;
            float atZ = z - aside * sin + along * cos;
            corners[corner] = at(atX, bottom, atZ);
            corners[corner + 4] = at(atX, top, atZ);
        }
        int rgb = box.rgb();
        boolean glows = box.glows();
        quad(pose, buffer, corners[7], corners[6], corners[5], corners[4], glows ? rgb : WarLand.shade(rgb, 1));
        quad(pose, buffer, corners[1], corners[0], corners[4], corners[5], glows ? rgb : WarLand.shade(rgb, side(-sin, -cos)));
        quad(pose, buffer, corners[3], corners[2], corners[6], corners[7], glows ? rgb : WarLand.shade(rgb, side(sin, cos)));
        quad(pose, buffer, corners[0], corners[3], corners[7], corners[4], glows ? rgb : WarLand.shade(rgb, side(-cos, sin)));
        quad(pose, buffer, corners[2], corners[1], corners[5], corners[6], glows ? rgb : WarLand.shade(rgb, side(cos, -sin)));
    }

    /** One standing square to the land on its middle, its colour its own whatever way it faces when it glows. */
    void box(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float wide, float high, int rgb, boolean glows)
    {
        box(pose, buffer, new WarShapes.Box(0, 0, 0, wide, high, wide, rgb, glows), x, y, z, 0, 1, 1);
    }

    /** A soft light of so many cells, drawn that much nearer the eye so that the land under it doesn't cut it in a hard line. */
    void halo(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float wide, int rgb, float alpha)
    {
        halo(pose, buffer, at(x, y, z), wide, rgb, alpha);
    }

    /** @param at from the camera */
    void halo(PoseStack.Pose pose, VertexConsumer buffer, Vector3f at, float wide, int rgb, float alpha)
    {
        float radius = wide * place.cell();
        float nearer = 1 - Math.min(0.5F, radius / Math.max(0.01F, at.length()));
        GlowDraw.softDot(buffer, pose, at.mul(nearer), radius * nearer, rgb, alpha);
    }

    void cube(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float side, int rgb)
    {
        box(pose, buffer, x, y, z, side, side, rgb, true);
    }

    /**
     * One lying any way over the table itself, its axes of unit length and right-handed.
     * @param halves how far it reaches from its middle along each of them
     */
    void solid(PoseStack.Pose pose, VertexConsumer buffer, Vector3f middle, Vector3f[] axes, float[] halves, int rgb)
    {
        for (int axis = 0; axis < 3; axis++)
        {
            int next = (axis + 1) % 3;
            int last = (axis + 2) % 3;
            for (int sign = -1; sign <= 1; sign += 2)
            {
                var corners = new Vector3f[4];
                for (int corner = 0; corner < 4; corner++)
                {
                    float first = corner == 1 || corner == 2 ? 1 : -1;
                    float second = corner >= 2 ? 1 : -1;
                    var at = new Vector3f(middle).fma(sign * halves[axis], axes[axis]).fma((sign > 0 ? first : second) * halves[next], axes[next])
                            .fma((sign > 0 ? second : first) * halves[last], axes[last]);
                    corners[corner] = still(at.x, at.y, at.z);
                }
                float sunlit = Math.max(0, sign * (float) (axes[axis].x * Voxels.SUN[0] + axes[axis].y * Voxels.SUN[1] + axes[axis].z * Voxels.SUN[2]));
                quad(pose, buffer, corners[0], corners[1], corners[2], corners[3], WarLand.shade(rgb, 0.56 + 0.62 * sunlit + 0.12 * sign * axes[axis].y));
            }
        }
    }

    /** One side of a cell's column, from {@code low} to {@code high}, seen from the cell a step on. */
    void wall(PoseStack.Pose pose, VertexConsumer buffer, int x, int z, int stepX, int stepZ, float low, float high, int rgb)
    {
        float middleX = x + 0.5F + stepX * 0.5F;
        float middleZ = z + 0.5F + stepZ * 0.5F;
        float asideX = stepZ * 0.5F;
        float asideZ = -stepX * 0.5F;
        quad(pose, buffer, at(middleX - asideX, low, middleZ - asideZ), at(middleX + asideX, low, middleZ + asideZ),
                at(middleX + asideX, high, middleZ + asideZ), at(middleX - asideX, high, middleZ - asideZ), rgb);
    }

    void roof(PoseStack.Pose pose, VertexConsumer buffer, int x, int z, float y, int rgb)
    {
        quad(pose, buffer, at(x, y, z), at(x, y, z + 1), at(x + 1, y, z + 1), at(x + 1, y, z), rgb);
    }

    static float side(float normalX, float normalZ)
    {
        return AROUND + SUNLIT * Math.max(0, (float) (normalX * Voxels.SUN[0] + normalZ * Voxels.SUN[2]) * 1.3F);
    }

    static void quad(PoseStack.Pose pose, VertexConsumer buffer, Vector3f a, Vector3f b, Vector3f c, Vector3f d, int rgb)
    {
        blended(pose, buffer, a, b, c, d, 0xFF000000 | rgb);
    }

    static void blended(PoseStack.Pose pose, VertexConsumer buffer, Vector3f a, Vector3f b, Vector3f c, Vector3f d, int argb)
    {
        GlowDraw.vertex(buffer, pose, a, argb);
        GlowDraw.vertex(buffer, pose, b, argb);
        GlowDraw.vertex(buffer, pose, c, argb);
        GlowDraw.vertex(buffer, pose, d, argb);
    }
}
