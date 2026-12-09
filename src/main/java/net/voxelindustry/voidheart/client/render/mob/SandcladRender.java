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
import net.voxelindustry.voidheart.client.model.mob.SandcladModel;
import net.voxelindustry.voidheart.common.content.glassed.Sandclad;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Draws the Sandclad, its glass whole while it is clad and cracked once it is bare, and over it the faint amber of its eyes and of the heart of its
 * rib cage: one {@code eyes} pass of the model, clear everywhere else.
 */
public class SandcladRender extends MobRenderer<Sandclad, SandcladRenderState, SandcladModel>
{
    private static final Identifier CLAD = Identifier.fromNamespaceAndPath(MODID, "textures/entity/sandclad.png");
    private static final Identifier BARE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/sandclad_bare.png");
    private static final RenderType GLOW = RenderTypes.eyes(Identifier.fromNamespaceAndPath(MODID, "textures/entity/sandclad_glow.png"));
    private static final float SHADOW = 0.7F;
    private static final int GLOW_COLOR = 0xFFFFFFFF;

    public SandcladRender(EntityRendererProvider.Context context)
    {
        super(context, new SandcladModel(context.bakeLayer(SandcladModel.LAYER)), SHADOW);
        addLayer(new RenderLayer<>(this)
        {
            @Override
            public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, SandcladRenderState state, float yRot, float xRot)
            {
                if (state.isInvisible)
                    return;
                collector.order(1).submitModel(getParentModel(), state, poseStack, GLOW, lightCoords, OverlayTexture.NO_OVERLAY, GLOW_COLOR, null, state.outlineColor);
            }
        });
    }

    @Override
    public SandcladRenderState createRenderState()
    {
        return new SandcladRenderState();
    }

    @Override
    public void extractRenderState(Sandclad sandclad, SandcladRenderState state, float partialTicks)
    {
        super.extractRenderState(sandclad, state, partialTicks);
        state.plates = sandclad.plates();
        state.bare = sandclad.isBare();
        state.gathering = sandclad.isGathering();
        int sweep = sandclad.sweepTicks();
        state.sweep = sweep > 0 ? sweep + partialTicks : 0;
        int lunge = sandclad.lungeTicks();
        state.lunge = lunge > 0 ? lunge + partialTicks : 0;
        int stun = sandclad.stunTicks();
        state.stun = stun > 0 ? stun + partialTicks : 0;
    }

    @Override
    public Identifier getTextureLocation(SandcladRenderState state)
    {
        return state.bare ? BARE : CLAD;
    }
}
