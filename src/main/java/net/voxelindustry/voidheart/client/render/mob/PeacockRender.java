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
import net.voxelindustry.voidheart.client.model.mob.PeacockModel;
import net.voxelindustry.voidheart.common.content.geode.Peacock;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Draws the Peacock, and over it the light of the gem eyes in its train and of its own eye: one {@code eyes} pass of the model, clear everywhere
 * else, so an empty socket stays dark.
 */
public class PeacockRender extends MobRenderer<Peacock, PeacockRenderState, PeacockModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/peacock.png");
    private static final RenderType GLOW = RenderTypes.eyes(Identifier.fromNamespaceAndPath(MODID, "textures/entity/peacock_glow.png"));
    private static final float SHADOW = 0.8F;
    private static final int GLOW_COLOR = 0xFFFFFFFF;

    public PeacockRender(EntityRendererProvider.Context context)
    {
        super(context, new PeacockModel(context.bakeLayer(PeacockModel.LAYER)), SHADOW);
        addLayer(new RenderLayer<>(this)
        {
            @Override
            public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, PeacockRenderState state, float yRot, float xRot)
            {
                if (state.isInvisible)
                    return;
                collector.order(1).submitModel(getParentModel(), state, poseStack, GLOW, lightCoords, OverlayTexture.NO_OVERLAY, GLOW_COLOR, null, state.outlineColor);
            }
        });
    }

    @Override
    public PeacockRenderState createRenderState()
    {
        return new PeacockRenderState();
    }

    @Override
    public void extractRenderState(Peacock peacock, PeacockRenderState state, float partialTicks)
    {
        super.extractRenderState(peacock, state, partialTicks);
        state.gems = peacock.gems();
        int fan = peacock.fanTicks();
        state.fan = fan > 0 ? fan + partialTicks : 0;
        int graze = peacock.grazeTicks();
        state.graze = graze > 0 ? graze + partialTicks : 0;
        int peck = peacock.peckTicks();
        state.peck = peck > 0 ? peck + partialTicks : 0;
    }

    @Override
    public Identifier getTextureLocation(PeacockRenderState state)
    {
        return TEXTURE;
    }
}
