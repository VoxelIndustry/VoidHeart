package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.model.mob.ForgeMasterModel;
import net.voxelindustry.voidheart.client.model.mob.HighSeneschalModel;
import net.voxelindustry.voidheart.common.content.palatine.boss.BossRemnant;
import net.voxelindustry.voidheart.common.content.palatine.boss.PalatineBoss;

/**
 * What is left where one of the halls' bosses fell: the High Seneschal's staff, standing by itself on its foot, its socket still alight, or the forge
 * master's hammer, standing on its head.
 */
public class BossRemnantRender extends EntityRenderer<BossRemnant, BossRemnantRender.State>
{
    /** Its foot is sunk a little in the floor, and it leans. */
    private static final float SUNK = 0.35F, LEANS = 5;
    private static final double TALL = 12;

    public static class State extends EntityRenderState
    {
        float yaw;
        PalatineBoss boss = PalatineBoss.SENESCHAL;
    }

    private final ModelPart staff, hammer;

    public BossRemnantRender(EntityRendererProvider.Context context)
    {
        super(context);
        staff = context.bakeLayer(HighSeneschalModel.STAFF);
        hammer = context.bakeLayer(ForgeMasterModel.HAMMER);
        shadowRadius = 0.5F;
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(BossRemnant remnant, State state, float partialTicks)
    {
        super.extractRenderState(remnant, state, partialTicks);
        state.yaw = remnant.getYRot(partialTicks);
        state.boss = remnant.boss();
    }

    @Override
    public boolean shouldRender(BossRemnant remnant, Frustum culler, double camX, double camY, double camZ, float partialTicks)
    {
        return remnant.isRisen() && super.shouldRender(remnant, culler, camX, camY, camZ, partialTicks);
    }

    @Override
    protected AABB getBoundingBoxForCulling(BossRemnant remnant, float partialTicks)
    {
        return super.getBoundingBoxForCulling(remnant, partialTicks).inflate(2, 0, 2).expandTowards(0, TALL, 0);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        poseStack.pushPose();
        boolean forge = state.boss == PalatineBoss.FORGE_MASTER;
        var part = forge ? hammer : staff;
        poseStack.translate(0, 1.5F - (forge ? 0.1F : SUNK), 0);
        poseStack.rotate(Axis.YP.rotationDegrees(180 - state.yaw));
        poseStack.rotate(Axis.ZP.rotationDegrees(LEANS));
        poseStack.scale(-1, -1, 1);
        collector.submitModelPart(part, poseStack, RenderTypes.entityCutout(forge ? ForgeMasterRender.TEXTURE : HighSeneschalRender.TEXTURE), state.lightCoords, OverlayTexture.NO_OVERLAY, null);
        collector.order(1).submitModelPart(part, poseStack, RenderTypes.eyes(forge ? ForgeMasterRender.GLOW : HighSeneschalRender.GLOW), LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null);
        poseStack.popPose();
    }
}
