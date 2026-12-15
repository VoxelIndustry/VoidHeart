package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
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
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.model.mob.WyvernModel;
import net.voxelindustry.voidheart.client.render.VoidFireBeamRender;
import net.voxelindustry.voidheart.client.render.state.WyvernRenderState;
import net.voxelindustry.voidheart.common.content.mob.VoidFireBeam;
import net.voxelindustry.voidheart.common.invasion.keep.wyvern.Wyvern;
import net.voxelindustry.voidheart.common.invasion.keep.wyvern.Wyvern.Phase;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Draws a keep's wyvern. Its amber eyes light once it is whole and go out when it is downed; its throat glows through a layer of its own as its breath
 * charges, full while it pours, and dim, ember-like, the rest of the time; its breath is the Dragoon's beam, poured from its maw. Downed it never takes
 * the game's death roll or red flush: its model falls and breaks instead.
 * <p>
 * Both glows are {@code eyes} layers faded through their alpha, which 26.3 blends translucent, with the colour left whole and unlit texels clear.
 */
public class WyvernRender extends MobRenderer<Wyvern, WyvernRenderState, WyvernModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/keep/wyvern.png");
    private static final RenderType EYES    = RenderTypes.eyes(Identifier.fromNamespaceAndPath(MODID, "textures/entity/keep/wyvern_eyes.png"));
    private static final RenderType THROAT  = RenderTypes.eyes(Identifier.fromNamespaceAndPath(MODID, "textures/entity/keep/wyvern_throat.png"));

    private static final float SHADOW = 1.6F;
    /** Its throat between breaths, an ember's glow, flickering a little. */
    private static final float THROAT_IDLE    = 0.25F;
    private static final float THROAT_FLICKER = 0.12F;
    /** How far its jaw hangs open at the first of its charge, and wide once it pours. */
    private static final float JAW_CHARGING = 0.45F;
    /** How far it banks for each degree it turns a tick, and at most. */
    private static final float BANK_PER_DEGREE = 0.06F;
    private static final float MOST_BANK       = 0.7F;
    /** Its wings and its breath reach well past its box. */
    private static final double WINGS_OUT = 3.6;

    public WyvernRender(EntityRendererProvider.Context context)
    {
        super(context, new WyvernModel(context.bakeLayer(WyvernModel.LAYER)), SHADOW);
        addLayer(new RenderLayer<>(this)
        {
            @Override
            public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, WyvernRenderState state, float yRot, float xRot)
            {
                if (state.isInvisible)
                    return;
                if (state.built >= 1 && state.phase != Phase.CRASH && state.phase != Phase.WRECK)
                    collector.order(1).submitModel(getParentModel(), state, poseStack, EYES, lightCoords, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF, null,
                            state.outlineColor);
                if (state.throat > 0)
                    collector.order(1).submitModel(getParentModel(), state, poseStack, THROAT, lightCoords, OverlayTexture.NO_OVERLAY,
                            ARGB.color(Math.round(Mth.clamp(state.throat, 0, 1) * 255), 0xFFFFFF), null, state.outlineColor);
            }
        });
    }

    @Override
    protected void scale(WyvernRenderState state, PoseStack poseStack)
    {
        poseStack.scale(WyvernModel.SCALE, WyvernModel.SCALE, WyvernModel.SCALE);
    }

    @Override
    public WyvernRenderState createRenderState()
    {
        return new WyvernRenderState();
    }

    @Override
    public void extractRenderState(Wyvern wyvern, WyvernRenderState state, float partialTicks)
    {
        super.extractRenderState(wyvern, state, partialTicks);
        state.phase = wyvern.phase();
        state.built = wyvern.built();
        boolean downed = wyvern.isDowned();
        // Its own fall and break stand in for the game's death roll and flush
        state.deathTime = 0;
        state.hasRedOverlay = !downed && wyvern.hurtTime > 0;
        state.downed = downed ? wyvern.deathTime + partialTicks : 0;

        float turn = Mth.wrapDegrees(wyvern.getYRot() - wyvern.yRotO);
        state.bank = Mth.clamp(turn * BANK_PER_DEGREE, -MOST_BANK, MOST_BANK);

        int ticks = wyvern.breathTicks();
        if (ticks > 0 && !downed)
        {
            float charge = Math.min(1, (ticks + partialTicks) / VoidFireBeam.CHARGE_TICKS);
            state.throat = Math.max(THROAT_IDLE, charge);
            state.jaw = wyvern.isBreathing() ? 1 : charge * JAW_CHARGING;
        }
        else
        {
            boolean cold = downed || state.built < 1;
            state.throat = cold ? 0 : THROAT_IDLE + THROAT_FLICKER * Mth.sin(state.ageInTicks * 0.37F + wyvern.getId());
            state.jaw = 0;
        }

        if (wyvern.isBreathing() && !downed)
        {
            var at = wyvern.getPosition(partialTicks);
            state.beamFrom = wyvern.maw(partialTicks).subtract(at);
            state.beamTo = wyvern.breathEnd().subtract(at);
            state.beamTicks = ticks - VoidFireBeam.CHARGE_TICKS + partialTicks;
        }
        else
        {
            state.beamFrom = null;
            state.beamTo = null;
        }
    }

    @Override
    public void submit(WyvernRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        if (state.beamFrom == null || state.beamTo == null)
            return;
        poseStack.pushPose();
        poseStack.translate(state.beamFrom.x, state.beamFrom.y, state.beamFrom.z);
        VoidFireBeamRender.submit(poseStack, collector, state.beamTo.subtract(state.beamFrom), state.beamTicks);
        poseStack.popPose();
    }

    @Override
    protected AABB getBoundingBoxForCulling(Wyvern wyvern, float partialTicks)
    {
        var box = super.getBoundingBoxForCulling(wyvern, partialTicks).inflate(WINGS_OUT, 1, WINGS_OUT);
        return wyvern.breathTicks() > 0 ? box.inflate(VoidFireBeam.RANGE) : box;
    }

    @Override
    public Identifier getTextureLocation(WyvernRenderState state)
    {
        return TEXTURE;
    }
}
