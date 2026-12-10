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
import net.voxelindustry.voidheart.client.render.state.WreckboundRenderState;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A Wreckbound: a hulk hunched over short thick legs, its small head sunk low and thrust forward between its shoulders, a slab of its wreck grown into its
 * back and a beam driven through its shoulder, long arms ending in heavy fists, a broken chain hanging from each. Walking, it lumbers and its arms swing;
 * striking, both fists come up over its head and down. Its textures come from {@code .claude/tools/wreckbound_texture.lua}, one per world.
 */
public class WreckboundModel extends EntityModel<WreckboundRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "wreckbound"), "main");

    private static final float HIPS  = 13;
    private static final float LEG_X = 3;
    /** Where a fist's chain hangs from, below its shoulder, for the binding drawn from it. */
    public static final float FIST_DROP = 19;
    public static final float SHOULDER_X = 7.5F;

    /** How far it hunches; its stride and arm swing; how high a slam lifts its fists and how far down it brings them. */
    private static final float HUNCH       = 0.35F;
    private static final float STRIDE      = 0.6F;
    private static final float ARM_SWING   = 0.4F;
    private static final float SLAM_LIFT   = 2.6F;
    private static final float SLAM_DOWN   = 0.5F;
    private static final float CHAIN_SWAY  = 0.08F;

    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;
    private final ModelPart rightChain;
    private final ModelPart leftChain;

    public WreckboundModel(ModelPart root)
    {
        super(root);
        body = root.getChild("body");
        head = body.getChild("head");
        rightArm = body.getChild("right_arm");
        leftArm = body.getChild("left_arm");
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
        rightChain = rightArm.getChild("fist").getChild("chain");
        leftChain = leftArm.getChild("fist").getChild("chain");
    }

    public static LayerDefinition createLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        // Each piece sunk into the one it grows from, so no two share a face
        var body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-6, -13, -3.5F, 12, 13, 7), PartPose.offset(0, HIPS, 0));
        body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(38, 0).addBox(-3, -5, -5, 6, 6, 6), PartPose.offset(0, -12, -2));
        body.addOrReplaceChild("slab", CubeListBuilder.create().texOffs(0, 40).addBox(-5, -5, -1, 10, 9, 3),
                PartPose.offsetAndRotation(0.5F, -8, 3.5F, -0.15F, 0, 0.25F));
        body.addOrReplaceChild("beam", CubeListBuilder.create().texOffs(26, 40).addBox(-1, -1, -6, 2, 2, 12),
                PartPose.offsetAndRotation(-5, -11.5F, 0.5F, 0.3F, 0.5F, 0));
        arm(body, "right_arm", -SHOULDER_X, false);
        arm(body, "left_arm", SHOULDER_X, true);
        root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(44, 20).addBox(-2.5F, -1, -2.5F, 5, 12, 5), PartPose.offset(-LEG_X, HIPS, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().mirror().texOffs(44, 20).addBox(-2.5F, -1, -2.5F, 5, 12, 5),
                PartPose.offset(LEG_X, HIPS, 0));
        return LayerDefinition.create(mesh, 64, 64);
    }

    private static void arm(PartDefinition body, String name, float x, boolean mirror)
    {
        var arm = body.addOrReplaceChild(name, mirrored(mirror).texOffs(0, 20).addBox(-2.5F, -1, -2.5F, 5, 15, 5), PartPose.offset(x, -11, -1.5F));
        var fist = arm.addOrReplaceChild("fist", mirrored(mirror).texOffs(20, 20).addBox(-3, -1, -3, 6, 5, 6), PartPose.offset(0, 14, 0));
        // A broken chain of two crossed planes, like a chain block's
        var chain = fist.addOrReplaceChild("chain", CubeListBuilder.create().texOffs(54, 40).addBox(-1.5F, 0, 0, 3, 12, 0, ModelBoxes.FRONT),
                PartPose.offset(0, 3.5F, 0));
        chain.addOrReplaceChild("cross", CubeListBuilder.create().texOffs(57, 40).addBox(-1.5F, 0, 0, 3, 12, 0, ModelBoxes.FRONT),
                PartPose.rotation(0, Mth.HALF_PI, 0));
    }

    private static CubeListBuilder mirrored(boolean mirror)
    {
        return mirror ? CubeListBuilder.create().mirror() : CubeListBuilder.create();
    }

    @Override
    public void setupAnim(WreckboundRenderState state)
    {
        super.setupAnim(state);

        float walk = state.walkAnimationPos * 0.6F;
        float speed = Math.min(1, state.walkAnimationSpeed);
        float swing = Mth.cos(walk) * STRIDE * speed;
        rightLeg.xRot = swing;
        leftLeg.xRot = -swing;

        body.xRot = HUNCH;
        body.zRot = Mth.sin(walk) * 0.05F * speed;
        head.yRot = Mth.clamp(state.yRot, -40, 40) * Mth.DEG_TO_RAD;
        head.xRot = -HUNCH + state.xRot * Mth.DEG_TO_RAD * 0.5F;

        float armSwing = Mth.cos(walk) * ARM_SWING * speed;
        // Both fists come up over its head, then down past where they hung
        float slam = state.attack <= 0 ? 0 : state.attack < 0.5F ? Mth.sin(state.attack * Mth.PI) * SLAM_LIFT : -Mth.sin((state.attack - 0.5F) * Mth.TWO_PI) * SLAM_DOWN
                + (1 - state.attack) * 2 * SLAM_LIFT;
        rightArm.xRot = -HUNCH - armSwing - slam;
        leftArm.xRot = -HUNCH + armSwing - slam;
        rightArm.zRot = 0.1F;
        leftArm.zRot = -0.1F;

        // The chains hang straight down whatever the arms do
        rightChain.xRot = -rightArm.xRot - body.xRot + Mth.sin(state.ageInTicks * 0.1F) * CHAIN_SWAY;
        leftChain.xRot = -leftArm.xRot - body.xRot + Mth.sin(state.ageInTicks * 0.1F + 1) * CHAIN_SWAY;
        rightChain.zRot = -rightArm.zRot;
        leftChain.zRot = -leftArm.zRot;
    }
}
