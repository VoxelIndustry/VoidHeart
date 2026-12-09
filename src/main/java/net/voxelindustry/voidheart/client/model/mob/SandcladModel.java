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
import net.voxelindustry.voidheart.client.render.mob.SandcladRenderState;
import net.voxelindustry.voidheart.common.content.glassed.SandcladShell;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Sandclad: a long-armed skeleton of fused glass, a pelvis, spine, rib cage and skull, under a coat of eight plates of packed sand, each a box
 * over the bones that it hides. A plate is shown while the coat holds that many, so blows strip it from the head down: the cap, the pauldrons and the
 * thighs first, the chest, back and belly last. Clad it lumbers upright; bare it hunches low and quick. It sweeps its right arm across before it
 * wound back to its right, crouches and flies arms first in a lunge, stands with its arms spread drawing sand in, and sways when it lands hard.
 */
public class SandcladModel extends EntityModel<SandcladRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "sandclad"), "main");

    private static final float WALK_RATE = 0.5F;
    private static final float WALK_REACH = 0.4F;
    private static final float BARE_WALK_REACH = 0.7F;
    private static final float ARM_SWAY = 0.25F;
    private static final float CLAD_LEAN = 0.08F;
    private static final float BARE_LEAN = 0.35F;
    private static final float BARE_ARMS = -0.35F;

    private static final float SWEEP_WOUND_TWIST = 0.7F;
    private static final float SWEEP_WOUND_RAISE = 1.3F;
    private static final float SWEEP_STRUCK_TWIST = -0.8F;
    private static final float SWEEP_STRUCK_REACH = -1.4F;
    private static final float SWEEP_STRIKE_TICKS = 4;

    private static final float CROUCH_LEAN = 0.6F;
    private static final float CROUCH_DROP = 2.5F;
    private static final float CROUCH_ARMS = 0.8F;
    private static final float FLIGHT_LEAN = 0.5F;
    private static final float FLIGHT_ARMS = -2.3F;

    private static final float GATHER_SPREAD = 0.55F;
    private static final float STUN_SWAY_RATE = 0.5F;

    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;
    /** The coat's plates, in the order they are kept: the last shown is the first to go. */
    private final ModelPart[] plates;

    public SandcladModel(ModelPart root)
    {
        super(root);
        body = root.getChild("body");
        head = body.getChild("head");
        rightArm = body.getChild("right_arm");
        leftArm = body.getChild("left_arm");
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
        plates = new ModelPart[] {
                body.getChild("belly"),
                body.getChild("back"),
                body.getChild("chest"),
                leftLeg.getChild("thigh"),
                rightLeg.getChild("thigh"),
                leftArm.getChild("pauldron"),
                rightArm.getChild("pauldron"),
                head.getChild("cap"),
        };
        if (plates.length != SandcladShell.PLATES)
            throw new IllegalStateException("The model shows " + plates.length + " plates of a coat of " + SandcladShell.PLATES);
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();

        // The glass: pelvis, a spine sunk into it and the rib cage over it
        var body = root.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-3.5F, -1, -2, 7, 3, 4)
                        .texOffs(22, 0).addBox(-1, -10, -0.5F, 2, 9, 2, ModelBoxes.SUNK)
                        .texOffs(30, 0).addBox(-4.5F, -16, -2.5F, 9, 7, 5),
                PartPose.offset(0, 11, 0));
        // The sand over it: belly, back and chest, each overlapping the next over the ribs
        body.addOrReplaceChild("belly", CubeListBuilder.create().texOffs(58, 20).addBox(-4.5F, -10.5F, -3, 9, 10, 6, ModelBoxes.PROUD), PartPose.ZERO);
        body.addOrReplaceChild("back", CubeListBuilder.create().texOffs(30, 20).addBox(-5, -17, -0.5F, 10, 7, 4), PartPose.ZERO);
        body.addOrReplaceChild("chest", CubeListBuilder.create().texOffs(0, 20).addBox(-5.5F, -16.5F, -3.5F, 11, 7, 4), PartPose.ZERO);

        // The skull on a vertebra sunk into it and the ribs, its sand a cap over its brow
        var head = body.addOrReplaceChild("head", CubeListBuilder.create()
                        .texOffs(58, 0).addBox(-3, -7, -3.5F, 6, 6, 6)
                        .texOffs(104, 20).addBox(-1, -1.5F, -1, 2, 2, 2),
                PartPose.offset(0, -16, -0.5F));
        head.addOrReplaceChild("cap", CubeListBuilder.create().texOffs(22, 36).addBox(-3.5F, -7.5F, -4, 7, 4, 7), PartPose.ZERO);

        // Long arms of glass to below the hips, a fist on each, a pauldron of sand over each shoulder
        arm(body, "right_arm", -6.5F, -3);
        arm(body, "left_arm", 6.5F, -2);

        leg(root, "right_leg", -2.25F);
        leg(root, "left_leg", 2.25F);

        return LayerDefinition.create(mesh, 128, 64);
    }

    private static void arm(PartDefinition body, String name, float x, float pauldronX)
    {
        var arm = body.addOrReplaceChild(name, CubeListBuilder.create()
                        .texOffs(82, 0).addBox(-1, -1, -1, 2, 17, 2)
                        .texOffs(90, 0).addBox(-1.5F, 15, -1.5F, 3, 3, 3),
                PartPose.offset(x, -15, 0));
        arm.addOrReplaceChild("pauldron", CubeListBuilder.create().texOffs(0, 36).addBox(pauldronX, -2.5F, -3, 5, 5, 6), PartPose.ZERO);
    }

    private static void leg(PartDefinition root, String name, float x)
    {
        var leg = root.addOrReplaceChild(name, CubeListBuilder.create()
                        .texOffs(102, 0).addBox(-1, 0, -1, 2, 10, 2)
                        .texOffs(110, 0).addBox(-1.5F, 9.5F, -2.5F, 3, 2, 4),
                PartPose.offset(x, 12.5F, 0));
        leg.addOrReplaceChild("thigh", CubeListBuilder.create().texOffs(88, 20).addBox(-2, -0.5F, -2, 4, 6, 4, ModelBoxes.PROUD), PartPose.ZERO);
    }

    @Override
    public void setupAnim(SandcladRenderState state)
    {
        super.setupAnim(state);
        for (int i = 0; i < plates.length; i++)
            plates[i].visible = i < state.plates;

        float reach = state.bare ? BARE_WALK_REACH : WALK_REACH;
        float stride = Mth.cos(state.walkAnimationPos * WALK_RATE) * state.walkAnimationSpeed;
        rightLeg.xRot = stride * reach;
        leftLeg.xRot = -stride * reach;

        float lean = state.bare ? BARE_LEAN : CLAD_LEAN;
        body.xRot = lean;
        body.yRot = 0;
        body.y = 11;
        head.xRot = state.xRot * Mth.DEG_TO_RAD - lean;
        head.yRot = Mth.clamp(state.yRot * Mth.DEG_TO_RAD, -0.8F, 0.8F);
        float rest = state.bare ? BARE_ARMS : 0;
        rightArm.xRot = rest - stride * ARM_SWAY;
        leftArm.xRot = rest + stride * ARM_SWAY;
        rightArm.yRot = leftArm.yRot = 0;
        rightArm.zRot = 0.08F;
        leftArm.zRot = -0.08F;

        if (state.stun > 0)
            stun(state);
        else if (state.sweep > 0)
            sweep(state.sweep);
        else if (state.lunge > 0)
            lunge(state.lunge);
        else if (state.gathering)
            gather(state.ageInTicks);
        // The arms hang from a body that leans, so they are set against the world
        rightArm.xRot -= body.xRot;
        leftArm.xRot -= body.xRot;
    }

    private void sweep(float ticks)
    {
        float windup = SandcladShell.SWEEP_WINDUP;
        float twist, raise, forward;
        if (ticks < windup)
        {
            float t = ease(ticks / windup);
            twist = SWEEP_WOUND_TWIST * t;
            raise = SWEEP_WOUND_RAISE * t;
            forward = -0.4F * t;
        }
        else if (ticks < windup + SWEEP_STRIKE_TICKS)
        {
            float t = (ticks - windup) / SWEEP_STRIKE_TICKS;
            twist = Mth.lerp(t, SWEEP_WOUND_TWIST, SWEEP_STRUCK_TWIST);
            raise = Mth.lerp(t, SWEEP_WOUND_RAISE, 0.5F);
            forward = Mth.lerp(t, -0.4F, SWEEP_STRUCK_REACH);
        }
        else
        {
            float t = ease(Mth.clamp((ticks - windup - SWEEP_STRIKE_TICKS) / (SandcladShell.SWEEP_TICKS - windup - SWEEP_STRIKE_TICKS), 0, 1));
            twist = Mth.lerp(t, SWEEP_STRUCK_TWIST, 0);
            raise = Mth.lerp(t, 0.5F, 0.08F);
            forward = Mth.lerp(t, SWEEP_STRUCK_REACH, 0);
        }
        body.yRot = twist;
        rightArm.zRot = raise;
        rightArm.xRot = forward + body.xRot;
        leftArm.zRot = -0.3F;
    }

    private void lunge(float ticks)
    {
        float windup = SandcladShell.LUNGE_WINDUP;
        if (ticks < windup)
        {
            float t = ease(ticks / windup);
            body.xRot = Mth.lerp(t, BARE_LEAN, CROUCH_LEAN);
            body.y = 11 + CROUCH_DROP * t;
            rightArm.xRot = leftArm.xRot = Mth.lerp(t, BARE_ARMS, CROUCH_ARMS) + body.xRot;
            rightLeg.xRot = leftLeg.xRot = -0.5F * t;
            return;
        }
        float t = ease(Mth.clamp((ticks - windup) / 3, 0, 1));
        body.xRot = Mth.lerp(t, CROUCH_LEAN, FLIGHT_LEAN);
        body.y = 11 + CROUCH_DROP * (1 - t);
        rightArm.xRot = leftArm.xRot = Mth.lerp(t, CROUCH_ARMS, FLIGHT_ARMS) + body.xRot;
        rightArm.zRot = 0.2F;
        leftArm.zRot = -0.2F;
        rightLeg.xRot = 0.6F * t;
        leftLeg.xRot = -0.2F * t;
    }

    private void gather(float age)
    {
        float sway = Mth.sin(age * 0.15F) * 0.08F;
        rightArm.zRot = GATHER_SPREAD + sway;
        leftArm.zRot = -GATHER_SPREAD - sway;
        rightArm.xRot = leftArm.xRot = -0.2F + body.xRot;
        head.xRot -= 0.25F;
    }

    private void stun(SandcladRenderState state)
    {
        float in = Mth.clamp(Math.min(state.stun, SandcladShell.STUN_TICKS - state.stun) / 4, 0, 1);
        float sway = Mth.sin(state.stun * STUN_SWAY_RATE);
        body.xRot += 0.3F * in;
        body.yRot = sway * 0.2F * in;
        body.y = 11 + 1.5F * in;
        head.xRot += 0.5F * in;
        rightArm.zRot = 0.25F * in;
        leftArm.zRot = -0.25F * in;
        rightArm.xRot = leftArm.xRot = body.xRot;
    }

    private static float ease(float t)
    {
        return t * t * (3 - 2 * t);
    }
}
