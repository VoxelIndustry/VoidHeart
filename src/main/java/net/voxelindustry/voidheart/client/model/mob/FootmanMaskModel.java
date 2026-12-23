package net.voxelindustry.voidheart.client.model.mob;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.render.state.FootmanRenderState;
import net.voxelindustry.voidheart.common.content.palatine.footman.MaskFall;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The mask a Footman wears: a blank pale face held by nothing before its hood, which goes round the hood to face whoever it looks at and rolls over on its own middle.
 * Once its wearer is slain it drops to the ground before it.
 */
public class FootmanMaskModel extends EntityModel<FootmanRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "footman"), "mask");

    private static final float HIPS = 12, NECK = -12, FACE = -4;
    /** Half the hood's width, and how far clear of it the mask hangs. */
    private static final float HOOD = 3.5F, CLEAR = 1.1F, NOD = 3;
    private static final float GROUND = 24;

    private final ModelPart body, neck, turn, mask;

    public FootmanMaskModel(ModelPart root)
    {
        super(root);
        body = root.getChild("body");
        neck = body.getChild("neck");
        turn = neck.getChild("turn");
        mask = turn.getChild("mask");
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var turn = mesh.getRoot().addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0, HIPS, 0))
                .addOrReplaceChild("neck", CubeListBuilder.create(), PartPose.offset(0, NECK, 0))
                .addOrReplaceChild("turn", CubeListBuilder.create(), PartPose.offset(0, FACE, 0));
        // An oval of three: a brow, the face, and a chin drawn to a point, each run a hair into the face
        turn.addOrReplaceChild("mask", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4, -4.5F, -0.5F, 8, 8, 1)
                .texOffs(0, 10).addBox(-3, -5.5F, -0.5F, 6, 1, 1, new CubeDeformation(-ModelBoxes.GAP, ModelBoxes.GAP, -ModelBoxes.GAP))
                .texOffs(0, 12).addBox(-3, 3.5F, -0.5F, 6, 2, 1, new CubeDeformation(-ModelBoxes.GAP, ModelBoxes.GAP, -ModelBoxes.GAP))
                .texOffs(0, 15).addBox(-1.5F, 5.5F, -0.5F, 3, 1, 1, new CubeDeformation(-2 * ModelBoxes.GAP, 2 * ModelBoxes.GAP, -2 * ModelBoxes.GAP)),
                PartPose.offset(0, 0, -HOOD - CLEAR));
        return LayerDefinition.create(mesh, 32, 32);
    }

    @Override
    public void setupAnim(FootmanRenderState state)
    {
        super.setupAnim(state);
        if (state.dying >= 0)
        {
            // Laid from the ground up, with the body and neck it hung from left out of it
            body.y = 0;
            neck.y = 0;
            turn.y = 0;
            mask.y = GROUND - (float) MaskFall.height(state.dying) * 16;
            mask.z = -HOOD - CLEAR - (float) MaskFall.slid(state.dying) * 16;
            mask.xRot = -(float) MaskFall.tipped(state.dying) * Mth.HALF_PI;
            mask.zRot = state.maskRoll * Mth.DEG_TO_RAD;
            return;
        }
        body.xRot = FootmanModel.lean(state);
        neck.yRot = (state.yRot + state.hoodYaw) * Mth.DEG_TO_RAD;
        neck.xRot = state.xRot * Mth.DEG_TO_RAD * 0.7F;
        turn.yRot = state.maskYaw * Mth.DEG_TO_RAD;
        turn.xRot = state.maskPitch * Mth.DEG_TO_RAD;
        // Further out as it comes round, clear of the hood's corners
        mask.z = -HOOD * (Math.abs(Mth.cos(turn.yRot)) + Math.abs(Mth.sin(turn.yRot))) - CLEAR - NOD * Math.abs(Mth.sin(turn.xRot));
        mask.zRot = state.maskRoll * Mth.DEG_TO_RAD;
    }
}
