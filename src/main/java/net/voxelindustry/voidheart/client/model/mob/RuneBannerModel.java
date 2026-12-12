package net.voxelindustry.voidheart.client.model.mob;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** A standard bearer's banner planted in the ground: {@link StandardModel#banner}'s pieces, the pole's foot sunk a little into the ground, its cloth stirring. */
public class RuneBannerModel extends EntityModel<LivingEntityRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "rune_banner"), "main");

    /** How high the banner's grip stands over the ground, the pole reaching four under it. */
    private static final float GRIP = 24 - 3;

    private final ModelPart clothFront;
    private final ModelPart clothBack;

    public RuneBannerModel(ModelPart root)
    {
        super(root);
        var banner = root.getChild("banner");
        clothFront = banner.getChild("cloth_front");
        clothBack = banner.getChild("cloth_back");
    }

    public static LayerDefinition createLayer()
    {
        var mesh = new MeshDefinition();
        StandardModel.banner(mesh.getRoot(), PartPose.offset(0, GRIP, 0));
        return LayerDefinition.create(mesh, 128, 64);
    }

    @Override
    public void setupAnim(LivingEntityRenderState state)
    {
        super.setupAnim(state);
        float lean = StandardModel.clothLean(state.ageInTicks, 0);
        clothFront.xRot = lean;
        clothBack.xRot = lean;
    }
}
