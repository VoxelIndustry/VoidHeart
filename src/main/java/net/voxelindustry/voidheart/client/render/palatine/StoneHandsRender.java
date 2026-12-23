package net.voxelindustry.voidheart.client.render.palatine;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.model.mob.StoneHandsModel;
import net.voxelindustry.voidheart.common.content.palatine.mask.StoneHands;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The hands the Handmaiden's Mask calls out of a wall, sized to whom they hold and closing where it stands. The wall hides what of them is still in it.
 */
public class StoneHandsRender extends EntityRenderer<StoneHands, StoneHandsRender.State>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/palatine/handmaiden.png");
    /** How big they are against the model for a foe of no width, how much bigger for each block of it, and the bounds of that. */
    private static final float SMALL = 0.4F, PER_WIDTH = 0.35F, SMALLEST = 0.5F, BIGGEST = 1.4F;
    private static final double AROUND = 2.5;

    public static class State extends EntityRenderState
    {
        public float yaw, scale = 1;
        /** Half their foe's width and how far its middle is from the wall, in the model's pixels. */
        public float half, reach;
        public float out, grip;
    }

    private final StoneHandsModel model;

    public StoneHandsRender(EntityRendererProvider.Context context)
    {
        super(context);
        model = new StoneHandsModel(context.bakeLayer(StoneHandsModel.LAYER));
        shadowRadius = 0;
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    protected AABB getBoundingBoxForCulling(StoneHands hands, float partialTicks)
    {
        return super.getBoundingBoxForCulling(hands, partialTicks).inflate(AROUND);
    }

    @Override
    public void extractRenderState(StoneHands hands, State state, float partialTicks)
    {
        super.extractRenderState(hands, state, partialTicks);
        state.yaw = hands.getYRot();
        state.out = hands.out(partialTicks);
        state.grip = hands.grip(partialTicks);
        var foe = hands.foe();
        // Gone, they draw back from where it was
        if (foe == null)
        {
            state.reach = Math.max(state.reach, 6);
            return;
        }
        double width = foe.getBbWidth();
        state.scale = (float) Mth.clamp(SMALL + PER_WIDTH * width, SMALLEST, BIGGEST);
        double off = foe.getPosition(partialTicks).subtract(hands.position()).dot(Vec3.directionFromRotation(0, state.yaw));
        state.half = (float) (width / 2 * 16 / state.scale);
        state.reach = (float) (Mth.clamp(off, width / 2, width / 2 + AROUND) * 16 / state.scale);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        if (state.out <= 0)
            return;
        poseStack.pushPose();
        poseStack.rotate(Axis.YP.rotationDegrees(180 - state.yaw));
        poseStack.scale(-state.scale, -state.scale, state.scale);
        collector.submitModel(model, state, poseStack, model.renderType(TEXTURE), state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}
