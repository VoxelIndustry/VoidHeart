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
import net.voxelindustry.voidheart.client.model.mob.PenitentModel;
import net.voxelindustry.voidheart.common.content.saltpits.Penitent;
import net.voxelindustry.voidheart.common.content.saltpits.PenitentRules.Hood;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Draws the Penitent in its soaked or its dried sackcloth, and over it the lamp's flame and the faint glint under its hood: one {@code eyes} pass of the
 * model, clear everywhere but the lamp's panes and the eyes. Near gas the flame is drawn tall and blue.
 */
public class PenitentRender extends MobRenderer<Penitent, PenitentRenderState, PenitentModel>
{
    private static final Identifier SOAKED = Identifier.fromNamespaceAndPath(MODID, "textures/entity/penitent.png");
    private static final Identifier DRY = Identifier.fromNamespaceAndPath(MODID, "textures/entity/penitent_dry.png");
    private static final RenderType LAMP = RenderTypes.eyes(Identifier.fromNamespaceAndPath(MODID, "textures/entity/penitent_lamp.png"));
    private static final RenderType LAMP_GAS = RenderTypes.eyes(Identifier.fromNamespaceAndPath(MODID, "textures/entity/penitent_lamp_gas.png"));
    private static final float SHADOW = 0.5F;
    private static final int LAMP_COLOR = 0xFFFFFFFF;

    public PenitentRender(EntityRendererProvider.Context context)
    {
        super(context, new PenitentModel(context.bakeLayer(PenitentModel.LAYER)), SHADOW);
        addLayer(new RenderLayer<>(this)
        {
            @Override
            public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, PenitentRenderState state, float yRot, float xRot)
            {
                if (state.isInvisible)
                    return;
                collector.order(1).submitModel(getParentModel(), state, poseStack, state.nearGas ? LAMP_GAS : LAMP, lightCoords, OverlayTexture.NO_OVERLAY,
                        LAMP_COLOR, null, state.outlineColor);
            }
        });
    }

    @Override
    public PenitentRenderState createRenderState()
    {
        return new PenitentRenderState();
    }

    @Override
    public void extractRenderState(Penitent penitent, PenitentRenderState state, float partialTicks)
    {
        super.extractRenderState(penitent, state, partialTicks);
        state.hood = penitent.hood();
        state.nearGas = penitent.nearGas();
        int hook = penitent.hookTicks();
        state.hook = hook > 0 ? hook + partialTicks : 0;
        int jab = penitent.jabTicks();
        state.jab = jab > 0 ? jab + partialTicks : 0;
        int stagger = penitent.staggerTicks();
        state.stagger = stagger > 0 ? stagger + partialTicks : 0;
    }

    @Override
    public Identifier getTextureLocation(PenitentRenderState state)
    {
        return state.hood == Hood.DRY ? DRY : SOAKED;
    }
}
