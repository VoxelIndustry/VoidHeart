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
import net.voxelindustry.voidheart.client.render.mob.PenitentRenderState;
import net.voxelindustry.voidheart.common.content.saltpits.PenitentRules;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Penitent: a stooped figure in a sackcloth robe and a deep hood with a cowl hung down its back, a long boathook in its right hand and a miner's
 * lamp hanging from its left.
 * <p>
 * The pole's tilt is set against the world, not the arm, so it stays upright while it walks and swings over only when it casts. The hook is drawn back
 * over its shoulder, thrown forward until the pole lies near level with the hook pointing down, then yanked back toward it. Its jab drives the pole's
 * top straight out. When its dry hood catches fire, it claws at it with both hands. The lamp always hangs straight down from its hand.
 */
public class PenitentModel extends EntityModel<PenitentRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "penitent"), "main");

    private static final float WALK_RATE = 0.6F;
    private static final float WALK_REACH = 0.45F;
    private static final float ARM_SWAY = 0.2F;
    private static final float LAMP_SWAY = 0.25F;
    /** How far it stoops, its back bowed under the hood. */
    private static final float HUNCH = 0.35F;
    /** Where the right hand grips the pole, down its arm. */
    private static final float GRIP = 9;

    // The pole's tilt against the world, positive tipping its top forward, and the right arm's swing, in each held pose
    private static final float REST_ARM = -0.35F;
    private static final float REST_POLE = 0.15F;
    private static final float DRAWN_ARM = -1.0F;
    private static final float DRAWN_POLE = -0.7F;
    private static final float THROWN_ARM = -1.3F;
    private static final float THROWN_POLE = 1.55F;
    private static final float YANKED_ARM = -0.6F;
    private static final float YANKED_POLE = 0.9F;
    /** Ticks the throw takes from drawn back to its catch, and the yank after it. */
    private static final float THROW_TICKS = 2;
    private static final float YANK_TICKS = 5;

    private static final float JAB_DRAWN_ARM = -0.9F;
    private static final float JAB_STRUCK_ARM = -1.45F;
    private static final float JAB_POLE = 1.5F;
    private static final float JAB_DRAWN_REACH = 2;
    private static final float JAB_STRUCK_REACH = -3;
    private static final float JAB_STRIKE_TICKS = 2;

    private static final float CLAW_ARM = -2.6F;
    private static final float CLAW_SPREAD = 0.35F;
    private static final float CLAW_RATE = 1.3F;
    private static final float CLAW_EASE_TICKS = 4;

    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart pole;
    private final ModelPart lamp;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;

    public PenitentModel(ModelPart root)
    {
        super(root);
        body = root.getChild("body");
        head = body.getChild("head");
        rightArm = body.getChild("right_arm");
        leftArm = body.getChild("left_arm");
        pole = rightArm.getChild("pole");
        lamp = leftArm.getChild("lamp");
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();

        // The trunk, bowing forward from its hips, its foot sunk into the robe's skirt
        var body = root.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-4, -12, -2.5F, 8, 12, 5),
                PartPose.offsetAndRotation(0, 12, 0, HUNCH, 0, 0));

        // The skirt of the robe, hanging straight from its waist over its thighs
        root.addOrReplaceChild("skirt", CubeListBuilder.create()
                        .texOffs(26, 0).addBox(-4.5F, 0, -3, 9, 9, 6),
                PartPose.offset(0, 11, 0));

        // The hood, deep enough that no head shows in it, its cowl hung down its back
        body.addOrReplaceChild("head", CubeListBuilder.create()
                        .texOffs(0, 17).addBox(-4.5F, -7.5F, -5, 9, 8, 8)
                        .texOffs(34, 17).addBox(-3.5F, -6, 2.5F, 7, 7, 3),
                PartPose.offset(0, -12, -1));

        var rightArm = body.addOrReplaceChild("right_arm", CubeListBuilder.create()
                        .texOffs(0, 33).addBox(-2, -1, -1.5F, 3, 11, 3),
                PartPose.offset(-5.5F, -11, 0));
        var leftArm = body.addOrReplaceChild("left_arm", CubeListBuilder.create()
                        .texOffs(12, 33).addBox(-1, -1, -1.5F, 3, 11, 3),
                PartPose.offset(5.5F, -11, 0));

        // The boathook through its fist: a pole taller than itself, a prong sunk across its top and the hook's tip hung from the prong's end
        rightArm.addOrReplaceChild("pole", CubeListBuilder.create()
                        .texOffs(60, 0).addBox(-0.5F, -30, -0.5F, 1, 40, 1)
                        .texOffs(36, 33).addBox(-0.5F, -30.5F, -4, 1, 1, 4, ModelBoxes.SUNK)
                        .texOffs(46, 33).addBox(-0.5F, -30, -4, 1, 3, 1, ModelBoxes.PROUD),
                PartPose.offset(-0.5F, GRIP, 0));

        // The lamp under its fist: a bail sunk through its cap, the cap sunk into the lamp's top
        leftArm.addOrReplaceChild("lamp", CubeListBuilder.create()
                        .texOffs(48, 43).addBox(-0.5F, 0, -0.5F, 1, 2, 1, ModelBoxes.SUNK)
                        .texOffs(48, 40).addBox(-1, 1, -1, 2, 1, 2)
                        .texOffs(36, 40).addBox(-1.5F, 1.5F, -1.5F, 3, 4, 3),
                PartPose.offset(0.5F, 9.5F, 0));

        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                        .texOffs(24, 33).addBox(-1.5F, 0, -1.5F, 3, 12, 3),
                PartPose.offset(-2, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().mirror()
                        .texOffs(24, 33).addBox(-1.5F, 0, -1.5F, 3, 12, 3),
                PartPose.offset(2, 12, 0));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(PenitentRenderState state)
    {
        super.setupAnim(state);

        float stride = Mth.cos(state.walkAnimationPos * WALK_RATE) * state.walkAnimationSpeed;
        rightLeg.xRot = stride * WALK_REACH;
        leftLeg.xRot = -stride * WALK_REACH;

        body.xRot = HUNCH;
        body.yRot = 0;
        head.yRot = Mth.clamp(state.yRot * Mth.DEG_TO_RAD, -0.9F, 0.9F);
        head.xRot = state.xRot * Mth.DEG_TO_RAD - HUNCH * 0.6F;
        head.zRot = 0;

        float arm = REST_ARM - stride * ARM_SWAY;
        float poleTilt = REST_POLE;
        float reach = 0;
        float leftX = stride * ARM_SWAY;
        float leftZ = 0;
        float rightZ = 0;

        if (state.hook > 0)
        {
            float[] cast = cast(state.hook);
            arm = cast[0];
            poleTilt = cast[1];
        }
        else if (state.jab > 0)
        {
            float[] jab = jab(state.jab);
            arm = jab[0];
            poleTilt = JAB_POLE;
            reach = jab[1];
        }

        if (state.stagger > 0)
        {
            // Its hood alight: both hands clawing at it, the body twisting under them
            float in = Mth.clamp(Math.min(state.stagger, PenitentRules.STAGGER_TICKS - state.stagger) / CLAW_EASE_TICKS, 0, 1);
            float claw = Mth.sin(state.stagger * CLAW_RATE);
            arm = Mth.lerp(in, arm, CLAW_ARM + claw * 0.25F);
            leftX = Mth.lerp(in, leftX, CLAW_ARM - claw * 0.25F);
            rightZ = in * -CLAW_SPREAD;
            leftZ = in * CLAW_SPREAD;
            body.yRot = in * claw * 0.25F;
            body.xRot = HUNCH - in * 0.25F;
            head.zRot = in * claw * 0.2F;
        }

        rightArm.xRot = arm;
        rightArm.zRot = rightZ;
        rightArm.z = reach;
        leftArm.xRot = leftX;
        leftArm.zRot = leftZ;
        pole.xRot = poleTilt - arm - body.xRot;

        // The lamp hangs plumb from its hand whatever the arm does, swinging a little as it walks
        lamp.xRot = -leftX - body.xRot;
        lamp.zRot = -leftZ + stride * LAMP_SWAY;
    }

    /** The right arm's swing and the pole's tilt while it casts its hook. */
    private static float[] cast(float ticks)
    {
        float windup = PenitentRules.HOOK_WINDUP;
        if (ticks < windup)
        {
            float t = ease(ticks / windup);
            return new float[] { Mth.lerp(t, REST_ARM, DRAWN_ARM), Mth.lerp(t, REST_POLE, DRAWN_POLE) };
        }
        float since = ticks - windup;
        if (since < THROW_TICKS)
        {
            float t = since / THROW_TICKS;
            return new float[] { Mth.lerp(t, DRAWN_ARM, THROWN_ARM), Mth.lerp(t, DRAWN_POLE, THROWN_POLE) };
        }
        since -= THROW_TICKS;
        if (since < YANK_TICKS)
        {
            float t = ease(since / YANK_TICKS);
            return new float[] { Mth.lerp(t, THROWN_ARM, YANKED_ARM), Mth.lerp(t, THROWN_POLE, YANKED_POLE) };
        }
        since -= YANK_TICKS;
        float back = PenitentRules.HOOK_TICKS - windup - THROW_TICKS - YANK_TICKS;
        float t = ease(Mth.clamp(since / back, 0, 1));
        return new float[] { Mth.lerp(t, YANKED_ARM, REST_ARM), Mth.lerp(t, YANKED_POLE, REST_POLE) };
    }

    /** The right arm's swing and its reach forward while it jabs. */
    private static float[] jab(float ticks)
    {
        float windup = PenitentRules.JAB_WINDUP;
        if (ticks < windup)
        {
            float t = ease(ticks / windup);
            return new float[] { Mth.lerp(t, REST_ARM, JAB_DRAWN_ARM), Mth.lerp(t, 0, JAB_DRAWN_REACH) };
        }
        float since = ticks - windup;
        if (since < JAB_STRIKE_TICKS)
        {
            float t = since / JAB_STRIKE_TICKS;
            return new float[] { Mth.lerp(t, JAB_DRAWN_ARM, JAB_STRUCK_ARM), Mth.lerp(t, JAB_DRAWN_REACH, JAB_STRUCK_REACH) };
        }
        float back = PenitentRules.JAB_TICKS - windup - JAB_STRIKE_TICKS;
        float t = ease(Mth.clamp((since - JAB_STRIKE_TICKS) / back, 0, 1));
        return new float[] { Mth.lerp(t, JAB_STRUCK_ARM, REST_ARM), Mth.lerp(t, JAB_STRUCK_REACH, 0) };
    }

    private static float ease(float t)
    {
        return t * t * (3 - 2 * t);
    }
}
