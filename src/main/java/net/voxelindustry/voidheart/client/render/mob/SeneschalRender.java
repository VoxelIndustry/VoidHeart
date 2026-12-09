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
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.model.mob.SeneschalModel;
import net.voxelindustry.voidheart.common.content.palace.Seneschal;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Draws the Seneschal, and while it draws its blade back to riposte, a glint running up the blade's edge to the spike's tip: one {@code eyes} pass of
 * the model in the frame of the glint's run, clear everywhere but a few texels of steel.
 */
public class SeneschalRender extends MobRenderer<Seneschal, SeneschalRenderState, SeneschalModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/seneschal.png");
    private static final int GLINT_FRAMES = 4;
    private static final RenderType[] GLINT = new RenderType[GLINT_FRAMES];
    private static final float SHADOW = 0.5F;
    private static final int GLINT_COLOR = 0xFFFFFFFF;

    static
    {
        for (int frame = 0; frame < GLINT_FRAMES; frame++)
            GLINT[frame] = RenderTypes.eyes(Identifier.fromNamespaceAndPath(MODID, "textures/entity/seneschal_glint_" + frame + ".png"));
    }

    public SeneschalRender(EntityRendererProvider.Context context)
    {
        super(context, new SeneschalModel(context.bakeLayer(SeneschalModel.LAYER)), SHADOW);
        addLayer(new RenderLayer<>(this)
        {
            @Override
            public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, SeneschalRenderState state, float yRot, float xRot)
            {
                float glint = SeneschalModel.glint(state);
                if (state.isInvisible || glint < 0)
                    return;
                int frame = Mth.clamp((int) (glint * GLINT_FRAMES), 0, GLINT_FRAMES - 1);
                collector.order(1).submitModel(getParentModel(), state, poseStack, GLINT[frame], lightCoords, OverlayTexture.NO_OVERLAY, GLINT_COLOR, null,
                        state.outlineColor);
            }
        });
    }

    @Override
    public SeneschalRenderState createRenderState()
    {
        return new SeneschalRenderState();
    }

    @Override
    public void extractRenderState(Seneschal seneschal, SeneschalRenderState state, float partialTicks)
    {
        super.extractRenderState(seneschal, state, partialTicks);
        state.stance = seneschal.stance();
        state.move = seneschal.move();
        state.poseTicks = seneschal.poseTicks() + partialTicks;
        int slam = seneschal.slamTicks();
        state.slam = slam > 0 ? slam + partialTicks : 0;
        state.guarding = seneschal.isAggressive();
    }

    @Override
    public Identifier getTextureLocation(SeneschalRenderState state)
    {
        return TEXTURE;
    }
}
