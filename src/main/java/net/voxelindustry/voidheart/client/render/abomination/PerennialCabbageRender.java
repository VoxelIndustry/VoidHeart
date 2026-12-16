package net.voxelindustry.voidheart.client.render.abomination;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.mob.AbominationRender;
import net.voxelindustry.voidheart.client.render.state.AbominationRenderState;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.perennial.PerennialCabbageBlock;
import net.voxelindustry.voidheart.common.content.abomination.perennial.PerennialCabbageTile;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What a Perennial Cabbage's block model can't hold: a flesh cabbage's heart, beating; its creature curled dark inside its last stage, seen through the
 * leaves; and, opening, its four leaves peeling back to the ground while the creature inside unfolds and lightens, until it climbs out.
 */
public class PerennialCabbageRender implements BlockEntityRenderer<PerennialCabbageTile, PerennialCabbageRender.State>
{
    private static final float PIXEL = 1 / 16F;
    /** Each stage's heart, in pixels across and high, as the block models' templates lay it. */
    private static final int[][] HEARTS = { { 3, 3 }, { 6, 5 }, { 8, 7 }, { 10, 9 } };
    /** The last stage's four leaves: how wide each is, how tall, and where it stands off the middle. */
    private static final float LEAF_SPAN   = 14 * PIXEL;
    private static final float LEAF_HEIGHT = 11 * PIXEL;
    private static final float LEAF_OFF    = 5.3F * PIXEL;
    /** How far each leaf leans out closed, as the model leans it, and how far peeled back. */
    private static final float LEAN_CLOSED = 22.5F;
    private static final float LEAN_OPEN   = 84;
    /** How much a flesh heart swells at each beat, and how fast it beats. */
    private static final float BEAT_SWELL  = 0.08F;
    private static final float BEAT_RATE   = 0.22F;
    /** The room inside the last stage the curled creature is shrunk to, in blocks, and how dark it shows through the leaves. */
    private static final float CURLED_WIDTH  = 0.55F;
    private static final float CURLED_HEIGHT = 0.5F;
    private static final int   SHADOW        = 0xFF2A2024;
    /** Opening, the creature grows to this share of the block before it climbs out. */
    private static final float OPEN_GROWN    = 1.5F;

    public static class State extends BlockEntityRenderState
    {
        boolean flesh;
        int stage;
        boolean peeling;
        float peeled;
        float time;
        @Nullable AbominationDesign design;
    }

    public PerennialCabbageRender(BlockEntityRendererProvider.Context context)
    {
    }

    /** An hour of ticks: the animations' clock starts over this often, a float still telling ticks apart well past it. */
    private static final long CLOCK_WRAP = 72_000;

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(PerennialCabbageTile cabbage, State state, float partialTicks, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking)
    {
        BlockEntityRenderer.super.extractRenderState(cabbage, state, partialTicks, camera, breaking);
        var block = cabbage.getBlockState();
        state.flesh = block.getValue(PerennialCabbageBlock.FLESH);
        state.stage = block.getValue(PerennialCabbageBlock.STAGE);
        state.peeling = block.getValue(PerennialCabbageBlock.PEELING);
        long now = cabbage.getLevel() == null ? 0 : cabbage.getLevel().getGameTime();
        // Its beat and the creature's stir run on a clock wrapped short of a float losing ticks, so an old world animates as smoothly as a new one
        state.time = now % CLOCK_WRAP + partialTicks;
        // The peel counts from its start in whole ticks first, then in a float, so it opens smoothly however old the world is
        state.peeled = !state.peeling || cabbage.peelStart() < 0 ? 0
                : Math.clamp((now - cabbage.peelStart() + partialTicks) / PerennialCabbageTile.PEEL_TICKS, 0, 1);
        state.design = cabbage.seed() == null ? null : cabbage.seed().design();
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        boolean last = state.stage == PerennialCabbageTile.LAST_STAGE;
        if (state.flesh && !last && !state.peeling)
            heart(state, poseStack, collector);
        if ((last || state.peeling) && state.design != null)
            curled(state, poseStack, collector);
        if (state.peeling)
            leaves(state, poseStack, collector);
    }

    /** A flesh cabbage's heart, beating under its leaves. */
    private static void heart(State state, PoseStack poseStack, SubmitNodeCollector collector)
    {
        var size = HEARTS[state.stage];
        float beat = Mth.sin(state.time * BEAT_RATE);
        float swell = 1 + BEAT_SWELL * beat * beat * beat * beat;
        float half = size[0] * PIXEL / 2 * swell;
        float top = size[1] * PIXEL * swell;
        var type = RenderTypes.entityCutout(texture("heart", true));
        int light = state.lightCoords;
        collector.submitCustomGeometry(poseStack, type, (matrix, buffer) -> box(matrix, buffer, 0.5F - half, 0, 0.5F - half, 0.5F + half, top, 0.5F + half, light));
    }

