package net.voxelindustry.voidheart.client.model.mob;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.render.mob.DevouringMawRender;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The devouring bite's maw: the gorger's two jaw plates and their crooked teeth, nothing else, each hinged at its outer back corner. Open, both swing
 * forward toward whoever called it; shut, they meet across the middle of what they closed on.
 */
public class DevouringMawModel extends EntityModel<DevouringMawRender.State>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "devouring_maw"), "main");

    /** The middle of the shut jaws in the model's pixels, which the renderer puts on its creature. */
    public static final float MIDDLE_Y = -2.25F;
    public static final float MIDDLE_Z = -5.35F;
    /** How wide and tall the shut jaws are, in pixels. */
    public static final float WIDTH    = 10;
    public static final float HEIGHT   = 5.5F;

    private final ModelPart rightJaw;
    private final ModelPart leftJaw;

    public DevouringMawModel(ModelPart root)
    {
        super(root);
        var maw = root.getChild("maw");
        rightJaw = maw.getChild("right_jaw");
        leftJaw = maw.getChild("left_jaw");
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var maw = mesh.getRoot().addOrReplaceChild("maw", CubeListBuilder.create(), PartPose.ZERO);

        // As the gorger's: each jaw stops short of the middle, and its teeth cross the slit between the other's
        var right = maw.addOrReplaceChild("right_jaw", CubeListBuilder.create()
                        .texOffs(0, 14).addBox(0, -5, -3.5F, 4.7F, 5.5F, 3.5F),
                PartPose.offset(-5, 0, -3.6F));
        var left = maw.addOrReplaceChild("left_jaw", CubeListBuilder.create()
                        .texOffs(0, 14).mirror().addBox(-4.7F, -5, -3.5F, 4.7F, 5.5F, 3.5F),
                PartPose.offset(5, 0, -3.6F));
        float[] rightTeeth = { -4.4F, -2.6F, -0.8F };
        float[] leftTeeth = { -3.5F, -1.7F };
        for (int i = 0; i < rightTeeth.length; i++)
            right.addOrReplaceChild("tooth_" + i, CubeListBuilder.create().texOffs(32, 14).addBox(4.4F, rightTeeth[i], -3.1F, 1.0F, 1.2F, 0.9F),
                    PartPose.ZERO);
        for (int i = 0; i < leftTeeth.length; i++)
            left.addOrReplaceChild("tooth_" + i, CubeListBuilder.create().texOffs(32, 14).mirror().addBox(-5.4F, leftTeeth[i], -2.9F, 1.0F, 1.2F, 0.9F),
                    PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 48);
    }

    @Override
    public void setupAnim(DevouringMawRender.State state)
    {
        super.setupAnim(state);
        // Swung forward, toward the caster, as far as the state says it gapes
        rightJaw.yRot = state.gape;
        leftJaw.yRot = -state.gape;
    }
}
