package net.voxelindustry.voidheart.client.render.energy.pearl;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.client.render.ForgePreviewRender;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import org.joml.Vector3f;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The press's lens: an upside-down lenticular cloud between a ripe pearl and the vessel under it, a stack of lens-shaped layers widest under the pearl
 * and narrowing as they sink, each squeezed into the vessel in turn. Tinted the essence's colour and faint, blended so it keeps its hue by day, with a
 * faint added glow that only shows at night. The vessel shows a little larger through it, the light bent by the pearl's pull.
 * <p>
 * Each layer is three octagonal discs one through the other, each narrower and thicker than the last, so its edge is thin and its middle full, as a
 * lens is. The layers are thick enough for the stack to read as one cloud with gaps between its plates, rather than as loose discs.
 */
public final class CoalescingLensRender
{
    private static final Identifier LENS_TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/coalescence/lens.png");

    // How many layers the cloud holds, and ticks between one reaching the vessel and the next
    private static final int   LAYERS        = 4;
    private static final float LAYER_TICKS   = 40;
    // Radius of a layer just under the pearl and as it presses into the vessel, and half its thickness at the middle just under the pearl
    private static final float TOP_RADIUS    = 0.55F;
    private static final float BOTTOM_RADIUS = 0.2F;
    private static final float TOP_HALF      = 2.6F / 16;
    // A layer's three tiers, outermost first: radius and half thickness as shares of the layer's
    private static final float[] TIER_RADIUS = {1, 0.72F, 0.42F};
    private static final float[] TIER_HALF   = {0.3F, 0.65F, 1};
    // How far under the pearl's centre the cloud starts, and how far above the vessel's floor it presses into it, its finial's top
    private static final float BELOW_PEARL   = 0.3F;
    private static final float VESSEL_TOP    = 13F / 16;
    // Shares of the way down a layer takes to appear under the pearl and to sink into the vessel
    private static final float FADE_IN       = 0.15F;
    private static final float FADE_OUT      = 0.2F;
    private static final int   TINT_ALPHA    = 70;
    private static final int   GLOW_ALPHA    = 22;
    // The vessel through the cloud: how much larger, and how faint its ghost
    private static final float BENT_SCALE    = 1.12F;
    private static final int   BENT_ALPHA    = 70;
    private static final int   FULL_BRIGHT   = 0xF000F0;
    private static final float SIDE_U        = 0.2F;

    /**
     * @param top         the pearl's centre, in its block
     * @param vesselBelow how many blocks below the vessel stands
     * @param color       the essence's colour, as 0xRRGGBB
     * @param vessel      the vessel's state, for its ghost
     */
    public record Input(Vector3f top, int vesselBelow, int color, double time, int light, BlockState vessel)
    {
    }

    private CoalescingLensRender()
    {
    }

