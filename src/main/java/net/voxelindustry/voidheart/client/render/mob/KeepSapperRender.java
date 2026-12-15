package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.model.mob.FallenModel;
import net.voxelindustry.voidheart.client.model.mob.SapperChargeModel;
import net.voxelindustry.voidheart.client.render.state.FallenRenderState;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepSapper;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A sapper: a Fallen Novice with its charge strapped high on its back until it sets it, its lens dark until then.
 */
public class KeepSapperRender extends FallenRender<KeepSapper>
{
    public static class State extends FallenRenderState
    {
        public boolean carrying;
    }

    public KeepSapperRender(EntityRendererProvider.Context context)
    {
        super(context, FallenModel.NOVICE, Identifier.fromNamespaceAndPath(MODID, "textures/entity/fallen_novice.png"), null);
        addLayer(new CarriedCharge(this, new SapperChargeModel(context.bakeLayer(SapperChargeModel.LAYER))));
    }

    @Override
    public FallenRenderState createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(KeepSapper sapper, FallenRenderState state, float partialTicks)
    {
        super.extractRenderState(sapper, state, partialTicks);
        ((State) state).carrying = sapper.carrying();
    }

    private static class CarriedCharge extends RenderLayer<FallenRenderState, FallenModel>
    {
        /** Where the charge's back sits on the novice's: the top of its back plate, the plate's outer face. */
        private static final float TOP  = 1;
        private static final float BACK = 3.5F;

        private final SapperChargeModel charge;

        CarriedCharge(RenderLayerParent<FallenRenderState, FallenModel> parent, SapperChargeModel charge)
        {
            super(parent);
            this.charge = charge;
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, FallenRenderState state, float yRot, float xRot)
        {
            if (!(state instanceof State sapper) || !sapper.carrying)
                return;
            poseStack.pushPose();
            poseStack.translate(0, (TOP - 17) / 16F, BACK / 16F);
            poseStack.rotate(Axis.YP.rotationDegrees(180));
            collector.submitModel(charge, 0F, poseStack, RenderTypes.entityCutout(SapperChargeModel.TEXTURE), lightCoords,
                    OverlayTexture.NO_OVERLAY, -1, null, state.outlineColor);
            poseStack.popPose();
        }
    }
}
