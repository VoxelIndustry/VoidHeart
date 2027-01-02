package net.voxelindustry.voidheart.client.render.conquest.factory;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.voxelindustry.voidheart.client.model.abomination.AbominationModel;
import net.voxelindustry.voidheart.client.render.state.AbominationRenderState;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Draws the part of a posed body over or under a line, the faces the line crosses cut into strips a pixel wide, each at a height of its own, so that it climbs raggedly. */
final class TwoTone
{
    /** How far over and under the line the strips are cut, in blocks. */
    private static final float RAGGED = 3 / 16F, PIXEL = 1 / 16F;

    private final PoseStack.Pose pose;
    private final VertexConsumer buffer;
    private final int            light;
    private final float          line;
    private final boolean        under;

    private final Vector3f[] corners = { new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f() };
    private final float[]    us      = new float[4], vs = new float[4];
    private final Vector3f   normal  = new Vector3f(), at = new Vector3f();

    private TwoTone(PoseStack.Pose pose, VertexConsumer buffer, int light, float line, boolean under)
    {
        this.pose = pose;
        this.buffer = buffer;
        this.light = light;
        this.line = line;
        this.under = under;
    }

    static void draw(AbominationModel model, AbominationRenderState state, Matrix4f body, float line, boolean under, PoseStack.Pose pose, VertexConsumer buffer, int light)
    {
        var drawn = new TwoTone(pose, buffer, light, line, under);
        model.setupAnim(state);
        var stack = new PoseStack();
        stack.mulPose(body);
        stack.scale(-1, -1, 1);
        stack.translate(0, -1.501F, 0);
        model.root().visit(stack, (place, path, index, cube) ->
        {
            int side = path.hashCode() * 31 + index * 7;
            for (var polygon : cube.polygons)
            {
                var vertices = polygon.vertices();
                for (int i = 0; i < 4; i++)
                {
                    var vertex = vertices[i];
                    place.pose().transformPosition(vertex.worldX(), vertex.worldY(), vertex.worldZ(), drawn.corners[i]);
                    drawn.us[i] = vertex.u();
                    drawn.vs[i] = vertex.v();
                }
                place.transformNormal(polygon.normal(), drawn.normal);
                drawn.face(side++);
            }
        });
    }

    private void face(int side)
    {
        float low = Math.min(Math.min(corners[0].y, corners[1].y), Math.min(corners[2].y, corners[3].y));
        float high = Math.max(Math.max(corners[0].y, corners[1].y), Math.max(corners[2].y, corners[3].y));
        if (low > line + RAGGED || high < line - RAGGED)
        {
            if (under == high < line - RAGGED)
                piece(0, 1, 0, 1);
            return;
        }
        boolean across = Math.abs(corners[3].y - corners[0].y) >= Math.abs(corners[1].y - corners[0].y);
        var wide = corners[across ? 1 : 3];
        var tall = corners[across ? 3 : 1];
        int strips = Math.max(1, Math.round(wide.distance(corners[0]) * 16));
        float rise = tall.y - corners[0].y, pixels = Math.max(1, tall.distance(corners[0]) * 16);
        for (int strip = 0; strip < strips; strip++)
        {
            float from = strip / (float) strips, to = (strip + 1F) / strips;
            float foot = corners[0].y + (wide.y - corners[0].y) * (from + to) / 2, height = line + ragged(side, strip);
            if (Math.abs(rise) < PIXEL)
            {
                if (foot < height == under)
                    strip(across, from, to, 0, 1);
                continue;
            }
            float cut = Math.round(Math.clamp((height - foot) / rise, 0, 1) * pixels) / pixels;
            boolean first = rise > 0 == under;
            if (first ? cut > 0 : cut < 1)
                strip(across, from, to, first ? 0 : cut, first ? Math.min(1, cut) : 1);
        }
    }

    /** Runs of the red two pixels wide or so, some well ahead of the rest. */
    private static float ragged(int side, int strip)
    {
        return RAGGED * (0.65F * (Beat.noise(side, strip / 2) * 2 - 1) + 0.35F * (Beat.noise(side, strip + 90) * 2 - 1));
    }

    private void strip(boolean across, float from, float to, float low, float high)
    {
        if (across)
            piece(from, to, low, high);
        else
            piece(low, high, from, to);
    }

    /** A piece of the face between shares along its first side and its last. */
    private void piece(float a0, float a1, float b0, float b1)
    {
        corner(a0, b0);
        corner(a1, b0);
        corner(a1, b1);
        corner(a0, b1);
    }

    private void corner(float a, float b)
    {
        at.set(corners[0]).add((corners[1].x - corners[0].x) * a + (corners[3].x - corners[0].x) * b, (corners[1].y - corners[0].y) * a + (corners[3].y - corners[0].y) * b,
                (corners[1].z - corners[0].z) * a + (corners[3].z - corners[0].z) * b);
        buffer.addVertex(pose, at.x, at.y, at.z).setColor(0xFFFFFFFF).setUv(us[0] + (us[1] - us[0]) * a + (us[3] - us[0]) * b, vs[0] + (vs[1] - vs[0]) * a + (vs[3] - vs[0]) * b)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, normal.x, normal.y, normal.z);
    }
}
