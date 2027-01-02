package net.voxelindustry.voidheart.client.render.overgrowth;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Draws the faces of {@link Lumps} off a sheet 128 pixels a side, a pixel of it for each of theirs. */
public final class LumpRender
{
    static final float PX    = 1 / 16F;
    static final float SHEET = 128;
    /** How far down a patch its middle lies, where what is drawn off it starts at its top: a bud's sides do, laid out from its foot. */
    private static final float MIDDLE = 24;

    private LumpRender()
    {
    }

    /** A face of something standing up from the top of a patch, whose middle across is at {@code u}. */
    static void face(PoseStack.Pose pose, VertexConsumer buffer, Lumps.Face<?> face, float u, float v, int color, int light)
    {
        face(pose, buffer, face, u, v, MIDDLE, color, light);
    }

    /** A face of something longer than its patch, which repeats every {@code tile} pixels and has its corner at {@code u} and {@code v}. */
    static void tiled(PoseStack.Pose pose, VertexConsumer buffer, Lumps.Face<?> face, int tile, int u, int v, int color, int light)
    {
        int along = along(face), down = face.axis() == 0 ? face.a0() : face.b0();
        face(pose, buffer, face, u + Math.floorMod(along, tile) - along, v + Math.floorMod(down, tile) - down, 0, color, light);
    }

    /** Where a face starts along its patch. */
    static int along(Lumps.Face<?> face)
    {
        return face.axis() == 0 ? face.b0() : face.a0();
    }

    /**
     * @param u      where the middle of the patch is across the sheet
     * @param v      where what lies at no height is drawn from, down the sheet
     * @param middle how much further down the middle of what faces up or down is
     */
    static void face(PoseStack.Pose pose, VertexConsumer buffer, Lumps.Face<?> face, float u, float v, float middle, int color, int light)
    {
        face(pose, buffer, face, u, v, middle, SHEET, color, light, OverlayTexture.NO_OVERLAY);
    }

    /** @param sheet how many pixels a side the texture it is drawn off has */
    public static void face(PoseStack.Pose pose, VertexConsumer buffer, Lumps.Face<?> face, float u, float v, float middle, float sheet, int color, int light, int overlay)
    {
        var corners = new float[4][3];
        int first = face.axis() == 0 ? 1 : 0, second = face.axis() == 2 ? 1 : 2;
        // Seen from outside, counter-clockwise: the other two axes turn the other way round facing up or down
        boolean turned = face.positive() == (face.axis() == 1);
        for (int i = 0; i < 4; i++)
        {
            int at = turned ? 3 - i : i;
            corners[i][face.axis()] = face.plane();
            corners[i][first] = at == 1 || at == 2 ? face.a1() : face.a0();
            corners[i][second] = at >= 2 ? face.b1() : face.b0();
        }
        float way = face.positive() ? 1 : -1;
        for (var corner : corners)
        {
            // Its ribs run its length; an end shows whatever of the sheet lies as far out
            float along = face.axis() == 0 ? corner[2] : corner[0], down = face.axis() == 1 ? corner[2] + middle : corner[1];
            buffer.addVertex(pose, corner[0] * PX, corner[1] * PX, corner[2] * PX).setColor(color).setUv((u + along) / sheet, (v + down) / sheet)
                    .setOverlay(overlay).setLight(light)
                    .setNormal(pose, face.axis() == 0 ? way : 0, face.axis() == 1 ? way : 0, face.axis() == 2 ? way : 0);
        }
    }
}