    public static void submit(Input input, PoseStack poseStack, SubmitNodeCollector collector)
    {
        float topY = input.top().y - BELOW_PEARL;
        float bottomY = -input.vesselBelow() + VESSEL_TOP;
        if (bottomY >= topY)
            return;

        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.tint(LENS_TEXTURE),
                (pose, buffer) -> layers(input, topY, bottomY, TINT_ALPHA, input.light(), pose, buffer));
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.radiant(LENS_TEXTURE),
                (pose, buffer) -> layers(input, topY, bottomY, GLOW_ALPHA, FULL_BRIGHT, pose, buffer));
        submitBent(input, poseStack, collector);
    }

    private static void layers(Input input, float topY, float bottomY, int alpha, int light, PoseStack.Pose pose, VertexConsumer buffer)
    {
        // Wrapped over a whole cycle in double first, so the phase keeps its precision in an old world
        float cycle = (float) ((input.time() % (LAYERS * (double) LAYER_TICKS)) / LAYER_TICKS);
        for (int layer = 0; layer < LAYERS; layer++)
        {
            // Each layer a step further down than the one above it, all sinking together
            float down = ((cycle + layer) / LAYERS) % 1;
            float y = topY + (bottomY - topY) * down;
            float radius = TOP_RADIUS + (BOTTOM_RADIUS - TOP_RADIUS) * down;
            // Squeezed as it narrows, it flattens as well
            float half = TOP_HALF * radius / TOP_RADIUS;
            float shown = Math.min(1, down / FADE_IN) * Math.min(1, (1 - down) / FADE_OUT);
            int color = ARGB.color(Math.round(alpha * shown), input.color());
            for (int tier = 0; tier < TIER_RADIUS.length; tier++)
                disc(pose, buffer, input.top().x, y, input.top().z, radius * TIER_RADIUS[tier], half * TIER_HALF[tier], color, light);
        }
    }

    /** An octagonal disc centred on x, y, z: its top, its bottom and its eight sides, the texture laid flat across it. */
    private static void disc(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float radius, float half, int color, int light)
    {
        var corners = new float[16];
        for (int i = 0; i < 8; i++)
        {
            double angle = Math.PI / 8 + i * Math.PI / 4;
            corners[i * 2] = (float) Math.cos(angle) * radius;
            corners[i * 2 + 1] = (float) Math.sin(angle) * radius;
        }
        // Top and bottom as four quads each, fanning from the first corner
        for (int i = 1; i < 7; i += 2)
        {
            face(pose, buffer, x, y + half, z, corners, radius, new int[] { 0, i, i + 1, i + 2 }, 1, color, light);
            face(pose, buffer, x, y - half, z, corners, radius, new int[] { 0, i + 2, i + 1, i }, -1, color, light);
        }
        for (int i = 0; i < 8; i++)
        {
            int j = (i + 1) % 8;
            float ax = x + corners[i * 2], az = z + corners[i * 2 + 1];
            float bx = x + corners[j * 2], bz = z + corners[j * 2 + 1];
            float nx = (corners[i * 2] + corners[j * 2]) / 2, nz = (corners[i * 2 + 1] + corners[j * 2 + 1]) / 2;
            // The sides take a sliver of the texture's middle band
            vertex(pose, buffer, ax, y + half, az, SIDE_U, 0.5F, nx, 0, nz, color, light);
            vertex(pose, buffer, ax, y - half, az, SIDE_U, 0.55F, nx, 0, nz, color, light);
            vertex(pose, buffer, bx, y - half, bz, SIDE_U + 0.05F, 0.55F, nx, 0, nz, color, light);
            vertex(pose, buffer, bx, y + half, bz, SIDE_U + 0.05F, 0.5F, nx, 0, nz, color, light);
        }
    }

    private static void face(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float[] corners, float radius, int[] order, int normalY,
                             int color, int light)
    {
        for (int index : order)
        {
            float cx = corners[index * 2];
            float cz = corners[index * 2 + 1];
            vertex(pose, buffer, x + cx, y, z + cz, 0.5F + cx / radius / 2, 0.5F + cz / radius / 2, 0, normalY, 0, color, light);
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, float nx, float ny, float nz, int color,
                               int light)
    {
        buffer.addVertex(pose, x, y, z)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, nx, ny, nz);
    }

    /** The vessel's ghost a little larger around it, as the cloud bends the light coming off it. */
    private static void submitBent(Input input, PoseStack poseStack, SubmitNodeCollector collector)
    {
        var quads = ForgePreviewRender.quadsOf(input.vessel());
        var instance = new QuadInstance();
        instance.setColor(ARGB.color(BENT_ALPHA, 0xFFFFFF));
        instance.setLightCoords(input.light());
        instance.setOverlayCoords(OverlayTexture.NO_OVERLAY);

        poseStack.pushPose();
        poseStack.translate(0.5F, -input.vesselBelow() + 6F / 16, 0.5F);
        poseStack.scale(BENT_SCALE, BENT_SCALE, BENT_SCALE);
        poseStack.translate(-0.5F, -6F / 16, -0.5F);
        collector.submitCustomGeometry(poseStack, RenderTypes.translucentMovingBlock(), (pose, buffer) ->
        {
            for (var quad : quads)
                buffer.putBakedQuad(pose, quad, instance);
        });
        poseStack.popPose();
    }
}
