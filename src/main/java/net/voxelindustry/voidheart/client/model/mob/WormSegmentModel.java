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
import net.voxelindustry.voidheart.client.render.mob.WormSegmentRender;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * One length of a breach's worm, sixteen pixels thick and drawn as thick as that length of the body: a ring of flesh with a darker band round its
 * middle. A sea worm's lengths carry a stepped fin along the back, and now and then a pair of fins along the flanks, which break the water as it swims
 * just under it. Its middle is its origin, so its renderer turns it about there.
 */
public class WormSegmentModel extends EntityModel<WormSegmentRender.State>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "jormungandr_segment"), "main");

    /** How many pixels thick the body is drawn, against its girth in blocks. */
    public static final float PIXELS = 16;
    private static final float FIN_SWAY = 0.15F;

    private final ModelPart body;
    private final ModelPart dorsal;
    private final ModelPart leftFin;
    private final ModelPart rightFin;

    public WormSegmentModel(ModelPart root)
    {
        super(root);
        body = root.getChild("body");
        dorsal = body.getChild("dorsal");
        leftFin = body.getChild("left_fin");
        rightFin = body.getChild("right_fin");
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        var body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-8, -8, -6.5F, 16, 16, 13)
                .texOffs(0, 30).addBox(-8.5F, -8.5F, -1.5F, 17, 17, 3), PartPose.ZERO);
        // A stepped fin, its foot sunk into the back
        body.addOrReplaceChild("dorsal", CubeListBuilder.create().texOffs(60, 0).addBox(-0.5F, -12, -4, 1, 4.5F, 9)
                .texOffs(60, 16).addBox(-0.4F, -15, -1, 0.8F, 3.2F, 5), PartPose.ZERO);
        body.addOrReplaceChild("left_fin", CubeListBuilder.create().texOffs(42, 30).addBox(0, 0, -3, 7.5F, 1, 7), PartPose.offset(7.5F, 2, 0));
        body.addOrReplaceChild("right_fin", CubeListBuilder.create().texOffs(42, 30).mirror().addBox(-7.5F, 0, -3, 7.5F, 1, 7), PartPose.offset(-7.5F, 2, 0));
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(WormSegmentRender.State state)
    {
        super.setupAnim(state);
        body.xRot = state.pitch * Mth.DEG_TO_RAD;
        dorsal.visible = state.dorsal;
        leftFin.visible = state.flankFins;
        rightFin.visible = state.flankFins;
        float sway = Mth.sin(state.ageInTicks * 0.2F + state.index * 0.8F) * FIN_SWAY;
        leftFin.zRot = sway;
        rightFin.zRot = -sway;
    }
}
