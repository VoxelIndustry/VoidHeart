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
import net.voxelindustry.voidheart.client.render.state.GleanerRenderState;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A Gleaner: thin legs under a body stooped well forward, a bundle of salvage lashed high on its back, a small head thrust out with a pale mask over it, and
 * long arms hanging to its shins, each ending in a hook. Walking, it scuttles, arms swinging; rummaging, it stoops lower and its hooks scrabble at the
 * ground; striking, its right hook sweeps up. Its texture comes from {@code .claude/tools/gleaner_texture.lua}.
 */
public class GleanerModel extends EntityModel<GleanerRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "gleaner"), "main");

    private static final float HIPS    = 13;
    private static final float LEG_X   = 2;
    /** How far it stoops, and further while rummaging; how far its legs and arms swing walking; how its hooks scrabble; how high a strike sweeps. */
    private static final float LEAN         = 0.55F;
    private static final float RUMMAGE_LEAN = 0.35F;
    private static final float STRIDE       = 0.8F;
    private static final float ARM_SWING    = 0.5F;
    private static final float SCRABBLE     = 0.35F;
    private static final float SCRABBLE_RATE = 0.9F;
    private static final float REACH_DOWN   = -0.7F;
    private static final float STRIKE       = 1.7F;

    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;

    public GleanerModel(ModelPart root)
    {
        super(root);
        body = root.getChild("body");
        head = body.getChild("head");
        rightArm = body.getChild("right_arm");
        leftArm = body.getChild("left_arm");
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
    }

    public static LayerDefinition createLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        // Each piece sunk into the next, so no two share a face
        var body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -10, -3, 8, 10, 6), PartPose.offset(0, HIPS, 1));
        var head = body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(28, 0).addBox(-3, -4, -5, 6, 5, 6), PartPose.offset(0, -10, -2));
        head.addOrReplaceChild("mask", CubeListBuilder.create().texOffs(52, 0).addBox(-2.5F, -3.5F, -5.6F, 5, 5, 1), PartPose.ZERO);
        body.addOrReplaceChild("sack", CubeListBuilder.create().texOffs(0, 16).addBox(-5, -2, 0, 10, 9, 6), PartPose.offset(0, -9, 2.5F));
        var right = body.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(32, 16).addBox(-1.5F, -1, -1.5F, 3, 14, 3),
                PartPose.offset(-5, -8.5F, -1));
        right.addOrReplaceChild("right_hook", CubeListBuilder.create().texOffs(56, 16).addBox(-0.5F, 11, -4, 1, 3, 3), PartPose.ZERO);
        var left = body.addOrReplaceChild("left_arm", CubeListBuilder.create().mirror().texOffs(32, 16).addBox(-1.5F, -1, -1.5F, 3, 14, 3),
                PartPose.offset(5, -8.5F, -1));
        left.addOrReplaceChild("left_hook", CubeListBuilder.create().mirror().texOffs(56, 16).addBox(-0.5F, 11, -4, 1, 3, 3), PartPose.ZERO);
        root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(44, 16).addBox(-1.5F, -1, -1.5F, 3, 12, 3), PartPose.offset(-LEG_X, HIPS, 1));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().mirror().texOffs(44, 16).addBox(-1.5F, -1, -1.5F, 3, 12, 3),
                PartPose.offset(LEG_X, HIPS, 1));
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(GleanerRenderState state)
    {
        super.setupAnim(state);

        float walk = state.walkAnimationPos * 0.9F;
        float speed = Math.min(1, state.walkAnimationSpeed);
        float swing = Mth.cos(walk) * STRIDE * speed;
        rightLeg.xRot = swing;
        leftLeg.xRot = -swing;

        float lean = LEAN + (state.rummaging ? RUMMAGE_LEAN : 0);
        body.xRot = lean;
        // The head looks out level from the stoop, or down at the ground while rummaging
        head.yRot = Mth.clamp(state.yRot, -50, 50) * Mth.DEG_TO_RAD;
        head.xRot = -lean + (state.rummaging ? 0.6F : state.xRot * Mth.DEG_TO_RAD);

        if (state.rummaging)
        {
            float scrabble = Mth.sin(state.ageInTicks * SCRABBLE_RATE) * SCRABBLE;
            rightArm.xRot = -lean + REACH_DOWN + scrabble;
            leftArm.xRot = -lean + REACH_DOWN - scrabble;
        }
        else
        {
            float armSwing = Mth.cos(walk) * ARM_SWING * speed;
            rightArm.xRot = -lean - armSwing;
            leftArm.xRot = -lean + armSwing;
        }
        rightArm.xRot -= Mth.sin(state.attack * Mth.PI) * STRIKE;
        rightArm.zRot = 0.08F;
        leftArm.zRot = -0.08F;
    }
}
