package net.voxelindustry.voidheart.client.body.shedskin;

import org.joml.Matrix3f;
import org.joml.Vector3f;

/** How an empty skin stands: a player's six boxes leant over their hips, in the model's own pixels with y down and the soles kept on the ground. */
public record HuskSlump(Joint body, Joint head, Joint rightArm, Joint leftArm, Joint rightLeg, Joint leftLeg)
{
    public record Joint(float x, float y, float z, float xRot, float yRot, float zRot)
    {
    }

    public static final float GROUND = 24, LEG = 12, TORSO = 12;

    private static final float HIP_X = 1.9F, SHOULDER_X = 5, SHOULDER_Y = 2;
    private static final float SPLAY = 0.24F, SPLAY_TORN = 0.24F, SPLAY_FALLEN = 1.42F;
    private static final float LEAN = 0.17F, LEAN_TORN = 0.34F, LEAN_FALLEN = 1.5F;
    private static final float SIDE = 0.07F, SIDE_TORN = 0.1F;
    private static final float HANG = 0.42F, HANG_TORN = 0.4F, HEAD_TILT = 0.2F, HEAD_TURN = 0.16F;
    private static final float ARM_OUT = 0.04F, ARM_FALLEN = -1.5F;
    private static final float KNOCK_LEAN = 0.16F, KNOCK_SIDE = 0.12F, KNOCK_ARM = 0.5F;

    /** Each from 0 to 1, but {@code knock}, which a blow throws either way from -1. */
    public static HuskSlump of(float settled, float torn, float knock, float fallen)
    {
        float splay = mix(fallen, settled * (SPLAY + SPLAY_TORN * torn), SPLAY_FALLEN);
        float lean = mix(fallen, settled * (LEAN + LEAN_TORN * torn), LEAN_FALLEN) + knock * KNOCK_LEAN;
        float side = (1 - fallen) * settled * (SIDE + SIDE_TORN * torn) + knock * KNOCK_SIDE;
        var hips = new Vector3f(0, GROUND - LEG * (float) Math.cos(splay), 0);
        var over = new Matrix3f().rotateZ(side).rotateX(lean);
        var neck = at(hips, over, 0, -TORSO);
        var right = at(hips, over, -SHOULDER_X, SHOULDER_Y - TORSO);
        var left = at(hips, over, SHOULDER_X, SHOULDER_Y - TORSO);
        float hang = Math.min(lean + settled * (HANG + HANG_TORN * torn), LEAN_FALLEN);
        float arms = mix(fallen, 0, ARM_FALLEN) + knock * KNOCK_ARM;
        return new HuskSlump(
                new Joint(neck.x, neck.y, neck.z, lean, 0, side),
                new Joint(neck.x, neck.y, neck.z, hang, settled * HEAD_TURN, side + settled * HEAD_TILT),
                new Joint(right.x, right.y, right.z, arms + settled * ARM_OUT, 0, settled * ARM_OUT),
                new Joint(left.x, left.y, left.z, arms * 0.8F - settled * ARM_OUT, 0, -settled * ARM_OUT),
                new Joint(hips.x - HIP_X, hips.y, hips.z, -splay, 0, 0),
                new Joint(hips.x + HIP_X, hips.y, hips.z, splay, 0, 0));
    }

    private static Vector3f at(Vector3f hips, Matrix3f over, float x, float y)
    {
        return new Vector3f(x, y, 0).mul(over).add(hips);
    }

    private static float mix(float share, float from, float to)
    {
        return from + (to - from) * share;
    }
}
