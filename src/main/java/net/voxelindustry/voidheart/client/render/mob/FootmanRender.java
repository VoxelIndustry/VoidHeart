package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.model.mob.FootmanMaskModel;
import net.voxelindustry.voidheart.client.model.mob.FootmanModel;
import net.voxelindustry.voidheart.client.render.state.FootmanRenderState;
import net.voxelindustry.voidheart.common.content.palatine.footman.Footman;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.common.content.palatine.footman.FootmanBalance.*;

/** A foot soldier of the palatine halls. Its mask turns and rolls on its own while it stands still, and is what is left of it once its body has run to ink. */
public class FootmanRender extends MobRenderer<Footman, FootmanRenderState, FootmanModel>
{
    private static final Identifier TEXTURE   = Identifier.fromNamespaceAndPath(MODID, "textures/entity/palatine/footman.png");
    private static final Identifier MASK      = Identifier.fromNamespaceAndPath(MODID, "textures/entity/palatine/footman_mask.png");
    private static final Identifier MASK_GLOW = Identifier.fromNamespaceAndPath(MODID, "textures/entity/palatine/footman_mask_glow.png");
    private static final RenderType FADING    = RenderTypes.entityCutoutDissolve(TEXTURE, PallbearerRender.KEEPER_FADE);
    private static final RenderType CRUMBLING = RenderTypes.entityCutoutDissolve(MASK, PallbearerRender.KEEPER_FADE);

    private static final float SHADOW = 0.4F;
    /** How far its mask alone goes round to look, up or down too, before its hood comes after it, and how far that goes. */
    private static final float MASK_ROUND = 62, MASK_NOD = 40, HOOD_ROUND = 75;

    public FootmanRender(EntityRendererProvider.Context context)
    {
        super(context, new FootmanModel(context.bakeLayer(FootmanModel.LAYER)), SHADOW);
        addLayer(new MaskLayer(this, new FootmanMaskModel(context.bakeLayer(FootmanMaskModel.LAYER))));
    }

    @Override
    public FootmanRenderState createRenderState()
    {
        return new FootmanRenderState();
    }

    @Override
    public void extractRenderState(Footman footman, FootmanRenderState state, float partialTicks)
    {
        super.extractRenderState(footman, state, partialTicks);
        state.maskRoll = footman.rolled(partialTicks);
        state.maskYaw = 0;
        state.maskPitch = 0;
        state.hoodYaw = 0;
        float turned = footman.turned(partialTicks);
        var watched = footman.watched();
        if (watched != null && turned != 0)
        {
            var to = watched.getEyePosition(partialTicks).subtract(footman.getEyePosition(partialTicks));
            float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-to.x, to.z)) - state.bodyRot - state.yRot);
            float pitch = (float) Math.toDegrees(-Math.atan2(to.y, Math.hypot(to.x, to.z)));
            float round = Mth.clamp(yaw, -MASK_ROUND, MASK_ROUND);
            state.maskYaw = round * turned;
            state.maskPitch = Mth.clamp(pitch, -MASK_NOD, MASK_NOD) * turned;
            // The hood follows without the bounces
            state.hoodYaw = Mth.clamp(yaw - round, -HOOD_ROUND, HOOD_ROUND) * Mth.clamp(turned, 0, 1);
        }
        state.atPost = footman.phase() != Footman.Phase.HUNT;
        state.blow = footman.blowTime(partialTicks);
        state.dying = state.deathTime > 0 ? state.deathTime : -1;
        state.presence = state.deathTime > 0 ? Math.max(0, 1 - state.deathTime / INK_TICKS) : 1;
        // Eased, or most of it is gone in the first few ticks
        state.maskPresence = Mth.sqrt(Mth.clamp((DEATH_TICKS - state.deathTime) / CRUMBLE_TICKS, 0, 1));
        if (state.deathTime > 0)
            state.hasRedOverlay = false;
    }

    @Override
    protected @Nullable RenderType getRenderType(FootmanRenderState state, boolean visible, boolean translucent, boolean glowing)
    {
        if (state.presence <= 0)
            return null;
        return visible && state.presence < 1 ? FADING : super.getRenderType(state, visible, translucent, glowing);
    }

    @Override
    protected int getModelTint(FootmanRenderState state)
    {
        return ARGB.white(state.presence);
    }

    @Override
    protected float getFlipDegrees()
    {
        return 0;
    }

    @Override
    protected float getShadowRadius(FootmanRenderState state)
    {
        return super.getShadowRadius(state) * state.presence;
    }

    @Override
    public Identifier getTextureLocation(FootmanRenderState state)
    {
        return TEXTURE;
    }

    /** The mask, and the faint light it keeps so that a rank of them is made out in the dark. */
    private static final class MaskLayer extends RenderLayer<FootmanRenderState, FootmanModel>
    {
        private final FootmanMaskModel mask;

        MaskLayer(RenderLayerParent<FootmanRenderState, FootmanModel> parent, FootmanMaskModel mask)
        {
            super(parent);
            this.mask = mask;
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, FootmanRenderState state, float yRot, float xRot)
        {
            if (state.isInvisible || state.maskPresence <= 0)
                return;
            var type = state.maskPresence < 1 ? CRUMBLING : RenderTypes.entityCutout(MASK);
            int overlay = OverlayTexture.pack(0, OverlayTexture.v(state.hasRedOverlay));
            collector.submitModel(mask, state, poseStack, type, lightCoords, overlay, ARGB.white(state.maskPresence), null, state.outlineColor);
            if (state.dying < 0)
                collector.order(1).submitModel(mask, state, poseStack, RenderTypes.eyes(MASK_GLOW), lightCoords, OverlayTexture.NO_OVERLAY, -1, null, 0);
        }
    }
}
