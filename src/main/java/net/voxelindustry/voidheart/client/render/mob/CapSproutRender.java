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
import net.voxelindustry.voidheart.client.model.mob.CapSproutModel;
import net.voxelindustry.voidheart.client.render.state.CapSproutRenderState;
import net.voxelindustry.voidheart.common.content.mycosis.CapSowing;
import net.voxelindustry.voidheart.common.content.mycosis.CapSprout;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Draws a sprout of the Cap Mother's, its gills glowing brighter as it grows and blazing, throbbing, once ripe, so a player sees which to weed first.
 */
public class CapSproutRender extends MobRenderer<CapSprout, CapSproutRenderState, CapSproutModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/cap_sprout.png");
    private static final RenderType GLOW = RenderTypes.eyes(Identifier.fromNamespaceAndPath(MODID, "textures/entity/cap_sprout_glow.png"));

    private static final float SHADOW = 0.2F;
    /** How strong its glow is as a speck, grown, and at the burst. */
    private static final float GLOW_SPECK = 0.15F;
    private static final float GLOW_GROWN = 0.55F;
    private static final float GLOW_THROB = 0.2F;

    public CapSproutRender(EntityRendererProvider.Context context)
    {
        super(context, new CapSproutModel(context.bakeLayer(CapSproutModel.LAYER)), SHADOW);
        addLayer(new RenderLayer<>(this)
        {
            @Override
            public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, CapSproutRenderState state, float yRot, float xRot)
            {
                if (state.isInvisible)
                    return;
                float throb = state.swell > 0 ? (0.5F + 0.5F * Mth.sin(state.ageInTicks * Mth.lerp(state.swell, 0.5F, 1.6F))) * GLOW_THROB : 0;
                float strength = Mth.clamp(Mth.lerp(state.growth, GLOW_SPECK, GLOW_GROWN) + state.swell * (1 - GLOW_GROWN - GLOW_THROB) + throb, 0, 1);
                collector.order(1).submitModel(getParentModel(), state, poseStack, GLOW, lightCoords, OverlayTexture.NO_OVERLAY,
                        ARGB.color(Math.round(strength * 255), 0xFFFFFF), null, state.outlineColor);
            }
        });
    }

    @Override
    public CapSproutRenderState createRenderState()
    {
        return new CapSproutRenderState();
    }

    @Override
    public void extractRenderState(CapSprout sprout, CapSproutRenderState state, float partialTicks)
    {
        super.extractRenderState(sprout, state, partialTicks);
        float age = sprout.age() + partialTicks;
        state.growth = CapSowing.growth(age);
        state.swell = CapSowing.swell(age);
        state.lean = (sprout.getId() * 0x9E3779B9 >>> 16 & 0xFF) / 127.5F - 1;
    }

    @Override
    protected boolean shouldShowName(CapSprout sprout, double distanceSqr)
    {
        return false;
    }

    @Override
    public Identifier getTextureLocation(CapSproutRenderState state)
    {
        return TEXTURE;
    }
}
