package net.voxelindustry.voidheart.client.model.mob;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.render.state.UsherRenderState;

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Usher: a very tall, thin figure stooping a little, its limbs long and narrow, its head small and featureless, its hands narrowing into long fingers.
 * Its right hand holds a black rod about its own height upright, a pale knob at the top and a ferrule at its foot, and a thin pale collar rings its neck.
 * <p>
 * Its body is the dark between stars and its rod and collar are worn things, drawn apart: one model is built over the same mesh for each, showing only its
 * own parts ({@link Shown}), so each submit draws one look and both pose alike from one state.
 * <p>
 * It stands still, swaying a little, and walks in long slow strides. Offering a seat, it lifts its rod and points it at the ring closing on the floor,
 * its other hand held out palm down; a seat taken, the rod comes back down with a tap; struck, it swings the rod over and down; refused, it recoils; freeing
 * those it seated, it shudders.
 */
public class UsherModel extends EntityModel<UsherRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "usher"), "main");
    /** The body again, a little larger, drawn as a faint rim round the dark. */
    public static final ModelLayerLocation RIM_LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "usher"), "rim");

    /** Which of its parts a model built over the mesh draws. */
    public enum Shown
    {
        DARK, WORN
    }

    /** Model units from the model's pivot down to the floor. */
    private static final float FLOOR     = 24;
    /** How far its rim stands out from the dark, in model units. */
    private static final float RIM_GROW  = 0.45F;

    private static final float HIP_Y     = -21.5F;
    private static final float LEG_X     = 1.5F;
    private static final float THIGH    = 11.5F;
    private static final float SHIN     = 10.6F;
    private static final float STOOP     = 0.16F;
    private static final float NECK_LEAN = 0.35F;
    private static final float SHOULDER_X = 3.2F;
    private static final float SHOULDER_Y = -17.5F;
    private static final float UPPER_ARM = 10.5F;
    private static final float FOREARM  = 11;
    private static final float GRIP_Y   = 1.4F;
    private static final float ROD_TOP  = -26;
    private static final float ROD_FOOT = 15.6F;

    // At rest its right arm holds the rod a little before it, upright; the left hangs
    private static final float REST_ARM      = -0.3F;
    private static final float REST_FOREARM  = -0.2F;
    private static final float REST_SPREAD   = 0.06F;
    private static final float HANG_ARM      = -STOOP + 0.04F;

    // Offering, its right arm lifts and the rod points at the ring, its left hand held out palm down
    private static final float LIFT_TICKS    = 6;
    private static final float POINT_ARM     = -0.9F;
    private static final float POINT_FOREARM = -0.4F;
    /** How far round from before it its arm turns to point, the rest left to its body turning. */
    private static final float POINT_TURN    = 1.2F;
    private static final float PALM_ARM      = -0.7F;
    private static final float PALM_FOREARM  = -0.35F;
    private static final float PALM_SPREAD   = 0.2F;
    private static final float FINGER_FAN    = 0.22F;

    // A seat taken, the rod comes back to the floor with a tap
    private static final float TAP_TICKS     = 10;
    private static final float TAP_DROP      = 2.5F;

    // Its rod blow: raised overhead, brought down before it, then back
    private static final float STRIKE_RAISE  = 4;
    private static final float STRIKE_DOWN   = 7;
    private static final float STRIKE_BACK   = 15;
    private static final float RAISED_ARM    = -2.6F;
    private static final float RAISED_ROD    = -0.3F;
    private static final float STRUCK_ARM    = -1.2F;
    private static final float STRUCK_ROD    = Mth.HALF_PI + 0.5F;

    // Refused, it recoils; freeing, it shudders
    private static final float RECOIL_TICKS  = 14;
    private static final float RECOIL_LEAN   = 0.22F;
    private static final float SHUDDER_TICKS = 20;
    private static final float SHUDDER       = 0.6F;
    private static final float SHUDDER_RATE  = 2.6F;

    private static final float STRIDE_RATE   = 0.42F;
    private static final float STRIDE        = 0.55F;
    private static final float KNEE          = 0.7F;
    private static final float ARM_SWING     = 0.35F;
    private static final float SWAY          = 0.025F;
    private static final float SWAY_RATE     = 0.04F;
    private static final float HEAD_TURN     = 50 * Mth.DEG_TO_RAD;
    private static final float HEAD_PITCH    = 0.5F;

    private final ModelPart body;
    private final ModelPart torso;
    private final ModelPart head;
    private final ModelPart rightLeg;
    private final ModelPart rightShin;
    private final ModelPart leftLeg;
    private final ModelPart leftShin;
    private final ModelPart rightArm;
    private final ModelPart rightForearm;
    private final ModelPart leftArm;
    private final ModelPart leftForearm;
    private final ModelPart leftHand;
    private final ModelPart[] leftFingers;
    private final ModelPart grip;

    public UsherModel(ModelPart root, Shown shown)
    {
        super(root);
        body = root.getChild("body");
        torso = body.getChild("torso");
        var neck = torso.getChild("neck");
        head = neck.getChild("head");
        rightLeg = body.getChild("right_leg");
        rightShin = rightLeg.getChild("shin");
        leftLeg = body.getChild("left_leg");
        leftShin = leftLeg.getChild("shin");
        rightArm = torso.getChild("right_arm");
        rightForearm = rightArm.getChild("forearm");
        var rightHand = rightForearm.getChild("hand");
        leftArm = torso.getChild("left_arm");
        leftForearm = leftArm.getChild("forearm");
        leftHand = leftForearm.getChild("hand");
        leftFingers = new ModelPart[] { leftHand.getChild("finger_0"), leftHand.getChild("finger_1"), leftHand.getChild("finger_2") };
        grip = rightHand.getChild("grip");
        var collar = neck.getChild("collar");

        var worn = List.of(grip, collar);
        if (shown == Shown.DARK)
            worn.forEach(part -> part.visible = false);
        else
        {
            var kept = worn.stream().flatMap(part -> part.getAllParts().stream()).toList();
            root.getAllParts().stream().filter(part -> !kept.contains(part)).forEach(part -> part.skipDraw = true);
        }
    }

    public static LayerDefinition createBodyLayer()
    {
        return createLayer(CubeDeformation.NONE);
    }

    public static LayerDefinition createRimLayer()
    {
        return createLayer(new CubeDeformation(RIM_GROW));
    }

    private static LayerDefinition createLayer(CubeDeformation grow)
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        var body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0, FLOOR, 0));

        leg(body, "right_leg", 1, grow);
        leg(body, "left_leg", -1, grow);

        // Pivoted at its hips, stooping forward
        var torso = body.addOrReplaceChild("torso", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-2.4F, -2.5F, -1.4F, 4.8F, 3, 2.8F, grow)
                        .texOffs(0, 0).addBox(-2.6F, -19, -1.6F, 5.2F, 17, 3.2F, grow),
                PartPose.offsetAndRotation(0, HIP_Y, 0, STOOP, 0, 0));
        var neck = torso.addOrReplaceChild("neck", CubeListBuilder.create().texOffs(0, 0).addBox(-0.8F, -3.5F, -0.8F, 1.6F, 4, 1.6F, grow),
                PartPose.offsetAndRotation(0, -19, -0.6F, NECK_LEAN, 0, 0));
        neck.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-2, -4.6F, -2.4F, 4, 4.8F, 4.4F, grow),
                PartPose.offsetAndRotation(0, -3.2F, 0, -NECK_LEAN - STOOP, 0, 0));
        neck.addOrReplaceChild("collar", CubeListBuilder.create().texOffs(20, 48).addBox(-1.3F, -0.7F, -1.3F, 2.6F, 0.8F, 2.6F, grow), PartPose.ZERO);

        arm(torso, "right_arm", 1, grow);
        arm(torso, "left_arm", -1, grow);
        return LayerDefinition.create(mesh, 64, 64);
    }

    /**
     * A long thin thigh and a shin a hair narrower sunk into it, ending in a narrow foot reaching forward.
     *
     * @param side 1 for the right leg, -1 for the left
     */
    private static void leg(PartDefinition body, String name, float side, CubeDeformation grow)
    {
        var leg = body.addOrReplaceChild(name, CubeListBuilder.create().texOffs(0, 0).addBox(-1.1F, 0, -1.1F, 2.2F, THIGH, 2.2F, grow),
                PartPose.offset(-side * LEG_X, HIP_Y - 0.5F, 0));
        var shin = leg.addOrReplaceChild("shin", CubeListBuilder.create().texOffs(0, 0).addBox(-0.9F, 0, -0.9F, 1.8F, SHIN, 1.8F, grow),
                PartPose.offset(0, THIGH - 0.5F, 0));
        shin.addOrReplaceChild("foot", CubeListBuilder.create().texOffs(0, 0).addBox(-0.8F, 10.1F, -2.2F, 1.6F, 0.9F, 3, grow), PartPose.ZERO);
    }

    /**
     * A long upper arm, a forearm a hair narrower, a flat hand and three long fingers fanning a little; the right hand grips the rod.
     *
     * @param side 1 for the right arm, -1 for the left
     */
    private static void arm(PartDefinition torso, String name, float side, CubeDeformation grow)
    {
        var arm = torso.addOrReplaceChild(name, CubeListBuilder.create().texOffs(0, 0).addBox(-0.9F, -0.8F, -0.9F, 1.8F, 11.5F, 1.8F, grow),
                PartPose.offsetAndRotation(-side * SHOULDER_X, SHOULDER_Y, 0, HANG_ARM, 0, side * REST_SPREAD));
        var forearm = arm.addOrReplaceChild("forearm", CubeListBuilder.create().texOffs(0, 0).addBox(-0.8F, -0.3F, -0.8F, 1.6F, 11.5F, 1.6F, grow),
                PartPose.offset(0, UPPER_ARM, 0));
        var hand = forearm.addOrReplaceChild("hand", CubeListBuilder.create().texOffs(0, 0).addBox(-0.4F, -0.2F, -0.9F, 0.8F, 2.6F, 1.8F, grow),
                PartPose.offset(0, FOREARM, 0));
        for (int i = 0; i < 3; i++)
        {
            hand.addOrReplaceChild("finger_" + i, CubeListBuilder.create().texOffs(0, 0).addBox(-0.25F, 0, -0.25F, 0.5F, 4.2F, 0.5F, grow),
                    PartPose.offsetAndRotation(0, 2.2F, (i - 1) * 0.6F, (i - 1) * 0.08F, 0, side * 0.05F * i));
        }
        if (side > 0)
        {
            var grip = hand.addOrReplaceChild("grip", CubeListBuilder.create(), PartPose.offset(0, GRIP_Y, 0));
            grip.addOrReplaceChild("rod", CubeListBuilder.create()
                    .texOffs(58, 0).addBox(-0.6F, ROD_TOP, -0.6F, 1.2F, ROD_FOOT - ROD_TOP, 1.2F, grow)
                    .texOffs(0, 48).addBox(-1.2F, ROD_TOP - 2.6F, -1.2F, 2.4F, 3, 2.4F, grow)
                    .texOffs(12, 48).addBox(-0.8F, ROD_FOOT - 0.8F, -0.8F, 1.6F, 1.2F, 1.6F, grow), PartPose.ZERO);
        }
    }

    @Override
    public void setupAnim(UsherRenderState state)
    {
        super.setupAnim(state);
        float age = state.ageInTicks + state.seed * 13;

        head.yRot = Mth.clamp(state.yRot * Mth.DEG_TO_RAD, -HEAD_TURN, HEAD_TURN);
        head.xRot += state.xRot * Mth.DEG_TO_RAD * HEAD_PITCH;
        body.zRot = Mth.sin(age * SWAY_RATE) * SWAY;
        torso.xRot += Mth.sin(age * SWAY_RATE * 0.7F) * SWAY * 0.5F;

        float walk = state.walkAnimationPos * STRIDE_RATE;
        float speed = Math.min(1, state.walkAnimationSpeed);
        float swing = Mth.cos(walk) * STRIDE * speed;
        rightLeg.xRot = swing;
        leftLeg.xRot = -swing;
        rightShin.xRot = Math.max(0, -Mth.sin(walk)) * KNEE * speed;
        leftShin.xRot = Math.max(0, Mth.sin(walk)) * KNEE * speed;

        // The left arm swings with the stride, the right keeps its rod
        leftArm.xRot = HANG_ARM + swing * ARM_SWING;
        rightArm.xRot = REST_ARM - swing * ARM_SWING * 0.3F;
        rightForearm.xRot = REST_FOREARM;
        grip.xRot = -(STOOP + rightArm.xRot + rightForearm.xRot);
        grip.y = GRIP_Y;

        float point = state.offerAge >= 0 ? smooth(state.offerAge / LIFT_TICKS) : 0;
        float tap = state.seatAge >= 0 && state.seatAge < TAP_TICKS ? 1 - smooth(state.seatAge / TAP_TICKS) : 0;
        float held = Math.max(point, tap);
        if (held > 0)
        {
            rightArm.xRot = Mth.lerp(held, rightArm.xRot, POINT_ARM);
            rightArm.yRot = Mth.lerp(held, 0, state.pointYaw);
            rightArm.zRot = Mth.lerp(held, rightArm.zRot, 0);
            rightForearm.xRot = Mth.lerp(held, rightForearm.xRot, POINT_FOREARM);
            float rest = -(STOOP + rightArm.xRot + rightForearm.xRot);
            grip.xRot = Mth.lerp(held, rest, state.pointPitch - rightArm.xRot - rightForearm.xRot);
            palm(held);
        }
        if (state.seatAge >= 0 && state.seatAge < TAP_TICKS)
            grip.y = GRIP_Y + Mth.sin(state.seatAge / TAP_TICKS * Mth.PI) * TAP_DROP;

        strike(state.strikeAge);

        if (state.refusedAge >= 0 && state.refusedAge < RECOIL_TICKS)
        {
            float recoil = Mth.sin(state.refusedAge / RECOIL_TICKS * Mth.PI);
            torso.xRot -= recoil * RECOIL_LEAN;
            head.xRot -= recoil * RECOIL_LEAN;
        }
        if (state.freeAge >= 0 && state.freeAge < SHUDDER_TICKS)
        {
            float fade = 1 - state.freeAge / SHUDDER_TICKS;
            body.x += Mth.sin(state.freeAge * SHUDDER_RATE) * SHUDDER * fade;
            torso.zRot += Mth.sin(state.freeAge * SHUDDER_RATE * 1.3F) * 0.05F * fade;
        }
    }

    /** Its left hand held out before it, palm down, fingers spread. */
    private void palm(float amount)
    {
        leftArm.xRot = Mth.lerp(amount, leftArm.xRot, PALM_ARM);
        leftArm.zRot = Mth.lerp(amount, leftArm.zRot, -PALM_SPREAD);
        leftForearm.xRot = Mth.lerp(amount, leftForearm.xRot, PALM_FOREARM);
        leftHand.yRot = Mth.lerp(amount, 0, Mth.HALF_PI);
        for (int i = 0; i < leftFingers.length; i++)
            leftFingers[i].xRot += (i - 1) * FINGER_FAN * amount;
    }

    /** The rod raised overhead, brought down hard before it, then back to rest. */
    private void strike(float age)
    {
        if (age < 0 || age >= STRIKE_BACK)
            return;
        float arm;
        float rod;
        float restArm = rightArm.xRot;
        float restRod = 0;
        if (age < STRIKE_RAISE)
        {
            float t = smooth(age / STRIKE_RAISE);
            arm = Mth.lerp(t, restArm, RAISED_ARM);
            rod = Mth.lerp(t, restRod, RAISED_ROD);
        }
        else if (age < STRIKE_DOWN)
        {
            float t = smooth((age - STRIKE_RAISE) / (STRIKE_DOWN - STRIKE_RAISE));
            arm = Mth.lerp(t, RAISED_ARM, STRUCK_ARM);
            rod = Mth.lerp(t, RAISED_ROD, STRUCK_ROD);
        }
        else
        {
            float t = smooth((age - STRIKE_DOWN) / (STRIKE_BACK - STRIKE_DOWN));
            arm = Mth.lerp(t, STRUCK_ARM, restArm);
            rod = Mth.lerp(t, STRUCK_ROD, restRod);
        }
        rightArm.xRot = arm;
        rightArm.yRot = 0;
        rightForearm.xRot = REST_FOREARM;
        // The rod's angle from upright comes of the stoop, the arm, the forearm and the grip together
        grip.xRot = rod - STOOP - arm - REST_FOREARM;
    }

    private static float smooth(float t)
    {
        float c = Mth.clamp(t, 0, 1);
        return c * c * (3 - 2 * c);
    }

    /**
     * Aims its rod along a way given in the model's own frame (x to its left, y down, z behind it): the arm's turn and the rod's lean from upright, taken
     * in its stooping torso's frame, where the arm, forearm and grip turn about one axis together.
     */
    public static void aim(UsherRenderState state, float x, float y, float z)
    {
        float cos = Mth.cos(-STOOP);
        float sin = Mth.sin(-STOOP);
        float ty = y * cos - z * sin;
        float tz = y * sin + z * cos;
        float length = Mth.sqrt(x * x + ty * ty + tz * tz);
        if (length < 1e-4F)
            return;
        state.pointPitch = (float) Math.acos(Mth.clamp(-ty / length, -1, 1));
        state.pointYaw = Mth.clamp((float) Mth.atan2(-x, -tz), -POINT_TURN, POINT_TURN);
    }
}
