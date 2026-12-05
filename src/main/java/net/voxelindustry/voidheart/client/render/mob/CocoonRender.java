package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.model.mob.CocoonModel;
import net.voxelindustry.voidheart.client.model.mob.CocoonSacModel;
import net.voxelindustry.voidheart.client.render.state.CocoonRenderState;
import net.voxelindustry.voidheart.common.invasion.BreachCocoon;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The shoggoth's dark mass drawn solid, and over it the veined sac see-through, its thin skin between the veins letting the mass show.
 */
public class CocoonRender extends MobRenderer<BreachCocoon, CocoonRenderState, CocoonModel>
{
    private static final Identifier CORE   = Identifier.fromNamespaceAndPath(MODID, "textures/entity/breach_cocoon_core.png");
    private static final Identifier SAC    = Identifier.fromNamespaceAndPath(MODID, "textures/entity/breach_cocoon.png");
    private static final float      SHADOW = 0.5F;

    public CocoonRender(EntityRendererProvider.Context context)
    {
        super(context, new CocoonModel(context.bakeLayer(CocoonModel.CORE)), SHADOW);
        addLayer(new SacLayer(this, new CocoonSacModel(context.bakeLayer(CocoonSacModel.SAC))));
    }

    @Override
    public CocoonRenderState createRenderState()
    {
        return new CocoonRenderState();
    }

    @Override
    public void extractRenderState(BreachCocoon cocoon, CocoonRenderState state, float partialTicks)
    {
        super.extractRenderState(cocoon, state, partialTicks);
        state.growth = cocoon.growth();
        state.unrest = cocoon.unrest();
        int breaking = cocoon.breakAge();
        state.breaking = breaking < 0 ? 0 : Math.min(1, (breaking + partialTicks) / BreachCocoon.BREAK_TICKS);
        state.cling = cocoon.cling();
    }

    @Override
    public Identifier getTextureLocation(CocoonRenderState state)
    {
        return CORE;
    }

    /**
     * It neither turns to face anything nor leans when it dies: it is a sac on the ground, or hanging from the side of a block, its foot against it.
     */
    @Override
    protected void setupRotations(CocoonRenderState state, PoseStack poseStack, float bodyRot, float scale)
    {
        var cling = state.cling;
        if (cling == null)
            return;
        poseStack.translate(cling.getStepX() * 0.5, 0.45 * scale, cling.getStepZ() * 0.5);
        poseStack.rotate(Axis.YP.rotationDegrees(switch (cling)
        {
            case SOUTH -> 180;
            case EAST -> -90;
            case WEST -> 90;
            default -> 0;
        }));
        poseStack.rotate(Axis.XP.rotationDegrees(90));
    }

    static class SacLayer extends RenderLayer<CocoonRenderState, CocoonModel>
    {
        private final CocoonSacModel sac;

        SacLayer(RenderLayerParent<CocoonRenderState, CocoonModel> parent, CocoonSacModel sac)
        {
            super(parent);
            this.sac = sac;
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, CocoonRenderState state, float yRot, float xRot)
        {
            collector.order(1).submitModel(sac, state, poseStack, RenderTypes.entityTranslucent(SAC), lightCoords, LivingEntityRenderer.getOverlayCoords(state, 0),
                    -1, null, state.outlineColor);
        }
    }
}
