package net.voxelindustry.voidheart.client.model.mob;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.render.state.ConductorRenderState;
import net.voxelindustry.voidheart.common.content.mob.Conductor;
import net.voxelindustry.voidheart.common.world.daedalus.ConductorRing;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A slender automaton on long legs, a copper mast running up its back to a finial over its head, copper windings on both shoulders and a third round
 * the mast. Its right hand holds a lightning-rod staff upright at its side, tipped with a crossbar and a ball. It plants the staff by lifting it high and
 * driving it down into the floor beside it; it fights by thrusting its tip forward. The staff keeps upright whatever the arm does, except in a thrust.
 */
public class ConductorModel extends EntityModel<ConductorRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "conductor"), "main");

    private static final float WALK_RATE      = 0.6F;
    private static final float LEG_SWING      = 0.7F;
    private static final float ARM_SWING      = 0.35F;
    private static final float REST_STAFF_ARM = -0.12F;
    private static final float BREATH_RATE    = 0.05F;
    private static final float BREATH         = 0.02F;
    private static final float LIFTED_PITCH   = -1.5F;
    private static final float REACHING_PITCH = -2.1F;
    private static final float LIFT_TICKS     = 14;
    private static final float DRIVE_TICKS    = 3;
    private static final float PLANTED_PITCH  = -0.3F;
    private static final float LEAN_BACK      = -0.1F;
    private static final float LEAN_PLANTED   = 0.18F;
    private static final float THRUST_PITCH   = -1.35F;
    private static final float THRUST_TIP     = Mth.HALF_PI;

    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart staff;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;

    public ConductorModel(ModelPart root)
    {
        super(root);
        body = root.getChild("body");
        head = body.getChild("head");
        rightArm = body.getChild("right_arm");
        leftArm = body.getChild("left_arm");
        staff = rightArm.getChild("staff");
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();

        // From the hip: a pelvis sunk into the torso's foot, a yoke of gilt plates proud of its shoulders, the mast standing off its back
        var body = root.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-4, -17, -2.5F, 8, 14, 5)
                        .texOffs(28, 0).addBox(-3.5F, -3.5F, -2, 7, 4, 4)
                        .texOffs(52, 0).addBox(-5.5F, -17.5F, -3, 11, 2, 6)
                        .texOffs(88, 0).addBox(-1, -27, 2.6F, 2, 28, 2)
                        .texOffs(98, 0).addBox(-1.5F, -29.5F, 2.1F, 3, 3, 3)
                        .texOffs(28, 10).addBox(-2, -13, 1.6F, 4, 5, 4),
                PartPose.offset(0, 6, 0));
        // A hair over the yoke, so its underside and the yoke's top don't meet
        body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 20).addBox(-3, -7, -3, 6, 7, 6), PartPose.offset(0, -17.5F - ModelBoxes.GAP, -0.3F));

        var rightArm = addArm(body, "right_arm", -5.5F, 40, false);
        addArm(body, "left_arm", 5.5F, 52, true);
        // Held at the outer side of the hand, clear of its face; the crossbar and ball stand a hair off the rod
        rightArm.addOrReplaceChild("staff", CubeListBuilder.create()
                        .texOffs(112, 0).addBox(-0.5F, -25, -0.5F, 1, 42, 1)
                        .texOffs(98, 8).addBox(-2, -24, -0.5F, 4, 1, 1, ModelBoxes.PROUD)
                        .texOffs(98, 12).addBox(-1, -27.05F, -1, 2, 2, 2),
                PartPose.offset(-2.55F, 15.5F, 0));

        addLeg(root, "right_leg", -2.2F, false);
        addLeg(root, "left_leg", 2.2F, true);
        return LayerDefinition.create(mesh, 128, 128);
    }

    /**
     * An arm under a shoulder winding, each winding on its own part of the sheet so each can light alone; the arm's top sinks into the winding, and the
     * winding stands a hair proud of the torso's front and back, which it overlaps.
     */
    private static PartDefinition addArm(PartDefinition body, String name, float x, int coilV, boolean mirror)
    {
        var builder = CubeListBuilder.create();
        if (mirror)
            builder.mirror();
        builder.texOffs(0, 40).addBox(-1.5F, -1, -1.5F, 3, 16, 3)
                .texOffs(14, coilV).addBox(-2.5F, -2, -2.5F, 5, 5, 5, ModelBoxes.PROUD)
                .texOffs(36, 40).addBox(-2, 14, -2, 4, 3, 4);
        // Low enough that the winding's top sinks into the yoke rather than meeting its top
        return body.addOrReplaceChild(name, builder, PartPose.offset(x, -15.3F, 0));
    }

    /** A thin leg, its greave clear of the foot, its sole sunk into the foot; the feet are narrow enough to stand apart. */
    private static void addLeg(PartDefinition root, String name, float x, boolean mirror)
    {
        var builder = CubeListBuilder.create();
        if (mirror)
            builder.mirror();
        builder.texOffs(0, 64).addBox(-1.5F, 0, -1.5F, 3, 17, 3)
                .texOffs(14, 64).addBox(-2, 9, -2.6F, 4, 6, 4)
                .texOffs(32, 64).addBox(-2, 16, -4, 4, 2, 6);
        root.addOrReplaceChild(name, builder, PartPose.offset(x, 6, 0));
    }

    @Override
    public void setupAnim(ConductorRenderState state)
    {
        super.setupAnim(state);

        float speed = state.walkAnimationSpeed;
        float stride = state.walkAnimationPos * WALK_RATE;
        float swing = Mth.sin(stride) * speed;
        rightLeg.xRot = swing * LEG_SWING;
        leftLeg.xRot = -swing * LEG_SWING;

        float lean = Mth.sin(state.ageInTicks * BREATH_RATE) * BREATH;
        float rightPitch = REST_STAFF_ARM - swing * ARM_SWING * 0.4F;
        float leftPitch = swing * ARM_SWING;
        // How far forward of upright the staff points, its tip leading
        float staffTip = 0;

        if (state.attackTime > 0)
        {
            float thrust = Mth.sin(state.attackTime * Mth.PI);
            rightPitch = Mth.lerp(thrust, rightPitch, THRUST_PITCH);
            staffTip = THRUST_TIP * thrust;
        }

        if (state.plant > 0)
        {
            float plant = state.plant;
            float tell = ConductorRing.TELL_TICKS;
            float end = tell + ConductorRing.RUN_TICKS + Conductor.RECOVER_TICKS;
            if (plant < tell - DRIVE_TICKS)
            {
                float lift = Mth.clamp(plant / LIFT_TICKS, 0, 1);
                rightPitch = Mth.lerp(lift, rightPitch, LIFTED_PITCH);
                leftPitch = Mth.lerp(lift, leftPitch, REACHING_PITCH);
                lean = Mth.lerp(lift, lean, LEAN_BACK);
            }
            else
            {
                float drive = Mth.clamp((plant - (tell - DRIVE_TICKS)) / DRIVE_TICKS, 0, 1);
                float release = Mth.clamp((end - plant) / Conductor.RECOVER_TICKS, 0, 1);
                rightPitch = Mth.lerp(release, rightPitch, Mth.lerp(drive, LIFTED_PITCH, PLANTED_PITCH));
                leftPitch = Mth.lerp(release, leftPitch, Mth.lerp(drive, REACHING_PITCH, PLANTED_PITCH));
                lean = Mth.lerp(release, lean, Mth.lerp(drive, LEAN_BACK, LEAN_PLANTED));
            }
            staffTip = 0;
        }

        body.xRot = lean;
        head.yRot = state.yRot * Mth.DEG_TO_RAD;
        head.xRot = state.xRot * Mth.DEG_TO_RAD - lean;
        rightArm.xRot = rightPitch;
        leftArm.xRot = leftPitch;
        rightArm.zRot = 0;
        leftArm.zRot = 0;
        // Upright in the world, whatever the arm and body do, unless thrust forward
        staff.xRot = staffTip - rightPitch - lean;
    }
}
