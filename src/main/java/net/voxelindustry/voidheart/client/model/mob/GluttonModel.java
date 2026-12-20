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
import net.voxelindustry.voidheart.client.render.state.GluttonRenderState;
import net.voxelindustry.voidheart.common.content.trawler.visitation.Glutton;
import net.voxelindustry.voidheart.common.content.trawler.visitation.GluttonGorge;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A hunched hulk of flesh with no head to speak of, only a low hump between heavy shoulders. Its trunk leans far forward from short thick hind legs, and
 * it goes on its knuckles at the ends of long forearms. Down its chest from throat to belly runs a gullet: two lips hinged at their outer edges, crooked
 * teeth crossing the slit between them, a throat behind smouldering a dull red. Small eyes are scattered over its back and shoulders.
 * <p>
 * The arms and legs hang from the root, so the trunk can heave and lunge over planted fists and feet. Its bite gapes the lips wide over the windup as it
 * rears back, then snaps them shut as it lunges; chewing a rib down, the lips work and its trunk bobs.
 */
public class GluttonModel extends EntityModel<GluttonRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "glutton"), "main");

    // The trunk's forward lean at rest, from its hips
    private static final float LEAN = 0.22F;
    private static final float BREATH_RATE = 0.07F;
    private static final float BREATH_TILT = 0.02F;
    private static final float BREATH_RISE = 0.35F;
    private static final float LOOK = 0.25F;
    private static final float LOOK_LIMIT = 30;

    // The lips' swing about their outer hinges: a slit left ajar at rest, breathing, gaping to bite and working to chew
    private static final float LIP_REST = 0.04F;
    private static final float LIP_BREATH = 0.03F;
    private static final float LIP_GAPE = 1.0F;
    private static final float LIP_CHEW = 0.45F;

    private static final float BITE_WINDUP = Glutton.BITE_WINDUP;
    private static final float SNAP_TICKS = 3;
    private static final float LUNGE_PEAK = 2;
    private static final float LUNGE_BACK = 6;
    private static final float REAR = 0.12F;
    private static final float LUNGE_TILT = 0.22F;
    private static final float LUNGE_REACH = 2.5F;

    private static final float CHEW_TICKS = GluttonGorge.CHEW_TICKS;
    private static final float CHEW_RATE = 0.6F;
    private static final float CHEW_NOD = 0.05F;
    private static final float CHEW_BOB = 0.6F;
    private static final float CHEW_FADE = 6;

    // The knuckle gait: arms and the hind legs across from them swing together, the lifted fist curling under
    private static final float WALK_RATE = 0.55F;
    private static final float ARM_REACH = 0.45F;
    private static final float FIST_CURL = 0.5F;
    private static final float LEG_REACH = 0.4F;
    private static final float SWAY = 0.05F;
    private static final float BOB = 1.0F;

    private static final float ARM_REST = -0.2F;
    private static final float ARM_OUT = 0.05F;
    private static final float FOREARM_REST = 0.1F;

    // Where the teeth sit along each lip's inner edge, and how crooked each one is
    private static final float[] RIGHT_TEETH = { -6.8F, -4.2F, -1.6F, 1.0F, 3.6F, 6.2F };
    private static final float[] LEFT_TEETH = { -5.5F, -2.9F, -0.3F, 2.3F, 4.9F };
    private static final float[] CROOK = { 0.18F, -0.12F, 0.25F, -0.2F, 0.1F, -0.16F };

    // Eyes on top of the shoulders and hump, looking up, then on the back, looking back: x, y, z of the box's corner
    private static final float[][] TOP_EYES = { { -8.5F, -23.6F, -6.5F }, { 6.2F, -23.6F, -3.0F }, { -7.2F, -23.6F, 0.8F }, { 5.5F, -23.6F, 1.6F },
                                                { -2.5F, -26.6F, -2.5F }, { 1.0F, -26.6F, 0.5F } };
    private static final float[][] BACK_EYES = { { -5.0F, -12.0F, 4.4F }, { 3.0F, -8.0F, 4.4F }, { -1.5F, -4.0F, 4.4F } };

    private final ModelPart body;
    private final ModelPart rightLip;
    private final ModelPart leftLip;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart rightForearm;
    private final ModelPart leftForearm;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;

    public GluttonModel(ModelPart root)
    {
        super(root);
        body = root.getChild("body");
        rightLip = body.getChild("right_lip");
        leftLip = body.getChild("left_lip");
        rightArm = root.getChild("right_arm");
        leftArm = root.getChild("left_arm");
        rightForearm = rightArm.getChild("forearm");
        leftForearm = leftArm.getChild("forearm");
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();

        // The trunk leans forward from its hips; the yoke of its shoulders is wider than the chest and stops short of its back
        var body = root.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-8, -18, -7, 16, 18, 12)
                        .texOffs(56, 0).addBox(-10, -23, -8, 20, 8, 12)
                        // The hump where a head would be, sunk into the yoke
                        .texOffs(56, 20).addBox(-4, -26, -4, 8, 4, 7)
                        // The throat behind the lips, a hair proud of the chest and short of the lips' ends
                        .texOffs(40, 64).addBox(-4, -16.5F, -7.5F, 8, 15, 1),
                PartPose.offsetAndRotation(0, 10, 4, LEAN, 0, 0));

        // Each lip is hinged at its outer edge and stops short of the middle, its back sunk into the chest
        var right = body.addOrReplaceChild("right_lip", CubeListBuilder.create().texOffs(0, 64).addBox(0, -8, -2.5F, 6, 16, 3),
                PartPose.offsetAndRotation(-7, -9, -7, 0, LIP_REST, 0));
        var left = body.addOrReplaceChild("left_lip", CubeListBuilder.create().texOffs(0, 64).mirror().addBox(-6, -8, -2.5F, 6, 16, 3),
                PartPose.offsetAndRotation(7, -9, -7, 0, -LIP_REST, 0));
        // Teeth jut a pixel and a half past each lip's inner edge, the two rows set between each other so they cross the slit
        for (int i = 0; i < RIGHT_TEETH.length; i++)
            right.addOrReplaceChild("tooth_" + i, CubeListBuilder.create().texOffs(64, 64).addBox(-0.5F, -1, -0.5F, 2, 2, 1),
                    PartPose.offsetAndRotation(6, RIGHT_TEETH[i], -1.7F, 0, 0, CROOK[i]));
        for (int i = 0; i < LEFT_TEETH.length; i++)
            left.addOrReplaceChild("tooth_" + i, CubeListBuilder.create().texOffs(64, 64).mirror().addBox(-1.5F, -1, -0.5F, 2, 2, 1),
                    PartPose.offsetAndRotation(-6, LEFT_TEETH[i], -1.7F, 0, 0, -CROOK[CROOK.length - 1 - i]));

        for (int i = 0; i < TOP_EYES.length; i++)
        {
            var at = TOP_EYES[i];
            body.addOrReplaceChild("top_eye_" + i, CubeListBuilder.create().texOffs(102, 20).addBox(at[0], at[1], at[2], 2, 1, 2), PartPose.ZERO);
        }
        for (int i = 0; i < BACK_EYES.length; i++)
        {
            var at = BACK_EYES[i];
            body.addOrReplaceChild("back_eye_" + i, CubeListBuilder.create().texOffs(110, 20).addBox(at[0], at[1], at[2], 2, 2, 1), PartPose.ZERO);
        }

        addArm(root, "right_arm", -10.5F, -1, false);
        addArm(root, "left_arm", 10.5F, 1, true);
        addLeg(root, "right_leg", -4.5F, false);
        addLeg(root, "left_leg", 4.5F, true);
        return LayerDefinition.create(mesh, 128, 128);
    }

    /** A long arm from the shoulder, a heavier forearm and a fist it walks on, each sinking a little into the part above. */
    private static void addArm(PartDefinition root, String name, float x, int side, boolean mirror)
    {
        var upper = CubeListBuilder.create().texOffs(16, 31);
        var fore = CubeListBuilder.create().texOffs(36, 31);
        var fist = fore;
        if (mirror)
            upper.mirror();
        upper.addBox(-2.5F, -2, -2.5F, 5, 16, 5);
        var arm = root.addOrReplaceChild(name, upper, PartPose.offsetAndRotation(x, -6, -6, ARM_REST, 0, side * ARM_OUT));

        if (mirror)
            fore.mirror();
        fore.addBox(-3, -1, -3, 6, 14, 6);
        // The knuckles, deeper than the forearm both ways so none of their faces meet
        fist.texOffs(60, 31).addBox(-3.5F, 12.5F, -4.5F, 7, 5, 8);
        arm.addOrReplaceChild("forearm", fist, PartPose.offsetAndRotation(0, 13, 0, FOREARM_REST, 0, 0));
    }

    /** A short thick thigh, a shin and a broad flat foot standing on the ground. */
    private static void addLeg(PartDefinition root, String name, float x, boolean mirror)
    {
        var thigh = CubeListBuilder.create().texOffs(90, 34);
        if (mirror)
            thigh.mirror();
        thigh.addBox(-3, -1, -3, 6, 8, 6);
        var leg = root.addOrReplaceChild(name, thigh, PartPose.offset(x, 10, 6));

        var shin = CubeListBuilder.create().texOffs(36, 52);
        if (mirror)
            shin.mirror();
        shin.addBox(-2.5F, -0.5F, -2.5F, 5, 6, 5)
                // Deeper behind than the shin, so their backs never meet
                .texOffs(60, 44).addBox(-3, 5, -4.5F, 6, 2, 8);
        leg.addOrReplaceChild("shin", shin, PartPose.offset(0, 7, 0));
    }

    @Override
    public void setupAnim(GluttonRenderState state)
    {
        super.setupAnim(state);
        float age = state.ageInTicks + state.seed * 7;

        float breath = Mth.sin(age * BREATH_RATE);
        body.xRot = LEAN + breath * BREATH_TILT;
        body.y += -breath * BREATH_RISE;
        body.yRot = Mth.clamp(state.yRot, -LOOK_LIMIT, LOOK_LIMIT) * Mth.DEG_TO_RAD * LOOK;

        float lips = LIP_REST + (0.5F + 0.5F * breath) * LIP_BREATH;

        if (state.bite >= 0)
        {
            float t = state.bite;
            if (t < BITE_WINDUP)
            {
                float p = t / BITE_WINDUP;
                lips += LIP_GAPE * (1 - (1 - p) * (1 - p));
                body.xRot -= REAR * p;
            }
            else
            {
                float s = t - BITE_WINDUP;
                lips += LIP_GAPE * Math.max(0, 1 - s / SNAP_TICKS);
                float lunge = s < LUNGE_PEAK ? s / LUNGE_PEAK : Math.max(0, 1 - (s - LUNGE_PEAK) / LUNGE_BACK);
                body.xRot += LUNGE_TILT * lunge;
                body.z -= LUNGE_REACH * lunge;
            }
        }
        else if (state.chew >= 0)
        {
            float c = state.chew;
            float fade = Math.min(1, (CHEW_TICKS - c) / CHEW_FADE);
            float work = Mth.sin(c * CHEW_RATE - Mth.HALF_PI);
            lips += LIP_CHEW * (0.5F + 0.5F * work) * fade;
            body.xRot += Mth.sin(c * CHEW_RATE) * CHEW_NOD * fade;
            body.y += (0.5F + 0.5F * work) * CHEW_BOB * fade;
        }
        rightLip.yRot = lips;
        leftLip.yRot = -lips;

        float walk = state.walkAnimationPos * WALK_RATE;
        float speed = Math.min(1, state.walkAnimationSpeed * 1.5F);
        float stride = Mth.sin(walk);
        rightArm.xRot = ARM_REST + stride * ARM_REACH * speed;
        leftArm.xRot = ARM_REST - stride * ARM_REACH * speed;
        // The fist swinging forward is the one off the ground, curled under as it goes
        rightForearm.xRot = FOREARM_REST + Math.max(0, Mth.cos(walk)) * FIST_CURL * speed;
        leftForearm.xRot = FOREARM_REST + Math.max(0, -Mth.cos(walk)) * FIST_CURL * speed;
        rightLeg.xRot = -stride * LEG_REACH * speed;
        leftLeg.xRot = stride * LEG_REACH * speed;
        body.zRot = stride * SWAY * speed;
        body.y += Math.abs(stride) * BOB * speed;
    }
}
