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
import net.voxelindustry.voidheart.client.render.state.GapingBaitRenderState;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** A Hungry strain's fruit split across its middle into two toothed jaws, its stem still on the upper, slowly opening and closing. */
public class GapingBaitModel extends EntityModel<GapingBaitRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "gaping_bait"), "main");

    /** How far its upper jaw stands open at the least and the most, in degrees, and how fast it works. */
    private static final float SHUT = 8;
    private static final float OPEN = 52;
    private static final float RATE = 0.16F;
    /** How small the last of it is. */
    private static final float LAST = 0.5F;

    private final ModelPart bait;
    private final ModelPart upper;
    private final ModelPart tongue;

    public GapingBaitModel(ModelPart root)
    {
        super(root);
        bait = root.getChild("bait");
        upper = bait.getChild("upper");
        tongue = bait.getChild("tongue");
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var bait = mesh.getRoot().addOrReplaceChild("bait", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -3, -4, 8, 3, 8), PartPose.offset(0, 24, 0));
        // Its lower teeth stand outside the upper ones, so they pass as it shuts
        teeth(bait, 3.5F, -5, 0, 6);
        bait.addOrReplaceChild("tongue", CubeListBuilder.create().texOffs(0, 23).addBox(-1.5F, -0.6F, -5, 3, 1, 5), PartPose.offset(0, -3, 2));
        // Hinged at its back
        var upper = bait.addOrReplaceChild("upper", CubeListBuilder.create().texOffs(0, 11).addBox(-4, -4, -8, 8, 4, 8), PartPose.offset(0, -3.1F, 4));
        teeth(upper.addOrReplaceChild("upper_teeth", CubeListBuilder.create(), PartPose.offset(0, 0, -4)), 2.9F, 0, 3, 8);
        upper.addOrReplaceChild("stem", CubeListBuilder.create().texOffs(16, 23).addBox(-0.5F, -2.8F, -0.5F, 1, 3, 1), PartPose.offsetAndRotation(0, -4, -4, 0, 0, 0.35F));
        upper.addOrReplaceChild("leaf", CubeListBuilder.create().texOffs(20, 23).addBox(0, -2, 0, 3, 2, 0, ModelBoxes.FRONT), PartPose.offset(1, -5.8F, -4));
        return LayerDefinition.create(mesh, 64, 32);
    }

    /** Teeth round the front and sides of a jaw, so far in from its middle, from one height down. */
    private static void teeth(PartDefinition jaw, float in, float top, int frontRow, int sideRow)
    {
        jaw.addOrReplaceChild("teeth_front", CubeListBuilder.create().texOffs(33, frontRow).addBox(-3.5F, top, 0, 7, 2, 0, ModelBoxes.FRONT), PartPose.offset(0, 0, -in));
        jaw.addOrReplaceChild("teeth_left", CubeListBuilder.create().texOffs(33, sideRow).addBox(0, top, -3.5F, 0, 2, 7, ModelBoxes.LEFT), PartPose.offset(-in, 0, 0));
        jaw.addOrReplaceChild("teeth_right", CubeListBuilder.create().texOffs(33, sideRow).addBox(0, top, -3.5F, 0, 2, 7, ModelBoxes.RIGHT), PartPose.offset(in, 0, 0));
    }

    @Override
    public void setupAnim(GapingBaitRenderState state)
    {
        super.setupAnim(state);
        float size = Mth.lerp(state.left, LAST, 1);
        bait.xScale = size;
        bait.yScale = size;
        bait.zScale = size;
        // Lingers open, then shuts quicker than it opened
        float wave = 0.5F + 0.5F * Mth.sin(state.ageInTicks * RATE + 0.5F * Mth.sin(state.ageInTicks * RATE));
        upper.xRot = -Mth.lerp(wave, SHUT, OPEN) * Mth.DEG_TO_RAD;
        tongue.xRot = -0.25F * wave;
    }
}
