package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.model.mob.KernacianDragoonModel;
import net.voxelindustry.voidheart.client.render.VoidFireBeamRender;
import net.voxelindustry.voidheart.client.render.state.KernacianDragoonRenderState;
import net.voxelindustry.voidheart.common.content.mob.KernacianDragoon;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Kernacian Dragoon, and its beam drawn by {@link VoidFireBeamRender} from the core inside its opened head.
 */
public class KernacianDragoonRender extends MobRenderer<KernacianDragoon, KernacianDragoonRenderState, KernacianDragoonModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/kernacian_dragoon.png");
    private static final Identifier GLOW = Identifier.fromNamespaceAndPath(MODID, "textures/entity/kernacian_dragoon_glow.png");

    private static final float MODEL_SCALE = 0.9F;

    public KernacianDragoonRender(EntityRendererProvider.Context context)
    {
        super(context, new KernacianDragoonModel(context.bakeLayer(KernacianDragoonModel.LAYER)), 0.8F);
        addLayer(new VoidGlowLayer<>(this, GLOW));
    }

    @Override
    public KernacianDragoonRenderState createRenderState()
    {
        return new KernacianDragoonRenderState();
    }

    @Override
    public Identifier getTextureLocation(KernacianDragoonRenderState state)
    {
        return TEXTURE;
    }

    @Override
    protected void scale(KernacianDragoonRenderState state, PoseStack poseStack)
    {
        poseStack.scale(MODEL_SCALE, MODEL_SCALE, MODEL_SCALE);
    }

    @Override
    public boolean shouldRender(KernacianDragoon dragoon, Frustum culler, double camX, double camY, double camZ, float partialTicks)
    {
        if (super.shouldRender(dragoon, culler, camX, camY, camZ, partialTicks))
            return true;
        return dragoon.isFiring() && culler.isVisible(new AABB(dragoon.beamOrigin(partialTicks), dragoon.beamEnd()).inflate(0.5));
    }

    @Override
    public void extractRenderState(KernacianDragoon dragoon, KernacianDragoonRenderState state, float partialTicks)
    {
        super.extractRenderState(dragoon, state, partialTicks);
        int beam = dragoon.beamTicks();
        KernacianDragoonModel.open(state, beam, dragoon.closingTicks, partialTicks);
        int kick = dragoon.kickTicks();
        state.kick = kick > 0 ? kick + partialTicks : 0;
        state.climb = Mth.lerp(partialTicks, dragoon.climbPoseO, dragoon.climbPose);
        state.climbCycle = Mth.lerp(partialTicks, dragoon.climbCycleO, dragoon.climbCycle);
        for (int i = 0; i < state.grown.length; i++)
            state.grown[i] = Mth.lerp(partialTicks, dragoon.grownO[i], dragoon.grown[i]);

        if (dragoon.isFiring())
        {
            var at = dragoon.getPosition(partialTicks);
            state.beamFrom = dragoon.beamOrigin(partialTicks).subtract(at);
            state.beamTo = dragoon.beamEnd().subtract(at);
            state.beamTicks = beam - KernacianDragoon.BEAM_CHARGE_TICKS + partialTicks;
        }
        else
        {
            state.beamFrom = null;
            state.beamTo = null;
        }
    }

    @Override
    public void submit(KernacianDragoonRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        if (state.beamFrom == null || state.beamTo == null)
            return;

        poseStack.pushPose();
        poseStack.translate(state.beamFrom.x, state.beamFrom.y, state.beamFrom.z);
        VoidFireBeamRender.submit(poseStack, collector, state.beamTo.subtract(state.beamFrom), state.beamTicks);
        poseStack.popPose();
    }
}
