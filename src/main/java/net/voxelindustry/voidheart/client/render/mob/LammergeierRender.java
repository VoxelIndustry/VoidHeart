package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.model.mob.LammergeierModel;
import net.voxelindustry.voidheart.client.render.state.LammergeierRenderState;
import net.voxelindustry.voidheart.client.util.MathUtil;
import net.voxelindustry.voidheart.common.content.monastery.Lammergeier;
import net.voxelindustry.voidheart.common.content.monastery.LammergeierFlight.Phase;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Draws the Lammergeier, and under it, on whatever ground lies below, the shadow of its spread wings: how a player on a terrace knows it is overhead before
 * they hear it. The shadow is one translucent quad a hair over the ground, fading the higher it circles.
 */
public class LammergeierRender extends MobRenderer<Lammergeier, LammergeierRenderState, LammergeierModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/lammergeier.png");
    private static final RenderType SHADOW = RenderTypes.entityTranslucent(Identifier.fromNamespaceAndPath(MODID, "textures/entity/lammergeier_shadow.png"));

    private static final float VANILLA_SHADOW = 0.6F;
    /** How far down its shadow is cast, and how dark it is close under it and far. */
    private static final int SHADOW_REACH = 40;
    private static final float SHADOW_NEAR_ALPHA = 0.6F;
    private static final float SHADOW_FAR_ALPHA = 0.15F;
    /** The shadow's size, across the wings and along the body, in blocks. */
    private static final float SHADOW_SPAN = 5.2F;
    private static final float SHADOW_LENGTH = 2.6F;
    private static final float SHADOW_LIFT = 0.02F;
    /** Below this it stands too close over the ground for its own shadow: the game's round one does. */
    private static final float SHADOW_LEAST = 1.2F;
    /** How far it banks for each degree it turns a tick, and at most. */
    private static final float BANK_PER_DEGREE = 0.09F;
    private static final float MOST_BANK = 0.6F;

    public LammergeierRender(EntityRendererProvider.Context context)
    {
        super(context, new LammergeierModel(context.bakeLayer(LammergeierModel.LAYER)), VANILLA_SHADOW);
    }

    @Override
    public LammergeierRenderState createRenderState()
    {
        return new LammergeierRenderState();
    }

    @Override
    public void extractRenderState(Lammergeier bird, LammergeierRenderState state, float partialTicks)
    {
        super.extractRenderState(bird, state, partialTicks);
        state.phase = bird.phase();
        state.groundDepth = groundDepth(bird, state.y);
        state.grounded = state.phase == Phase.FEED && !Float.isNaN(state.groundDepth) && state.groundDepth < 0.4F;
        state.pecking = state.grounded;
        state.diveSweep = state.phase == Phase.DIVE ? 1 : 0;
        float turn = Mth.wrapDegrees(bird.getYRot() - bird.yRotO);
        state.bank = state.grounded ? 0 : Mth.clamp(turn * BANK_PER_DEGREE, -MOST_BANK, MOST_BANK);
    }

    private static float groundDepth(Lammergeier bird, double y)
    {
        var level = bird.level();
        var pos = BlockPos.containing(bird.getX(), y + 0.5, bird.getZ()).mutable();
        for (int down = 0; down < SHADOW_REACH; down++)
        {
            pos.move(0, -1, 0);
            var shape = level.getBlockState(pos).getCollisionShape(level, pos);
            if (!shape.isEmpty())
                return (float) (y - (pos.getY() + shape.max(Direction.Axis.Y)));
        }
        return Float.NaN;
    }

    @Override
    public void submit(LammergeierRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        float depth = state.groundDepth;
        if (Float.isNaN(depth) || depth < SHADOW_LEAST || state.isInvisible)
            return;
        float alpha = Mth.lerp(Mth.clamp(depth / SHADOW_REACH, 0, 1), SHADOW_NEAR_ALPHA, SHADOW_FAR_ALPHA);
        int color = ARGB.color(Math.round(alpha * 255), 0xFFFFFF);
        float halfSpan = SHADOW_SPAN / 2;
        float halfLength = SHADOW_LENGTH / 2;
        poseStack.pushPose();
        poseStack.translate(0, -depth + SHADOW_LIFT, 0);
        poseStack.rotate(MathUtil.quatFromAngleDegrees(-state.bodyRot, MathUtil.POSITIVE_Y));
        collector.submitCustomGeometry(poseStack, SHADOW, (pose, buffer) ->
        {
            vertex(pose, buffer, -halfSpan, -halfLength, 0, 0, color, state.lightCoords);
            vertex(pose, buffer, -halfSpan, halfLength, 0, 1, color, state.lightCoords);
            vertex(pose, buffer, halfSpan, halfLength, 1, 1, color, state.lightCoords);
            vertex(pose, buffer, halfSpan, -halfLength, 1, 0, color, state.lightCoords);
        });
        poseStack.popPose();
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float z, float u, float v, int color, int light)
    {
        buffer.addVertex(pose, x, 0, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
    }

    @Override
    protected AABB getBoundingBoxForCulling(Lammergeier bird, float partialTicks)
    {
        // Its wings reach well past its box, and its shadow lies far below it
        var box = super.getBoundingBoxForCulling(bird, partialTicks).inflate(2.6, 0.5, 2.6);
        return box.setMinY(box.minY - SHADOW_REACH);
    }

    @Override
    public Identifier getTextureLocation(LammergeierRenderState state)
    {
        return TEXTURE;
    }
}
