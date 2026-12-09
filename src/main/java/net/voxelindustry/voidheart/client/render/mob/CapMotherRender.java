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
import net.voxelindustry.voidheart.client.model.mob.CapMotherModel;
import net.voxelindustry.voidheart.client.render.state.CapMotherRenderState;
import net.voxelindustry.voidheart.common.content.mycosis.CapMother;
import net.voxelindustry.voidheart.common.content.mycosis.CapSowing;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Draws the Cap Mother, and over it the embers of its burning cap: its gills and rim smoulder, flickering, and flare as it gathers spores to sow. {@code
 * eyes} blends translucent in 26.3, so the strength goes in the alpha, as the Foreman's seams do. One model pass for the glow.
 */
public class CapMotherRender extends MobRenderer<CapMother, CapMotherRenderState, CapMotherModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/cap_mother.png");
    private static final RenderType GLOW = RenderTypes.eyes(Identifier.fromNamespaceAndPath(MODID, "textures/entity/cap_mother_glow.png"));

    private static final float SHADOW = 0.8F;
    /** How strong its embers smoulder, how far they flicker, and what gathering spores adds. */
    private static final float GLOW_BASE = 0.7F;
    private static final float GLOW_FLICKER = 0.15F;
    private static final float GLOW_GATHER = 0.3F;

    public CapMotherRender(EntityRendererProvider.Context context)
    {
        super(context, new CapMotherModel(context.bakeLayer(CapMotherModel.LAYER)), SHADOW);
        addLayer(new RenderLayer<>(this)
        {
            @Override
            public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, CapMotherRenderState state, float yRot, float xRot)
            {
                if (state.isInvisible)
                    return;
                float flicker = (Mth.sin(state.ageInTicks * 0.9F) * 0.6F + Mth.sin(state.ageInTicks * 2.3F + 1.7F) * 0.4F) * GLOW_FLICKER;
                float gather = state.action == CapMother.Action.SOW ? Mth.clamp(state.actionAge / CapSowing.SOW_THROW, 0, 1) * GLOW_GATHER : 0;
                float strength = Mth.clamp(GLOW_BASE + flicker + gather, 0, 1);
                collector.order(1).submitModel(getParentModel(), state, poseStack, GLOW, lightCoords, OverlayTexture.NO_OVERLAY,
                        ARGB.color(Math.round(strength * 255), 0xFFFFFF), null, state.outlineColor);
            }
        });
    }

    @Override
    public CapMotherRenderState createRenderState()
    {
        return new CapMotherRenderState();
    }

    @Override
    public void extractRenderState(CapMother mother, CapMotherRenderState state, float partialTicks)
    {
        super.extractRenderState(mother, state, partialTicks);
        state.action = mother.action();
        state.actionAge = state.action == CapMother.Action.NONE ? 0 : Math.min(mother.actionTicks() + partialTicks, state.action.ticks);
    }

    @Override
    public Identifier getTextureLocation(CapMotherRenderState state)
    {
        return TEXTURE;
    }
}
