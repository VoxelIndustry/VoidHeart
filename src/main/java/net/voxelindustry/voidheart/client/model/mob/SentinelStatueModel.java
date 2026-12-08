package net.voxelindustry.voidheart.client.model.mob;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A palace guard carved in sandstone, standing to attention with a halberd upright in its right hand: a crested headdress, a broad chest, a pleated kilt and
 * gilt pauldrons. It holds one pose always, since no one ever sees it move.
 */
public class SentinelStatueModel extends EntityModel<LivingEntityRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "sentinel_statue"), "main");

    private static final float HALBERD_ARM_PITCH = -0.3F;
    private static final float LEFT_ARM_ROLL = -0.06F;

    public SentinelStatueModel(ModelPart root)
    {
        super(root);
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();

        root.addOrReplaceChild("head", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-4, -8, -4, 8, 8, 8)
                        .texOffs(32, 0).addBox(-0.5F, -12, -4.5F, 1, 4, 9),
                PartPose.ZERO);

        var body = root.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(0, 16).addBox(-5, 0, -2.5F, 10, 12, 5),
                PartPose.ZERO);
        body.addOrReplaceChild("kilt", CubeListBuilder.create()
                        .texOffs(0, 33).addBox(-5.5F, 10, -3, 11, 5, 6),
                PartPose.ZERO);

        var rightArm = root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                        .texOffs(32, 16).addBox(-3, -2, -2, 4, 12, 4)
                        .texOffs(36, 48).addBox(-3.5F, -2.5F, -2.5F, 5, 3, 5),
                PartPose.offsetAndRotation(-6, 2, 0, HALBERD_ARM_PITCH, 0, 0));
        // Held upright whatever the arm's pitch, its foot just off the ground
        rightArm.addOrReplaceChild("halberd", CubeListBuilder.create()
                        .texOffs(60, 0).addBox(-0.5F, -22, -0.5F, 1, 34, 1)
                        .texOffs(16, 48).addBox(-0.5F, -21, -5.5F, 1, 7, 5)
                        .texOffs(28, 48).addBox(-0.5F, -24, -0.5F, 1, 2, 1),
                PartPose.offsetAndRotation(-1, 9, -0.5F, -HALBERD_ARM_PITCH, 0, 0));

        root.addOrReplaceChild("left_arm", CubeListBuilder.create().mirror()
                        .texOffs(32, 16).addBox(-1, -2, -2, 4, 12, 4)
                        .texOffs(36, 48).addBox(-1.5F, -2.5F, -2.5F, 5, 3, 5),
                PartPose.offsetAndRotation(6, 2, 0, 0, 0, LEFT_ARM_ROLL));

        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                        .texOffs(0, 48).addBox(-2, 0, -2, 4, 12, 4),
                PartPose.offset(-2.5F, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().mirror()
                        .texOffs(0, 48).addBox(-2, 0, -2, 4, 12, 4),
                PartPose.offset(2.5F, 12, 0));

        return LayerDefinition.create(mesh, 64, 64);
    }
}
