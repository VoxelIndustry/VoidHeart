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
import net.voxelindustry.voidheart.client.render.state.StandardRenderState;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A standard bearer: the army's hooded figure ({@link TakenModel#figure}) with a tall rune banner standing up from its right fist, kept upright whatever its
 * arm does. Once it has planted the banner it fights bare-handed, raising its fist and bringing it down.
 * <p>
 * The banner is built along its own -y from the grip, so the planted {@link RuneBannerModel} stands the same pieces on the ground.
 */
public class StandardModel extends EntityModel<StandardRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "standard"), "main");

    private static final float WALK_RATE    = 0.7F;
    private static final float WALK_REACH   = 0.6F;
    private static final float ARM_IN       = 0.04F;
    private static final float HOLD_FORWARD = -0.3F;
    private static final float RAISE_ARM    = -2.6F;
    private static final float STRIKE_END   = -0.5F;
    private static final float TABARD_FOLLOW = 0.6F;
    private static final float TABARD_SWAY   = 0.05F;

    // The fist, in the arm's frame
    private static final float FIST_Y = 9.5F;
    private static final float FIST_Z = -1.6F;

    /** Where the cloth hangs from, along the banner from its grip, and how far before and behind the pole its two faces hang. */
    static final float CLOTH_TOP  = -32.5F;
    static final float CLOTH_OFF  = 0.6F;
    /** How the cloth stirs as it stands and trails as it is carried. */
    static final float CLOTH_SWAY  = 0.06F;
    static final float CLOTH_RATE  = 0.09F;
    static final float CLOTH_TRAIL = 0.5F;

    private final ModelPart head;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;
    private final ModelPart tabardFront;
    private final ModelPart tabardBack;
    private final ModelPart banner;
    private final ModelPart clothFront;
    private final ModelPart clothBack;

    public StandardModel(ModelPart root)
    {
        super(root);
        head = root.getChild("head");
        var body = root.getChild("body");
        tabardFront = body.getChild("tabard_front");
        tabardBack = body.getChild("tabard_back");
        rightArm = root.getChild("right_arm");
        leftArm = root.getChild("left_arm");
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
        banner = rightArm.getChild("banner");
        clothFront = banner.getChild("cloth_front");
        clothBack = banner.getChild("cloth_back");
    }

    public static LayerDefinition createLayer()
    {
        var mesh = new MeshDefinition();
        var figure = TakenModel.figure(mesh.getRoot());
        banner(figure.rightArm(), PartPose.offset(0, FIST_Y, FIST_Z));
        return LayerDefinition.create(mesh, 128, 64);
    }

    /**
     * The banner along its own -y from the grip: a pole reaching a little under it, a crossbar near its top, a finial, and a cloth hanging from the
     * crossbar as two plates, one before the pole showing its north face and one behind it its south face.
     */
    static PartDefinition banner(PartDefinition parent, PartPose pose)
    {
        var banner = parent.addOrReplaceChild("banner", CubeListBuilder.create()
                .texOffs(64, 0).addBox(-0.5F, -36, -0.5F, 1, 40, 1)
                .texOffs(70, 0).addBox(-5.5F, -33, -0.5F, 11, 1, 1, ModelBoxes.proud(0, 1, 1))
                // Sunk over the pole's end, so the two never share a face
                .texOffs(70, 4).addBox(-0.5F, -37.5F, -0.5F, 1, 2, 1, new CubeDeformation(0.25F, 0, 0.25F)), pose);
        banner.addOrReplaceChild("cloth_front", CubeListBuilder.create().texOffs(96, 0).addBox(-4.5F, 0, 0, 9, 18, 0, ModelBoxes.FRONT),
                PartPose.offset(0, CLOTH_TOP, -CLOTH_OFF));
        banner.addOrReplaceChild("cloth_back", CubeListBuilder.create().texOffs(96, 0).addBox(-4.5F, 0, 0, 9, 18, 0, ModelBoxes.BACK),
                PartPose.offset(0, CLOTH_TOP, CLOTH_OFF));
        return banner;
    }

    /** The cloth's lean back from the crossbar: a slow stir, and a trail as whoever holds it walks. */
    static float clothLean(float ageInTicks, float stride)
    {
        return Mth.sin(ageInTicks * CLOTH_RATE) * CLOTH_SWAY + Math.abs(stride) * CLOTH_TRAIL;
    }

    @Override
    public void setupAnim(StandardRenderState state)
    {
        super.setupAnim(state);

        head.yRot = state.yRot * Mth.DEG_TO_RAD;
        head.xRot = state.xRot * Mth.DEG_TO_RAD;

        float stride = Mth.cos(state.walkAnimationPos * WALK_RATE) * WALK_REACH * state.walkAnimationSpeed;
        rightLeg.xRot = stride;
        leftLeg.xRot = -stride;
        leftArm.xRot = state.atAttention ? 0 : stride * 0.8F;
        leftArm.zRot = state.atAttention ? -ARM_IN : -0.06F;

        banner.visible = state.carriesBanner;
        if (state.carriesBanner)
        {
            // The banner held up before it, standing straight whatever the arm does
            rightArm.xRot = state.atAttention ? 0 : HOLD_FORWARD - stride * 0.3F;
            rightArm.zRot = state.atAttention ? ARM_IN : 0.06F;
            banner.xRot = -rightArm.xRot;
            float lean = clothLean(state.ageInTicks, stride);
            clothFront.xRot = lean;
            clothBack.xRot = lean;
        }
        else if (state.aggressive)
        {
            // A bare fist raised and brought down through the blow
            float strike = Mth.sin(state.attack * Mth.PI);
            rightArm.xRot = RAISE_ARM + (STRIKE_END - RAISE_ARM) * strike;
            rightArm.zRot = 0.06F;
        }
        else
        {
            rightArm.xRot = state.atAttention ? 0 : -stride * 0.8F;
            rightArm.zRot = state.atAttention ? ARM_IN : 0.06F;
        }

        tabardFront.xRot = -Math.abs(stride) * TABARD_FOLLOW + Mth.sin(state.ageInTicks * 0.07F) * TABARD_SWAY;
        tabardBack.xRot = Math.abs(stride) * TABARD_FOLLOW + Mth.sin(state.ageInTicks * 0.07F + 1.3F) * TABARD_SWAY;
    }
}
