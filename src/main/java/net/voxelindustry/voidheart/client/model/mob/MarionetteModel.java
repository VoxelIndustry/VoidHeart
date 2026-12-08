package net.voxelindustry.voidheart.client.model.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.render.state.MarionetteRenderState;
import net.voxelindustry.voidheart.common.content.marionette.MarionetteRig;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * A puppet of painted wood: head, body, two arms and two legs hung from the root, each a separate piece on its pins. Its limbs sit where its strings hold them;
 * one whose string is cut drops loose, and a puppet with none left falls into a heap of its pieces.
 * <p>
 * The point each string ties to is given on its part in the part's own pixels, so the strings follow the limbs however they move.
 */
public abstract class MarionetteModel extends EntityModel<MarionetteRenderState>
{
    // How long a limb takes to drop once its string snaps, in ticks
    private static final float DROP_TICKS = 4;
    private static final float HEAD_DROP = 0.7F;
    private static final float BACK_DROP = 0.3F;
    private static final float LEG_DANGLE = 0.5F;
    private static final float LEG_RATE = 0.55F;
    private static final float TWITCH = 0.12F;
    private static final float HEAP_TICKS = 8;

    protected final ModelPart head;
    protected final ModelPart body;
    protected final ModelPart rightArm;
    protected final ModelPart leftArm;
    protected final ModelPart rightLeg;
    protected final ModelPart leftLeg;

    protected MarionetteModel(ModelPart root)
    {
        super(root);
        head = root.getChild("head");
        body = root.getChild("body");
        rightArm = root.getChild("right_arm");
        leftArm = root.getChild("left_arm");
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
    }

    /** The part a string ties to. */
    protected ModelPart limbPart(MarionetteRig.Limb limb)
    {
        return switch (limb)
        {
            case HEAD -> head;
            case BACK -> body;
            case RIGHT_HAND -> rightArm;
            case LEFT_HAND -> leftArm;
        };
    }

    /** Where on {@link #limbPart} the string ties, in the part's own pixels. */
    protected abstract Vector3fc limbPoint(MarionetteRig.Limb limb);

    /**
     * Where a string ties on the posed model, in the space {@code poseStack} draws the model in.
     */
    public Vector3f anchor(MarionetteRig.Limb limb, PoseStack poseStack)
    {
        poseStack.pushPose();
        root().translateAndRotate(poseStack);
        limbPart(limb).translateAndRotate(poseStack);
        var point = limbPoint(limb);
        var anchor = poseStack.last().pose().transformPosition(point.x() / 16, point.y() / 16, point.z() / 16, new Vector3f());
        poseStack.popPose();
        return anchor;
    }

    @Override
    public void setupAnim(MarionetteRenderState state)
    {
        super.setupAnim(state);

        head.yRot = state.yRot * Mth.DEG_TO_RAD * 0.6F;
        head.xRot = state.xRot * Mth.DEG_TO_RAD * 0.6F;

        // Its feet only brush the floor, so its legs dangle after it rather than stride
        float dangle = Mth.cos(state.walkAnimationPos * LEG_RATE) * Math.min(1, state.walkAnimationSpeed) * LEG_DANGLE;
        rightLeg.xRot = dangle;
        leftLeg.xRot = -dangle * 0.7F;

        pose(state);

        // Jerked at the start of each lurch, as if the hand above twitched
        float twitch = state.stepPhase < 0.15F ? (1 - state.stepPhase / 0.15F) * TWITCH : 0;
        rightArm.zRot += twitch;
        leftArm.zRot -= twitch;
        head.zRot += twitch * 0.5F;

        var anchors = state.kind.anchors();
        for (int i = 0; i < anchors.size(); i++)
        {
            if (!state.isCut(i))
                continue;
            float drop = Mth.clamp(state.cutAge[i] / DROP_TICKS, 0, 1);
            drop(anchors.get(i).limb(), drop);
        }

        if (state.collapsed && state.deathTime > 0)
            heap(Mth.clamp(state.deathTime / HEAP_TICKS, 0, 1));
    }

    /** Lays the limbs out as their strings hold them, and swings what it strikes with. */
    protected abstract void pose(MarionetteRenderState state);

    /** A limb whose string has snapped falls loose, {@code drop} from zero to one. */
    protected void drop(MarionetteRig.Limb limb, float drop)
    {
        switch (limb)
        {
            case HEAD -> head.xRot = Mth.lerp(drop, head.xRot, HEAD_DROP);
            case BACK -> body.xRot = Mth.lerp(drop, body.xRot, BACK_DROP);
            case RIGHT_HAND -> hang(rightArm, drop);
            case LEFT_HAND -> hang(leftArm, drop);
        }
    }

    private static void hang(ModelPart arm, float drop)
    {
        arm.xRot = Mth.lerp(drop, arm.xRot, 0.1F);
        arm.yRot = Mth.lerp(drop, arm.yRot, 0);
        arm.zRot = Mth.lerp(drop, arm.zRot, 0);
    }

    /**
     * Its pieces drop to the boards in a heap once nothing holds it up.
     */
    protected void heap(float fall)
    {
        float floor = 24;
        body.y = Mth.lerp(fall, body.y, floor - 5);
        body.xRot = Mth.lerp(fall, body.xRot, 1.45F);
        head.y = Mth.lerp(fall, head.y, floor - 4);
        head.z = Mth.lerp(fall, head.z, -6);
        head.xRot = Mth.lerp(fall, head.xRot, 0.9F);
        head.zRot = Mth.lerp(fall, head.zRot, 0.6F);
        rightArm.y = Mth.lerp(fall, rightArm.y, floor - 2);
        rightArm.xRot = Mth.lerp(fall, rightArm.xRot, 1.57F);
        rightArm.yRot = Mth.lerp(fall, rightArm.yRot, 0.9F);
        rightArm.zRot = Mth.lerp(fall, rightArm.zRot, 0);
        leftArm.y = Mth.lerp(fall, leftArm.y, floor - 2);
        leftArm.xRot = Mth.lerp(fall, leftArm.xRot, 1.57F);
        leftArm.yRot = Mth.lerp(fall, leftArm.yRot, -1.2F);
        leftArm.zRot = Mth.lerp(fall, leftArm.zRot, 0);
        rightLeg.y = Mth.lerp(fall, rightLeg.y, floor - 2);
        rightLeg.xRot = Mth.lerp(fall, rightLeg.xRot, -1.57F);
        rightLeg.yRot = Mth.lerp(fall, rightLeg.yRot, 0.4F);
        leftLeg.y = Mth.lerp(fall, leftLeg.y, floor - 2);
        leftLeg.xRot = Mth.lerp(fall, leftLeg.xRot, -1.57F);
        leftLeg.yRot = Mth.lerp(fall, leftLeg.yRot, -0.7F);
    }
}
