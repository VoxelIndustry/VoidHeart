package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.model.mob.UndertowModel;
import net.voxelindustry.voidheart.client.render.state.UndertowRenderState;
import net.voxelindustry.voidheart.common.content.voidtemple.Undertow;
import net.voxelindustry.voidheart.common.content.voidtemple.UndertowBreath;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Draws the Undertow, and over it its glow: the violet seams of its core and the edges of its shards, faint while its core is shut, gathering as it draws
 * breath and blazing while its core stands open. {@code eyes} blends translucent in 26.3, so the strength goes in the alpha, as the Foreman's seams do. One
 * model pass for the glow.
 */
public class UndertowRender extends MobRenderer<Undertow, UndertowRenderState, UndertowModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/undertow.png");
    private static final RenderType GLOW = RenderTypes.eyes(Identifier.fromNamespaceAndPath(MODID, "textures/entity/undertow_glow.png"));

    private static final float SHADOW = 0.5F;
    /** How strong the glow is shut, what drawing breath adds, and how long its core takes to open and to shut, as shares of the out-breath. */
    private static final float GLOW_SHUT = 0.25F;
    private static final float GLOW_GATHER = 0.3F;
    private static final float OPENING = 0.12F;
    private static final float SHUTTING = 0.3F;
    /** How far its flung shards reach past its box. */
    private static final double FLUNG_REACH = 0.5;

    public UndertowRender(EntityRendererProvider.Context context)
    {
        super(context, new UndertowModel(context.bakeLayer(UndertowModel.LAYER)), SHADOW);
        addLayer(new RenderLayer<>(this)
        {
            @Override
            public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, UndertowRenderState state, float yRot, float xRot)
            {
                if (state.isInvisible)
                    return;
                float gather = state.phase == UndertowBreath.Phase.IN ? state.progress * GLOW_GATHER : 0;
                float strength = Mth.clamp(GLOW_SHUT + gather + (1 - GLOW_SHUT) * state.open, 0, 1);
                collector.order(1).submitModel(getParentModel(), state, poseStack, GLOW, lightCoords, OverlayTexture.NO_OVERLAY,
                        ARGB.color(Math.round(strength * 255), 0xFFFFFF), null, state.outlineColor);
            }
        });
    }

    @Override
    public UndertowRenderState createRenderState()
    {
        return new UndertowRenderState();
    }

    @Override
    public void extractRenderState(Undertow undertow, UndertowRenderState state, float partialTicks)
    {
        super.extractRenderState(undertow, state, partialTicks);
        int breath = undertow.breath();
        // The partial tick carries the breath between ticks, unless it would carry it over into the next phase early
        float at = breath + partialTicks;
        var phase = UndertowBreath.phaseAt(breath);
        state.phase = phase;
        state.progress = UndertowBreath.phaseAt((int) Math.floor(at)) == phase ? progressAt(at, phase) : 1;
        state.open = phase == UndertowBreath.Phase.OUT ? opening(state.progress) : 0;
    }

    private static float progressAt(float at, UndertowBreath.Phase phase)
    {
        return switch (phase)
        {
            case REST -> at / UndertowBreath.REST_TICKS;
            case IN -> (at - UndertowBreath.REST_TICKS) / UndertowBreath.IN_TICKS;
            case OUT -> (at - UndertowBreath.REST_TICKS - UndertowBreath.IN_TICKS) / UndertowBreath.OUT_TICKS;
        };
    }

    private static float opening(float progress)
    {
        if (progress < OPENING)
            return progress / OPENING;
        if (progress > 1 - SHUTTING)
            return (1 - progress) / SHUTTING;
        return 1;
    }

    @Override
    protected AABB getBoundingBoxForCulling(Undertow undertow, float partialTicks)
    {
        return super.getBoundingBoxForCulling(undertow, partialTicks).inflate(FLUNG_REACH);
    }

    @Override
    public Identifier getTextureLocation(UndertowRenderState state)
    {
        return TEXTURE;
    }
}
