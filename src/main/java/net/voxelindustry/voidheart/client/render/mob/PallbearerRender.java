package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.model.mob.PallbearerModel;
import net.voxelindustry.voidheart.client.render.state.PallbearerRenderState;
import net.voxelindustry.voidheart.common.content.palatine.keeper.Pallbearer;
import net.voxelindustry.voidheart.common.content.palatine.keeper.PallbearerGait;

import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.common.content.palatine.keeper.PallbearerBalance.*;

/**
 * An attendant of the palatine halls, its feet where its limbs' entities are. Sinking, rising and falling, it settles into the stain under it as
 * the ink it is made of runs out of its shape.
 */
public class PallbearerRender extends MobRenderer<Pallbearer, PallbearerRenderState, PallbearerModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/palatine/pallbearer.png");
    /** The order in which a keeper's ink runs out of its shape, the same for them all. */
    static final Identifier KEEPER_FADE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/palatine/keeper_fade.png");
    private static final Identifier GLOW    = Identifier.fromNamespaceAndPath(MODID, "textures/entity/palatine/pallbearer_glow.png");

    private static final RenderType FADING = RenderTypes.entityCutoutDissolve(TEXTURE, KEEPER_FADE);

    private static final float  SHADOW = 3;
    // How low it has settled once wholly gone, and how much wider
    private static final float  FLAT   = 0.4F;
    private static final float  SPREAD = 0.08F;
    // Far enough past its body's box to hold every leg, its mask and its train
    private static final double REACH  = 16;

    public PallbearerRender(EntityRendererProvider.Context context)
    {
        super(context, new PallbearerModel(context.bakeLayer(PallbearerModel.LAYER)), SHADOW);
        addLayer(new VoidGlowLayer<>(this, GLOW, state -> state.presence > 0.6F));
    }

    @Override
    public PallbearerRenderState createRenderState()
    {
        return new PallbearerRenderState();
    }

    @Override
    public void extractRenderState(Pallbearer bearer, PallbearerRenderState state, float partialTicks)
    {
        super.extractRenderState(bearer, state, partialTicks);
        state.height = bearer.height(partialTicks);
        state.presence = bearer.presence(partialTicks);
        // Slain it only darkens into the stone
        if (state.deathTime > 0)
            state.hasRedOverlay = false;

        var middle = bearer.getPosition(partialTicks);
        double yaw = Math.toRadians(state.bodyRot);
        double forwardX = -Math.sin(yaw), forwardZ = Math.cos(yaw);
        for (int leg = 0; leg < PallbearerGait.LEGS; leg++)
        {
            var part = bearer.part(leg);
            if (part == null)
            {
                state.along[leg] = (float) (PallbearerGait.isFront(leg) ? FOOT_ALONG : -FOOT_ALONG);
                state.aside[leg] = (float) (PallbearerGait.side(leg) * FOOT_ASIDE);
                state.up[leg] = 0;
                continue;
            }
            var foot = part.getPosition(partialTicks).subtract(middle);
            state.along[leg] = (float) (foot.x * forwardX + foot.z * forwardZ);
            state.aside[leg] = (float) (-foot.x * forwardZ + foot.z * forwardX);
            state.up[leg] = (float) foot.y;
        }
    }

    @Override
    protected void scale(PallbearerRenderState state, PoseStack poseStack)
    {
        float sunk = 1 - state.presence;
        float eased = sunk * sunk * (3 - 2 * sunk);
        float wide = PallbearerModel.SCALE * (1 + SPREAD * eased);
        poseStack.scale(wide, PallbearerModel.SCALE * Mth.lerp(eased, 1, FLAT), wide);
    }

    @Override
    protected @Nullable RenderType getRenderType(PallbearerRenderState state, boolean visible, boolean translucent, boolean glowing)
    {
        return visible && state.presence < 1 ? FADING : super.getRenderType(state, visible, translucent, glowing);
    }

    @Override
    protected int getModelTint(PallbearerRenderState state)
    {
        return ARGB.white(state.presence);
    }

    @Override
    protected float getFlipDegrees()
    {
        return 0;
    }

    @Override
    protected AABB getBoundingBoxForCulling(Pallbearer bearer, float partialTicks)
    {
        return super.getBoundingBoxForCulling(bearer, partialTicks).inflate(REACH);
    }

    @Override
    protected float getShadowRadius(PallbearerRenderState state)
    {
        return super.getShadowRadius(state) * state.presence;
    }

    @Override
    public Identifier getTextureLocation(PallbearerRenderState state)
    {
        return TEXTURE;
    }
}
