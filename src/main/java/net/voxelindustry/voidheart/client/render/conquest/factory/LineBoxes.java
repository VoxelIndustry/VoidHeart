package net.voxelindustry.voidheart.client.render.conquest.factory;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** Boxes in a line's metals, sixteen pixels of its sheet to a block whatever their size, from {@code .claude/tools/conquest_line.lua}. */
public final class LineBoxes
{
    private static final Identifier SHEET  = Identifier.fromNamespaceAndPath(MODID, "textures/entity/conquest/line.png");
    public static final  RenderType SOLID  = RenderTypes.entitySolid(SHEET);
    static final         RenderType CUTOUT = RenderTypes.entityCutout(SHEET);
    static final         RenderType GLOW   = RenderTypes.entityTranslucentEmissive(SHEET);

    private static final float SIDE = 64, TILE = 16;

    public enum Metal
    {
        POLISHED(0, 0),
        COAL(1, 0),
        LEAD(2, 0),
        DULL_LEAD(3, 0),
        BONE(0, 1),
        BRONZE(1, 1),
        HIDE(2, 1),
        BLOOD(3, 1),
        DARK(1, 2),
        /** Fades from its foot up, drawn through {@link LineBoxes#GLOW}. */
        LIGHT(2, 2),
        SEAM(3, 2),
        EMBER_0(0, 3),
        EMBER_1(1, 3),
        EMBER_2(2, 3),
        EMBER_3(3, 3);

        private final int u, v;

        Metal(int column, int row)
        {
            u = column * 16;
            v = row * 16;
        }
    }

    private final PoseStack.Pose pose;
    private final VertexConsumer buffer;
    private       int            light, tint = 0xFFFFFFFF;
    private final Vector3f       corner = new Vector3f(), normal = new Vector3f(), way = new Vector3f();
    private final Matrix4f       along  = new Matrix4f();
    private final Quaternionf    turn   = new Quaternionf();

    public LineBoxes(PoseStack.Pose pose, VertexConsumer buffer, int light)
    {
        this.pose = pose;
        this.buffer = buffer;
        this.light = light;
    }

    LineBoxes lit(int light)
    {
        this.light = light;
        return this;
    }

    LineBoxes tinted(int tint)
    {
        this.tint = tint;
        return this;
    }

    /** A sheet standing between two corners, its tile stretched up it once and laid along it block by block. Seen from both sides. */
    void sheet(Matrix4f at, float x0, float y0, float z0, float x1, float y1, float z1, Metal metal)
    {
        float across = Math.max(Math.abs(x1 - x0), Math.abs(z1 - z0));
        normal.set(0, 1, 0);
        for (float from = 0; from < across - 1e-3F; from++)
        {
            float to = Math.min(across, from + 1), a = from / across, b = to / across;
            float xa = Mth.lerp(a, x0, x1), xb = Mth.lerp(b, x0, x1), za = Mth.lerp(a, z0, z1), zb = Mth.lerp(b, z0, z1);
            vertex(at, xa, y1, za, metal.u, metal.v);
            vertex(at, xa, y0, za, metal.u, metal.v + TILE);
            vertex(at, xb, y0, zb, metal.u + (to - from) * TILE, metal.v + TILE);
            vertex(at, xb, y1, zb, metal.u + (to - from) * TILE, metal.v);
        }
    }

    /** A square rod from one point to another. */
    void rod(Matrix4f at, Vector3f from, Vector3f to, float thick, Metal metal)
    {
        to.sub(from, way);
        float length = way.length(), half = thick / 2;
        if (length < 1e-3F)
            return;
        along.set(at).translate(from).rotate(turn.rotationTo(0, 1, 0, way.x, way.y, way.z));
        box(along, -half, 0, -half, half, length, half, metal);
    }

    void cube(Matrix4f at, Vector3f middle, float side, Metal metal)
    {
        float half = side / 2;
        box(at, middle.x - half, middle.y - half, middle.z - half, middle.x + half, middle.y + half, middle.z + half, metal);
    }

