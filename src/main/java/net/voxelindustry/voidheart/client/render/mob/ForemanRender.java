package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.model.mob.ForemanModel;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.common.content.foundry.Foreman;
import net.voxelindustry.voidheart.common.content.foundry.ForemanHeat;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Draws the Foreman, the glow of its firebox through the seams of its plates, its visor and its hammer's head, coloured by its heat, and while it vents
 * a jet of steam from each flank.
 * <p>
 * The glow is two {@code eyes} passes over the whole model whose textures light the seams differently, weighted against each other on a slow wobble, so
 * each seam flickers on a beat of its own. {@code eyes} blends translucent in 26.3, so the weight goes in the alpha and the colour stays whole: dimming the
 * colour would paint the seams a dull tan instead of letting the iron show through. Each jet is a few crossed planes in a tint render type, as the Kernacian Mess's floor vents are, laid along its
 * flank instead of up. Two model passes and eight quads a Foreman.
 */
public class ForemanRender extends MobRenderer<Foreman, ForemanRenderState, ForemanModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/foreman.png");
    private static final RenderType GLOW_A = RenderTypes.eyes(Identifier.fromNamespaceAndPath(MODID, "textures/entity/foreman_glow_a.png"));
    private static final RenderType GLOW_B = RenderTypes.eyes(Identifier.fromNamespaceAndPath(MODID, "textures/entity/foreman_glow_b.png"));
    private static final RenderType STEAM = VoidHeartRenderTypes.tint(Identifier.fromNamespaceAndPath(MODID, "textures/entity/atelier_steam.png"));

    private static final float SHADOW = 0.8F;
    /** How fast the two glow frames trade places, and how deep the trade goes, as a share of the glow. */
    private static final float FLICKER_RATE = 0.37F;
    private static final float FLICKER_DEPTH = 0.5F;

    /** A jet: where it leaves its flank, its height, how long it reaches, how wide it is at its root and its end, and how its steam scrolls and wobbles. */
    private static final float JET_FROM = 0.72F;
    private static final float JET_HEIGHT = 1.45F;
    private static final float JET_LENGTH = (float) (ForemanHeat.STEAM_FROM + ForemanHeat.STEAM_REACH) - JET_FROM + 0.4F;
    private static final float JET_ROOT_WIDTH = 0.45F;
    private static final float JET_END_WIDTH = 1.5F;
    private static final float JET_WOBBLE = 0.15F;
    private static final float JET_SCROLL = 0.35F;
    private static final float JET_BUILD_TICKS = 3;
    private static final int JET_PLANES = 4;
    private static final int STEAM_COLOR = 0xF0F2F6;
    private static final float JET_ALPHA_ROOT = 0.9F;
    private static final float JET_ALPHA_END = 0.05F;

    public ForemanRender(EntityRendererProvider.Context context)
    {
        super(context, new ForemanModel(context.bakeLayer(ForemanModel.LAYER)), SHADOW);
        addLayer(new RenderLayer<>(this)
        {
            @Override
            public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, ForemanRenderState state, float yRot, float xRot)
            {
                if (state.isInvisible)
                    return;
                int glow = ForemanHeat.glow(state.glowHeat);
                float wobble = 0.5F + 0.5F * (Mth.sin(state.ageInTicks * FLICKER_RATE + state.flickerPhase) * 0.6F
                        + Mth.sin(state.ageInTicks * FLICKER_RATE * 2.3F + state.flickerPhase * 1.7F) * 0.4F);
                float a = 1 - FLICKER_DEPTH * wobble;
                float b = 1 - FLICKER_DEPTH * (1 - wobble);
                collector.order(1).submitModel(getParentModel(), state, poseStack, GLOW_A, lightCoords, OverlayTexture.NO_OVERLAY, scaled(glow, a), null,
                        state.outlineColor);
                collector.order(1).submitModel(getParentModel(), state, poseStack, GLOW_B, lightCoords, OverlayTexture.NO_OVERLAY, scaled(glow, b), null,
                        state.outlineColor);
            }
        });
    }

    private static int scaled(int color, float factor)
    {
        return ARGB.color(Math.round(Mth.clamp(factor, 0, 1) * 255), color);
    }

    @Override
    public ForemanRenderState createRenderState()
    {
        return new ForemanRenderState();
    }

    @Override
    public void extractRenderState(Foreman foreman, ForemanRenderState state, float partialTicks)
    {
        super.extractRenderState(foreman, state, partialTicks);
        int vent = foreman.ventTicks();
        state.vent = vent > 0 ? vent + partialTicks : 0;
        state.plates = foreman.plates();
        int hammer = foreman.hammerTicks();
        int tongs = foreman.tongsTicks();
        state.hammer = hammer > 0 ? hammer + partialTicks : 0;
        state.tongs = tongs > 0 ? tongs + partialTicks : 0;
        state.windup = ForemanHeat.windupTicks(foreman.stage());
        state.flickerPhase = (foreman.getId() * 2.399F) % Mth.TWO_PI;

        // Opened, its firebox shows white whatever its heat, and the glow sinks back to its heat as the plates shut
        state.glowHeat = foreman.shownHeat(partialTicks);
    }

    @Override
    public Identifier getTextureLocation(ForemanRenderState state)
    {
        return TEXTURE;
    }

    @Override
    public void submit(ForemanRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        if (state.isInvisible || state.vent <= 0)
            return;
        float held = state.vent - ForemanHeat.VENT_OPEN_TICKS;
        float shut = ForemanHeat.VENT_OPEN_TICKS + ForemanHeat.VENT_HOLD_TICKS + ForemanHeat.VENT_CLOSE_TICKS - state.vent;
        float strength = Mth.clamp(held / JET_BUILD_TICKS, 0, 1) * Mth.clamp(shut / ForemanHeat.VENT_CLOSE_TICKS, 0, 1);
        if (strength <= 0)
            return;

        poseStack.pushPose();
        poseStack.rotateDegrees(Axis.YP, 180 - state.bodyRot);
        collector.submitCustomGeometry(poseStack, STEAM, (pose, buffer) ->
        {
            for (int side = -1; side <= 1; side += 2)
                jet(pose, buffer, side, strength, state.ageInTicks);
        });
        poseStack.popPose();
    }

    /**
     * A jet out of one flank, along x in the frame turned to its body, its planes crossed about its axis and widening as the steam spreads.
     */
    private static void jet(PoseStack.Pose pose, VertexConsumer buffer, int side, float strength, float age)
    {
        float length = JET_LENGTH * strength;
        float x0 = side * JET_FROM;
        float x1 = side * (JET_FROM + length);
        float wobble = 1 + JET_WOBBLE * Mth.sin(age * 0.8F + side * 1.3F);
        float root = JET_ROOT_WIDTH / 2;
        float end = JET_END_WIDTH * wobble / 2;
        float scroll = -age * JET_SCROLL;
        int rootColor = ARGB.color(Math.round(255 * JET_ALPHA_ROOT * strength), STEAM_COLOR);
        int endColor = ARGB.color(Math.round(255 * JET_ALPHA_END), STEAM_COLOR);
        for (int plane = 0; plane < JET_PLANES; plane++)
        {
            float angle = Mth.PI * plane / JET_PLANES;
            float dy = Mth.cos(angle), dz = Mth.sin(angle);
            vertex(pose, buffer, x0, JET_HEIGHT - dy * root, -dz * root, scroll, 0, rootColor);
            vertex(pose, buffer, x1, JET_HEIGHT - dy * end, -dz * end, scroll + length / 2, 0, endColor);
            vertex(pose, buffer, x1, JET_HEIGHT + dy * end, dz * end, scroll + length / 2, 1, endColor);
            vertex(pose, buffer, x0, JET_HEIGHT + dy * root, dz * root, scroll, 1, rootColor);
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int color)
    {
        buffer.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(pose, 0, 1, 0);
    }
}
