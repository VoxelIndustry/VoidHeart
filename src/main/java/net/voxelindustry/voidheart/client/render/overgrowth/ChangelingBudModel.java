package net.voxelindustry.voidheart.client.render.overgrowth;

import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.model.mob.ModelBoxes;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The pieces of a Changeling's graft that aren't its strain's: the swollen collar it is rooted in, and the bud that does the looking, four pointed petals
 * hinged on a green cup round one eye, the upper one broader and hanging over it as a lid. Each piece is drawn on its own, posed by {@link ChangelingLayer},
 * since many Changelings share them.
 */
public final class ChangelingBudModel
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "changeling_bud"), "main");

    final ModelPart collar;
    final ModelPart cup;
    final ModelPart eye;
    final ModelPart lid;
    final ModelPart petal;

    ChangelingBudModel(ModelPart root)
    {
        collar = root.getChild("collar");
        cup = root.getChild("cup");
        eye = root.getChild("eye");
        lid = root.getChild("lid");
        petal = root.getChild("petal");
    }

    public static LayerDefinition createBodyLayer()
    {
        return LayerDefinition.create(createMesh(), 64, 32);
    }

    /** Every piece about its own origin, where they would run through one another: only the cup and the eye are drawn as they lie here. */
    public static MeshDefinition createMesh()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        // Lumps of callus sunk in the hide at odds with one another, and three roots running out of them under it
        var collar = root.addOrReplaceChild("collar", CubeListBuilder.create().texOffs(0, 18).addBox(-2, -2.2F, -2, 4, 3, 4), PartPose.ZERO);
        collar.addOrReplaceChild("lump_0", CubeListBuilder.create().texOffs(16, 18).addBox(-1.5F, -1.4F, -1.5F, 3, 2, 3),
                PartPose.offsetAndRotation(2, 0, 1, 0, 0.6F, 0.15F));
        collar.addOrReplaceChild("lump_1", CubeListBuilder.create().texOffs(16, 18).addBox(-1.5F, -1.1F, -1.5F, 3, 2, 3),
                PartPose.offsetAndRotation(-1.8F, 0, -1.3F, 0.1F, 1.1F, -0.1F));
        for (int i = 0; i < 3; i++)
            collar.addOrReplaceChild("root_" + i, CubeListBuilder.create().texOffs(28, 18).addBox(-1, -0.6F, 1, 2, 1, 5),
                    PartPose.offsetAndRotation(0, 0, 0, -0.06F, (20 + i * 125) * Mth.DEG_TO_RAD, 0));

        var cup = root.addOrReplaceChild("cup", CubeListBuilder.create().texOffs(16, 10).addBox(-2, -2, -1.2F, 4, 4, 3), PartPose.ZERO);
        // The dark its petals open on, which closes the gaps between them
        cup.addOrReplaceChild("throat", CubeListBuilder.create().texOffs(30, 10).addBox(-2.5F, -2.5F, -3.5F, 5, 5, 3, new CubeDeformation(-0.2F)), PartPose.ZERO);
        // Four sepals bent back off the cup's corners, along the stem rather than round the face like a flower's
        for (int i = 0; i < 4; i++)
        {
            var turned = cup.addOrReplaceChild("sepal_" + i, CubeListBuilder.create(), PartPose.offsetAndRotation(0, 0, 0, 0, 0, (45 + i * 90) * Mth.DEG_TO_RAD));
            turned.addOrReplaceChild("leaf", CubeListBuilder.create().texOffs(58, 0).addBox(-1.5F, 0, 0, 3, 6, 0, ModelBoxes.FRONT),
                    PartPose.offsetAndRotation(0, 2.2F, 0, 66 * Mth.DEG_TO_RAD, 0, 0));
        }
        root.addOrReplaceChild("eye", CubeListBuilder.create().texOffs(0, 10).addBox(-2, -2, -5, 4, 4, 4), PartPose.ZERO);

        // Each hinged at its foot over the axis, its upper stretches bent in toward it
        var petal = root.addOrReplaceChild("petal", CubeListBuilder.create().texOffs(0, 0).addBox(-2.5F, -1, -4, 5, 1, 4), PartPose.ZERO);
        var tip = petal.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(18, 0).addBox(-1.5F, 0, -3, 3, 1, 3), bent(-1, -4, 34));
        tip.addOrReplaceChild("point", CubeListBuilder.create().texOffs(30, 0).addBox(-0.5F, 0, -2, 1, 1, 2), bent(0, -3, 14));
        var lid = root.addOrReplaceChild("lid", CubeListBuilder.create().texOffs(0, 5).addBox(-3, -1, -4, 6, 1, 4), PartPose.ZERO);
        var hood = lid.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(20, 5).addBox(-2, 0, -3, 4, 1, 3), bent(-1, -4, 38));
        hood.addOrReplaceChild("point", CubeListBuilder.create().texOffs(34, 5).addBox(-1, 0, -1, 2, 1, 1), bent(0, -3, 18));
        return mesh;
    }

    private static PartPose bent(float y, float z, float angle)
    {
        return PartPose.offsetAndRotation(0, y, z, angle * Mth.DEG_TO_RAD, 0, 0);
    }
}