    /** The creature curled inside, dark through the leaves; opening, it unfolds and lightens to its own colours. */
    private static void curled(State state, PoseStack poseStack, SubmitNodeCollector collector)
    {
        var design = state.design;
        var dimensions = Abomination.typeOf(design.size()).getDimensions();
        float fit = Math.min(CURLED_WIDTH / dimensions.width(), CURLED_HEIGHT / dimensions.height());
        float grown = Mth.lerp(state.peeled, fit, Math.min(OPEN_GROWN / dimensions.width(), OPEN_GROWN / dimensions.height()) * 0.6F);
        var body = new AbominationRenderState();
        body.design = design;
        body.ageInTicks = state.time;
        // Curled, it barely stirs; unfolding, its legs work as it rises
        body.walkAnimationPos = state.time * 0.05F;
        body.walkAnimationSpeed = state.peeled * 0.4F;
        body.xRot = Mth.lerp(state.peeled, 25, 0);

        var model = AbominationRender.model(design);
        poseStack.pushPose();
        poseStack.translate(0.5F, PIXEL, 0.5F);
        poseStack.scale(grown, grown * Mth.lerp(state.peeled, 0.8F, 1), grown);
        poseStack.rotate(Axis.YP.rotationDegrees((design.seed() & 0xFF) * 1.4F));
        poseStack.scale(-1, -1, 1);
        poseStack.translate(0, -1.501F, 0);
        int tint = ARGB.srgbLerp(state.peeled, SHADOW, 0xFFFFFFFF);
        collector.submitModel(model, body, poseStack, model.renderType(AbominationRender.texture(design.form(), design.blood())), state.lightCoords,
                OverlayTexture.NO_OVERLAY, tint, null, 0);
        AbominationRender.submitGraft(model, body, poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, tint, 0);
        poseStack.popPose();
    }

    /** The four leaves of the last stage, each hinged at its foot, peeling back from leaning to lying nearly flat. */
    private static void leaves(State state, PoseStack poseStack, SubmitNodeCollector collector)
    {
        float eased = 1 - (1 - state.peeled) * (1 - state.peeled);
        float lean = Mth.lerp(eased, LEAN_CLOSED, LEAN_OPEN);
        var type = RenderTypes.entityCutout(texture("leaf", state.flesh));
        int light = state.lightCoords;
        for (int side = 0; side < 4; side++)
        {
            poseStack.pushPose();
            poseStack.translate(0.5F, 0, 0.5F);
            poseStack.rotate(Axis.YP.rotationDegrees(side * 90));
            // Hinged at its foot, the leaf on the south side leans out southward
            poseStack.translate(0, 0, LEAF_OFF);
            poseStack.rotate(Axis.XP.rotationDegrees(lean));
            collector.submitCustomGeometry(poseStack, type, (matrix, buffer) ->
            {
                float half = LEAF_SPAN / 2;
                // Both faces, each wound to face out its own side, so the leaf reads from inside the cabbage and out
                vertex(matrix, buffer, -half, 0, 0, 0, 1, light, 0, 0, 1);
                vertex(matrix, buffer, half, 0, 0, 1, 1, light, 0, 0, 1);
                vertex(matrix, buffer, half, LEAF_HEIGHT, 0, 1, 1 - LEAF_HEIGHT / 1, light, 0, 0, 1);
                vertex(matrix, buffer, -half, LEAF_HEIGHT, 0, 0, 1 - LEAF_HEIGHT / 1, light, 0, 0, 1);
            });
            poseStack.popPose();
        }
    }

    private static Identifier texture(String part, boolean flesh)
    {
        return Identifier.fromNamespaceAndPath(MODID, "textures/block/perennial_" + part + "_" + (flesh ? "flesh" : "earth") + ".png");
    }

    /** A box with each face showing the whole texture, wound counter-clockwise from outside. */
    private static void box(PoseStack.Pose matrix, VertexConsumer buffer, float x0, float y0, float z0, float x1, float y1, float z1, int light)
    {
        // North and south
        quad(matrix, buffer, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, light, 0, 0, -1);
        quad(matrix, buffer, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, light, 0, 0, 1);
        // West and east
        quad(matrix, buffer, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, light, -1, 0, 0);
        quad(matrix, buffer, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, light, 1, 0, 0);
        // Top
        quad(matrix, buffer, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, light, 0, 1, 0);
    }

    private static void quad(PoseStack.Pose matrix, VertexConsumer buffer, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy,
                             float cz, float dx, float dy, float dz, int light, float nx, float ny, float nz)
    {
        vertex(matrix, buffer, ax, ay, az, 0, 1, light, nx, ny, nz);
        vertex(matrix, buffer, bx, by, bz, 1, 1, light, nx, ny, nz);
        vertex(matrix, buffer, cx, cy, cz, 1, 0, light, nx, ny, nz);
        vertex(matrix, buffer, dx, dy, dz, 0, 0, light, nx, ny, nz);
    }

    private static void vertex(PoseStack.Pose matrix, VertexConsumer buffer, float x, float y, float z, float u, float v, int light, float nx, float ny,
                               float nz)
    {
        buffer.addVertex(matrix, x, y, z)
                .setColor(0xFFFFFFFF)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(matrix, nx, ny, nz);
    }

    @Override
    public boolean shouldRenderOffScreen()
    {
        return false;
    }
}
