package net.voxelindustry.voidheart.client.curse;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

/**
 * The player model posed as the psalm's figure. The pose is applied in {@link #setupAnim}, since the renderer poses a submitted model again when it draws it.
 */
public final class PsalmFigureModel extends PlayerModel
{
    private static final float ARM_SPREAD = 0.1F;

    public PsalmFigureModel(ModelPart root, boolean slim)
    {
        super(root, slim);
    }

    @Override
    public void setupAnim(AvatarRenderState state)
    {
        super.setupAnim(state);
        if (!(state instanceof Pose pose))
            return;
        rightArm.xRot = pose.rightArmPitch;
        leftArm.xRot = pose.leftArmPitch;
        rightArm.yRot = -ARM_SPREAD;
        leftArm.yRot = ARM_SPREAD;
        rightArm.zRot = 0;
        leftArm.zRot = 0;
        head.zRot = pose.headTilt;
    }

    public static final class Pose extends AvatarRenderState
    {
        public float rightArmPitch;
        public float leftArmPitch;
        public float headTilt;
    }
}
