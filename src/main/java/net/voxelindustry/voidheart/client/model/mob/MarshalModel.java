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
import net.voxelindustry.voidheart.client.render.state.SecurityMobRenderState;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A tall command automaton: an iron cuirass over three banded brass skirts that hide its legs to the shin, a signal lamp for a head, under a brass hood,
 * its lens behind three amber shutters, and a sabre-lance in its right hand. Asleep, it holds the lance upright as a standard; awake, it couches it and
 * thrusts. Signalling, it points with its left hand as its shutters clatter, and calling its reserve, it turns its lamp up and sweeps the ceiling.
 */
public class MarshalModel extends EntityModel<SecurityMobRenderState.Marshal>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "marshal"), "main");

    private static final float WALK_RATE = 0.5F;
    private static final float WALK_REACH = 0.4F;
    /** Its skirts swing behind its stride, each band more than the one above it. */
    private static final float SKIRT_SWAY = 0.06F;
    /** Asleep, it settles a little into its skirts. */
    private static final float SETTLED = 1.0F;
    /** How far its shutters turn open, in radians: near flat, so the lens shows between them. */
    private static final float SHUTTERS_OPEN = 1.4F;
    /** Its lance: upright as a standard, then couched along its forearm, level and pointing ahead. */
    private static final float ARM_STANDARD = -0.4F;
    private static final float ARM_COUCHED = -0.6F;
    private static final float LANCE_COUCHED = Mth.HALF_PI - ARM_COUCHED;
    /** How far its arm drives the lance forward in a thrust, in model pixels, and how far it leans in. */
    private static final float THRUST = 7;
    private static final float THRUST_LEAN = 0.2F;
    /** Its left hand points at whom it signals. */
    private static final float POINT = -1.45F;
    /** Calling its reserve, it turns its lamp this far up, and round this fast, in radians a tick. */
    public static final float SWEEP_TILT = 0.9F;
    public static final float SWEEP_RATE = 0.35F;

    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart[] shutters = new ModelPart[3];
    private final ModelPart rightArm;
    private final ModelPart lance;
    private final ModelPart leftArm;
    private final ModelPart skirt;
    private final ModelPart skirtMid;
    private final ModelPart skirtLow;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;

    public MarshalModel(ModelPart root)
    {
        super(root);
        body = root.getChild("body");
        head = body.getChild("head");
        for (int i = 0; i < shutters.length; i++)
            shutters[i] = head.getChild("shutter_" + i);
        rightArm = body.getChild("right_arm");
        lance = rightArm.getChild("lance");
        leftArm = body.getChild("left_arm");
        skirt = root.getChild("skirt");
        skirtMid = skirt.getChild("mid");
        skirtLow = skirtMid.getChild("low");
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();

        // The cuirass stands a hair proud of the collar on it and the skirts under it
        var body = root.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-5, -16, -4, 10, 16, 8, ModelBoxes.PROUD)
                        .texOffs(68, 15).addBox(-3, -18, -3, 6, 2, 6),
                PartPose.offset(0, 4, 0));

        // The lamp, its lens in a bezel, a brass hood over it, and three shutters before the lens
        var head = body.addOrReplaceChild("head", CubeListBuilder.create()
                        .texOffs(80, 0).addBox(-3.5F, -6, -3.5F, 7, 6, 7)
                        .texOffs(36, 15).addBox(-4, -7, -4, 8, 1, 8, ModelBoxes.PROUD)
                        .texOffs(92, 13).addBox(-3, -5.5F, -4.5F, 6, 5, 1, ModelBoxes.proud(0, 0, 1)),
                PartPose.offset(0, -18, 0));
        for (int i = 0; i < 3; i++)
            head.addOrReplaceChild("shutter_" + i, CubeListBuilder.create().texOffs(92, 19).addBox(-3.5F, -1, -0.5F, 7, 2, 1), PartPose.offset(0, -5 + 2 * i, -5.6F));

        var rightArm = body.addOrReplaceChild("right_arm", CubeListBuilder.create()
                        .texOffs(0, 44).addBox(-3, -2.5F, -3.5F, 5, 4, 7)
                        .texOffs(112, 0).addBox(-1.5F, -1, -1.5F, 3, 12, 3)
                        .texOffs(66, 44).addBox(-2, 10, -2, 4, 4, 4),
                PartPose.offsetAndRotation(-6.5F, -14.5F, 0, ARM_STANDARD, 0, 0));
        // The lance runs through its fist: a long shaft, a guard, and a curved sabre blade at its head
        rightArm.addOrReplaceChild("lance", CubeListBuilder.create()
                        .texOffs(124, 0).addBox(-0.5F, -22, -0.5F, 1, 34, 1)
                        .texOffs(42, 44).addBox(-1.5F, -23, -2, 3, 1, 4)
                        .texOffs(56, 44).addBox(-0.5F, -31, -1.5F, 1, 8, 2)
                        .texOffs(62, 44).addBox(-0.5F, -34, -0.5F, 1, 3, 1),
                PartPose.offsetAndRotation(0, 12, 0, -ARM_STANDARD, 0, 0));
        body.addOrReplaceChild("left_arm", CubeListBuilder.create().mirror()
                        .texOffs(0, 44).addBox(-2, -2.5F, -3.5F, 5, 4, 7)
                        .texOffs(112, 0).addBox(-1.5F, -1, -1.5F, 3, 12, 3)
                        .texOffs(66, 44).addBox(-2, 10, -2, 4, 4, 4),
                PartPose.offset(6.5F, -14.5F, 0));

        // Three bands of skirt, each hung inside the rim of the one above
        var skirt = root.addOrReplaceChild("skirt", CubeListBuilder.create().texOffs(36, 0).addBox(-6, 0, -5, 12, 5, 10), PartPose.offset(0, 4, 0));
        var mid = skirt.addOrReplaceChild("mid", CubeListBuilder.create().texOffs(60, 24).addBox(-7, 0, -6, 14, 6, 12), PartPose.offset(0, 4, 0));
        mid.addOrReplaceChild("low", CubeListBuilder.create().texOffs(0, 24).addBox(-8, 0, -7, 16, 6, 14), PartPose.offset(0, 5, 0));

        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                        .texOffs(112, 16).addBox(-1.5F, -1, -1.5F, 3, 10, 3)
                        .texOffs(24, 44).addBox(-2, 9, -3, 4, 2, 5),
                PartPose.offset(-3, 13, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().mirror()
                        .texOffs(112, 16).addBox(-1.5F, -1, -1.5F, 3, 10, 3)
                        .texOffs(24, 44).addBox(-2, 9, -3, 4, 2, 5),
                PartPose.offset(3, 13, 0));
        return LayerDefinition.create(mesh, 128, 64);
    }

    @Override
    public void setupAnim(SecurityMobRenderState.Marshal state)
    {
        super.setupAnim(state);
        float up = Mth.clamp(state.wake * 2 - 1, 0, 1);
        float settle = Mth.lerp(up, SETTLED, 0);
        body.y += settle;

        head.yRot = state.yRot * Mth.DEG_TO_RAD * up;
        head.xRot = state.xRot * Mth.DEG_TO_RAD * up;
        if (state.sweep > 0)
        {
            head.yRot = state.sweep * SWEEP_RATE;
            head.xRot = -SWEEP_TILT;
        }
        for (var shutter : shutters)
            shutter.xRot = state.shutters * SHUTTERS_OPEN;

        // Couched once it moves; a thrust drives the lance out along its line and leans it in
        rightArm.xRot = Mth.lerp(up, ARM_STANDARD, ARM_COUCHED);
        lance.xRot = Mth.lerp(up, -ARM_STANDARD, LANCE_COUCHED);
        float thrust = Mth.sin(state.attack * Mth.PI);
        rightArm.z -= thrust * THRUST;
        body.xRot = thrust * THRUST_LEAN;
        leftArm.xRot = state.signalling ? POINT + head.xRot : 0;

        if (up <= 0)
            return;
        float stride = Mth.cos(state.walkAnimationPos * WALK_RATE) * state.walkAnimationSpeed;
        rightLeg.xRot = stride * WALK_REACH;
        leftLeg.xRot = -stride * WALK_REACH;
        SecurityKick.pose(rightLeg, state.kick);
        if (!state.signalling)
            leftArm.xRot = -stride * WALK_REACH * 0.6F;
        // The skirts trail the stride a little, the lowest most
        float sway = Mth.sin(state.walkAnimationPos * WALK_RATE) * state.walkAnimationSpeed * SKIRT_SWAY;
        skirt.zRot = sway;
        skirtMid.zRot = sway;
        skirtLow.zRot = sway;
    }
}
