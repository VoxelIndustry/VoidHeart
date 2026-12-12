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
import net.voxelindustry.voidheart.client.render.state.HeraldRenderState;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A herald: the army's hooded figure ({@link TakenModel#figure}) with a long horn slung across its back. Calling, it holds the horn to its hood's mouth,
 * raised a little, the right arm under it.
 */
public class HeraldModel extends EntityModel<HeraldRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "herald"), "main");

    private static final float WALK_RATE   = 0.7F;
    private static final float WALK_REACH  = 0.6F;
    private static final float ARM_IN      = 0.04F;
    private static final float CALL_ARM    = -1.95F;
    private static final float CALL_ARM_IN = -0.45F;
    /** How far the hood tips back while it sounds, and the horn up from its mouth. */
    private static final float CALL_TIP    = -0.15F;
    private static final float HORN_RAISE  = -0.25F;
    private static final float SLUNG_ACROSS = -0.6F;
    private static final float TABARD_FOLLOW = 0.6F;
    private static final float TABARD_SWAY   = 0.05F;

    private final ModelPart head;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;
    private final ModelPart tabardFront;
    private final ModelPart tabardBack;
    private final ModelPart raised;
    private final ModelPart slung;

    public HeraldModel(ModelPart root)
    {
        super(root);
        head = root.getChild("head");
        var body = root.getChild("body");
        tabardFront = body.getChild("tabard_front");
        tabardBack = body.getChild("tabard_back");
        slung = body.getChild("horn_slung");
        raised = head.getChild("horn_raised");
        rightArm = root.getChild("right_arm");
        leftArm = root.getChild("left_arm");
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
    }

    public static LayerDefinition createLayer()
    {
        var mesh = new MeshDefinition();
        var figure = TakenModel.figure(mesh.getRoot());
        // Its mouthpiece set a little into the hood's mouth, pointing out of it
        figure.head().addOrReplaceChild("horn_raised", horn(), PartPose.offsetAndRotation(0, -2.5F, -4, HORN_RAISE, 0, 0));
        // Hung from the right shoulder down across the back to the left hip, the bell lowest
        figure.body().addOrReplaceChild("horn_slung", horn(), PartPose.offsetAndRotation(-3, 0.5F, 3.4F, Mth.HALF_PI, 0, SLUNG_ACROSS));
        return LayerDefinition.create(mesh, 128, 64);
    }

    /** A long horn along its own -z from the mouthpiece: a narrow tube widening to a flared bell, each piece reaching into the next. */
    private static CubeListBuilder horn()
    {
        return CubeListBuilder.create()
                .texOffs(64, 0).addBox(-0.5F, -0.5F, -3, 1, 1, 3)
                .texOffs(64, 4).addBox(-1, -1, -9, 2, 2, 7)
                .texOffs(84, 0).addBox(-1.5F, -1.5F, -12, 3, 3, 4)
                .texOffs(98, 0).addBox(-2.5F, -2.5F, -13, 5, 5, 2);
    }

    @Override
    public void setupAnim(HeraldRenderState state)
    {
        super.setupAnim(state);

        head.yRot = state.yRot * Mth.DEG_TO_RAD;
        head.xRot = state.xRot * Mth.DEG_TO_RAD + (state.calling ? CALL_TIP : 0);

        float stride = Mth.cos(state.walkAnimationPos * WALK_RATE) * WALK_REACH * state.walkAnimationSpeed;
        rightLeg.xRot = stride;
        leftLeg.xRot = -stride;

        raised.visible = state.calling;
        slung.visible = !state.calling;
        if (state.calling)
        {
            rightArm.xRot = CALL_ARM;
            rightArm.yRot = CALL_ARM_IN;
            rightArm.zRot = 0;
            leftArm.xRot = 0;
            leftArm.zRot = -ARM_IN;
        }
        else if (state.atAttention)
        {
            rightArm.xRot = 0;
            leftArm.xRot = 0;
            rightArm.zRot = ARM_IN;
            leftArm.zRot = -ARM_IN;
        }
        else
        {
            rightArm.xRot = -stride * 0.8F;
            leftArm.xRot = stride * 0.8F;
            rightArm.zRot = 0.06F;
            leftArm.zRot = -0.06F;
        }

        tabardFront.xRot = -Math.abs(stride) * TABARD_FOLLOW + Mth.sin(state.ageInTicks * 0.07F) * TABARD_SWAY;
        tabardBack.xRot = Math.abs(stride) * TABARD_FOLLOW + Mth.sin(state.ageInTicks * 0.07F + 1.3F) * TABARD_SWAY;
    }
}
