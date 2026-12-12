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
import net.voxelindustry.voidheart.client.render.state.CocoonRenderState;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A cluster of roe hanging from where it was laid: a knot of flesh at the top and pale sacs of several sizes hanging off it on short strands, each with
 * a dark shape curled inside. It sways in the water, the sacs shudder as noise builds up, and they swell as it bursts.
 */
public class RoeModel extends EntityModel<CocoonRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "breach_roe"), "main");

    // Each sac: its size, where it hangs from the knot and how far down
    private static final float[][] SACS = {
            { 5, 0, 0, 3.5F }, { 4, -3.2F, 1.2F, 2.5F }, { 4, 2.8F, -1.6F, 3 }, { 3, 1.5F, 3, 1.5F }, { 3, -2, -3, 2 }, { 4, 0.5F, -3.6F, 5.5F },
            { 3, -3.4F, -1.2F, 5.8F }, { 3, 3.3F, 1.8F, 5.2F } };

    private final ModelPart knot;
    private final ModelPart[] sacs = new ModelPart[SACS.length];

    public RoeModel(ModelPart root)
    {
        super(root);
        knot = root.getChild("knot");
        for (int i = 0; i < SACS.length; i++)
            sacs[i] = knot.getChild("sac_" + i);
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        // The knot at the top, against what it hangs from, its top 8 pixels over the entity's feet: the face of the block it clings to
        var knot = root.addOrReplaceChild("knot", CubeListBuilder.create().texOffs(36, 0).addBox(-2.5F, 0, -2.5F, 5, 2, 5), PartPose.offset(0, 16, 0));
        for (int i = 0; i < SACS.length; i++)
        {
            float size = SACS[i][0];
            int v = size == 5 ? 0 : size == 4 ? 10 : 18;
            var sac = CubeListBuilder.create().texOffs(0, v).addBox(-size / 2, 0, -size / 2, size, size, size)
                    // Its strand, from the knot down to the sac's top
                    .texOffs(36, 8).addBox(-0.4F, -SACS[i][3] + 0.2F, -0.4F, 0.8F, SACS[i][3], 0.8F);
            knot.addOrReplaceChild("sac_" + i, sac, PartPose.offset(SACS[i][1], 2 + SACS[i][3], SACS[i][2]));
        }
        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    public void setupAnim(CocoonRenderState state)
    {
        super.setupAnim(state);
        float age = state.ageInTicks;
        knot.xRot = Mth.sin(age * 0.05F) * 0.08F;
        knot.zRot = Mth.cos(age * 0.043F) * 0.08F;
        for (int i = 0; i < sacs.length; i++)
        {
            var sac = sacs[i];
            float shudder = state.unrest * state.unrest * 0.25F;
            sac.xRot = Mth.sin(age * 0.07F + i) * 0.12F + Mth.sin(age * 2.3F + i * 1.7F) * shudder;
            sac.zRot = Mth.cos(age * 0.06F + i * 0.8F) * 0.12F + Mth.cos(age * 2.1F + i) * shudder;
            float swell = 0.8F + state.growth * 0.3F + state.breaking * state.breaking * 0.5F + Mth.sin(age * 0.1F + i) * 0.03F;
            sac.xScale = swell;
            sac.yScale = swell;
            sac.zScale = swell;
        }
    }
}
