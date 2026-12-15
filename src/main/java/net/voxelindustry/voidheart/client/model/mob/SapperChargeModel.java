package net.voxelindustry.voidheart.client.model.mob;

import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A sapper's charge: an iron-banded casing with an amber lens at its front and a fuse stub on top, standing on its foot at y 24 with its back on z 0 and its
 * front toward -z, as it stands set against a wall or hangs on a sapper's back.
 */
public class SapperChargeModel extends Model<Float>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "sapper_charge"), "main");
    public static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/keep/sapper_charge.png");
    public static final Identifier GLOW = Identifier.fromNamespaceAndPath(MODID, "textures/entity/keep/sapper_charge_glow.png");

    public SapperChargeModel(ModelPart root)
    {
        super(root, RenderTypes::entityCutout);
    }

    public static LayerDefinition createLayer()
    {
        var mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("charge", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3, 17, -4.1F, 6, 7, 4)
                .texOffs(0, 12).addBox(-3, 18, -4.1F, 6, 1, 4, ModelBoxes.proud(0.25F, 0, 0.25F))
                .texOffs(0, 12).addBox(-3, 22, -4.1F, 6, 1, 4, ModelBoxes.proud(0.25F, 0, 0.25F))
                .texOffs(22, 0).addBox(-1, 19.5F, -5.1F, 2, 2, 1)
                .texOffs(22, 4).addBox(-0.5F, 15, -2.6F, 1, 2, 1), PartPose.ZERO);
        return LayerDefinition.create(mesh, 32, 32);
    }
}
