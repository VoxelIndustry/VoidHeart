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
import net.voxelindustry.voidheart.client.render.state.NoviceRenderState;
import net.voxelindustry.voidheart.common.content.shores.army.Novice;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A Novice: a tall hood stepped to a point and empty inside, over a robe to the ground with a wider ragged hem and nothing under it, hanging a hair over
 * the ground and bobbing as it drifts. Its sleeves hang at its sides; mending, it reaches one out to the one it bleeds into, and casting, it raises both.
 * Its texture comes from {@code .claude/tools/novice_texture.lua}.
 */
public class NoviceModel extends EntityModel<NoviceRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "novice"), "main");

    private static final float NECK    = 8;
    private static final float SHOULDER = 9.5F;
    private static final float ARM_X   = 5.45F;
    /** How high it bobs and how fast, how far its robe sways as it drifts, and how its sleeves reach while it acts. */
    private static final float BOB      = 0.6F;
    private static final float BOB_RATE = 0.1F;
    private static final float SWAY     = 0.12F;
    private static final float REACH    = -1.45F;
    private static final float RAISE    = -2.3F;
    private static final float RAISE_OUT = 0.35F;
    private static final float TREMBLE  = 0.06F;
    private static final float ARM_IN   = 0.05F;
    /** Stoking: both sleeves out toward the kiln's mouth, heaving further in and the robe leaning after them as the fire flares. */
    private static final float STOKE_REACH = -1.0F;
    private static final float STOKE_HEAVE = -0.6F;
    private static final float STOKE_LEAN  = 0.18F;

    private final ModelPart head;
    private final ModelPart body;
    private final ModelPart rightArm;
    private final ModelPart leftArm;

    public NoviceModel(ModelPart root)
    {
        super(root);
        head = root.getChild("head");
        body = root.getChild("body");
        rightArm = root.getChild("right_arm");
        leftArm = root.getChild("left_arm");
    }

    public static LayerDefinition createLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        // Each piece sunk a hair into the next, so no two share a face
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3.5F, -8, -3.5F, 7, 8, 7, ModelBoxes.proud(0, 1, 0))
                .texOffs(28, 0).addBox(-2.5F, -10, -2.5F, 5, 2, 5, ModelBoxes.proud(0, 1, 0))
                .texOffs(48, 0).addBox(-1.5F, -12, -1.5F, 3, 2, 3, ModelBoxes.proud(0, 1, 0)), PartPose.offset(0, NECK, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 16).addBox(-4, 0, -3, 8, 15, 6)
                .texOffs(0, 38).addBox(-5, 12, -4, 10, 3, 8, ModelBoxes.proud(0, 1, 0)), PartPose.offset(0, NECK, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(28, 16).addBox(-1.5F, -1, -1.5F, 3, 10, 3),
                PartPose.offset(-ARM_X, SHOULDER, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create().mirror().texOffs(28, 16).addBox(-1.5F, -1, -1.5F, 3, 10, 3),
                PartPose.offset(ARM_X, SHOULDER, 0));
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(NoviceRenderState state)
    {
        super.setupAnim(state);

        float bob = Mth.sin(state.ageInTicks * BOB_RATE) * BOB;
        head.y = NECK + bob;
        body.y = NECK + bob;
        rightArm.y = SHOULDER + bob;
        leftArm.y = SHOULDER + bob;

        head.yRot = state.yRot * Mth.DEG_TO_RAD;
        head.xRot = state.xRot * Mth.DEG_TO_RAD;
        // Drifting, the robe leans back from where it goes
        body.xRot = state.walkAnimationSpeed * SWAY;

        float tremble = Mth.sin(state.ageInTicks * 1.3F) * TREMBLE;
        switch (state.act)
        {
            case Novice.MENDING ->
            {
                rightArm.xRot = REACH + tremble;
                rightArm.zRot = 0;
                leftArm.xRot = 0;
                leftArm.zRot = -ARM_IN;
            }
            case Novice.STOKING ->
            {
                // Furthest in as the fire flares out of the mouth
                float phase = (state.ageInTicks - Novice.STOKE_FLARE) / Novice.STOKE_EVERY;
                float heave = 0.5F + 0.5F * Mth.cos(phase * Mth.TWO_PI);
                rightArm.xRot = STOKE_REACH + STOKE_HEAVE * heave;
                leftArm.xRot = STOKE_REACH + STOKE_HEAVE * heave;
                rightArm.zRot = ARM_IN;
                leftArm.zRot = -ARM_IN;
                body.xRot += STOKE_LEAN * heave;
            }
            case Novice.CASTING ->
            {
                rightArm.xRot = RAISE + tremble;
                leftArm.xRot = RAISE - tremble;
                rightArm.zRot = RAISE_OUT;
                leftArm.zRot = -RAISE_OUT;
            }
            default ->
            {
                rightArm.xRot = state.walkAnimationSpeed * SWAY;
                leftArm.xRot = state.walkAnimationSpeed * SWAY;
                rightArm.zRot = ARM_IN;
                leftArm.zRot = -ARM_IN;
            }
        }
    }
}
