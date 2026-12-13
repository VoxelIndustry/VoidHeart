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
import net.voxelindustry.voidheart.client.render.mob.JormungandrRender;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A breach's worm's head, drawn three times over its pixels: a blunt hide whose front is a round maw ringed in rows of teeth, closed by two jaws
 * that part up and down as it gathers itself and gape as it strikes. Its body is drawn apart, a {@link WormSegmentModel} for each length.
 */
public class JormungandrModel extends EntityModel<JormungandrRender.State>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "jormungandr"), "main");

    /** How much bigger than its pixels it is drawn. */
    public static final float SCALE = 3;
    // How far its jaws swing open, in radians
    private static final float GAPE = 1.25F;
    private static final float BREATHE = 0.05F;

    private final ModelPart head;
    private final ModelPart upper;
    private final ModelPart lower;

    public JormungandrModel(ModelPart root)
    {
        super(root);
        head = root.getChild("head");
        upper = head.getChild("upper_jaw");
        lower = head.getChild("lower_jaw");
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        // Its middle sits half its height over the ground: 24 is the ground, in pixels a third of the head's size
        var head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 52).addBox(-8.5F, -8.5F, -7, 17, 17, 13),
                PartPose.offset(0, 24 - 8.5F, 0));
        // The maw, a plate of teeth a little proud of the hide's front
        head.addOrReplaceChild("maw", CubeListBuilder.create().texOffs(60, 52).addBox(-6, -6, -7.3F, 12, 12, 1), PartPose.ZERO);
        // The jaws, hinged at the hide's top and bottom edges, a seam between them where they meet
        head.addOrReplaceChild("upper_jaw", CubeListBuilder.create().texOffs(60, 66).addBox(-8.5F, 0, -1.5F, 17, 8.4F, 1.5F),
                PartPose.offset(0, -8.5F, -7.5F));
        head.addOrReplaceChild("lower_jaw", CubeListBuilder.create().texOffs(60, 78).addBox(-8.5F, -8.4F, -1.5F, 17, 8.4F, 1.5F),
                PartPose.offset(0, 8.5F, -7.5F));
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(JormungandrRender.State state)
    {
        super.setupAnim(state);
        head.xRot = state.xRot * Mth.DEG_TO_RAD;
        float open = state.open;
        upper.xRot = -open * GAPE;
        lower.xRot = open * GAPE;
        float breathe = 1 + BREATHE * Mth.sin(state.ageInTicks * 0.12F);
        head.xScale = breathe;
        head.yScale = breathe;
    }
}
