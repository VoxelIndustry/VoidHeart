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
import net.voxelindustry.voidheart.client.render.state.CapMotherRenderState;
import net.voxelindustry.voidheart.common.content.mycosis.CapSowing;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A swollen, villager-shaped host: a long head with its heavy nose, grown through by a burning cap as wide as a door with a smaller crown on it, a body
 * gone round and bulging over short legs, and two long arms. It plods; it shakes its cap to sow, raises both arms high and brings them down to slam, and
 * stoops low over a sprout to eat it.
 */
public class CapMotherModel extends EntityModel<CapMotherRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "cap_mother"), "main");

    private static final float WALK_RATE = 0.45F;
    private static final float LEG_SWING = 0.7F;
    private static final float ARM_SWING = 0.3F;
    /** A heavy rolling gait: the body rocks side to side with each step. */
    private static final float ROLL = 0.06F;
    private static final float CAP_SHAKE = 0.09F;
    private static final float CAP_SHAKE_RATE = 2.6F;
    private static final float SOW_SPREAD = 0.7F;
    private static final float SOW_TOSS = -0.35F;
    private static final float SLAM_RAISED = -2.9F;
    private static final float SLAM_DOWN = -0.35F;
    private static final float SLAM_LEAN_BACK = -0.22F;
    private static final float SLAM_LEAN_IN = 0.4F;
    /** How long the arms take to come down once raised. */
    private static final float SLAM_FALL = 3;
    private static final float STOOP_LEAN = 0.8F;
    // Tipped back against the lean, so the wide cap stays near level until the bite
    private static final float STOOP_HEAD = -0.25F;
    private static final float STOOP_DOWN_TICKS = 8;
    private static final float STOOP_UP_TICKS = 6;

    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;

    public CapMotherModel(ModelPart root)
    {
        super(root);
        body = root.getChild("body");
        head = body.getChild("head");
        rightArm = body.getChild("right_arm");
        leftArm = body.getChild("left_arm");
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();

        // Hinged at the hips, so it stoops and leans from there
        var body = root.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(56, 26).addBox(-5, -12, -4.5F, 10, 12, 9)
                        .texOffs(94, 26).addBox(-4, -8, -5.5F, 8, 6, 2),
                PartPose.offset(0, 16, 0));
        body.addOrReplaceChild("head", CubeListBuilder.create()
                        .texOffs(88, 0).addBox(-4, -10, -4, 8, 10, 8)
                        .texOffs(120, 0).addBox(-1, -3, -5.5F, 2, 4, 2)
                        // The cap the host grew into, and its crown, each sunk into what is under it
                        .texOffs(0, 0).addBox(-11, -13.5F, -11, 22, 4, 22)
                        .texOffs(0, 26).addBox(-7, -16, -7, 14, 3, 14),
                PartPose.offset(0, -11.5F, 0));
        body.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(94, 34).addBox(-2, -1, -2, 4, 11, 4), PartPose.offset(-7.1F, -10.5F, 0));
        body.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(94, 34).mirror().addBox(-2, -1, -2, 4, 11, 4), PartPose.offset(7.1F, -10.5F, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(110, 34).addBox(-2, 0, -2, 4, 9, 4), PartPose.offset(-2.5F, 15, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(110, 34).mirror().addBox(-2, 0, -2, 4, 9, 4), PartPose.offset(2.5F, 15, 0));
        return LayerDefinition.create(mesh, 128, 64);
    }

    @Override
    public void setupAnim(CapMotherRenderState state)
    {
        super.setupAnim(state);

        float speed = state.walkAnimationSpeed;
        float stride = Mth.cos(state.walkAnimationPos * WALK_RATE) * speed;
        rightLeg.xRot = stride * LEG_SWING;
        leftLeg.xRot = -stride * LEG_SWING;
        body.zRot = Mth.sin(state.walkAnimationPos * WALK_RATE) * speed * ROLL;

        head.yRot = state.yRot * Mth.DEG_TO_RAD;
        head.xRot = state.xRot * Mth.DEG_TO_RAD;
        rightArm.xRot = -stride * ARM_SWING;
        leftArm.xRot = stride * ARM_SWING;
        rightArm.zRot = 0.12F;
        leftArm.zRot = -0.12F;

        float age = state.actionAge;
        switch (state.action)
        {
            case SOW ->
            {
                // The cap shudders as the spores gather, then tosses them off
                float gather = Mth.clamp(age / CapSowing.SOW_THROW, 0, 1);
                float after = Mth.clamp((age - CapSowing.SOW_THROW) / (CapSowing.SOW_TICKS - CapSowing.SOW_THROW), 0, 1);
                float shake = age < CapSowing.SOW_THROW ? Mth.sin(age * CAP_SHAKE_RATE) * CAP_SHAKE * gather : 0;
                head.zRot = shake;
                head.xRot += age < CapSowing.SOW_THROW ? 0.15F * gather : Mth.lerp(after, SOW_TOSS, 0);
                float spread = SOW_SPREAD * (age < CapSowing.SOW_THROW ? gather : 1 - after);
                rightArm.zRot += spread;
                leftArm.zRot -= spread;
            }
            case SLAM ->
            {
                float raise = smooth(Mth.clamp(age / (CapSowing.SLAM_WINDUP - SLAM_FALL), 0, 1));
                float fall = Mth.clamp((age - (CapSowing.SLAM_WINDUP - SLAM_FALL)) / SLAM_FALL, 0, 1);
                float rise = smooth(Mth.clamp((age - CapSowing.SLAM_WINDUP - 4) / (CapSowing.SLAM_TICKS - CapSowing.SLAM_WINDUP - 4), 0, 1));
                float arms = fall <= 0 ? Mth.lerp(raise, 0, SLAM_RAISED) : Mth.lerp(rise, Mth.lerp(fall, SLAM_RAISED, SLAM_DOWN), 0);
                rightArm.xRot = arms;
                leftArm.xRot = arms;
                rightArm.zRot = 0.05F;
                leftArm.zRot = -0.05F;
                float lean = fall <= 0 ? SLAM_LEAN_BACK * raise : Mth.lerp(rise, Mth.lerp(fall, SLAM_LEAN_BACK, SLAM_LEAN_IN), 0);
                body.xRot = lean;
                head.xRot -= lean * 0.5F;
            }
            case STOOP ->
            {
                float down = smooth(Mth.clamp(age / STOOP_DOWN_TICKS, 0, 1));
                float up = smooth(Mth.clamp((age - (CapSowing.STOOP_TICKS - STOOP_UP_TICKS)) / STOOP_UP_TICKS, 0, 1));
                float stoop = down * (1 - up);
                // A dip of the head on the bite
                float bite = Mth.clamp(1 - Math.abs(age - CapSowing.STOOP_BITE) / 3, 0, 1);
                body.xRot = STOOP_LEAN * stoop;
                head.xRot = (STOOP_HEAD + bite * 0.3F) * stoop;
                rightArm.xRot = -0.9F * stoop;
                leftArm.xRot = -0.9F * stoop;
            }
            default ->
            {
            }
        }
    }

    private static float smooth(float t)
    {
        return t * t * (3 - 2 * t);
    }

}