    /** A box between two corners in blocks, stood where a matrix puts it. */
    public void box(Matrix4f at, float x0, float y0, float z0, float x1, float y1, float z1, Metal metal)
    {
        // Each face from its top left corner, seen from outside, across and down
        face(at, x0, y1, z1, x1 - x0, 0, 0, 0, y0 - y1, 0, 0, 0, 1, metal);
        face(at, x1, y1, z0, x0 - x1, 0, 0, 0, y0 - y1, 0, 0, 0, -1, metal);
        face(at, x1, y1, z1, 0, 0, z0 - z1, 0, y0 - y1, 0, 1, 0, 0, metal);
        face(at, x0, y1, z0, 0, 0, z1 - z0, 0, y0 - y1, 0, -1, 0, 0, metal);
        face(at, x0, y1, z0, x1 - x0, 0, 0, 0, 0, z1 - z0, 0, 1, 0, metal);
        face(at, x0, y0, z1, x1 - x0, 0, 0, 0, 0, z0 - z1, 0, -1, 0, metal);
    }

    private void face(Matrix4f at, float x, float y, float z, float ax, float ay, float az, float dx, float dy, float dz, float nx, float ny, float nz, Metal metal)
    {
        float wide = Math.abs(ax + ay + az) * TILE, tall = Math.abs(dx + dy + dz) * TILE;
        at.transformDirection(nx, ny, nz, normal).normalize();
        for (float u = 0; u < wide - 1e-3F; u += TILE)
            for (float v = 0; v < tall - 1e-3F; v += TILE)
            {
                float u1 = Math.min(wide, u + TILE), v1 = Math.min(tall, v + TILE);
                float a0 = u / wide, a1 = u1 / wide, d0 = v / tall, d1 = v1 / tall;
                vertex(at, x + ax * a0 + dx * d0, y + ay * a0 + dy * d0, z + az * a0 + dz * d0, metal.u, metal.v);
                vertex(at, x + ax * a0 + dx * d1, y + ay * a0 + dy * d1, z + az * a0 + dz * d1, metal.u, metal.v + v1 - v);
                vertex(at, x + ax * a1 + dx * d1, y + ay * a1 + dy * d1, z + az * a1 + dz * d1, metal.u + u1 - u, metal.v + v1 - v);
                vertex(at, x + ax * a1 + dx * d0, y + ay * a1 + dy * d0, z + az * a1 + dz * d0, metal.u + u1 - u, metal.v);
            }
    }

    private void vertex(Matrix4f at, float x, float y, float z, float u, float v)
    {
        at.transformPosition(x, y, z, corner);
        buffer.addVertex(pose, corner.x, corner.y, corner.z).setColor(tint).setUv(u / SIDE, v / SIDE).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose, normal.x, normal.y, normal.z);
    }

    /** Where the chain's links lie on the sheet, how tall they are and how many pixels a flat one is before the next, which lies on edge. */
    private static final float CHAIN_V = 32, CHAIN_TALL = 3, CHAIN_NEXT = 4;

    /** A length of chain from one point to another, on two sheets crossed, its links slid along it. Seen from both sides. */
    void chain(Matrix4f at, Vector3f from, Vector3f to, Vector3f across, float slid)
    {
        var way = to.sub(from, new Vector3f());
        float length = way.length();
        var other = way.cross(across, new Vector3f()).normalize();
        for (var side : new Vector3f[] { across, other })
        {
            var half = side.mul(CHAIN_TALL / TILE / 2, new Vector3f());
            at.transformDirection(way.cross(side, normal)).normalize();
            float start = -slid * TILE + (side == across ? 0 : CHAIN_NEXT), end = start + length * TILE;
            // The sheet's links fill one tile, which a length may run past
            for (float u = start; u < end - 1e-3F; )
            {
                float next = Math.min(end, (float) Math.floor(u / TILE + 1e-4F) * TILE + TILE);
                var a = way.mul((u - start) / (end - start), new Vector3f()).add(from);
                var b = way.mul((next - start) / (end - start), new Vector3f()).add(from);
                float u0 = u - (float) Math.floor(u / TILE + 1e-4F) * TILE, u1 = u0 + next - u;
                vertex(at, a.x + half.x, a.y + half.y, a.z + half.z, u0, CHAIN_V);
                vertex(at, a.x - half.x, a.y - half.y, a.z - half.z, u0, CHAIN_V + CHAIN_TALL);
                vertex(at, b.x - half.x, b.y - half.y, b.z - half.z, u1, CHAIN_V + CHAIN_TALL);
                vertex(at, b.x + half.x, b.y + half.y, b.z + half.z, u1, CHAIN_V);
                u = next;
            }
        }
    }
}
