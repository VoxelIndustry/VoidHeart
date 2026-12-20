package net.voxelindustry.voidheart.client.model.mob;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.render.state.UnraisedHuskRenderState;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * One of the Unraised, a void-walker of a player's build dried to ash in their gear: the hood over a dark hollow of a face, a long coat whose skirt hangs
 * to the knee, sleeves over the arms and a shielding apparatus's frame strapped to the back, rails, bars and its break core. Its staff is the item in its hand.
 */
public class UnraisedHuskModel extends HumanoidModel<UnraisedHuskRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "unraised_husk"), "main");

    private static final float COAT   = 0.3F;
    private static final float SKIRT  = 0.4F;
    private static final float SLEEVE = 0.25F;
    /** Where the frame sits on the back, sunk a hair into the coat so their faces never share a plane. */
    private static final float FRAME_Z = 2 + COAT - ModelBoxes.GAP;
    /** How far its head hangs, as something long dead. */
    private static final float HANG   = 0.2F;
    /** Its staff raised high and its other hand held out as it draws its circle. */
    private static final float TELL_RAISE = -2.7F;
    private static final float TELL_OUT   = -1.3F;
    /** Both hands pressed forward as it sinks into a wall or comes out of one. */
    private static final float PRESS = -1.45F;

    public UnraisedHuskModel(ModelPart root)
    {
        super(root);
    }

    public static LayerDefinition createLayer()
    {
        var mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0);
        var root = mesh.getRoot();
        var body = root.getChild("body");
        body.addOrReplaceChild("coat", CubeListBuilder.create().texOffs(16, 32).addBox(-4, 0, -2, 8, 12, 4, new CubeDeformation(COAT)), PartPose.ZERO);
        body.addOrReplaceChild("skirt", CubeListBuilder.create().texOffs(0, 48).addBox(-4, 12, -2, 8, 6, 4, new CubeDeformation(SKIRT)), PartPose.ZERO);
        body.addOrReplaceChild("frame", CubeListBuilder.create()
                .texOffs(56, 32).addBox(-3.5F, 1, FRAME_Z, 1, 10, 1)
                .texOffs(56, 32).addBox(2.5F, 1, FRAME_Z, 1, 10, 1)
                .texOffs(24, 48).addBox(-2.5F, 2, FRAME_Z, 5, 1, 1)
                .texOffs(24, 48).addBox(-2.5F, 9, FRAME_Z, 5, 1, 1)
                .texOffs(24, 52).addBox(-1, 4.5F, FRAME_Z, 2, 2, 1), PartPose.ZERO);
        root.getChild("right_arm").addOrReplaceChild("sleeve",
                CubeListBuilder.create().texOffs(40, 32).addBox(-3, -2, -2, 4, 12, 4, new CubeDeformation(SLEEVE)), PartPose.ZERO);
        root.getChild("left_arm").addOrReplaceChild("sleeve",
                CubeListBuilder.create().texOffs(40, 32).mirror().addBox(-1, -2, -2, 4, 12, 4, new CubeDeformation(SLEEVE)), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(UnraisedHuskRenderState state)
    {
        super.setupAnim(state);
        head.xRot += HANG;
        switch (state.act)
        {
            case TELL ->
            {
                rightArm.xRot = TELL_RAISE + Mth.sin(state.ageInTicks * 0.4F) * 0.05F;
                rightArm.yRot = -0.2F;
                leftArm.xRot = TELL_OUT;
                leftArm.yRot = 0.35F;
            }
            case SINK, EMERGE ->
            {
                rightArm.xRot = PRESS;
                leftArm.xRot = PRESS;
                rightArm.yRot = 0.1F;
                leftArm.yRot = -0.1F;
            }
            default ->
            {
            }
        }
        if (state.rising > 0)
        {
            // Its arms still crossed over its chest as it was laid, falling to its sides as it stands
            float laid = Mth.clamp(state.rising * 1.6F, 0, 1);
            rightArm.xRot = Mth.lerp(laid, rightArm.xRot, -1.1F);
            rightArm.yRot = Mth.lerp(laid, rightArm.yRot, -0.7F);
            leftArm.xRot = Mth.lerp(laid, leftArm.xRot, -1.1F);
            leftArm.yRot = Mth.lerp(laid, leftArm.yRot, 0.7F);
            head.xRot = Mth.lerp(laid, head.xRot, 0.5F);
        }
    }
}
