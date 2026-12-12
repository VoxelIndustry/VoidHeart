package net.voxelindustry.voidheart.client.model.mob;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.render.state.WreckEngineRenderState;
import net.voxelindustry.voidheart.common.content.shores.army.WreckEngine;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A Wreck-engine: a hull of wreck pieces on four stumps, a small head sunk in its front, a load of pieces lashed on its back, and two long arms ending in
 * fists of stone that hang near the ground. It lumbers, its diagonal stumps together. Heaving, it raises both fists over its head and leans back; slamming,
 * it brings them down before it and bows; winding, it swings one arm back and turns its hull; hurling, it slings that arm forward and up. After each it
 * settles back. Its texture comes from {@code .claude/tools/wreck_engine_texture.lua}.
 */
public class WreckEngineModel extends EntityModel<WreckEngineRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "wreck_engine"), "main");

    private static final float BODY_Y   = 8;
    private static final float ARM_X    = 16.5F;
    private static final float LEG_X    = 7, LEG_Z = 5.5F, LEG_Y = 7;
    /** How far the stumps swing and how fast, how much the hull rolls and rises on each step, and how its arms swing. */
    private static final float STRIDE    = 0.45F;
    private static final float STEP_RATE = 0.45F;
    private static final float ROLL      = 0.05F;
    private static final float LIFT      = 1.2F;
    private static final float ARM_SWING = 0.3F;
    private static final float ARM_HANG  = -0.15F;
    private static final float ARM_OUT   = 0.06F;
    /** The poses it swings between: fists overhead, fists down before it, one arm back, that arm slung forward. */
    private static final float OVERHEAD   = -3.3F;
    private static final float SLAMMED    = -0.8F;
    private static final float WOUND      = 1.3F;
    private static final float SLUNG      = -2.0F;
    private static final float LEAN_BACK  = -0.12F;
    private static final float BOW        = 0.3F;
    private static final float TWIST      = 0.3F;
    private static final float TREMBLE    = 0.04F;
    /** Ticks each swing takes: raising the fists, bringing them down, winding back, slinging forward, and settling after. */
    private static final float RAISE  = 14;
    private static final float STRIKE = 3;
    private static final float WIND   = 12;
    private static final float SLING  = 3;
    private static final float SETTLE = 10;

    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart rightFront;
    private final ModelPart leftFront;
    private final ModelPart rightHind;
    private final ModelPart leftHind;

    public WreckEngineModel(ModelPart root)
    {
        super(root);
        body = root.getChild("body");
        head = body.getChild("head");
        rightArm = body.getChild("right_arm");
        leftArm = body.getChild("left_arm");
        rightFront = root.getChild("right_front_leg");
        leftFront = root.getChild("left_front_leg");
        rightHind = root.getChild("right_hind_leg");
        leftHind = root.getChild("left_hind_leg");
    }

    public static LayerDefinition createLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        // The hull pivots at its underside, so it bows and leans back over its stumps; each piece is sunk into the next so no two share a face
        var body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-14, -22, -10, 28, 22, 20), PartPose.offset(0, BODY_Y, 0));
        body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 44).addBox(-6, -6, -6, 12, 10, 12), PartPose.offset(0, -20, -9));
        body.addOrReplaceChild("load", CubeListBuilder.create().texOffs(48, 76).addBox(-8, -6, -6, 16, 8, 12), PartPose.offset(0, -22, 5));
        var right = body.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(80, 44).addBox(-3, -2, -3, 6, 24, 6),
                PartPose.offset(-ARM_X, -19, -2));
        right.addOrReplaceChild("right_fist", CubeListBuilder.create().texOffs(0, 72).addBox(-5, 20, -6, 10, 10, 12), PartPose.ZERO);
        var left = body.addOrReplaceChild("left_arm", CubeListBuilder.create().mirror().texOffs(80, 44).addBox(-3, -2, -3, 6, 24, 6),
                PartPose.offset(ARM_X, -19, -2));
        left.addOrReplaceChild("left_fist", CubeListBuilder.create().mirror().texOffs(0, 72).addBox(-5, 20, -6, 10, 10, 12), PartPose.ZERO);
        var leg = CubeListBuilder.create().texOffs(48, 44).addBox(-4, -1, -4, 8, 18, 8);
        var mirrored = CubeListBuilder.create().mirror().texOffs(48, 44).addBox(-4, -1, -4, 8, 18, 8);
        root.addOrReplaceChild("right_front_leg", leg, PartPose.offset(-LEG_X, LEG_Y, -LEG_Z));
        root.addOrReplaceChild("left_front_leg", mirrored, PartPose.offset(LEG_X, LEG_Y, -LEG_Z));
        root.addOrReplaceChild("right_hind_leg", leg, PartPose.offset(-LEG_X, LEG_Y, LEG_Z));
        root.addOrReplaceChild("left_hind_leg", mirrored, PartPose.offset(LEG_X, LEG_Y, LEG_Z));
        return LayerDefinition.create(mesh, 128, 128);
    }

    /** Where its arms and hull stand at a moment of what it does: right arm, left arm, bow, twist. */
    private record Pose(float right, float left, float bow, float twist)
    {
        Pose toward(Pose other, float share)
        {
            return new Pose(Mth.lerp(share, right, other.right), Mth.lerp(share, left, other.left), Mth.lerp(share, bow, other.bow),
                    Mth.lerp(share, twist, other.twist));
        }
    }

    private static final Pose HANGING = new Pose(ARM_HANG, ARM_HANG, 0, 0);

    private static float ease(float share)
    {
        share = Mth.clamp(share, 0, 1);
        return share * share * (3 - 2 * share);
    }

    private static Pose pose(byte act, float age)
    {
        return switch (act)
        {
            case WreckEngine.HEAVING -> HANGING.toward(new Pose(OVERHEAD, OVERHEAD, LEAN_BACK, 0), ease(age / RAISE));
            case WreckEngine.SLAMMING ->
            {
                // Down hard, faster as it comes
                float share = Mth.clamp(age / STRIKE, 0, 1);
                yield new Pose(OVERHEAD, OVERHEAD, LEAN_BACK, 0).toward(new Pose(SLAMMED, SLAMMED, BOW, 0), share * share);
            }
            case WreckEngine.WINDING -> HANGING.toward(new Pose(WOUND, SLAMMED * 0.5F, LEAN_BACK, TWIST), ease(age / WIND));
            case WreckEngine.HURLING ->
            {
                float share = Mth.clamp(age / SLING, 0, 1);
                yield new Pose(WOUND, SLAMMED * 0.5F, LEAN_BACK, TWIST).toward(new Pose(SLUNG, ARM_HANG, BOW * 0.5F, -TWIST * 0.6F), share * share);
            }
            default -> HANGING;
        };
    }

    @Override
    public void setupAnim(WreckEngineRenderState state)
    {
        super.setupAnim(state);

        float walk = state.walkAnimationPos * STEP_RATE;
        float speed = Math.min(1, state.walkAnimationSpeed);
        float swing = Mth.cos(walk) * STRIDE * speed;
        rightFront.xRot = swing;
        leftHind.xRot = swing;
        leftFront.xRot = -swing;
        rightHind.xRot = -swing;
        body.y = BODY_Y - Math.abs(Mth.sin(walk)) * LIFT * speed;
        body.zRot = Mth.sin(walk) * ROLL * speed;

        head.yRot = Mth.clamp(state.yRot, -WreckEngine.TURN * 5, WreckEngine.TURN * 5) * Mth.DEG_TO_RAD;
        head.xRot = state.xRot * Mth.DEG_TO_RAD * 0.5F;

        Pose pose;
        if (state.act == WreckEngine.IDLE && state.priorAct != WreckEngine.IDLE && state.actAge < SETTLE)
            pose = pose(state.priorAct, Float.MAX_VALUE / 2).toward(HANGING, ease(state.actAge / SETTLE));
        else
            pose = pose(state.act, state.actAge);

        float armSwing = state.act == WreckEngine.IDLE ? Mth.cos(walk) * ARM_SWING * speed : 0;
        float tremble = state.act == WreckEngine.HEAVING && state.actAge > RAISE ? Mth.sin(state.ageInTicks * 1.3F) * TREMBLE : 0;
        rightArm.xRot = pose.right + armSwing + tremble;
        leftArm.xRot = pose.left - armSwing + tremble;
        rightArm.zRot = ARM_OUT;
        leftArm.zRot = -ARM_OUT;
        body.xRot = pose.bow;
        body.yRot = pose.twist;
    }
}
