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
import net.voxelindustry.voidheart.client.model.mob.AurochsModel;
import net.voxelindustry.voidheart.common.content.rime.Aurochs;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Draws the Aurochs, and over it the faint light held in the void-ice of its horns: one {@code eyes} pass of the model, clear everywhere but the ice.
 */
public class AurochsRender extends MobRenderer<Aurochs, AurochsRenderState, AurochsModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/aurochs.png");
    private static final RenderType ICE = RenderTypes.eyes(Identifier.fromNamespaceAndPath(MODID, "textures/entity/aurochs_ice.png"));
    private static final float SHADOW = 1.0F;
    private static final int ICE_COLOR = 0xFFFFFFFF;

    public AurochsRender(EntityRendererProvider.Context context)
    {
        super(context, new AurochsModel(context.bakeLayer(AurochsModel.LAYER)), SHADOW);
        addLayer(new RenderLayer<>(this)
        {
            @Override
            public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, AurochsRenderState state, float yRot, float xRot)
            {
                if (state.isInvisible)
                    return;
                collector.order(1).submitModel(getParentModel(), state, poseStack, ICE, lightCoords, OverlayTexture.NO_OVERLAY, ICE_COLOR, null, state.outlineColor);
            }
        });
    }

    @Override
    public AurochsRenderState createRenderState()
    {
        return new AurochsRenderState();
    }

    @Override
    public void extractRenderState(Aurochs aurochs, AurochsRenderState state, float partialTicks)
    {
        super.extractRenderState(aurochs, state, partialTicks);
        state.phase = aurochs.phase();
        state.phaseTicks = aurochs.phaseTicks() + partialTicks;
        int gore = aurochs.goreTicks();
        state.gore = gore > 0 ? gore + partialTicks : 0;
        int breath = aurochs.breathTicks();
        state.breath = breath > 0 ? breath + partialTicks : 0;
    }

    @Override
    public Identifier getTextureLocation(AurochsRenderState state)
    {
        return TEXTURE;
    }
}
