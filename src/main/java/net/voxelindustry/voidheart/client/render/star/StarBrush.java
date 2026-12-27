package net.voxelindustry.voidheart.client.render.star;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Pieces of a star out in the world, laid by their corners rather than by turning the pose, so all their faces keep the one normal pointing up and take full
 * light evenly. Every face is counter-clockwise seen from outside or from the eye: seen from behind, the entity shader turns its normal and it goes dull.
 */
final class StarBrush
{
    static final float PIXEL = 1 / 16F;

    private static final int[][] CUBE = { { 1, 0, 2, 3 }, { 4, 5, 7, 6 }, { 0, 4, 6, 2 }, { 5, 1, 3, 7 }, { 3, 2, 6, 7 }, { 5, 4, 0, 1 } };

    /** Which way something points, and the two ways across it: right, up and ahead as they are for an eye behind it. */
    record Frame(Vec3 right, Vec3 up, Vec3 ahead)
    {
        /** @param roll how far it is turned about its own length, in radians */
        static Frame along(Vec3 ahead, double roll)
        {
            var way = ahead.normalize();
            var side = (Math.abs(way.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).cross(way).normalize();
            var over = way.cross(side);
            double cos = Math.cos(roll), sin = Math.sin(roll);
            return new Frame(side.scale(cos).add(over.scale(sin)), over.scale(cos).subtract(side.scale(sin)), way);
        }

        /** A sheet facing the eye, upright. */
        static Frame facing(Vec3 toEye)
        {
            var out = toEye.normalize();
            var right = (Math.abs(out.y) > 0.999 ? new Vec3(0, 0, 1) : new Vec3(0, 1, 0)).cross(out).normalize();
            return new Frame(right, out.cross(right), out);
        }

        Vec3 at(double x, double y, double z)
        {
            return right.scale(x).add(up.scale(y)).add(ahead.scale(z));
        }
    }

    private StarBrush()
    {
    }

    static Identifier texture(String name)
    {
        return Identifier.fromNamespaceAndPath(MODID, "textures/entity/star/" + name + ".png");
    }

    /** A cube of one texel's colour, from its lowest corner in its frame. */
    static void cube(VertexConsumer buffer, PoseStack.Pose pose, Vec3 origin, Frame frame, double x, double y, double z, double side, int color, int texel)
    {
        var corners = new Vec3[8];
        for (int at = 0; at < 8; at++)
            corners[at] = origin.add(frame.at(x + (at & 1) * side, y + (at >> 1 & 1) * side, z + (at >> 2 & 1) * side));
        float u = (texel * 5 % 16 + 0.5F) / 16, v = (texel * 7 % 16 + 0.5F) / 16;
        for (var face : CUBE)
        {
            for (int corner : face)
                vertex(buffer, pose, corners[corner], u, v, color);
        }
    }

    /** A sheet on its frame's right and up, seen from where the frame points. */
    static void sheet(VertexConsumer buffer, PoseStack.Pose pose, Vec3 middle, Frame frame, double half, float u0, float v0, float u1, float v1, int color)
    {
        vertex(buffer, pose, middle.add(frame.at(-half, -half, 0)), u0, v1, color);
        vertex(buffer, pose, middle.add(frame.at(half, -half, 0)), u1, v1, color);
        vertex(buffer, pose, middle.add(frame.at(half, half, 0)), u1, v0, color);
        vertex(buffer, pose, middle.add(frame.at(-half, half, 0)), u0, v0, color);
    }

    static void vertex(VertexConsumer buffer, PoseStack.Pose pose, Vec3 at, float u, float v, int color)
    {
        buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }

    static float chance(int which, long seed, int salt)
    {
        long mixed = (which * 0x9E3779B97F4A7C15L ^ seed * 0xC2B2AE3D27D4EB4FL) + salt * 0x165667B19E3779F9L;
        mixed = (mixed ^ mixed >>> 31) * 0xBF58476D1CE4E5B9L;
        return (mixed >>> 40) / (float) (1 << 24);
    }
}
